package com.jax3.overhaulgenerators.fuel;

import com.jax3.overhaulgenerators.OverhaulGenerators;
import com.jax3.overhaulgenerators.network.FuelOverridesPayload;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * The fuel overrides from every datapack's {@code thermal_generator_fuels} folder, reloaded with {@code /reload}. The
 * server keeps one copy and sends it to each client (for the window and JEI), which keeps another, so a dedicated
 * server's datapacks show correctly on the clients.
 */
public final class FuelOverrides {
    public static final String FOLDER = "thermal_generator_fuels";
    private static final FuelOverrides SERVER = new FuelOverrides();
    private static final FuelOverrides CLIENT = new FuelOverrides();

    private volatile List<FuelEntry> entries = List.of();
    private volatile Map<Item, FuelEntry> byItem = Map.of();
    private volatile List<FuelEntry> byTag = List.of();

    public static FuelOverrides server() {
        return SERVER;
    }

    public static FuelOverrides client() {
        return CLIENT;
    }

    /** The copy for this side of the game. */
    public static FuelOverrides of(Level level) {
        return level.isClientSide() ? CLIENT : SERVER;
    }

    /** Every entry, in the order they apply (what the server sends to clients). */
    public List<FuelEntry> entries() {
        return entries;
    }

    /** Replaces the entries. Item entries whose item isn't in the game (another mod's, not installed) are skipped. */
    public void set(List<FuelEntry> newEntries) {
        Map<Item, FuelEntry> items = new IdentityHashMap<>();
        Map<TagKey<Item>, FuelEntry> tags = new LinkedHashMap<>();
        for (FuelEntry entry : newEntries) {
            if (entry.item().isPresent()) {
                Identifier id = entry.item().get();
                BuiltInRegistries.ITEM.getOptional(id).ifPresentOrElse(item -> items.put(item, entry),
                        () -> OverhaulGenerators.LOGGER.debug("Fuel override for {} skipped: no such item", id));
            } else {
                // A later entry for the same tag replaces the earlier one but keeps its place.
                tags.put(entry.tag().orElseThrow(), entry);
            }
        }
        this.entries = List.copyOf(newEntries);
        this.byItem = items;
        this.byTag = List.copyOf(tags.values());
    }

    /** The override for this stack: an entry for its item first, else the first entry for one of its tags, else null. */
    public @Nullable FuelEntry find(ItemStack stack) {
        if (stack.isEmpty()) return null;
        FuelEntry entry = byItem.get(stack.getItem());
        if (entry != null) return entry;
        for (FuelEntry tagEntry : byTag) {
            if (stack.is(tagEntry.tag().orElseThrow())) return tagEntry;
        }
        return null;
    }

    /** Every item named by an item entry that is in the game (JEI lists them even if they're not furnace fuel). */
    public List<Item> items() {
        return new ArrayList<>(byItem.keySet());
    }

    // --- Loading and syncing -------------------------------------------------------------------------------------

    public static void onAddReloadListeners(AddServerReloadListenersEvent event) {
        event.addListener(OverhaulGenerators.id("fuel_overrides"), new Loader());
    }

    public static void onDatapackSync(OnDatapackSyncEvent event) {
        FuelOverridesPayload payload = new FuelOverridesPayload(SERVER.entries());
        event.getRelevantPlayers().forEach(player -> PacketDistributor.sendToPlayer(player, payload));
    }

    /** Reads every {@code thermal_generator_fuels/*.json}; the files apply in id order. */
    private static final class Loader extends SimpleJsonResourceReloadListener<FuelFile> {
        Loader() {
            super(FuelFile.CODEC, FileToIdConverter.json(FOLDER));
        }

        @Override
        protected void apply(Map<Identifier, FuelFile> files, ResourceManager manager, ProfilerFiller profiler) {
            List<FuelEntry> all = new ArrayList<>();
            files.entrySet().stream().sorted(Map.Entry.comparingByKey(Comparator.comparing(Identifier::toString)))
                    .forEach(file -> all.addAll(file.getValue().values()));
            SERVER.set(all);
            OverhaulGenerators.LOGGER.info("Loaded {} Thermal Generator fuel overrides from {} files", all.size(), files.size());
        }
    }
}
