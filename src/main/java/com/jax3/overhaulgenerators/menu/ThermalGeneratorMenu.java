package com.jax3.overhaulgenerators.menu;

import com.jax3.overhaulgenerators.blockentity.RunStatus;
import com.jax3.overhaulgenerators.blockentity.ThermalGeneratorBlockEntity;
import com.jax3.overhaulgenerators.config.TGConfig;
import com.jax3.overhaulgenerators.fuel.FuelLookup;
import com.jax3.overhaulgenerators.logic.HeatState;
import com.jax3.overhaulgenerators.registry.ModBlocks;
import com.jax3.overhaulgenerators.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** The generator's window: the fuel and container slots, and its state synced as whole ints ({@link Int32Data}). */
public class ThermalGeneratorMenu extends AbstractContainerMenu {
    public static final int FUEL_X = 26, FUEL_Y = 20, OUTPUT_X = 26, OUTPUT_Y = 58, INVENTORY_Y = 98;
    private static final int MACHINE_SLOTS = 2;

    private final Container container;
    private final ContainerData data;
    private final ContainerLevelAccess access;
    private final Level level;

    /** Client: from the network. */
    public ThermalGeneratorMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(containerId, inventory, new SimpleContainer(MACHINE_SLOTS), new SimpleContainerData(ThermalGeneratorBlockEntity.DATA_COUNT * 2),
                ContainerLevelAccess.create(inventory.player.level(), buf.readBlockPos()));
    }

    /** Server: for a generator. */
    public ThermalGeneratorMenu(int containerId, Inventory inventory, ThermalGeneratorBlockEntity generator, ContainerData data) {
        this(containerId, inventory, generator, data, ContainerLevelAccess.create(generator.getLevel(), generator.getBlockPos()));
    }

    private ThermalGeneratorMenu(int containerId, Inventory inventory, Container container, ContainerData data, ContainerLevelAccess access) {
        super(ModMenus.THERMAL_GENERATOR.get(), containerId);
        checkContainerSize(container, MACHINE_SLOTS);
        this.container = container;
        this.data = data;
        this.access = access;
        this.level = inventory.player.level();
        addSlot(new Slot(container, ThermalGeneratorBlockEntity.SLOT_FUEL, FUEL_X, FUEL_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return isFuel(stack);
            }
        });
        addSlot(new Slot(container, ThermalGeneratorBlockEntity.SLOT_OUTPUT, OUTPUT_X, OUTPUT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });
        addStandardInventorySlots(inventory, 8, INVENTORY_Y);
        addDataSlots(data);
    }

    public boolean isFuel(ItemStack stack) {
        return FuelLookup.of(stack, level, TGConfig.settings()).isFuel();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int inventoryEnd = slots.size();
        if (index < MACHINE_SLOTS) {
            if (!moveItemStackTo(stack, MACHINE_SLOTS, inventoryEnd, true)) return ItemStack.EMPTY;
        } else if (isFuel(stack)) {
            if (!moveItemStackTo(stack, ThermalGeneratorBlockEntity.SLOT_FUEL, ThermalGeneratorBlockEntity.SLOT_FUEL + 1, false)) return ItemStack.EMPTY;
        } else {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        if (stack.getCount() == original.getCount()) return ItemStack.EMPTY;
        slot.onTake(player, stack);
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.THERMAL_GENERATOR.get());
    }

    public BlockPos pos() {
        return access.evaluate((l, p) -> p, BlockPos.ZERO);
    }

    // --- Synced values -------------------------------------------------------------------------------------------

    public int value(int index) {
        return Int32Data.read(data, index);
    }

    public int energy() {
        return value(ThermalGeneratorBlockEntity.DATA_ENERGY);
    }

    public int capacity() {
        return Math.max(1, value(ThermalGeneratorBlockEntity.DATA_CAPACITY));
    }

    public int heatMilli() {
        return value(ThermalGeneratorBlockEntity.DATA_HEAT);
    }

    public int maxHeatMilli() {
        return Math.max(1, value(ThermalGeneratorBlockEntity.DATA_MAX_HEAT));
    }

    public RunStatus status() {
        return RunStatus.byIndex(value(ThermalGeneratorBlockEntity.DATA_STATUS));
    }

    public HeatState heatState() {
        return HeatState.byIndex(value(ThermalGeneratorBlockEntity.DATA_HEAT_STATE));
    }

    /** 0 … 1 of the current fuel item left. */
    public float burnFraction() {
        int total = value(ThermalGeneratorBlockEntity.DATA_BURN_TOTAL);
        return total <= 0 ? 0F : Math.min(1F, value(ThermalGeneratorBlockEntity.DATA_BURN_LEFT) / (float) total);
    }
}
