package com.jax3.overhaulgenerators.gametest.client;

import com.jax3.overhaulgenerators.OverhaulGenerators;
import com.jax3.overhaulgenerators.block.UpgradeBlock;
import com.jax3.overhaulgenerators.block.BiomassBurnerBlock;
import com.jax3.overhaulgenerators.blockentity.BiomassBurnerBlockEntity;
import com.jax3.overhaulgenerators.blockentity.ThermalGeneratorBlockEntity;
import com.jax3.overhaulgenerators.blockentity.WaterCoolerBlockEntity;
import com.jax3.overhaulgenerators.config.TGConfig;
import com.jax3.overhaulgenerators.registry.ModBlocks;
import com.jax3.overhaulgenerators.registry.ModItems;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.FileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * Dev-only client check, left out of the released jar: {@code ./gradlew runClient -Doverhaulgenerators.harness=true}
 * (or the {@code harness} Gradle property) makes a flat creative world, builds two Thermal Generators with upgrades and a Biomass Burner, and
 * saves screenshots of the blocks, both windows and the JEI fuels page to {@code run/screenshots}, then quits.
 */
@EventBusSubscriber(modid = OverhaulGenerators.MOD_ID, value = Dist.CLIENT)
public final class ScreenshotHarness {
    private static final boolean ENABLED = Boolean.getBoolean("overhaulgenerators.harness");
    private static boolean worldRequested;
    private static int tick = -1;
    private static BlockPos origin = BlockPos.ZERO;

    private ScreenshotHarness() {
    }

