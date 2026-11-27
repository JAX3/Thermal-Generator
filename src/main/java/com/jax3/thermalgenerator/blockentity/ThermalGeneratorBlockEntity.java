package com.jax3.thermalgenerator.blockentity;

import com.jax3.thermalgenerator.block.GeneratorStatus;
import com.jax3.thermalgenerator.block.HeatExhaustBlock;
import com.jax3.thermalgenerator.block.ThermalGeneratorBlock;
import com.jax3.thermalgenerator.block.UpgradeType;
import com.jax3.thermalgenerator.config.Settings;
import com.jax3.thermalgenerator.config.TGConfig;
import com.jax3.thermalgenerator.fuel.FuelLookup;
import com.jax3.thermalgenerator.logic.HeatModel;
import com.jax3.thermalgenerator.logic.HeatState;
import com.jax3.thermalgenerator.logic.UpgradeEffects;
import com.jax3.thermalgenerator.menu.Int32Data;
import com.jax3.thermalgenerator.menu.ThermalGeneratorMenu;
import com.jax3.thermalgenerator.registry.ModBlockEntities;
import com.jax3.thermalgenerator.registry.ModSounds;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jspecify.annotations.Nullable;

/**
 * The Thermal Generator. Slot 0 takes fuel, slot 1 holds what's left of it (an empty bucket from lava). Each server
 * tick it follows the order documented in {@link HeatModel}: count upgrades, burn, make FE, add heat, cool, check
 * for shutdown, push FE out. All maths is whole numbers (see {@link HeatModel}).
 */
public class ThermalGeneratorBlockEntity extends BlockEntity implements WorldlyContainer, MenuProvider {
    public static final int SLOT_FUEL = 0, SLOT_OUTPUT = 1;
    private static final int[] SLOTS = {SLOT_FUEL, SLOT_OUTPUT};

    // Synced to the window (see ThermalGeneratorMenu).
    public static final int DATA_ENERGY = 0, DATA_CAPACITY = 1, DATA_MADE = 2, DATA_OUTPUT = 3, DATA_HEAT = 4, DATA_MAX_HEAT = 5,
            DATA_EFFICIENCY = 6, DATA_FUEL_RATE = 7, DATA_BURN_LEFT = 8, DATA_BURN_TOTAL = 9, DATA_STATUS = 10, DATA_HEAT_STATE = 11,
            DATA_COOLERS = 12, DATA_COOLERS_ATTACHED = 13, DATA_CHARGERS = 14, DATA_CHARGERS_ATTACHED = 15, DATA_EXHAUSTS = 16,
            DATA_EXHAUSTS_ATTACHED = 17, DATA_CHARGER_ENERGY = 18, DATA_CHARGER_FUEL = 19, DATA_CHARGER_HEAT = 20, DATA_COOLER_FUEL = 21,
            DATA_HEAT_GAIN = 22, DATA_COOLING = 23, DATA_RESTART_HEAT = 24, DATA_SHUTDOWN_HEAT = 25, DATA_WATERED = 26, DATA_FAN = 27,
            DATA_FUEL_ENERGY = 28, DATA_FUEL_HEAT = 29, DATA_COUNT = 30;

    private final NonNullList<ItemStack> items = NonNullList.withSize(2, ItemStack.EMPTY);
    private final GeneratorEnergy energy;
    private final ContainerData data = new Int32Data(DATA_COUNT, this::dataValue);

    // Saved state.
    private int heatMilli;
    private boolean shutdown;
    private int burnLeftMilli, burnTotalMilli;
    private int fuelEnergyPermille = 1000, fuelHeatPermille = 1000;
    private long carryMilli;
    private int ticksAtMax;

    // Worked out each tick (shown in the window).
    private RunStatus status = RunStatus.NO_FUEL;
    private long madeMilli;
    private int outputLastTick, efficiency = 1000, fuelRate = 1000, heatGain, cooling, watered;
    private int chargerEnergy = 1000, chargerFuel = 1000, chargerHeat = 1000, coolerFuel = 1000;
    private boolean fanRunning;

