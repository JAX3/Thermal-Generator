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
import com.jax3.overhaulgenerators.registry.ModSounds;
import net.minecraft.sounds.SoundSource;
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
 * <p>It heats up as it burns, like the Thermal Generator but more gently ({@link TGConfig#burnerHeat()}: its own
 * heat numbers and efficiency table, no overheat damage), and shuts down at its maximum until it cools to the restart
 * temperature. All three upgrades attach to its faces with the generator's limits and diminishing returns: Super
 * Chargers give more FE but burn faster and hotter; Water Coolers with water cool it and make Biomass last longer;
 * Heat Exhausts vent heat as on the generator and are also a flue, their fans drawing air through the firebox while
 * it burns for extra FE (the {@code biomassBurner} config's bonus). Boilers against it take its extra heat, last.
 * FE is worked out in milli-FE with the fraction carried, and burn time in milli-ticks, as in the generator.
 */
public class BiomassBurnerBlockEntity extends BlockEntity implements WorldlyContainer, MenuProvider, UpgradeHost {
    public static final int SLOT_FUEL = 0;
    private static final int[] SLOTS = {SLOT_FUEL};

    // Synced to the window (see BiomassBurnerMenu).
    public static final int DATA_ENERGY = 0, DATA_CAPACITY = 1, DATA_MADE = 2, DATA_OUTPUT = 3, DATA_BURN_LEFT = 4,
            DATA_BURN_TOTAL = 5, DATA_STATUS = 6, DATA_MAX_OUTPUT = 7, DATA_FUEL_RATE = 8, DATA_CHARGER_ENERGY = 9,
            DATA_CHARGER_FUEL = 10, DATA_COOLER_FUEL = 11, DATA_COOLERS = 12, DATA_COOLERS_ATTACHED = 13, DATA_CHARGERS = 14,
            DATA_CHARGERS_ATTACHED = 15, DATA_WATERED = 16, DATA_EXHAUSTS = 17, DATA_EXHAUSTS_ATTACHED = 18,
            DATA_EXHAUST_ENERGY = 19, DATA_HEAT = 20, DATA_MAX_HEAT = 21, DATA_HEAT_STATE = 22, DATA_EFFICIENCY = 23,
            DATA_HEAT_GAIN = 24, DATA_COOLING = 25, DATA_RESTART_HEAT = 26, DATA_SHUTDOWN_HEAT = 27, DATA_BOILERS = 28,
            DATA_BOILED = 29, DATA_CHARGER_HEAT = 30, DATA_COUNT = 31;

    private final NonNullList<ItemStack> items = NonNullList.withSize(1, ItemStack.EMPTY);
    private final GeneratorEnergy energy;
    private final ContainerData data = new Int32Data(DATA_COUNT, this::dataValue);
    private final EnergyPush push = new EnergyPush();

    // Saved.
    private int burnLeftMilli, burnTotalMilli;
    private long carryMilli;
    private int heatMilli;
    private boolean shutdown;

    // Worked out each tick (shown in the window).
    private RunStatus status = RunStatus.NO_FUEL;
    private long madeMilli;
    private int outputLastTick;
    private int fuelRate = 1000, chargerEnergy = 1000, chargerFuel = 1000, coolerFuel = 1000, exhaustEnergy = 1000, watered;
    private boolean fansRunning;
    private long coolerTurn;
    private int efficiency = 1000, chargerHeat = 1000, heatGain, cooling, boiledMilli;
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
        Settings h = TGConfig.burnerHeat(); // the generator's upgrade numbers with the burner's own heat numbers
        energy.refreshLimits(s.energyCapacity(), s.maxOutputPerTick());
        if (upgradesDirty) refreshUpgrades(h);

        // Upgrade factors.
        List<WaterCoolerBlockEntity> coolers = coolers();
        watered = 0;
        for (WaterCoolerBlockEntity cooler : coolers) {
            if (cooler.tank().getAmount() >= h.coolerWaterPerTick()) watered++;
        }
        int chargers = upgrades.activeCount(UpgradeType.SUPER_CHARGER);
        int exhausts = upgrades.activeCount(UpgradeType.HEAT_EXHAUST);
        chargerEnergy = UpgradeEffects.chargerEnergy(chargers, h);
        chargerFuel = UpgradeEffects.chargerFuel(chargers, h);
        chargerHeat = UpgradeEffects.chargerHeat(chargers, h);
        coolerFuel = UpgradeEffects.coolerFuel(watered, h);
        exhaustEnergy = exhaustFactor(exhausts, s, h);
        fuelRate = HeatModel.fuelRate(chargerFuel, coolerFuel);

        boolean wasShutdown = shutdown;
        if (shutdown) {
            status = RunStatus.SHUTDOWN;
        } else if (s.pauseWhenFull() && energy.isFull()) {
            status = RunStatus.BUFFER_FULL;
        } else {
            status = burnLeftMilli > 0 ? RunStatus.RUNNING : startNextFuel(s);
        }
        efficiency = HeatModel.efficiency(heatMilli, shutdown, h);
        madeMilli = 0;
        heatGain = 0;
        boolean running = status == RunStatus.RUNNING;
        if (running) {
            // energy × efficiency × Super Chargers × Heat Exhausts, all permille: one division at the end, so nothing rounds away.
            madeMilli = (long) s.energyPerTick() * efficiency * chargerEnergy / 1000L * exhaustEnergy / 1000L;
            long[] split = HeatModel.carry(carryMilli, madeMilli);
            int whole = (int) Math.min(Integer.MAX_VALUE, split[0]);
            carryMilli = split[1];
            if (energy.add(whole) < whole) carryMilli = 0; // full: what didn't fit is lost, fraction too
            burnLeftMilli -= fuelRate;
            heatGain = HeatModel.heatGain(h, chargerHeat, 1000);
            heatMilli = (int) Math.min(Integer.MAX_VALUE, (long) heatMilli + heatGain);
            setChanged();
        }

        // Heat out: the air, Heat Exhausts (their fans run while it burns), Water Coolers, then Boilers last.
        cooling = h.ambientCoolingMilli() + HeatModel.dissipation(heatMilli, h);
        cooling += UpgradeEffects.exhaustPassive(exhausts, h);
        if (running && UpgradeEffects.exhaustFanRuns(heatMilli, h)) cooling += UpgradeEffects.exhaustActive(exhausts, h);
        int rank = 0;
        long tick = coolerTurn++; // whose turn it is: one step a tick
        for (int i = 0; i < coolers.size(); i++) {
            WaterCoolerBlockEntity cooler = coolers.get(i);
            boolean hasWater = cooler.tank().getAmount() >= h.coolerWaterPerTick();
            if (hasWater && !UpgradeEffects.coolerOnTurn(i, coolers.size(), tick, h)) {
                cooler.report(false, 0); // resting this tick, while the other takes its turn
                continue;
            }
            if (hasWater && (running || heatMilli - cooling > 0)) {
                cooler.tank().drain(h.coolerWaterPerTick());
                int amount = UpgradeEffects.coolerCooling(rank++, h);
                cooling += amount;
                cooler.report(true, amount);
            } else {
                int amount = !hasWater && h.coolerPassive() ? h.coolerPassiveCoolingMilli() : 0;
                cooling += amount;
                cooler.report(false, amount);
            }
        }
        boiledMilli = BoilerBlockEntity.boilAll(level, upgrades.boilers(), heatMilli - cooling, energy, h);
        cooling += boiledMilli;
        heatMilli = (int) Math.max(0, Math.min((long) h.maxHeatMilli(), (long) heatMilli - cooling));
        shutdown = HeatModel.shutdown(shutdown, heatMilli, h);
        if (shutdown != wasShutdown) {
            level.playSound(null, worldPosition, shutdown ? ModSounds.GENERATOR_SHUTDOWN.get() : ModSounds.GENERATOR_RESTART.get(),
                    SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        if (heatMilli > 0 || shutdown != wasShutdown) setChanged();

        // Heat Exhaust fans spin while it burns.
        if (running != fansRunning) {
            fansRunning = running;
            setExhaustFans(running);
        }
        outputLastTick = s.pushEnergy() ? push.push(serverLevel, worldPosition, energy, s.maxOutputPerTick(), upgrades::isActive) : 0;

        boolean overheated = shutdown || HeatModel.state(heatMilli, false, h).isOverheated();
        BlockState state = getBlockState();
        BlockState next = state.setValue(BiomassBurnerBlock.LIT, running).setValue(BiomassBurnerBlock.OVERHEATED, overheated);
        if (next != state) level.setBlock(worldPosition, next, Block.UPDATE_ALL);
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

    @Override
    public List<BlockPos> activeBoilers() {
        return upgrades.boilers();
    }

    @Override
    public boolean isActiveBoiler(BlockPos pos) {
        if (upgradesDirty && level != null) refreshUpgrades(TGConfig.burnerHeat());
        return upgrades.isActiveBoiler(pos);
    }

    @Override
    public Settings heatSettings() {
        return TGConfig.burnerHeat();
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
        if (upgradesDirty && level != null) refreshUpgrades(TGConfig.burnerHeat());
        return upgrades.isActive(pos);
    }

    public UpgradeSet upgrades() {
        return upgrades;
    }

    private void refreshUpgrades(Settings us) {
        UpgradeSet old = upgrades;
        upgrades = UpgradeSet.scan(level, worldPosition, us, this::accepts, TGConfig.boiler().maxBoilers());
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
            case DATA_HEAT -> heatMilli;
            case DATA_MAX_HEAT -> TGConfig.burnerHeat().maxHeatMilli();
            case DATA_HEAT_STATE -> heatState().ordinal();
            case DATA_EFFICIENCY -> efficiency;
            case DATA_HEAT_GAIN -> heatGain;
            case DATA_COOLING -> cooling;
            case DATA_RESTART_HEAT -> HeatModel.restartHeat(TGConfig.burnerHeat());
            case DATA_SHUTDOWN_HEAT -> HeatModel.shutdownHeat(TGConfig.burnerHeat());
            case DATA_BOILERS -> upgrades.boilers().size();
            case DATA_BOILED -> boiledMilli;
            case DATA_CHARGER_HEAT -> chargerHeat;
            default -> 0;
        };
    }

    @Override
    public RunStatus status() {
        return status;
    }

    @Override
    public int heatMilli() {
        return heatMilli;
    }

    @Override
    public HeatState heatState() {
        return HeatModel.state(heatMilli, shutdown, TGConfig.burnerHeat());
    }

    public boolean isShutdown() {
        return shutdown;
    }

    public int efficiency() {
        return efficiency;
    }

    /** Sets the heat (GameTests). */
    public void setHeatMilli(int heatMilli) {
        this.heatMilli = Math.max(0, heatMilli);
        this.shutdown = HeatModel.shutdown(false, this.heatMilli, TGConfig.burnerHeat());
        setChanged();
    }

    public long madeMilli() {
        return madeMilli;
    }

    public int fuelRate() {
        return fuelRate;
    }

    @Override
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
        heatMilli = Math.max(0, input.getIntOr("heat", 0)); // 1.2.0 saves had no heat
        shutdown = input.getBooleanOr("shutdown", false);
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
        output.putInt("heat", heatMilli);
        output.putBoolean("shutdown", shutdown);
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
