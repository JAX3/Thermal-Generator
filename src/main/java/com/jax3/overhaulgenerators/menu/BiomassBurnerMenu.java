package com.jax3.overhaulgenerators.menu;

import com.jax3.overhaulgenerators.blockentity.BiomassBurnerBlockEntity;
import com.jax3.overhaulgenerators.blockentity.RunStatus;
import com.jax3.overhaulgenerators.registry.ModBlocks;
import com.jax3.overhaulgenerators.registry.ModMenus;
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

/** The Biomass Burner's window: the biomass slot and its state, laid out on the original Biomass Burner GUI art. */
public class BiomassBurnerMenu extends AbstractContainerMenu {
    public static final int FUEL_X = 80, FUEL_Y = 38, INVENTORY_Y = 86;

    private final ContainerData data;
    private final ContainerLevelAccess access;

    /** Client: from the network. */
    public BiomassBurnerMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(containerId, inventory, new SimpleContainer(1), new SimpleContainerData(BiomassBurnerBlockEntity.DATA_COUNT * 2),
                ContainerLevelAccess.create(inventory.player.level(), buf.readBlockPos()));
    }

    /** Server: for a burner. */
    public BiomassBurnerMenu(int containerId, Inventory inventory, BiomassBurnerBlockEntity burner, ContainerData data) {
        this(containerId, inventory, burner, data, ContainerLevelAccess.create(burner.getLevel(), burner.getBlockPos()));
    }

    private BiomassBurnerMenu(int containerId, Inventory inventory, Container container, ContainerData data, ContainerLevelAccess access) {
        super(ModMenus.BIOMASS_BURNER.get(), containerId);
        checkContainerSize(container, 1);
        this.data = data;
        this.access = access;
        addSlot(new Slot(container, BiomassBurnerBlockEntity.SLOT_FUEL, FUEL_X, FUEL_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return BiomassBurnerBlockEntity.isFuel(stack);
            }
        });
        addStandardInventorySlots(inventory, 8, INVENTORY_Y);
        addDataSlots(data);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index == 0) {
            if (!moveItemStackTo(stack, 1, slots.size(), true)) return ItemStack.EMPTY;
        } else if (BiomassBurnerBlockEntity.isFuel(stack)) {
            if (!moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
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
        return stillValid(access, player, ModBlocks.BIOMASS_BURNER.get());
    }

    public int value(int index) {
        return Int32Data.read(data, index);
    }

    public int energy() {
        return value(BiomassBurnerBlockEntity.DATA_ENERGY);
    }

    public int capacity() {
        return Math.max(1, value(BiomassBurnerBlockEntity.DATA_CAPACITY));
    }

    public RunStatus status() {
        return RunStatus.byIndex(value(BiomassBurnerBlockEntity.DATA_STATUS));
    }

    /** 0 … 1 of the current item left. */
    public float burnFraction() {
        int total = value(BiomassBurnerBlockEntity.DATA_BURN_TOTAL);
        return total <= 0 ? 0F : Math.min(1F, value(BiomassBurnerBlockEntity.DATA_BURN_LEFT) / (float) total);
    }
}
