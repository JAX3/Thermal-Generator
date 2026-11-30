package com.jax3.overhaulgenerators.blockentity;

import com.jax3.overhaulgenerators.block.UpgradeBlock;
import com.jax3.overhaulgenerators.config.Settings;
import com.jax3.overhaulgenerators.config.TGConfig;
import com.jax3.overhaulgenerators.menu.Int32Data;
import com.jax3.overhaulgenerators.menu.WaterCoolerMenu;
import com.jax3.overhaulgenerators.registry.ModBlockEntities;
import com.jax3.overhaulgenerators.registry.ModDataComponents;
import com.jax3.overhaulgenerators.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * A Water Cooler's tank. It doesn't tick: the generator it's attached to uses its water and tells it what it did
 * ({@link #report}), which its window shows. Its water goes with it when it's broken (the {@code stored_water}
 * item component).
 */
public class WaterCoolerBlockEntity extends BlockEntity implements MenuProvider {
    public static final int DATA_WATER = 0, DATA_CAPACITY = 1, DATA_WATER_PER_TICK = 2, DATA_COOLING = 3, DATA_LINK = 4,
            DATA_GEN_HEAT = 5, DATA_GEN_MAX_HEAT = 6, DATA_GEN_STATE = 7, DATA_GEN_STATUS = 8, DATA_COOLING_NOW = 9,
            DATA_FUEL_SAVING = 10, DATA_NOMINAL_COOLING = 11, DATA_REGEN = 12, DATA_COUNT = 13;
    /** {@link #DATA_LINK} values. */
    public static final int LINK_NONE = 0, LINK_ACTIVE = 1, LINK_OVER_LIMIT = 2;

    private final CoolerTank tank;
    private final ContainerData data = new Int32Data(DATA_COUNT, this::dataValue);
    private boolean coolingNow;
    private int coolingMilli;
    private int hissCooldown;
    private int regenCarryMilli;
    private long givenMilli;

    public WaterCoolerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WATER_COOLER.get(), pos, state);
        this.tank = new CoolerTank(TGConfig.settings().coolerCapacity(), this::setChanged);
    }

    public CoolerTank tank() {
        tank.resize(TGConfig.settings().coolerCapacity());
        return tank;
    }

    /**
     * Makes its own water, slowly ({@code waterMadePerTick}), fractions carried. It fills its own tank first; once that
     * is full, the water goes to the Boiler with the least water on the generator it's attached to (none: it's lost).
     */
    public void serverTick() {
        Settings s = TGConfig.settings();
        if (s.coolerRegenMilli() <= 0 || level == null) return;
        regenCarryMilli += s.coolerRegenMilli();
        int whole = regenCarryMilli / 1000;
        if (whole <= 0) return;
        regenCarryMilli -= whole * 1000;
        CoolerTank t = tank();
        int kept = Math.min(whole, t.room());
        if (kept > 0) t.fill(kept);
        int spare = whole - kept;
        if (spare > 0) {
            BoilerBlockEntity boiler = thirstiestBoiler();
            if (boiler != null) {
                int fitted = Math.min(spare, boiler.water().room());
                if (fitted > 0) {
                    boiler.water().fill(fitted);
                    boiler.acceptCondensate(fitted * 1000);
                    givenMilli += fitted * 1000;
                }
            }
        }
    }

    /** The Boiler with the least water on the generator this cooler is attached to and working on. */
    private @Nullable BoilerBlockEntity thirstiestBoiler() {
        UpgradeHost host = UpgradeBlock.generator(level, worldPosition, getBlockState());
        if (host == null || !host.isActiveUpgrade(worldPosition)) return null;
        BoilerBlockEntity best = null;
        for (BlockPos pos : host.activeBoilers()) {
            if (level.getBlockEntity(pos) instanceof BoilerBlockEntity boiler && boiler.water().room() > 0
                    && (best == null || boiler.water().getAmount() < best.water().getAmount())) {
                best = boiler;
            }
        }
        return best;
    }

    /** Water given to Boilers so far (milli-mB; tests). */
    public long givenMilli() {
        return givenMilli;
    }

    /** Called by the generator each tick: whether it cooled with water this tick, and how much heat it took away. */
    public void report(boolean cooling, int milli) {
        if (cooling && !coolingNow && level != null && hissCooldown <= 0) {
            level.playSound(null, worldPosition, ModSounds.COOLER_HISS.get(), SoundSource.BLOCKS, 0.3F, 1.4F);
            hissCooldown = 100;
        }
        if (hissCooldown > 0) hissCooldown--;
        coolingNow = cooling;
        coolingMilli = milli;
    }

    public boolean isCooling() {
        return coolingNow;
    }

    private int dataValue(int index) {
        Settings s = TGConfig.settings();
        UpgradeHost generator = level == null ? null : UpgradeBlock.generator(level, worldPosition, getBlockState());
        int link = generator == null ? LINK_NONE : generator.isActiveUpgrade(worldPosition) ? LINK_ACTIVE : LINK_OVER_LIMIT;
        return switch (index) {
            case DATA_WATER -> tank().getAmount();
            case DATA_CAPACITY -> tank().capacity();
            case DATA_WATER_PER_TICK -> s.coolerWaterPerTick();
            case DATA_COOLING -> link == LINK_ACTIVE ? coolingMilli : 0;
            case DATA_LINK -> link;
            case DATA_GEN_HEAT -> generator == null ? 0 : generator.heatMilli();
            case DATA_GEN_MAX_HEAT -> s.maxHeatMilli();
            case DATA_GEN_STATE -> generator == null ? 0 : generator.heatState().ordinal();
            case DATA_GEN_STATUS -> generator == null ? 0 : generator.status().ordinal();
            case DATA_COOLING_NOW -> link == LINK_ACTIVE && coolingNow ? 1 : 0;
            case DATA_FUEL_SAVING -> s.coolerFuelSavingPermille();
            case DATA_NOMINAL_COOLING -> s.coolerCoolingMilli();
            case DATA_REGEN -> s.coolerRegenMilli();
            default -> 0;
        };
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        tank.resize(TGConfig.settings().coolerCapacity());
        tank.setAmount(input.getIntOr("water", 0));
        regenCarryMilli = Math.max(0, input.getIntOr("regen_carry", 0));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("water", tank.getAmount());
        output.putInt("regen_carry", regenCarryMilli);
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        Integer water = components.get(ModDataComponents.STORED_WATER.get());
        if (water != null) tank().setAmount(water);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (tank.getAmount() > 0) components.set(ModDataComponents.STORED_WATER.get(), tank.getAmount());
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.overhaulgenerators.water_cooler");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new WaterCoolerMenu(containerId, inventory, this, data);
    }
}
