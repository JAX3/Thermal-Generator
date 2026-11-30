package com.jax3.overhaulgenerators.blockentity;

import com.jax3.overhaulgenerators.block.BoilerBlock;
import com.jax3.overhaulgenerators.config.BoilerSettings;
import com.jax3.overhaulgenerators.config.Settings;
import com.jax3.overhaulgenerators.config.TGConfig;
import com.jax3.overhaulgenerators.logic.HeatState;
import com.jax3.overhaulgenerators.menu.BoilerMenu;
import com.jax3.overhaulgenerators.menu.Int32Data;
import com.jax3.overhaulgenerators.registry.ModBlockEntities;
import com.jax3.overhaulgenerators.registry.ModDataComponents;
import com.jax3.overhaulgenerators.registry.ModFluids;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.CombinedResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jspecify.annotations.Nullable;

/**
 * The Boiler. The generator its back is against calls {@link #boil} once a tick, last in its heat-out step, with the
 * heat it still has over the boil point; the Boiler takes what it can (up to its per-tick limit, while it has water
 * and room for the steam), turns it into steam and reports how much it took. On its own tick it empties a water bucket
 * from its slot, pushes steam up into the block above (the Steam Turbine) and updates its look.
 *
 * <p>All in whole numbers: heat in milli-degrees, steam made in milli-mB with the fraction carried, and water used
 * counted in steam milli-mB so {@code steamExpansion} never rounds away.
 */
public class BoilerBlockEntity extends BlockEntity implements WorldlyContainer, MenuProvider {
    public static final int SLOT_IN = 0, SLOT_OUT = 1;
    private static final int[] SLOTS = {SLOT_IN, SLOT_OUT};

    /** What it did this tick (its window's status line). */
    public enum Status {
        BOILING(0xFF5FD35F), BELOW_BOIL_POINT(0xFFAEB4C6), STEAM_FULL(0xFF5DA9FF), NO_WATER(0xFFF2B33D), NOT_ATTACHED(0xFF7F7F7F),
        NO_POWER(0xFFE8412C);

        private static final Status[] VALUES = values();
        public final int color;

        Status(int color) {
            this.color = color;
        }

        public String key() {
            return "status.overhaulgenerators.boiler." + name().toLowerCase(Locale.ROOT);
        }

        public static Status byIndex(int i) {
            return VALUES[Math.max(0, Math.min(VALUES.length - 1, i))];
        }
    }

    public static final int DATA_WATER = 0, DATA_WATER_CAPACITY = 1, DATA_STEAM = 2, DATA_STEAM_CAPACITY = 3, DATA_STATUS = 4,
            DATA_TAKEN = 5, DATA_STEAM_MADE = 6, DATA_RETURNED = 7, DATA_GEN_HEAT = 8, DATA_GEN_MAX_HEAT = 9, DATA_GEN_STATE = 10,
            DATA_BOIL_POINT = 11, DATA_COUNT = 12;

    private final CoolerTank water;
    private final FluidTank steam;
    private final ResourceHandler<FluidResource> top;
    private final NonNullList<ItemStack> items = NonNullList.withSize(2, ItemStack.EMPTY);
    private final ContainerData data = new Int32Data(DATA_COUNT, this::dataValue);
    private @Nullable BlockCapabilityCache<ResourceHandler<FluidResource>, @Nullable Direction> above;

    // Saved: the fractions not yet turned into whole mB.
    private int steamCarryMilli;
    private long waterDebt;

    // This tick, for the window and the look.
    private long lastBoilTick = Long.MIN_VALUE;
    private int takenMilli, steamMadeMilli, returnedMilli, returnedShown, returnedTicks;
    private long returnedAccum;
    private Status status = Status.NOT_ATTACHED;
    private Status shownStatus = Status.NOT_ATTACHED;
    private int takenShown, steamShown;

