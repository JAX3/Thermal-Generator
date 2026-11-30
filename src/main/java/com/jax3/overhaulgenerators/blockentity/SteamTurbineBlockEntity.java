package com.jax3.overhaulgenerators.blockentity;

import com.jax3.overhaulgenerators.OverhaulGenerators;
import com.jax3.overhaulgenerators.block.SteamTurbineBlock;
import com.jax3.overhaulgenerators.config.BoilerSettings;
import com.jax3.overhaulgenerators.config.TGConfig;
import com.jax3.overhaulgenerators.logic.HeatModel;
import com.jax3.overhaulgenerators.menu.Int32Data;
import com.jax3.overhaulgenerators.menu.SteamTurbineMenu;
import com.jax3.overhaulgenerators.registry.ModBlockEntities;
import com.jax3.overhaulgenerators.registry.ModFluids;
import java.util.Locale;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jspecify.annotations.Nullable;

/**
 * The Steam Turbine (its lower half). Each tick it uses up to {@code maxSteamPerTick} of the steam in its tank; that
 * sets the speed its rotor wants ({@code steamUsed ÷ maxSteamPerTick}), and the rotor moves toward it by
 * {@code spinUp}/{@code spinDown} a tick. The rotor's actual speed sets the FE: {@code ratedEnergyPerTick × speed},
 * in milli-FE with the fraction carried. Its condenser sends {@code condenserReturn} of the water in the steam it used
 * back down into the block below (normally the Boiler feeding it); what can't go anywhere drips away.
 *
 * <p>Speed is in millionths of full speed (ppm); the client gets it in block updates and turns the rotor with it.
 */
public class SteamTurbineBlockEntity extends BlockEntity implements MenuProvider {
    /** Degrees the rotor turns per tick at full speed. */
    public static final float MAX_DEGREES_PER_TICK = 24F;

    /** What it's doing (its window's status line). */
    public enum Status {
        SPINNING_UP(0xFFFFB347), RUNNING(0xFF5FD35F), SPINNING_DOWN(0xFF5DA9FF), NO_STEAM(0xFFAEB4C6), OUTPUT_FULL(0xFFF2B33D);

        private static final Status[] VALUES = values();
        public final int color;

        Status(int color) {
            this.color = color;
        }

        public String key() {
            return "status.overhaulgenerators.turbine." + name().toLowerCase(Locale.ROOT);
        }

        public static Status byIndex(int i) {
            return VALUES[Math.max(0, Math.min(VALUES.length - 1, i))];
        }
    }

    public static final int DATA_STEAM = 0, DATA_STEAM_CAPACITY = 1, DATA_SPEED = 2, DATA_TARGET = 3, DATA_STEAM_USED = 4,
            DATA_MADE = 5, DATA_ENERGY = 6, DATA_CAPACITY = 7, DATA_OUTPUT = 8, DATA_STATUS = 9, DATA_RETURNED = 10,
            DATA_RATED = 11, DATA_MAX_STEAM = 12, DATA_MAX_OUTPUT = 13, DATA_COUNT = 14;

    private final FluidTank steam;
    private final GeneratorEnergy energy;
    private final ContainerData data = new Int32Data(DATA_COUNT, this::dataValue);
    private final EnergyPush push = new EnergyPush();
    private @Nullable BlockCapabilityCache<ResourceHandler<FluidResource>, @Nullable Direction> below;

    // Saved.
    private int speedPpm;
    private long carryMilli;
    private long condensateMilli;

    // This tick.
    private int targetPpm, steamUsed, outputLastTick, returnedMilli;
    private long madeMilli;
    private Status status = Status.NO_STEAM;
    private int syncedSpeed = -1, syncTimer;
    private long returnedAccum;
    private int returnedTicks, returnedShown;
    private int lostWater;

    // Client: the rotor's angle in degrees, and last tick's (for smooth drawing).
    private float angle, lastAngle;

