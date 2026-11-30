package com.jax3.overhaulgenerators.menu;

import com.jax3.overhaulgenerators.blockentity.SteamTurbineBlockEntity;
import com.jax3.overhaulgenerators.registry.ModBlocks;
import com.jax3.overhaulgenerators.registry.ModMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

/** The Steam Turbine's window: no slots, just its state as whole ints. */
public class SteamTurbineMenu extends AbstractContainerMenu {
    private final ContainerData data;
    private final ContainerLevelAccess access;

    public SteamTurbineMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(containerId, new SimpleContainerData(SteamTurbineBlockEntity.DATA_COUNT * 2),
                ContainerLevelAccess.create(inventory.player.level(), buf.readBlockPos()));
    }

    public SteamTurbineMenu(int containerId, Inventory inventory, SteamTurbineBlockEntity turbine, ContainerData data) {
        this(containerId, data, ContainerLevelAccess.create(turbine.getLevel(), turbine.getBlockPos()));
    }

    private SteamTurbineMenu(int containerId, ContainerData data, ContainerLevelAccess access) {
        super(ModMenus.STEAM_TURBINE.get(), containerId);
        this.data = data;
        this.access = access;
        addDataSlots(data);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.STEAM_TURBINE.get());
    }

    public int value(int index) {
        return Int32Data.read(data, index);
    }

    public SteamTurbineBlockEntity.Status status() {
        return SteamTurbineBlockEntity.Status.byIndex(value(SteamTurbineBlockEntity.DATA_STATUS));
    }
}
