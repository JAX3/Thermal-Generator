package com.jax3.overhaulgenerators.gametest.client;

import com.jax3.overhaulgenerators.OverhaulGenerators;
import com.jax3.overhaulgenerators.block.BiomassBurnerBlock;
import com.jax3.overhaulgenerators.block.BoilerBlock;
import com.jax3.overhaulgenerators.block.SteamTurbineBlock;
import com.jax3.overhaulgenerators.block.ThermalGeneratorBlock;
import com.jax3.overhaulgenerators.block.UpgradeBlock;
import com.jax3.overhaulgenerators.blockentity.BiomassBurnerBlockEntity;
import com.jax3.overhaulgenerators.blockentity.BoilerBlockEntity;
import com.jax3.overhaulgenerators.blockentity.ThermalGeneratorBlockEntity;
import com.jax3.overhaulgenerators.blockentity.WaterCoolerBlockEntity;
import com.jax3.overhaulgenerators.registry.ModBlocks;
import com.jax3.overhaulgenerators.registry.ModItems;
import java.io.IOException;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.FileUtil;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * Dev only, left out of the released jar: {@code ./gradlew runClient -PtestWorld} makes a fresh superflat world,
 * "Overhaul Generators Test World", builds every machine of the mod in it, set up and running (the Boiler and Steam
 * Turbine stacks at the back), lets it run for a while so the turbines spin up, saves an overview screenshot and the
 * world, and quits. The world ends up in {@code run/saves/OG Test World}; {@code test-world/README.md} says what's where.
 */
@EventBusSubscriber(modid = OverhaulGenerators.MOD_ID, value = Dist.CLIENT)
public final class TestWorldBuilder {
    private static final boolean ENABLED = Boolean.getBoolean("overhaulgenerators.testWorld");
    public static final String FOLDER = "OG Test World";
    private static boolean worldRequested;
    private static int tick = -1;
    private static BlockPos origin = BlockPos.ZERO;

    private TestWorldBuilder() {
    }