    public SteamTurbineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STEAM_TURBINE.get(), pos, state);
        BoilerSettings b = TGConfig.boiler();
        this.steam = new FluidTank(b.turbineSteamCapacity(), r -> r.is(ModFluids.STEAM_TAG), this::setChanged);
        this.energy = new GeneratorEnergy(b.turbineEnergyCapacity(), b.turbineMaxOutput(), this::setChanged);
    }

    public FluidTank steam() {
        steam.resize(TGConfig.boiler().turbineSteamCapacity());
        return steam;
    }

    public GeneratorEnergy energy() {
        return energy;
    }

    // --- Ticking -----------------------------------------------------------------------------------------------------

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) return;
        BoilerSettings b = TGConfig.boiler();
        steam();
        energy.refreshLimits(b.turbineEnergyCapacity(), b.turbineMaxOutput());

        // Steam in sets the speed the rotor wants.
        boolean full = b.turbinePauseWhenFull() && energy.isFull();
        steamUsed = full ? 0 : steam.drain(b.turbineMaxSteamPerTick());
        targetPpm = (int) Math.min(BoilerSettings.FULL_SPEED, (long) steamUsed * BoilerSettings.FULL_SPEED / Math.max(1, b.turbineMaxSteamPerTick()));
        int before = speedPpm;
        if (speedPpm < targetPpm) speedPpm = Math.min(targetPpm, speedPpm + b.turbineSpinUpPpm());
        else if (speedPpm > targetPpm) speedPpm = Math.max(targetPpm, speedPpm - b.turbineSpinDownPpm());

        // The rotor's speed sets the FE.
        madeMilli = (long) b.turbineRatedEnergy() * speedPpm / 1000L;
        if (madeMilli > 0) {
            long[] split = HeatModel.carry(carryMilli, madeMilli);
            int whole = (int) Math.min(Integer.MAX_VALUE, split[0]);
            carryMilli = split[1];
            if (energy.add(whole) < whole) carryMilli = 0;
        }
        status = full ? Status.OUTPUT_FULL
                : speedPpm == 0 && steamUsed == 0 ? Status.NO_STEAM
                : speedPpm < before || (steamUsed == 0) ? Status.SPINNING_DOWN
                : speedPpm > before ? Status.SPINNING_UP : Status.RUNNING;

        condense(serverLevel, b);
        returnedAccum += returnedMilli;
        if (++returnedTicks >= 20) {
            returnedShown = (int) (returnedAccum / returnedTicks);
            returnedAccum = 0;
            returnedTicks = 0;
        }
        outputLastTick = push.push(serverLevel, worldPosition, energy, b.turbineMaxOutput(),
                p -> p.equals(worldPosition.below()) || p.equals(worldPosition.above()));
        if (steamUsed > 0 || speedPpm != before) setChanged();
        updateLookAndSync(serverLevel, before);
    }

    /** The condenser: part of the water in the steam it used goes back down into the block below. */
    private void condense(ServerLevel serverLevel, BoilerSettings b) {
        returnedMilli = 0;
        if (steamUsed <= 0 || b.condenserPermille() <= 0) return;
        // milli-mB of water: steam ÷ expansion × return share.
        condensateMilli += (long) steamUsed * 1000L * b.condenserPermille() / 1000L / Math.max(1, b.steamExpansion());
        int whole = (int) (condensateMilli / 1000L);
        if (whole <= 0) return;
        condensateMilli -= whole * 1000L;
        int fitted = 0;
        BlockEntity under = serverLevel.getBlockEntity(worldPosition.below());
        if (under instanceof BoilerBlockEntity boiler) {
            int room = boiler.water().room();
            fitted = Math.min(room, whole);
            if (fitted > 0) {
                boiler.water().fill(fitted);
                boiler.acceptCondensate(fitted * 1000);
            }
        } else {
            if (below == null) below = BlockCapabilityCache.create(Capabilities.Fluid.BLOCK, serverLevel, worldPosition.below(), Direction.UP);
            ResourceHandler<FluidResource> target = below.getCapability();
            if (target != null) {
                try (Transaction tx = Transaction.openRoot()) {
                    fitted = target.insert(CoolerTank.WATER, whole, tx);
                    if (fitted > 0) tx.commit();
                }
            }
        }
        returnedMilli = fitted * 1000;
        lostWater += whole - fitted;
        // What didn't fit drips away under it.
        if (lostWater > 0 && serverLevel.getGameTime() % 10 == 0) {
            serverLevel.sendParticles(ParticleTypes.DRIPPING_WATER, worldPosition.getX() + 0.5, worldPosition.getY() - 0.05,
                    worldPosition.getZ() + 0.5, Math.min(4, lostWater), 0.2, 0, 0.2, 0);
            lostWater = 0;
        }
    }

    private void updateLookAndSync(ServerLevel serverLevel, int before) {
        boolean running = speedPpm > 0;
        BlockState state = getBlockState();
        if (state.getValue(SteamTurbineBlock.RUNNING) != running) {
            level.setBlock(worldPosition, state.setValue(SteamTurbineBlock.RUNNING, running), Block.UPDATE_ALL);
        }
        // Send the speed to clients when it changes by 1% or more, or each second while it changes.
        syncTimer++;
        if (syncedSpeed < 0 || Math.abs(speedPpm - syncedSpeed) >= 10_000 || (speedPpm != syncedSpeed && syncTimer >= 20)) {
            syncedSpeed = speedPpm;
            syncTimer = 0;
            serverLevel.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
        if (speedPpm >= BoilerSettings.FULL_SPEED && before < BoilerSettings.FULL_SPEED) awardFullSpeed(serverLevel);
    }

    /** "Full Steam Ahead": to everyone within 16 blocks when the rotor reaches full speed. */
    private void awardFullSpeed(ServerLevel serverLevel) {
        AdvancementHolder advancement = serverLevel.getServer().getAdvancements().get(OverhaulGenerators.id("full_steam_ahead"));
        if (advancement == null) return;
        for (ServerPlayer player : serverLevel.players()) {
            if (player.blockPosition().closerThan(worldPosition, 16)) player.getAdvancements().award(advancement, "full_speed");
        }
    }

    /** Client: turns the rotor at the synced speed. */
    public void clientTick() {
        lastAngle = angle;
        angle = (angle + MAX_DEGREES_PER_TICK * speedPpm / (float) BoilerSettings.FULL_SPEED) % 360F;
        if (angle < lastAngle) lastAngle -= 360F;
    }

    /** The rotor's angle, smoothed between ticks. */
    public float rotorAngle(float partialTick) {
        return lastAngle + (angle - lastAngle) * partialTick;
    }

    // --- For the window, comparators and tests -----------------------------------------------------------------------

    private int dataValue(int index) {
        BoilerSettings b = TGConfig.boiler();
        return switch (index) {
            case DATA_STEAM -> steam.getAmount();
            case DATA_STEAM_CAPACITY -> steam.capacity();
            case DATA_SPEED -> speedPpm;
            case DATA_TARGET -> targetPpm;
            case DATA_STEAM_USED -> steamUsed;
            case DATA_MADE -> (int) Math.min(Integer.MAX_VALUE, madeMilli);
            case DATA_ENERGY -> energy.getEnergy();
            case DATA_CAPACITY -> energy.getCapacity();
            case DATA_OUTPUT -> outputLastTick;
            case DATA_STATUS -> status.ordinal();
            case DATA_RETURNED -> returnedShown; // averaged over a second
            case DATA_RATED -> b.turbineRatedEnergy();
            case DATA_MAX_STEAM -> b.turbineMaxSteamPerTick();
            case DATA_MAX_OUTPUT -> b.turbineMaxOutput();
            default -> 0;
        };
    }

    public int speedPpm() {
        return speedPpm;
    }

    public int targetPpm() {
        return targetPpm;
    }

    public int steamUsed() {
        return steamUsed;
    }

    public long madeMilli() {
        return madeMilli;
    }

    public int returnedMilli() {
        return returnedMilli;
    }

    public Status status() {
        return status;
    }

    /** Sets the rotor speed (GameTests). */
    public void setSpeedPpm(int ppm) {
        speedPpm = Math.max(0, Math.min(BoilerSettings.FULL_SPEED, ppm));
    }

    /** 0 when still, 1-15 by rotor speed. */
    public int comparatorSignal() {
        if (speedPpm <= 0) return 0;
        return 1 + (int) ((long) speedPpm * 14 / BoilerSettings.FULL_SPEED);
    }

    // --- Saving and syncing ------------------------------------------------------------------------------------------

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        steam();
        int amount = input.getIntOr("steam", 0);
        steam.setAmount(FluidResource.of(ModFluids.STEAM.get()), amount);
        energy.deserialize(input.childOrEmpty("energy"));
        speedPpm = Math.max(0, Math.min(BoilerSettings.FULL_SPEED, input.getIntOr("speed", 0)));
        carryMilli = input.getLongOr("carry", 0L);
        condensateMilli = input.getLongOr("condensate", 0L);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("steam", steam.getAmount());
        energy.serialize(output.child("energy"));
        output.putInt("speed", speedPpm);
        output.putLong("carry", carryMilli);
        output.putLong("condensate", condensateMilli);
    }

    /** Clients only need the speed (to turn the rotor). */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("speed", speedPpm);
        return tag;
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        push.clear();
        below = null;
    }

    // --- Menu --------------------------------------------------------------------------------------------------------

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.overhaulgenerators.steam_turbine");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new SteamTurbineMenu(containerId, inventory, this, data);
    }
}
