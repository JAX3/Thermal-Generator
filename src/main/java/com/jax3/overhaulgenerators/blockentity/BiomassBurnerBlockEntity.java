package com.jax3.overhaulgenerators.blockentity;

import com.jax3.overhaulgenerators.biomass.BiomassFuel;
import com.jax3.overhaulgenerators.block.BiomassBurnerBlock;
import com.jax3.overhaulgenerators.block.HeatExhaustBlock;
import com.jax3.overhaulgenerators.block.UpgradeType;
import com.jax3.overhaulgenerators.config.BurnerSettings;
import com.jax3.overhaulgenerators.config.Settings;
import com.jax3.overhaulgenerators.config.TGConfig;
import com.jax3.overhaulgenerators.logic.HeatModel;
import com.jax3.overhaulgenerators.logic.HeatState;
import com.jax3.overhaulgenerators.logic.UpgradeEffects;
import com.jax3.overhaulgenerators.menu.BiomassBurnerMenu;
import com.jax3.overhaulgenerators.menu.Int32Data;
import com.jax3.overhaulgenerators.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * The Biomass Burner. Its one slot takes Biomass (anything in the {@link BiomassFuel} data map). Each tick it burns,
 * it makes the configured FE; it pauses while its buffer is full, and pushes FE into neighbours that take it.
 *
 * <p>All three upgrades attach to its faces as they do to the Thermal Generator, with the same limits and diminishing
 * returns. It has no heat, so: Super Chargers multiply its FE/t and how fast it burns; each Water Cooler with water
 * makes Biomass last longer, using water while it burns; each Heat Exhaust is a flue, its fan drawing air through the
 * firebox while it burns for extra FE (the {@code biomassBurner} config's bonus), at no extra Biomass. FE is worked out in milli-FE with the fraction carried, and
 * burn time in milli-ticks, as in the Thermal Generator.
 */
public class BiomassBurnerBlockEntity extends BlockEntity implements WorldlyContainer, MenuProvider, UpgradeHost {
    public static final int SLOT_FUEL = 0;
    private static final int[] SLOTS = {SLOT_FUEL};

    // Synced to the window (see BiomassBurnerMenu).
    public static final int DATA_ENERGY = 0, DATA_CAPACITY = 1, DATA_MADE = 2, DATA_OUTPUT = 3, DATA_BURN_LEFT = 4,
            DATA_BURN_TOTAL = 5, DATA_STATUS = 6, DATA_MAX_OUTPUT = 7, DATA_FUEL_RATE = 8, DATA_CHARGER_ENERGY = 9,
            DATA_CHARGER_FUEL = 10, DATA_COOLER_FUEL = 11, DATA_COOLERS = 12, DATA_COOLERS_ATTACHED = 13, DATA_CHARGERS = 14,
            DATA_CHARGERS_ATTACHED = 15, DATA_WATERED = 16, DATA_EXHAUSTS = 17, DATA_EXHAUSTS_ATTACHED = 18,
            DATA_EXHAUST_ENERGY = 19, DATA_COUNT = 20;

    private final NonNullList<ItemStack> items = NonNullList.withSize(1, ItemStack.EMPTY);
    private final GeneratorEnergy energy;
    private final ContainerData data = new Int32Data(DATA_COUNT, this::dataValue);
    private final EnergyPush push = new EnergyPush();

    // Saved.
    private int burnLeftMilli, burnTotalMilli;
    private long carryMilli;

    // Worked out each tick (shown in the window).
    private RunStatus status = RunStatus.NO_FUEL;
    private long madeMilli;
    private int outputLastTick;
    private int fuelRate = 1000, chargerEnergy = 1000, chargerFuel = 1000, coolerFuel = 1000, exhaustEnergy = 1000, watered;
    private boolean fansRunning;
    private int lastComparator = -1;

    // Attachment, recounted only when a neighbour changes.
    private UpgradeSet upgrades = UpgradeSet.EMPTY;
    private boolean upgradesDirty = true;

    public BiomassBurnerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BIOMASS_BURNER.get(), pos, state);
        BurnerSettings s = TGConfig.burner();
        this.energy = new GeneratorEnergy(s.energyCapacity(), s.maxOutputPerTick(), this::setChanged);
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) return;
        BurnerSettings s = TGConfig.burner();
        Settings us = TGConfig.settings(); // the upgrades' numbers are shared with the Thermal Generator
        energy.refreshLimits(s.energyCapacity(), s.maxOutputPerTick());
        if (upgradesDirty) refreshUpgrades(us);

        // Upgrade factors.
        List<WaterCoolerBlockEntity> coolers = coolers();
        watered = 0;
        for (WaterCoolerBlockEntity cooler : coolers) {
            if (cooler.tank().getAmount() >= us.coolerWaterPerTick()) watered++;
        }
        int chargers = upgrades.activeCount(UpgradeType.SUPER_CHARGER);
        chargerEnergy = UpgradeEffects.chargerEnergy(chargers, us);
        chargerFuel = UpgradeEffects.chargerFuel(chargers, us);
        coolerFuel = UpgradeEffects.coolerFuel(watered, us);
        exhaustEnergy = exhaustFactor(upgrades.activeCount(UpgradeType.HEAT_EXHAUST), s, us);
        fuelRate = HeatModel.fuelRate(chargerFuel, coolerFuel);

        if (s.pauseWhenFull() && energy.isFull()) {
            status = RunStatus.BUFFER_FULL;
        } else {
            status = burnLeftMilli > 0 ? RunStatus.RUNNING : startNextFuel(s);
        }
        madeMilli = 0;
        boolean running = status == RunStatus.RUNNING;
        if (running) {
            madeMilli = (long) s.energyPerTick() * chargerEnergy * exhaustEnergy / 1000L;
            long[] split = HeatModel.carry(carryMilli, madeMilli);
            int whole = (int) Math.min(Integer.MAX_VALUE, split[0]);
            carryMilli = split[1];
            if (energy.add(whole) < whole) carryMilli = 0; // full: what didn't fit is lost, fraction too
            burnLeftMilli -= fuelRate;
            setChanged();
        }
        // Coolers with water use it while the burner burns.
        for (WaterCoolerBlockEntity cooler : coolers) {
            boolean using = running && cooler.tank().getAmount() >= us.coolerWaterPerTick();
            if (using) cooler.tank().drain(us.coolerWaterPerTick());
            cooler.report(using, 0);
        }
        // Heat Exhaust fans spin while it burns.
        if (running != fansRunning) {
            fansRunning = running;
            setExhaustFans(running);
        }
        outputLastTick = s.pushEnergy() ? push.push(serverLevel, worldPosition, energy, s.maxOutputPerTick(), upgrades::isActive) : 0;

        boolean lit = status == RunStatus.RUNNING;
        BlockState state = getBlockState();
        if (state.getValue(BiomassBurnerBlock.LIT) != lit) {
            level.setBlock(worldPosition, state.setValue(BiomassBurnerBlock.LIT, lit), Block.UPDATE_ALL);
        }
        int comparator = comparatorSignal();
        if (comparator != lastComparator) {
            lastComparator = comparator;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    /** Takes one item from the slot and starts burning it. */
    private RunStatus startNextFuel(BurnerSettings s) {
        ItemStack fuel = items.get(SLOT_FUEL);
        int ticks = s.burnTicks(BiomassFuel.burnTime(fuel));
        if (ticks <= 0) {
            burnLeftMilli = Math.max(0, burnLeftMilli);
            burnTotalMilli = 0;
            return RunStatus.NO_FUEL;
        }
        fuel.shrink(1);
        if (fuel.isEmpty()) items.set(SLOT_FUEL, ItemStack.EMPTY);
        burnTotalMilli = (int) Math.min(Integer.MAX_VALUE, ticks * 1000L);
        // A fraction of a tick overrun on the last item comes off this one, so nothing is lost or gained.
        burnLeftMilli += burnTotalMilli;
        setChanged();
        return RunStatus.RUNNING;
    }

    // --- Upgrades --------------------------------------------------------------------------------------------------

    @Override
    public boolean accepts(UpgradeType type) {
        return true;
    }

    /** The FE factor of {@code count} Heat Exhausts, in permille: {@code 1 + bonus × (w₀ + w₁ + …)}. */
    public static int exhaustFactor(int count, BurnerSettings s, Settings us) {
        return (int) Math.min(Integer.MAX_VALUE, 1000L + UpgradeEffects.sum(count, s.exhaustEnergyPermille(), us.exhaustDiminishing()));
    }

    private void setExhaustFans(boolean on) {
        for (BlockPos pos : upgrades.active(UpgradeType.HEAT_EXHAUST)) setExhaustFan(pos, on);
    }

    private void setExhaustFan(BlockPos pos, boolean on) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof HeatExhaustBlock && state.getValue(HeatExhaustBlock.ACTIVE) != on) {
            level.setBlock(pos, state.setValue(HeatExhaustBlock.ACTIVE, on), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void markUpgradesDirty() {
        upgradesDirty = true;
    }

    @Override
    public boolean isActiveUpgrade(BlockPos pos) {
        if (upgradesDirty && level != null) refreshUpgrades(TGConfig.settings());
        return upgrades.isActive(pos);
    }

    public UpgradeSet upgrades() {
        return upgrades;
    }

    private void refreshUpgrades(Settings us) {
        UpgradeSet old = upgrades;
        upgrades = UpgradeSet.scan(level, worldPosition, us, this::accepts);
        upgradesDirty = false;
        for (BlockPos pos : old.active(UpgradeType.WATER_COOLER)) {
            if (!upgrades.isActive(pos) && level.getBlockEntity(pos) instanceof WaterCoolerBlockEntity cooler) cooler.report(false, 0);
        }
        // Exhausts that stopped counting stop their fans; the rest are set again on the next tick.
        for (BlockPos pos : old.active(UpgradeType.HEAT_EXHAUST)) {
            if (!upgrades.isActive(pos)) setExhaustFan(pos, false);
        }
        fansRunning = false;
        setExhaustFans(false);
    }

    private List<WaterCoolerBlockEntity> coolers() {
        List<BlockPos> positions = upgrades.active(UpgradeType.WATER_COOLER);
        if (positions.isEmpty()) return List.of();
        List<WaterCoolerBlockEntity> list = new ArrayList<>(positions.size());
        for (BlockPos pos : positions) {
            if (level.getBlockEntity(pos) instanceof WaterCoolerBlockEntity cooler) list.add(cooler);
        }
        return list;
    }

    // --- State for the window, comparators and tests ---------------------------------------------------------------

    private int dataValue(int index) {
        return switch (index) {
            case DATA_ENERGY -> energy.getEnergy();
            case DATA_CAPACITY -> energy.getCapacity();
            case DATA_MADE -> (int) Math.min(Integer.MAX_VALUE, madeMilli);
            case DATA_OUTPUT -> outputLastTick;
            case DATA_BURN_LEFT -> Math.max(0, burnLeftMilli);
            case DATA_BURN_TOTAL -> burnTotalMilli;
            case DATA_STATUS -> status.ordinal();
            case DATA_MAX_OUTPUT -> TGConfig.burner().maxOutputPerTick();
            case DATA_FUEL_RATE -> fuelRate;
            case DATA_CHARGER_ENERGY -> chargerEnergy;
            case DATA_CHARGER_FUEL -> chargerFuel;
            case DATA_COOLER_FUEL -> coolerFuel;
            case DATA_COOLERS -> upgrades.activeCount(UpgradeType.WATER_COOLER);
            case DATA_COOLERS_ATTACHED -> upgrades.attachedCount(UpgradeType.WATER_COOLER);
            case DATA_CHARGERS -> upgrades.activeCount(UpgradeType.SUPER_CHARGER);
            case DATA_CHARGERS_ATTACHED -> upgrades.attachedCount(UpgradeType.SUPER_CHARGER);
            case DATA_WATERED -> watered;
            case DATA_EXHAUSTS -> upgrades.activeCount(UpgradeType.HEAT_EXHAUST);
            case DATA_EXHAUSTS_ATTACHED -> upgrades.attachedCount(UpgradeType.HEAT_EXHAUST);
            case DATA_EXHAUST_ENERGY -> exhaustEnergy;
            default -> 0;
        };
    }

    @Override
    public RunStatus status() {
        return status;
    }

    /** It has no heat (for the Water Cooler's window). */
    @Override
    public int heatMilli() {
        return 0;
    }

    @Override
    public HeatState heatState() {
        return HeatState.OPTIMAL;
    }

    public long madeMilli() {
        return madeMilli;
    }

    public int fuelRate() {
        return fuelRate;
    }

    public GeneratorEnergy energy() {
        return energy;
    }

    public int burnLeftMilli() {
        return burnLeftMilli;
    }

    public int burnTotalMilli() {
        return burnTotalMilli;
    }

    /** 0 when empty, 1-15 by how full the FE buffer is. */
    public int comparatorSignal() {
        int capacity = energy.getCapacity();
        if (energy.getEnergy() <= 0 || capacity <= 0) return 0;
        return 1 + (int) ((long) energy.getEnergy() * 14 / capacity);
    }

    // --- Saving ----------------------------------------------------------------------------------------------------

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        items.clear();
        ContainerHelper.loadAllItems(input, items);
        energy.deserialize(input.childOrEmpty("energy"));
        // 1.1.0 saved whole ticks under burn_left/burn_total.
        burnLeftMilli = input.getIntOr("burn_left_milli", Math.max(0, input.getIntOr("burn_left", 0)) * 1000);
        burnTotalMilli = input.getIntOr("burn_total_milli", Math.max(0, input.getIntOr("burn_total", 0)) * 1000);
        carryMilli = input.getLongOr("carry", 0L);
        upgradesDirty = true;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, items);
        energy.serialize(output.child("energy"));
        output.putInt("burn_left_milli", burnLeftMilli);
        output.putInt("burn_total_milli", burnTotalMilli);
        output.putLong("carry", carryMilli);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        push.clear();
    }

    // --- Menu ------------------------------------------------------------------------------------------------------

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.overhaulgenerators.biomass_burner");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new BiomassBurnerMenu(containerId, inventory, this, data);
    }

    // --- Container (hoppers, pipes and the window) -----------------------------------------------------------------

    public static boolean isFuel(ItemStack stack) {
        return BiomassFuel.burnTime(stack) > 0;
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return isFuel(stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return false;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return isFuel(stack);
    }

    @Override
    public int getContainerSize() {
        return items.size();
    }

    @Override
    public boolean isEmpty() {
        return items.get(SLOT_FUEL).isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack removed = ContainerHelper.removeItem(items, slot, amount);
        if (!removed.isEmpty()) setChanged();
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
        stack.limitSize(getMaxStackSize(stack));
        setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        items.clear();
    }
}