    @SubscribeEvent
    static void onScreenOpened(ScreenEvent.Opening event) {
        if (!ENABLED || worldRequested || !(event.getNewScreen() instanceof net.minecraft.client.gui.screens.TitleScreen
                || event.getNewScreen() instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen)) return;
        worldRequested = true;
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            try {
                LevelSettings settings = new LevelSettings("Overhaul Generators Test World", GameType.CREATIVE,
                        LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT);
                String folder = FileUtil.findAvailableName(mc.getLevelSource().getBaseDir(), FOLDER, "");
                mc.createWorldOpenFlows().createFreshLevel(folder, settings, new WorldOptions(26L, false, false),
                        WorldPresets::createFlatWorldDimensions, new net.minecraft.client.gui.screens.TitleScreen());
            } catch (IOException e) {
                OverhaulGenerators.LOGGER.error("Test world: could not create the world", e);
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
        mc.gui.getChat().clearMessages(false);
        switch (tick) {
            case 40 -> server.execute(() -> build(server));
            // Let it run four minutes: the generators warm up and settle, the Boilers boil and the Turbines spin up.
            case 4_840 -> {
                server.execute(() -> {
                    ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
                    p.getAbilities().flying = true; // stay up for the overview
                    p.onUpdateAbilities();
                });
                server.execute(() -> command(server, String.format(Locale.ROOT, "tp @p %.1f %d %.1f 180 30",
                        origin.getX() + 0.5, origin.getY() + 7, origin.getZ() + 9.5)));
                mc.options.hideGui = true;
            }
            case 4_880 -> Screenshot.grab(mc.gameDirectory, "og_test_world.png", mc.getMainRenderTarget(), 1,
                    msg -> OverhaulGenerators.LOGGER.warn("Test world screenshot: {}", msg.getString()));
            case 4_890 -> server.execute(() -> {
                ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
                p.getAbilities().flying = false;
                p.onUpdateAbilities();
            });
            case 4_895 -> server.execute(() -> command(server, String.format(Locale.ROOT, "tp @p %.1f %d %.1f 180 10",
                    origin.getX() + 0.5, origin.getY(), origin.getZ() + 7.5)));
            case 4_920 -> {
                OverhaulGenerators.LOGGER.warn("Test world built and saved in run/saves/{}", FOLDER);
                mc.stop(); // saves the world on the way out
            }
            default -> {
            }
        }
    }

    private static void command(MinecraftServer server, String cmd) {
        // Not suppressed, so a command that fails says why in the log.
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), cmd);
    }

    private static void build(MinecraftServer server) {
        ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
        ServerLevel level = player.level();
        // A fixed place (x 0, z 0, on the ground), so the coordinates in test-world/README.md are always right.
        origin = new BlockPos(0, player.blockPosition().getY(), 0);
        for (String c : new String[]{"time set noon", "weather clear", "gamerule send_command_feedback false", "gamerule advance_time false",
                "gamerule advance_weather false", "gamerule spawn_mobs false"}) {
            command(server, c);
        }
        keepRunningWhenFull();
        int y = origin.getY();
        // A stone floor for the whole site, with brick lines between the two rows.
        fill(server, -30, y - 1, -24, 28, y - 1, 4, "smooth_stone");
        fill(server, -30, y - 1, -10, 28, y - 1, -10, "stone_bricks");

        // --- Front row: the generators and their upgrades ------------------------------------------------------
        int rz = -4;
        // 1. A Thermal Generator on its own.
        ThermalGeneratorBlockEntity plain = generator(level, at(-24, 0, rz));
        plain.setItem(ThermalGeneratorBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL, 64));
        label(server, -24, rz, "Thermal Generator", "#FFB347");
        // 2. All three upgrades.
        BlockPos g2 = at(-16, 0, rz);
        ThermalGeneratorBlockEntity upgraded = generator(level, g2);
        upgraded.setItem(ThermalGeneratorBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL, 64));
        attach(level, g2, ModBlocks.WATER_COOLER.get(), Direction.UP);
        attach(level, g2, ModBlocks.SUPER_CHARGER.get(), Direction.WEST);
        attach(level, g2, ModBlocks.HEAT_EXHAUST.get(), Direction.EAST);
        water(level, g2.above(), 8_000);
        label(server, -16, rz, "Water Cooler, Super Charger, Heat Exhaust", "#5DA9FF");
        // 3. Two Water Coolers taking turns: they keep up with their own water.
        BlockPos g3 = at(-7, 0, rz);
        ThermalGeneratorBlockEntity cooled = generator(level, g3);
        cooled.setItem(ThermalGeneratorBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL, 64));
        attach(level, g3, ModBlocks.WATER_COOLER.get(), Direction.WEST);
        attach(level, g3, ModBlocks.WATER_COOLER.get(), Direction.EAST);
        water(level, g3.west(), 4_000);
        water(level, g3.east(), 4_000);
        label(server, -7, rz, "Two Water Coolers take turns", "#5DA9FF");
        // 4. Three Super Chargers and nothing to cool it: it overheats, shuts down and restarts.
        BlockPos g4 = at(2, 0, rz);
        ThermalGeneratorBlockEntity hot = generator(level, g4);
        hot.setItem(ThermalGeneratorBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL, 64));
        attach(level, g4, ModBlocks.SUPER_CHARGER.get(), Direction.UP);
        attach(level, g4, ModBlocks.SUPER_CHARGER.get(), Direction.WEST);
        attach(level, g4, ModBlocks.SUPER_CHARGER.get(), Direction.EAST);
        hot.setHeatMilli(hot.heatMilli() + 900_000);
        label(server, 2, rz, "Overheating: shuts down, cools, restarts", "#E8412C");
        // 5. A Biomass Burner with its upgrades.
        BlockPos b5 = at(11, 0, rz);
        BiomassBurnerBlockEntity burner = burner(level, b5);
        burner.setItem(BiomassBurnerBlockEntity.SLOT_FUEL, new ItemStack(ModItems.BIOMASS_BLOCK.get(), 64));
        attach(level, b5, ModBlocks.WATER_COOLER.get(), Direction.UP);
        attach(level, b5, ModBlocks.SUPER_CHARGER.get(), Direction.WEST);
        attach(level, b5, ModBlocks.HEAT_EXHAUST.get(), Direction.EAST);
        water(level, b5.above(), 8_000);
        label(server, 11, rz, "Biomass Burner with upgrades", "#86B840");
        // 6. Making Biomass: wheat seeds in a Smoker, the Biomass dropping into a chest.
        BlockPos smoker = at(20, 0, rz);
        level.setBlockAndUpdate(smoker.below(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        level.setBlockAndUpdate(smoker.below(2), Blocks.CHEST.defaultBlockState());
        level.setBlockAndUpdate(smoker, Blocks.SMOKER.defaultBlockState().setValue(net.minecraft.world.level.block.AbstractFurnaceBlock.FACING, Direction.SOUTH));
        if (level.getBlockEntity(smoker) instanceof Container c) {
            c.setItem(0, new ItemStack(Items.WHEAT_SEEDS, 64));
            c.setItem(1, new ItemStack(Items.COAL, 16));
        }
        label(server, 20, rz, "Smoker: wheat seeds into Biomass", "#86B840");

        // --- Back row: steam -----------------------------------------------------------------------------------
        int sz = -18;
        // 7. Thermal Generator, Boiler, Steam Turbine.
        BlockPos s7 = at(-20, 0, sz);
        ThermalGeneratorBlockEntity steamGen = generator(level, s7);
        steamGen.setItem(ThermalGeneratorBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL, 64));
        boilerAndTurbine(level, s7.east(), Direction.EAST);
        // Two Water Coolers taking turns, with water to spare for the Boiler, and a Super Charger: coolers cool before
        // Boilers, so without its extra heat the coolers would hold the generator under the boil point.
        attach(level, s7, ModBlocks.SUPER_CHARGER.get(), Direction.NORTH);
        attach(level, s7, ModBlocks.WATER_COOLER.get(), Direction.WEST);
        attach(level, s7, ModBlocks.WATER_COOLER.get(), Direction.UP);
        water(level, s7.west(), 8_000);
        water(level, s7.above(), 8_000);
        label(server, -19.5, sz, "Super Charger, two Water Coolers, Boiler, Steam Turbine", "#DDE1E6", 4.2);
        // 8. A Super-Charged generator driving two Boilers and Turbines, a Heat Exhaust on top.
        BlockPos s8 = at(-4, 0, sz);
        ThermalGeneratorBlockEntity driven = generator(level, s8);
        driven.setItem(ThermalGeneratorBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL, 64));
        attach(level, s8, ModBlocks.SUPER_CHARGER.get(), Direction.NORTH);
        attach(level, s8, ModBlocks.HEAT_EXHAUST.get(), Direction.UP);
        boilerAndTurbine(level, s8.west(), Direction.WEST);
        boilerAndTurbine(level, s8.east(), Direction.EAST);
        label(server, -4, sz, "Super Charger and two Boilers", "#DDE1E6", 4.2);
        // 9. Biomass Burner, Boiler, Steam Turbine.
        BlockPos s9 = at(12, 0, sz);
        BiomassBurnerBlockEntity steamBurner = burner(level, s9);
        steamBurner.setItem(BiomassBurnerBlockEntity.SLOT_FUEL, new ItemStack(ModItems.BIOMASS_BLOCK.get(), 64));
        boilerAndTurbine(level, s9.west(), Direction.WEST);
        label(server, 11.5, sz, "Biomass Burner, Boiler, Steam Turbine", "#DDE1E6", 4.2);

        // Spawn at the front, facing the machines.
        command(server, String.format(Locale.ROOT, "setworldspawn %d %d %d", origin.getX(), y, origin.getZ() + 7));
        command(server, String.format(Locale.ROOT, "tp @p %.1f %d %.1f 180 10", origin.getX() + 0.5, y, origin.getZ() + 7.5));
    }

    /**
     * Nothing in the mod uses FE, so in this world (its own server config) the generators, burner and turbines keep
     * running with full buffers, wasting the FE, instead of pausing: the world stays running for as long as its fuel
     * and water last.
     */
    private static void keepRunningWhenFull() {
        // The world's config is the instance's with three changes, so the instance's must be the defaults.
        for (var value : new net.neoforged.neoforge.common.ModConfigSpec.ConfigValue<?>[]{
                com.jax3.overhaulgenerators.config.TGConfig.COOLER_REGEN_PER_TICK, com.jax3.overhaulgenerators.config.TGConfig.BOILER_ENERGY_PER_TICK,
                com.jax3.overhaulgenerators.config.TGConfig.BASE_ENERGY_PER_TICK, com.jax3.overhaulgenerators.config.TGConfig.BOILER_BOIL_POINT_PERCENT}) {
            if (!value.get().equals(value.getDefault())) {
                OverhaulGenerators.LOGGER.error("Test world: run/config/overhaulgenerators-server.toml isn't the defaults ({} = {}); delete it and rebuild",
                        value.getPath(), value.get());
            }
        }
        // This session runs with them...
        com.jax3.overhaulgenerators.config.TGConfig.override(com.jax3.overhaulgenerators.config.TGConfig.settings().with(x -> {
            x.pauseWhenFull = false;
            return x;
        }));
        var burner = com.jax3.overhaulgenerators.config.TGConfig.burner();
        com.jax3.overhaulgenerators.config.TGConfig.overrideBurner(burner.withBuffer(burner.energyCapacity(), false));
        com.jax3.overhaulgenerators.config.TGConfig.overrideBoiler(com.jax3.overhaulgenerators.config.TGConfig.boiler().withTurbinePause(false));
        // ...and the world keeps them: NeoForge reads a world's serverconfig folder over the instance's config, so a copy
        // of the server config with the three pauseWhenFull lines off goes there. The instance's config isn't touched.
        try {
            java.nio.file.Path config = net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get().resolve("overhaulgenerators-server.toml");
            java.nio.file.Path world = Minecraft.getInstance().getSingleplayerServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
                    .resolve("serverconfig");
            java.nio.file.Files.createDirectories(world);
            String text = java.nio.file.Files.readString(config).replace("pauseWhenFull = true", "pauseWhenFull = false");
            java.nio.file.Files.writeString(world.resolve("overhaulgenerators-server.toml"), text);
        } catch (java.io.IOException e) {
            OverhaulGenerators.LOGGER.error("Test world: could not write the world's server config", e);
        }
    }

    private static BlockPos at(int dx, int dy, int dz) {
        return origin.offset(dx, dy, dz);
    }

    private static void fill(MinecraftServer server, int x1, int y1, int z1, int x2, int y2, int z2, String block) {
        command(server, String.format(Locale.ROOT, "fill %d %d %d %d %d %d minecraft:%s", origin.getX() + x1, y1, origin.getZ() + z1,
                origin.getX() + x2, y2, origin.getZ() + z2, block));
    }

    private static void label(MinecraftServer server, double dx, int dz, String text, String color) {
        label(server, dx, dz, text, color, 2.6);
    }

    private static void label(MinecraftServer server, double dx, int dz, String text, String color, double height) {
        command(server, String.format(Locale.ROOT,
                "summon text_display %.2f %.2f %.2f {billboard:\"center\",text:{text:\"%s\",color:\"%s\"},background:1342177280}",
                origin.getX() + dx + 0.5, origin.getY() + height, origin.getZ() + dz + 0.5, text, color));
    }

    private static ThermalGeneratorBlockEntity generator(ServerLevel level, BlockPos pos) {
        level.setBlockAndUpdate(pos, ModBlocks.THERMAL_GENERATOR.get().defaultBlockState().setValue(ThermalGeneratorBlock.FACING, Direction.SOUTH));
        return (ThermalGeneratorBlockEntity) level.getBlockEntity(pos);
    }

    private static BiomassBurnerBlockEntity burner(ServerLevel level, BlockPos pos) {
        level.setBlockAndUpdate(pos, ModBlocks.BIOMASS_BURNER.get().defaultBlockState().setValue(BiomassBurnerBlock.FACING, Direction.SOUTH));
        return (BiomassBurnerBlockEntity) level.getBlockEntity(pos);
    }

    private static void attach(ServerLevel level, BlockPos generator, Block upgrade, Direction face) {
        BlockState state = upgrade.defaultBlockState().setValue(UpgradeBlock.FACING, face);
        level.setBlockAndUpdate(generator.relative(face), state);
    }

    private static void water(ServerLevel level, BlockPos cooler, int mb) {
        if (level.getBlockEntity(cooler) instanceof WaterCoolerBlockEntity c) c.tank().setAmount(mb);
    }

    /** A full Boiler at {@code pos}, its back to the generator, and a Steam Turbine standing on it. */
    private static void boilerAndTurbine(ServerLevel level, BlockPos pos, Direction away) {
        level.setBlockAndUpdate(pos, ModBlocks.BOILER.get().defaultBlockState().setValue(BoilerBlock.FACING, away));
        ((BoilerBlockEntity) level.getBlockEntity(pos)).water().setAmount(16_000);
        BlockState turbine = ModBlocks.STEAM_TURBINE.get().defaultBlockState().setValue(SteamTurbineBlock.FACING, Direction.SOUTH);
        level.setBlockAndUpdate(pos.above(), turbine);
        level.setBlockAndUpdate(pos.above(2), turbine.setValue(SteamTurbineBlock.HALF, DoubleBlockHalf.UPPER));
    }
}