    public BoilerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BOILER.get(), pos, state);
        BoilerSettings b = TGConfig.boiler();
        this.water = new CoolerTank(b.waterCapacity(), this::setChanged);
        this.steam = new FluidTank(b.steamCapacity(), r -> r.is(ModFluids.STEAM.get()), this::setChanged);
        this.top = new CombinedResourceHandler<>(water, steam);
    }

    public CoolerTank water() {
        water.resize(TGConfig.boiler().waterCapacity());
        return water;
    }

    public FluidTank steam() {
        steam.resize(TGConfig.boiler().steamCapacity());
        return steam;
    }

    /** Pipes: the top gives steam (and takes condensate water); the other faces take and give water. */
    public ResourceHandler<FluidResource> fluidHandler(@Nullable Direction side) {
        return side == Direction.UP ? top : water();
    }

    // --- Boiling (called by the generator) ---------------------------------------------------------------------------

    /**
     * Takes up to {@code maxMilli} of the {@code excessMilli} heat the generator has over the boil point, as much as
     * its water and steam room allow, and makes steam from it. Returns the heat taken, in milli-degrees.
     */
    public int boil(int excessMilli, int maxMilli, BoilerSettings b) {
        return boil(excessMilli, maxMilli, b, null);
    }

    /**
     * As {@link #boil(int, int, BoilerSettings)}, paying its feed pump's {@code energyPerTick} from {@code power} (the
     * generator's buffer) on a tick it boils; without the FE it doesn't boil. {@code null} power means free (tests).
     */
    public int boil(int excessMilli, int maxMilli, BoilerSettings b, @Nullable GeneratorEnergy power) {
        // Its one generator calls this once a tick, so each call is that tick's boiling.
        lastBoilTick = level == null ? 0 : level.getGameTime();
        takenMilli = 0;
        steamMadeMilli = 0;
        if (excessMilli <= 0 || maxMilli <= 0) {
            status = Status.BELOW_BOIL_POINT;
            return 0;
        }
        water();
        steam();
        long perSteam = (long) b.steamExpansion() * 1000L; // water debt per mB of water
        long waterMilliSteam = (long) water.getAmount() * perSteam - waterDebt; // steam milli-mB the water can still make
        if (waterMilliSteam <= 0) {
            status = Status.NO_WATER;
            return 0;
        }
        long roomMilli = (long) steam.room() * 1000L - steamCarryMilli;
        boolean venting = b.safetyValve();
        if (!venting && roomMilli <= 0) {
            status = Status.STEAM_FULL;
            return 0;
        }
        long taken = Math.min(maxMilli, excessMilli);
        taken = Math.min(taken, waterMilliSteam / b.steamPerHeat());
        if (!venting) taken = Math.min(taken, roomMilli / b.steamPerHeat());
        if (taken <= 0) {
            status = venting || roomMilli > 0 ? Status.NO_WATER : Status.STEAM_FULL;
            return 0;
        }
        if (power != null && b.energyPerTick() > 0 && !power.use(b.energyPerTick())) {
            status = Status.NO_POWER;
            return 0;
        }
        long made = taken * b.steamPerHeat();
        // Steam: whole mB into the tank, the fraction carried (the safety valve vents what doesn't fit).
        long steamTotal = steamCarryMilli + made;
        int wholeSteam = (int) (steamTotal / 1000L);
        steamCarryMilli = (int) (steamTotal % 1000L);
        if (wholeSteam > 0) steam.fill(FluidResource.of(ModFluids.STEAM.get()), wholeSteam);
        // Water: counted in steam milli-mB; each whole mB of water is steamExpansion × 1000 of them.
        waterDebt += made;
        int wholeWater = (int) (waterDebt / perSteam);
        waterDebt %= perSteam;
        if (wholeWater > 0) water.drain(wholeWater);
        takenMilli = (int) taken;
        steamMadeMilli = (int) made;
        status = Status.BOILING;
        setChanged();
        return (int) taken;
    }

    /**
     * Runs the generator's Boilers, last in its heat-out step: {@code remainingMilli} is its heat after every other
     * kind of cooling. Each Boiler in turn takes from what the ones before left over the boil point, the k-th up to
     * {@code maxHeatPerTick × diminishingReturnsᵏ}. Returns the total heat taken.
     */
    public static int boilAll(Level level, List<BlockPos> boilers, int remainingMilli, @Nullable GeneratorEnergy power, Settings heat) {
        if (boilers.isEmpty()) return 0;
        BoilerSettings b = TGConfig.boiler();
        int boilPoint = b.boilPointMilli(heat);
        int total = 0;
        int k = 0;
        for (BlockPos pos : boilers) {
            if (!(level.getBlockEntity(pos) instanceof BoilerBlockEntity boiler)) continue;
            int max = (int) Math.min(Integer.MAX_VALUE, Math.round(b.maxHeatPerTickMilli() * Math.pow(b.diminishing(), k++)));
            total += boiler.boil(remainingMilli - total - boilPoint, max, b, power);
        }
        return total;
    }

    /** Water coming in from the Turbine's condenser or the Water Coolers (milli-mB), for its window. */
    public void acceptCondensate(int milli) {
        returnedMilli += milli;
    }

    // --- Ticking -----------------------------------------------------------------------------------------------------

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) return;
        water();
        steam();
        long now = level.getGameTime();
        // Statuses from the generator's call this tick or the last (block entities tick in no set order).
        boolean attached = lastBoilTick >= now - 1;
        shownStatus = attached ? status : Status.NOT_ATTACHED;
        takenShown = attached ? takenMilli : 0;
        steamShown = attached ? steamMadeMilli : 0;
        // Condensate arrives in whole mB every few ticks: show it averaged over a second.
        returnedAccum += returnedMilli;
        returnedMilli = 0;
        if (++returnedTicks >= 20) {
            returnedShown = (int) (returnedAccum / returnedTicks);
            returnedAccum = 0;
            returnedTicks = 0;
        }
        emptyBucket();
        pushSteamUp(serverLevel);
        updateLook(attached && status == Status.BOILING);
    }

    private void emptyBucket() {
        ItemStack in = items.get(SLOT_IN);
        if (!in.is(Items.WATER_BUCKET) || !water.hasRoomForBucket()) return;
        ItemStack out = items.get(SLOT_OUT);
        if (!out.isEmpty() && !(out.is(Items.BUCKET) && out.getCount() < out.getMaxStackSize())) return;
        water.fill(1000);
        in.shrink(1);
        if (in.isEmpty()) items.set(SLOT_IN, ItemStack.EMPTY);
        if (out.isEmpty()) items.set(SLOT_OUT, new ItemStack(Items.BUCKET));
        else out.grow(1);
        setChanged();
    }

    private void pushSteamUp(ServerLevel serverLevel) {
        if (steam.getAmount() <= 0) return;
        if (above == null) above = BlockCapabilityCache.create(Capabilities.Fluid.BLOCK, serverLevel, worldPosition.above(), Direction.DOWN);
        ResourceHandler<FluidResource> target = above.getCapability();
        if (target == null) return;
        FluidResource fluid = steam.fluid();
        try (Transaction tx = Transaction.openRoot()) {
            int moved = target.insert(fluid, steam.getAmount(), tx);
            if (moved > 0) {
                tx.commit();
                steam.drain(moved);
            }
        }
    }

    private void updateLook(boolean boiling) {
        BlockState state = getBlockState();
        int waterLevel = water.getAmount() <= 0 ? 0 : Math.min(4, 1 + water.getAmount() * 4 / Math.max(1, water.capacity() + 1));
        int steamLevel = steam.getAmount() <= 0 ? 0 : Math.min(3, 1 + steam.getAmount() * 3 / Math.max(1, steam.capacity() + 1));
        BlockState next = state.setValue(BoilerBlock.WATER, waterLevel).setValue(BoilerBlock.STEAM, steamLevel).setValue(BoilerBlock.BOILING, boiling);
        if (next != state) level.setBlock(worldPosition, next, Block.UPDATE_CLIENTS);
    }

    public void neighbourChanged() {
        above = null;
    }

    // --- For the window, comparators and tests -----------------------------------------------------------------------

    /** The generator its back is against, if that generator counts it. */
    public @Nullable UpgradeHost host() {
        if (level == null) return null;
        return level.getBlockEntity(BoilerBlock.mountPos(worldPosition, getBlockState())) instanceof UpgradeHost host
                && host.isActiveBoiler(worldPosition) ? host : null;
    }

    private int dataValue(int index) {
        BoilerSettings b = TGConfig.boiler();
        UpgradeHost host = host();
        Settings heat = host == null ? TGConfig.settings() : host.heatSettings();
        return switch (index) {
            case DATA_WATER -> water.getAmount();
            case DATA_WATER_CAPACITY -> water.capacity();
            case DATA_STEAM -> steam.getAmount();
            case DATA_STEAM_CAPACITY -> steam.capacity();
            case DATA_STATUS -> (host == null ? Status.NOT_ATTACHED : shownStatus).ordinal();
            case DATA_TAKEN -> takenShown;
            case DATA_STEAM_MADE -> steamShown;
            case DATA_RETURNED -> returnedShown;
            case DATA_GEN_HEAT -> host == null ? 0 : host.heatMilli();
            case DATA_GEN_MAX_HEAT -> heat.maxHeatMilli();
            case DATA_GEN_STATE -> host == null ? 0 : host.heatState().ordinal();
            case DATA_BOIL_POINT -> b.boilPointMilli(heat);
            default -> 0;
        };
    }

    public Status status() {
        return status;
    }

    public int takenMilli() {
        return takenMilli;
    }

    public int steamMadeMilli() {
        return steamMadeMilli;
    }

    /** 0 when empty, 1-15 by how full the steam tank is. */
    public int comparatorSignal() {
        if (steam.getAmount() <= 0) return 0;
        return 1 + (int) ((long) steam.getAmount() * 14 / Math.max(1, steam.capacity()));
    }

    // --- Saving ------------------------------------------------------------------------------------------------------

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        items.clear();
        ContainerHelper.loadAllItems(input, items);
        water();
        steam();
        water.setAmount(input.getIntOr("water", 0));
        steam.setAmount(FluidResource.of(ModFluids.STEAM.get()), input.getIntOr("steam", 0));
        steamCarryMilli = Math.max(0, input.getIntOr("steam_carry", 0));
        waterDebt = Math.max(0L, input.getLongOr("water_debt", 0L));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, items);
        output.putInt("water", water.getAmount());
        output.putInt("steam", steam.getAmount());
        output.putInt("steam_carry", steamCarryMilli);
        output.putLong("water_debt", waterDebt);
    }

    /** A broken Boiler keeps its water (not its steam). */
    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        Integer stored = components.get(ModDataComponents.STORED_WATER.get());
        if (stored != null) water().setAmount(stored);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (water.getAmount() > 0) components.set(ModDataComponents.STORED_WATER.get(), water.getAmount());
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        above = null;
    }

    // --- Menu --------------------------------------------------------------------------------------------------------

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.overhaulgenerators.boiler");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new BoilerMenu(containerId, inventory, this, data);
    }

    // --- Container (the bucket slots) --------------------------------------------------------------------------------

    @Override
    public int[] getSlotsForFace(Direction side) {
        return SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return slot == SLOT_IN && stack.is(Items.WATER_BUCKET);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == SLOT_OUT;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == SLOT_IN && stack.is(Items.WATER_BUCKET);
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

    /** Heat state of its generator, for tests. */
    public @Nullable HeatState hostState() {
        UpgradeHost host = host();
        return host == null ? null : host.heatState();
    }
}
