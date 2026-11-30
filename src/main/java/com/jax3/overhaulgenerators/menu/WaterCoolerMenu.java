package com.jax3.overhaulgenerators.menu;

import com.jax3.overhaulgenerators.blockentity.RunStatus;
import com.jax3.overhaulgenerators.blockentity.WaterCoolerBlockEntity;
import com.jax3.overhaulgenerators.logic.HeatState;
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

/** The Water Cooler's window: no slots, just its tank, its cooling and the generator it's on. */
public class WaterCoolerMenu extends AbstractContainerMenu {
    private final ContainerData data;
    private final ContainerLevelAccess access;

    public WaterCoolerMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(containerId, new SimpleContainerData(WaterCoolerBlockEntity.DATA_COUNT * 2),
                ContainerLevelAccess.create(inventory.player.level(), buf.readBlockPos()));
    }

    public WaterCoolerMenu(int containerId, Inventory inventory, WaterCoolerBlockEntity cooler, ContainerData data) {
        this(containerId, data, ContainerLevelAccess.create(cooler.getLevel(), cooler.getBlockPos()));
    }

    private WaterCoolerMenu(int containerId, ContainerData data, ContainerLevelAccess access) {
        super(ModMenus.WATER_COOLER.get(), containerId);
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
        return stillValid(access, player, ModBlocks.WATER_COOLER.get());
    }

    public int value(int index) {
        return Int32Data.read(data, index);
    }

    public int water() {
        return value(WaterCoolerBlockEntity.DATA_WATER);
    }

    public int capacity() {
        return Math.max(1, value(WaterCoolerBlockEntity.DATA_CAPACITY));
    }

    public int link() {
        return value(WaterCoolerBlockEntity.DATA_LINK);
    }

    public boolean coolingNow() {
        return value(WaterCoolerBlockEntity.DATA_COOLING_NOW) != 0;
    }

    public HeatState generatorState() {
        return HeatState.byIndex(value(WaterCoolerBlockEntity.DATA_GEN_STATE));
    }

    public RunStatus generatorStatus() {
        return RunStatus.byIndex(value(WaterCoolerBlockEntity.DATA_GEN_STATUS));
    }
}