    // Attachment, recounted only when a neighbour changes.
    private UpgradeSet upgrades = UpgradeSet.EMPTY;
    private boolean upgradesDirty = true;
    private final Map<Direction, BlockCapabilityCache<EnergyHandler, @Nullable Direction>> energyTargets = new EnumMap<>(Direction.class);
    private int pushStart;
    private int lastComparator = -1;

    public ThermalGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.THERMAL_GENERATOR.get(), pos, state);
        this.energy = new GeneratorEnergy(TGConfig.settings(), this::setChanged);
    }

    // --- Ticking -------------------------------------------------------------------------------------------------

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) return;
        Settings s = TGConfig.settings();
        energy.refreshLimits(s);
        if (upgradesDirty) refreshUpgrades(s);

        // 1-3. Upgrade factors.
        List<WaterCoolerBlockEntity> coolers = coolers();
        watered = 0;
        for (WaterCoolerBlockEntity cooler : coolers) {
            if (cooler.tank().getAmount() >= s.coolerWaterPerTick()) watered++;
        }
        int chargers = upgrades.activeCount(UpgradeType.SUPER_CHARGER);
        chargerEnergy = UpgradeEffects.chargerEnergy(chargers, s);
        chargerFuel = UpgradeEffects.chargerFuel(chargers, s);
        chargerHeat = UpgradeEffects.chargerHeat(chargers, s);
        coolerFuel = UpgradeEffects.coolerFuel(watered, s);
        // 4. Fuel rate.
        fuelRate = HeatModel.fuelRate(chargerFuel, coolerFuel);

        // Can it burn this tick?
        boolean wasShutdown = shutdown;
        if (shutdown) {
            status = RunStatus.SHUTDOWN;
        } else if (s.pauseWhenFull() && energy.isFull()) {
            status = RunStatus.BUFFER_FULL;
        } else {
            status = burnLeftMilli > 0 ? RunStatus.RUNNING : startNextFuel(s);
        }

        // 5. Efficiency from the heat at the start of the tick.
        efficiency = HeatModel.efficiency(heatMilli, shutdown, s);
        heatGain = 0;
        madeMilli = 0;
        if (status == RunStatus.RUNNING) {
            // 6. FE, carrying the fraction.
            madeMilli = HeatModel.energyMilli(s, efficiency, chargerEnergy, fuelEnergyPermille);
            long[] split = HeatModel.carry(carryMilli, madeMilli);
            int whole = (int) Math.min(Integer.MAX_VALUE, split[0]);
            carryMilli = split[1];
            if (energy.add(whole) < whole) carryMilli = 0; // the buffer is full: what didn't fit is lost, fraction too
            burnLeftMilli -= fuelRate;
            // 7. Heat in.
            heatGain = HeatModel.heatGain(s, chargerHeat, fuelHeatPermille);
            heatMilli = (int) Math.min(Integer.MAX_VALUE, (long) heatMilli + heatGain);
        }

        // 8. Heat out.
        cooling = s.ambientCoolingMilli() + HeatModel.dissipation(heatMilli, s);
        int exhausts = upgrades.activeCount(UpgradeType.HEAT_EXHAUST);
        cooling += UpgradeEffects.exhaustPassive(exhausts, s);
        boolean fan = exhausts > 0 && UpgradeEffects.exhaustFanRuns(heatMilli, s)
                && energy.use((int) Math.min(Integer.MAX_VALUE, (long) s.exhaustActiveEnergy() * exhausts));
        if (fan) cooling += UpgradeEffects.exhaustActive(exhausts, s);
        int rank = 0;
        for (WaterCoolerBlockEntity cooler : coolers) {
            boolean hasWater = cooler.tank().getAmount() >= s.coolerWaterPerTick();
            if (hasWater && heatMilli - cooling > 0) {
                cooler.tank().drain(s.coolerWaterPerTick());
                int amount = UpgradeEffects.coolerCooling(rank++, s);
                cooling += amount;
                cooler.report(true, amount);
            } else {
                int amount = !hasWater && s.coolerPassive() ? s.coolerPassiveCoolingMilli() : 0;
                cooling += amount;
                cooler.report(false, amount);
            }
        }
        // 9. Clamp and shutdown latch.
        heatMilli = (int) Math.max(0, Math.min((long) s.maxHeatMilli(), (long) heatMilli - cooling));
        shutdown = HeatModel.shutdown(shutdown, heatMilli, s);
        if (shutdown != wasShutdown) {
            level.playSound(null, worldPosition, shutdown ? ModSounds.GENERATOR_SHUTDOWN.get() : ModSounds.GENERATOR_RESTART.get(),
                    SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        if (fan != fanRunning) {
            fanRunning = fan;
            setExhaustFans(fan);
        }
        overheatEffects(serverLevel, s);
        if (isRemoved()) return; // it exploded

        // 10. Output.
        outputLastTick = s.pushEnergy() ? pushEnergy(serverLevel, s) : 0;

        GeneratorStatus look = shutdown || HeatModel.state(heatMilli, false, s).isOverheated() ? GeneratorStatus.OVERHEATED
                : status == RunStatus.RUNNING ? GeneratorStatus.ON : GeneratorStatus.OFF;
        BlockState state = getBlockState();
        if (state.getValue(ThermalGeneratorBlock.STATUS) != look) {
            level.setBlock(worldPosition, state.setValue(ThermalGeneratorBlock.STATUS, look), Block.UPDATE_ALL);
        }
        if (status == RunStatus.RUNNING || heatMilli > 0 || shutdown != wasShutdown) setChanged();
        int comparator = comparatorSignal();
        if (comparator != lastComparator) {
            lastComparator = comparator;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    /** Takes one fuel item from slot 0, its container to slot 1. */
    private RunStatus startNextFuel(Settings s) {
        ItemStack fuel = items.get(SLOT_FUEL);
        FuelLookup lookup = FuelLookup.of(fuel, level, s);
        if (!lookup.isFuel()) {
            burnLeftMilli = Math.max(0, burnLeftMilli);
            return RunStatus.NO_FUEL;
        }
        // Query the remainder before shrinking: it may depend on the stack.
        ItemStackTemplate template = fuel.getCraftingRemainder();
        ItemStack remainder = template != null ? template.create() : ItemStack.EMPTY;
        if (!remainder.isEmpty() && !canOutput(remainder)) return RunStatus.OUTPUT_BLOCKED;
        fuel.shrink(1);
        if (fuel.isEmpty()) items.set(SLOT_FUEL, ItemStack.EMPTY);
        if (!remainder.isEmpty()) {
            ItemStack out = items.get(SLOT_OUTPUT);
            if (out.isEmpty()) items.set(SLOT_OUTPUT, remainder);
            else out.grow(remainder.getCount());
        }
        burnTotalMilli = lookup.burnTicks() * 1000;
        // A fraction of a tick overrun on the last item comes off this one, so nothing is lost or gained.
        burnLeftMilli += burnTotalMilli;
        fuelEnergyPermille = lookup.energyPermille();
        fuelHeatPermille = lookup.heatPermille();
        setChanged();
        return RunStatus.RUNNING;
    }

    private boolean canOutput(ItemStack remainder) {
        ItemStack out = items.get(SLOT_OUTPUT);
        if (out.isEmpty()) return true;
        return ItemStack.isSameItemSameComponents(out, remainder) && out.getCount() + remainder.getCount() <= out.getMaxStackSize();
    }

    /** Burns things touching it and, after long enough at maximum heat, explodes, if the config turns these on. */
    private void overheatEffects(ServerLevel serverLevel, Settings s) {
        ticksAtMax = heatMilli >= s.maxHeatMilli() ? ticksAtMax + 1 : 0;
        if (s.overheatDamage() && HeatModel.permille(heatMilli, s) >= s.overheatDamagePermille()
                && serverLevel.getGameTime() % s.overheatDamageInterval() == 0) {
            AABB box = new AABB(worldPosition).inflate(0.2);
            for (LivingEntity entity : serverLevel.getEntitiesOfClass(LivingEntity.class, box)) {
                entity.hurtServer(serverLevel, serverLevel.damageSources().hotFloor(), s.overheatDamageAmount());
            }
        }
        if (s.overheatExplosion() && ticksAtMax >= s.overheatExplosionDelay()) {
            ticksAtMax = 0;
            serverLevel.explode(null, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5,
                    s.overheatExplosionPower(), s.overheatExplosionBreaksBlocks() ? Level.ExplosionInteraction.BLOCK : Level.ExplosionInteraction.NONE);
        }
    }

    /** Pushes FE to neighbours that take it, up to the output limit in total, starting from a different face each tick. */
    private int pushEnergy(ServerLevel serverLevel, Settings s) {
        int budget = Math.min(s.maxOutputPerTick(), energy.getEnergy());
        if (budget <= 0) return 0;
        Direction[] faces = Direction.values();
        int sent = 0;
        for (int i = 0; i < faces.length && sent < budget; i++) {
            Direction face = faces[(pushStart + i) % faces.length];
            if (upgrades.isActive(worldPosition.relative(face))) continue;
            EnergyHandler target = energyTargets.computeIfAbsent(face, f ->
                    BlockCapabilityCache.create(Capabilities.Energy.BLOCK, serverLevel, worldPosition.relative(f), f.getOpposite())).getCapability();
            if (target == null) continue;
            try (Transaction tx = Transaction.openRoot()) {
                int accepted = target.insert(budget - sent, tx);
                if (accepted > 0) {
                    tx.commit();
                    sent += accepted;
                }
            }
        }
        pushStart = (pushStart + 1) % faces.length;
        if (sent > 0) energy.use(sent);
        return sent;
    }

    // --- Upgrades ------------------------------------------------------------------------------------------------

    /** An upgrade or other neighbour changed: recount on the next tick. */
    public void markUpgradesDirty() {
        upgradesDirty = true;
    }

    private void refreshUpgrades(Settings s) {
        UpgradeSet old = upgrades;
        upgrades = UpgradeSet.scan(level, worldPosition, s);
        upgradesDirty = false;
        // Exhausts that stopped counting (removed or over the limit) stop their fans; coolers stop showing cooling.
        for (BlockPos pos : old.active(UpgradeType.HEAT_EXHAUST)) {
            if (!upgrades.isActive(pos)) setExhaustFan(pos, false);
        }
        for (BlockPos pos : old.active(UpgradeType.WATER_COOLER)) {
            if (!upgrades.isActive(pos) && level.getBlockEntity(pos) instanceof WaterCoolerBlockEntity cooler) cooler.report(false, 0);
        }
        fanRunning = false;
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

    private void setExhaustFans(boolean on) {
        for (BlockPos pos : upgrades.active(UpgradeType.HEAT_EXHAUST)) setExhaustFan(pos, on);
    }

    private void setExhaustFan(BlockPos pos, boolean on) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof HeatExhaustBlock && state.getValue(HeatExhaustBlock.ACTIVE) != on) {
            level.setBlock(pos, state.setValue(HeatExhaustBlock.ACTIVE, on), Block.UPDATE_CLIENTS);
        }
    }

    public boolean isActiveUpgrade(BlockPos pos) {
        if (upgradesDirty && level != null) refreshUpgrades(TGConfig.settings());
        return upgrades.isActive(pos);
    }

    public UpgradeSet upgrades() {
        return upgrades;
    }

    // --- State for the window, comparators, coolers and tests -----------------------------------------------------

    private int dataValue(int index) {
        Settings s = TGConfig.settings();
        return switch (index) {
            case DATA_ENERGY -> energy.getEnergy();
            case DATA_CAPACITY -> energy.getCapacity();
            case DATA_MADE -> (int) Math.min(Integer.MAX_VALUE, madeMilli);
            case DATA_OUTPUT -> outputLastTick;
            case DATA_HEAT -> heatMilli;
            case DATA_MAX_HEAT -> s.maxHeatMilli();
            case DATA_EFFICIENCY -> efficiency;
            case DATA_FUEL_RATE -> fuelRate;
            case DATA_BURN_LEFT -> Math.max(0, burnLeftMilli);
            case DATA_BURN_TOTAL -> burnTotalMilli;
            case DATA_STATUS -> status.ordinal();
            case DATA_HEAT_STATE -> heatState().ordinal();
            case DATA_COOLERS -> upgrades.activeCount(UpgradeType.WATER_COOLER);
            case DATA_COOLERS_ATTACHED -> upgrades.attachedCount(UpgradeType.WATER_COOLER);
            case DATA_CHARGERS -> upgrades.activeCount(UpgradeType.SUPER_CHARGER);
            case DATA_CHARGERS_ATTACHED -> upgrades.attachedCount(UpgradeType.SUPER_CHARGER);
            case DATA_EXHAUSTS -> upgrades.activeCount(UpgradeType.HEAT_EXHAUST);
            case DATA_EXHAUSTS_ATTACHED -> upgrades.attachedCount(UpgradeType.HEAT_EXHAUST);
            case DATA_CHARGER_ENERGY -> chargerEnergy;
            case DATA_CHARGER_FUEL -> chargerFuel;
            case DATA_CHARGER_HEAT -> chargerHeat;
            case DATA_COOLER_FUEL -> coolerFuel;
            case DATA_HEAT_GAIN -> heatGain;
            case DATA_COOLING -> cooling;
            case DATA_RESTART_HEAT -> HeatModel.restartHeat(s);
            case DATA_SHUTDOWN_HEAT -> HeatModel.shutdownHeat(s);
            case DATA_WATERED -> watered;
            case DATA_FAN -> fanRunning ? 1 : 0;
            case DATA_FUEL_ENERGY -> fuelEnergyPermille;
            case DATA_FUEL_HEAT -> fuelHeatPermille;
            default -> 0;
        };
    }

    public HeatState heatState() {
        return HeatModel.state(heatMilli, shutdown, TGConfig.settings());
    }

    public RunStatus status() {
        return status;
    }

    public GeneratorEnergy energy() {
        return energy;
    }

    public int heatMilli() {
        return heatMilli;
    }

    public boolean isShutdown() {
        return shutdown;
    }

    public long madeMilli() {
        return madeMilli;
    }

    public int fuelRate() {
        return fuelRate;
    }

    public int efficiency() {
        return efficiency;
    }

    public int burnLeftMilli() {
        return burnLeftMilli;
    }

    /** Sets the heat (GameTests). */
    public void setHeatMilli(int heatMilli) {
        this.heatMilli = Math.max(0, heatMilli);
        this.shutdown = HeatModel.shutdown(false, this.heatMilli, TGConfig.settings());
        setChanged();
    }

    /** 0 when empty, 1-15 by how full the FE buffer is. */
    public int comparatorSignal() {
        int capacity = energy.getCapacity();
        if (energy.getEnergy() <= 0 || capacity <= 0) return 0;
        return 1 + (int) ((long) energy.getEnergy() * 14 / capacity);
    }

    // --- Saving --------------------------------------------------------------------------------------------------

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        items.clear();
        ContainerHelper.loadAllItems(input, items);
        energy.deserialize(input.childOrEmpty("energy"));
        heatMilli = Math.max(0, input.getIntOr("heat", 0));
        shutdown = input.getBooleanOr("shutdown", false);
        burnLeftMilli = input.getIntOr("burn_left", 0);
        burnTotalMilli = input.getIntOr("burn_total", 0);
        fuelEnergyPermille = input.getIntOr("fuel_energy", 1000);
        fuelHeatPermille = input.getIntOr("fuel_heat", 1000);
        carryMilli = input.getLongOr("carry", 0L);
        ticksAtMax = input.getIntOr("ticks_at_max", 0);
        upgradesDirty = true;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, items);
        energy.serialize(output.child("energy"));
        output.putInt("heat", heatMilli);
        output.putBoolean("shutdown", shutdown);
        output.putInt("burn_left", burnLeftMilli);
        output.putInt("burn_total", burnTotalMilli);
        output.putInt("fuel_energy", fuelEnergyPermille);
        output.putInt("fuel_heat", fuelHeatPermille);
        output.putLong("carry", carryMilli);
        output.putInt("ticks_at_max", ticksAtMax);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        energyTargets.clear();
    }

    // --- Menu ----------------------------------------------------------------------------------------------------

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.thermalgenerator.thermal_generator");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new ThermalGeneratorMenu(containerId, inventory, this, data);
    }

    // --- Container (hoppers, pipes and the window) ---------------------------------------------------------------

    public boolean isFuel(ItemStack stack) {
        return level != null && FuelLookup.of(stack, level, TGConfig.settings()).isFuel();
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return slot == SLOT_FUEL && isFuel(stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == SLOT_OUTPUT;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == SLOT_FUEL && isFuel(stack);
    }

    @Override
    public int getContainerSize() {
        return items.size();
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) return false;
        }
        return true;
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