    @SubscribeEvent
    static void onScreenOpened(ScreenEvent.Opening event) {
        if (!ENABLED || worldRequested || !(event.getNewScreen() instanceof net.minecraft.client.gui.screens.TitleScreen
                || event.getNewScreen() instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen)) return;
        worldRequested = true;
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            try {
                LevelSettings settings = new LevelSettings("OG Harness", GameType.CREATIVE, LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT);
                String folder = FileUtil.findAvailableName(mc.getLevelSource().getBaseDir(), "OG Harness", "");
                mc.createWorldOpenFlows().createFreshLevel(folder, settings, new WorldOptions(42L, false, false),
                        WorldPresets::createFlatWorldDimensions, new net.minecraft.client.gui.screens.TitleScreen());
            } catch (IOException e) {
                OverhaulGenerators.LOGGER.error("Harness could not create a world", e);
            }
        });
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        if (!ENABLED) return;
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = mc.getSingleplayerServer();
        if (mc.player == null || server == null || mc.level == null) return;
        tick++;
        mc.getToastManager().clear();
        switch (tick) {
            case 40 -> server.execute(() -> buildScene(server));
            case 140 -> {
                mc.options.hideGui = true;
                shot(mc, "tg_scene");
            }
            case 150 -> {
                mc.options.hideGui = false;
                server.execute(() -> open(server, origin.offset(-2, 0, -4)));
            }
            case 180 -> shot(mc, "tg_generator_window");
            case 190 -> server.execute(() -> open(server, origin.offset(-2, 1, -4)));
            case 220 -> shot(mc, "tg_water_cooler_window");
            case 230 -> server.execute(() -> open(server, origin.offset(2, 0, -4)));
            case 260 -> shot(mc, "tg_overheated_window");
            case 270 -> {
                mc.setScreen(null);
                HarnessJeiPlugin.showFuels();
            }
            case 310 -> shot(mc, "tg_jei_fuels");
            case 320 -> {
                mc.setScreen(null);
                HarnessJeiPlugin.showInfo();
            }
            case 350 -> shot(mc, "tg_jei_info");
            case 360 -> {
                mc.setScreen(null);
                server.execute(() -> open(server, origin.offset(0, 0, -4)));
            }
            case 390 -> shot(mc, "og_biomass_burner_window");
            case 400 -> {
                mc.setScreen(null);
                HarnessJeiPlugin.showBiomassFuels();
            }
            case 440 -> shot(mc, "og_jei_biomass_fuels");
            case 450 -> {
                OverhaulGenerators.LOGGER.warn("Overhaul Generators harness finished; settings {} / {}", TGConfig.settings(), TGConfig.burner());
                mc.stop();
            }
            default -> {
            }
        }
    }

    private static void command(MinecraftServer server, String cmd) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), cmd);
    }

    private static ServerPlayer player(MinecraftServer server) {
        return server.getPlayerList().getPlayers().getFirst();
    }

    private static void buildScene(MinecraftServer server) {
        ServerPlayer player = player(server);
        ServerLevel level = player.level();
        origin = player.blockPosition();
        command(server, "time set 6000");
        command(server, "weather clear");
        command(server, "tp @p " + (origin.getX() + 0.5) + " " + origin.getY() + " " + (origin.getZ() + 0.5) + " 180 15");

        // Left: running hot, with all three upgrades.
        BlockPos left = origin.offset(-2, 0, -4);
        level.setBlockAndUpdate(left, ModBlocks.THERMAL_GENERATOR.get().defaultBlockState().setValue(
                com.jax3.overhaulgenerators.block.ThermalGeneratorBlock.FACING, Direction.SOUTH));
        attach(level, left, ModBlocks.WATER_COOLER.get(), Direction.UP);
        attach(level, left, ModBlocks.SUPER_CHARGER.get(), Direction.WEST);
        attach(level, left, ModBlocks.HEAT_EXHAUST.get(), Direction.EAST);
        ThermalGeneratorBlockEntity running = (ThermalGeneratorBlockEntity) level.getBlockEntity(left);
        running.setItem(ThermalGeneratorBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL, 24));
        running.setItem(ThermalGeneratorBlockEntity.SLOT_OUTPUT, new ItemStack(Items.BUCKET, 2));
        running.energy().set(46_250);
        running.setHeatMilli(TGConfig.settings().maxHeatMilli() / 100 * 58);
        ((WaterCoolerBlockEntity) level.getBlockEntity(left.above())).tank().fill(6_000);

        // Right: shut down from overheating, an exhaust venting on top.
        BlockPos right = origin.offset(2, 0, -4);
        level.setBlockAndUpdate(right, ModBlocks.THERMAL_GENERATOR.get().defaultBlockState().setValue(
                com.jax3.overhaulgenerators.block.ThermalGeneratorBlock.FACING, Direction.SOUTH));
        attach(level, right, ModBlocks.HEAT_EXHAUST.get(), Direction.UP);
        ThermalGeneratorBlockEntity hot = (ThermalGeneratorBlockEntity) level.getBlockEntity(right);
        hot.setItem(ThermalGeneratorBlockEntity.SLOT_FUEL, new ItemStack(Items.LAVA_BUCKET));
        hot.energy().set(80_000);
        hot.setHeatMilli(TGConfig.settings().maxHeatMilli());

        // Middle: a Biomass Burner burning, with a Water Cooler and a Super Charger, a Block of Biomass behind it.
        BlockPos middle = origin.offset(0, 0, -4);
        level.setBlockAndUpdate(middle, ModBlocks.BIOMASS_BURNER.get().defaultBlockState().setValue(BiomassBurnerBlock.FACING, Direction.SOUTH));
        BiomassBurnerBlockEntity burner = (BiomassBurnerBlockEntity) level.getBlockEntity(middle);
        burner.setItem(BiomassBurnerBlockEntity.SLOT_FUEL, new ItemStack(ModItems.BIOMASS.get(), 37));
        burner.energy().set(4_000);
        attach(level, middle, ModBlocks.WATER_COOLER.get(), Direction.UP);
        attach(level, middle, ModBlocks.SUPER_CHARGER.get(), Direction.EAST);
        ((WaterCoolerBlockEntity) level.getBlockEntity(middle.above())).tank().fill(5_000);
        level.setBlockAndUpdate(middle.north(), ModBlocks.BIOMASS_BLOCK.get().defaultBlockState());
    }

    private static void attach(ServerLevel level, BlockPos generator, Block upgrade, Direction face) {
        BlockState state = upgrade.defaultBlockState().setValue(UpgradeBlock.FACING, face);
        level.setBlockAndUpdate(generator.relative(face), state);
    }

    private static void open(MinecraftServer server, BlockPos pos) {
        ServerPlayer player = player(server);
        if (player.level().getBlockEntity(pos) instanceof net.minecraft.world.MenuProvider provider) player.openMenu(provider, pos);
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), 1,
                msg -> OverhaulGenerators.LOGGER.warn("Harness screenshot {}: {}", name, msg.getString()));
    }
}
