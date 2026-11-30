package com.jax3.overhaulgenerators.blockentity;

import com.jax3.overhaulgenerators.biomass.BiomassFuel;
import com.jax3.overhaulgenerators.block.BiomassBurnerBlock;
import com.jax3.overhaulgenerators.config.BurnerSettings;
import com.jax3.overhaulgenerators.config.TGConfig;
import com.jax3.overhaulgenerators.menu.BiomassBurnerMenu;
import com.jax3.overhaulgenerators.menu.Int32Data;
import com.jax3.overhaulgenerators.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
 */
public class BiomassBurnerBlockEntity extends BlockEntity implements WorldlyContainer, MenuProvider {
    public static final int SLOT_FUEL = 0;
    private static final int[] SLOTS = {SLOT_FUEL};

    // Synced to the window (see BiomassBurnerMenu).
    public static final int DATA_ENERGY = 0, DATA_CAPACITY = 1, DATA_MADE = 2, DATA_OUTPUT = 3, DATA_BURN_LEFT = 4,
            DATA_BURN_TOTAL = 5, DATA_STATUS = 6, DATA_MAX_OUTPUT = 7, DATA_COUNT = 8;

    private final NonNullList<ItemStack> items = NonNullList.withSize(1, ItemStack.EMPTY);
    private final GeneratorEnergy energy;
    private final ContainerData data = new Int32Data(DATA_COUNT, this::dataValue);
    private final EnergyPush push = new EnergyPush();

    // Saved.
    private int burnLeft, burnTotal;

    // Worked out each tick (shown in the window).
    private RunStatus status = RunStatus.NO_FUEL;
    private int madeLastTick, outputLastTick;
    private int lastComparator = -1;

    public BiomassBurnerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BIOMASS_BURNER.get(), pos, state);
        BurnerSettings s = TGConfig.burner();
        this.energy = new GeneratorEnergy(s.energyCapacity(), s.maxOutputPerTick(), this::setChanged);
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) return;
        BurnerSettings s = TGConfig.burner();
        energy.refreshLimits(s.energyCapacity(), s.maxOutputPerTick());

        if (s.pauseWhenFull() && energy.isFull()) {
            status = RunStatus.BUFFER_FULL;
        } else {
            status = burnLeft > 0 ? RunStatus.RUNNING : startNextFuel(s);
        }
        madeLastTick = 0;
        if (status == RunStatus.RUNNING) {
            madeLastTick = energy.add(s.energyPerTick());
            burnLeft--;
            setChanged();
        }
        outputLastTick = s.pushEnergy() ? push.push(serverLevel, worldPosition, energy, s.maxOutputPerTick(), p -> false) : 0;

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
            burnTotal = 0;
            return RunStatus.NO_FUEL;
        }
        fuel.shrink(1);
        if (fuel.isEmpty()) items.set(SLOT_FUEL, ItemStack.EMPTY);
        burnTotal = ticks;
        burnLeft = ticks;
        setChanged();
        return RunStatus.RUNNING;
    }

    // --- State for the window, comparators and tests ---------------------------------------------------------------

    private int dataValue(int index) {
        return switch (index) {
            case DATA_ENERGY -> energy.getEnergy();
            case DATA_CAPACITY -> energy.getCapacity();
            case DATA_MADE -> madeLastTick;
            case DATA_OUTPUT -> outputLastTick;
            case DATA_BURN_LEFT -> burnLeft;
            case DATA_BURN_TOTAL -> burnTotal;
            case DATA_STATUS -> status.ordinal();
            case DATA_MAX_OUTPUT -> TGConfig.burner().maxOutputPerTick();
            default -> 0;
        };
    }

    public RunStatus status() {
        return status;
    }

    public GeneratorEnergy energy() {
        return energy;
    }

    public int burnLeft() {
        return burnLeft;
    }

    public int burnTotal() {
        return burnTotal;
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
        burnLeft = Math.max(0, input.getIntOr("burn_left", 0));
        burnTotal = Math.max(0, input.getIntOr("burn_total", 0));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, items);
        energy.serialize(output.child("energy"));
        output.putInt("burn_left", burnLeft);
        output.putInt("burn_total", burnTotal);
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
