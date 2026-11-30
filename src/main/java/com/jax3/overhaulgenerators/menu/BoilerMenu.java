package com.jax3.overhaulgenerators.menu;

import com.jax3.overhaulgenerators.blockentity.BoilerBlockEntity;
import com.jax3.overhaulgenerators.logic.HeatState;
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
import net.minecraft.world.item.Items;

/** The Boiler's window: a water-bucket slot and the empty-bucket slot under it, and its state as whole ints. */
public class BoilerMenu extends AbstractContainerMenu {
    public static final int IN_X = 26, IN_Y = 20, OUT_X = 26, OUT_Y = 58, INVENTORY_Y = 98;

    private final ContainerData data;
    private final ContainerLevelAccess access;

    public BoilerMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(containerId, inventory, new SimpleContainer(2), new SimpleContainerData(BoilerBlockEntity.DATA_COUNT * 2),
                ContainerLevelAccess.create(inventory.player.level(), buf.readBlockPos()));
    }

    public BoilerMenu(int containerId, Inventory inventory, BoilerBlockEntity boiler, ContainerData data) {
        this(containerId, inventory, boiler, data, ContainerLevelAccess.create(boiler.getLevel(), boiler.getBlockPos()));
    }

    private BoilerMenu(int containerId, Inventory inventory, Container container, ContainerData data, ContainerLevelAccess access) {
        super(ModMenus.BOILER.get(), containerId);
        checkContainerSize(container, 2);
        this.data = data;
        this.access = access;
        addSlot(new Slot(container, BoilerBlockEntity.SLOT_IN, IN_X, IN_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(Items.WATER_BUCKET);
            }
        });
        addSlot(new Slot(container, BoilerBlockEntity.SLOT_OUT, OUT_X, OUT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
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
        if (index < 2) {
            if (!moveItemStackTo(stack, 2, slots.size(), true)) return ItemStack.EMPTY;
        } else if (stack.is(Items.WATER_BUCKET)) {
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
        return stillValid(access, player, ModBlocks.BOILER.get());
    }

    public int value(int index) {
        return Int32Data.read(data, index);
    }

    public BoilerBlockEntity.Status status() {
        return BoilerBlockEntity.Status.byIndex(value(BoilerBlockEntity.DATA_STATUS));
    }

    public HeatState generatorState() {
        return HeatState.byIndex(value(BoilerBlockEntity.DATA_GEN_STATE));
    }
}
