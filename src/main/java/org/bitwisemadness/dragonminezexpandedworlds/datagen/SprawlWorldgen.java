package org.bitwisemadness.dragonminezexpandedworlds.datagen;

//? if forge {

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import org.bitwisemadness.dragonminezexpandedworlds.DragonMineZExpandedWorlds;

/**
 * The JSON half of the overworld sprawl (issue #18): one jigsaw structure
 * per village family and style, a single structure set carrying all ten, and
 * the template pools the generated templates hang from.
 *
 * <p>Biomes come straight from vanilla's {@code has_structure/village_*}
 * families - the habitability table passes every one of them - so the
 * sprawl appears exactly where villages already belong. The modern start
 * pools carry both layout centres, which is where grid versus organic gets
 * decided; the town templates join only the plains starts, because their
 * joints pool into the plains-neutral street ids.</p>
 */
public final class SprawlWorldgen implements DataProvider {

    private static final String MOD = DragonMineZExpandedWorlds.MOD_ID;

    private static final List<String> BIOMES =
            List.of("plains", "desert", "savanna", "snowy", "taiga");

    private final PackOutput.PathProvider structures;
    private final PackOutput.PathProvider sets;
    private final PackOutput.PathProvider pools;

    // saveStable writes on the background executor - run() must return a
    // future that covers every write or the datagen finishes before they
    // land (the symptom: a random subset of files per run).
    private final java.util.List<CompletableFuture<?>> pending = new java.util.ArrayList<>();

    public SprawlWorldgen(final PackOutput output) {
        this.structures = output.createPathProvider(PackOutput.Target.DATA_PACK,
                "worldgen/structure");
        this.sets = output.createPathProvider(PackOutput.Target.DATA_PACK,
                "worldgen/structure_set");
        this.pools = output.createPathProvider(PackOutput.Target.DATA_PACK,
                "worldgen/template_pool");
    }

    @Override
    public CompletableFuture<?> run(final CachedOutput cache) {
        try {
            for (final String biome : BIOMES) {
                final boolean root = "plains".equals(biome);
                final String family = root ? "sprawl" : "sprawl/" + biome;
                writePools(cache, biome, root, family);
                writeStructure(cache, biome, root, family, "rustic");
                writeStructure(cache, biome, root, family, "modern");
            }
            writeSet(cache);
        } catch (final IOException failure) {
            throw new IllegalStateException("cannot write sprawl worldgen", failure);
        }
        return CompletableFuture.allOf(this.pending.toArray(new CompletableFuture<?>[0]));
    }

    @Override
    public String getName() {
        return "Sprawl pools and structures";
    }

    private void writeStructure(final CachedOutput cache, final String biome,
                                final boolean root, final String family,
                                final String style) throws IOException {
        final JsonObject structure = new JsonObject();
        structure.addProperty("type", "minecraft:jigsaw");
        structure.addProperty("biomes", "#minecraft:has_structure/village_" + biome);
        structure.addProperty("max_distance_from_center", 100);
        structure.addProperty("project_start_to_heightmap", "WORLD_SURFACE_WG");
        structure.addProperty("size", 7);
        structure.add("spawn_overrides", new JsonObject());
        final JsonObject startHeight = new JsonObject();
        startHeight.addProperty("absolute", 0);
        structure.add("start_height", startHeight);
        structure.addProperty("start_pool", MOD + ":" + family + "/"
                + ("modern".equals(style) ? "modern/start" : "start"));
        structure.addProperty("step", "surface_structures");
        structure.addProperty("terrain_adaptation", "beard_thin");
        structure.addProperty("use_expansion_hack", true);
        final net.minecraft.resources.ResourceLocation id = new ResourceLocation(MOD,
                "sprawl_" + biome + "_" + style);
        this.pending.add(DataProvider.saveStable(cache, structure, this.structures.json(id)));
    }

    private void writeSet(final CachedOutput cache) throws IOException {
        final JsonObject set = new JsonObject();
        final JsonObject placement = new JsonObject();
        placement.addProperty("type", "minecraft:random_spread");
        placement.addProperty("salt", 991771);
        placement.addProperty("separation", 16);
        placement.addProperty("spacing", 48);
        set.add("placement", placement);
        final JsonArray entries = new JsonArray();
        for (final String biome : BIOMES) {
            for (final String style : List.of("rustic", "modern")) {
                final JsonObject entry = new JsonObject();
                entry.addProperty("structure", MOD + ":sprawl_" + biome + "_" + style);
                entry.addProperty("weight", 1);
                entries.add(entry);
            }
        }
        set.add("structures", entries);
        this.pending.add(DataProvider.saveStable(cache, set,
                this.sets.json(new ResourceLocation(MOD, "sprawl"))));
    }

    private void writePools(final CachedOutput cache, final String biome,
                            final boolean root, final String family)
            throws IOException {
        final String modern = family + "/modern";
        // The rustic start: the plaza, and on plains the two rustic towns.
        if (root) {
            pool(cache, family + "/start", List.of(
                    entry(family + "/center", 3),
                    entry("sprawl/ginger_town", 2),
                    entry("sprawl/aru_village", 1)));
            pool(cache, family + "/streets", List.of(
                    entry("sprawl/street_straight", 3),
                    entry("sprawl/street_corner", 2)));
            pool(cache, family + "/houses", List.of(
                    entry("sprawl/house_oak", 4),
                    entry("sprawl/shop_general", 2),
                    entry("sprawl/shop_food", 1),
                    entry("sprawl/shop_tools", 1),
                    entry("sprawl/shop_clothes", 1),
                    entry("sprawl/shop_library", 1),
                    entry("sprawl/shop_apotheosis", 1)));
            // The modern start: both layout centres and the three cities.
            pool(cache, modern + "/start", List.of(
                    entry(modern + "/grid/center", 2),
                    entry(modern + "/organic/center", 2),
                    entry("sprawl/central_city", 2),
                    entry("sprawl/east_city", 1),
                    entry("sprawl/satan_city", 1)));
            pool(cache, modern + "/grid/streets", List.of(
                    entry(modern + "/grid/street_straight", 3),
                    entry(modern + "/grid/street_corner", 2),
                    entry(modern + "/grid/cross", 1)));
            pool(cache, modern + "/organic/streets", List.of(
                    entry(modern + "/organic/street_straight", 3),
                    entry(modern + "/organic/street_corner", 2),
                    entry(modern + "/organic/dogleg", 2),
                    entry(modern + "/organic/t_junction", 1)));
            pool(cache, modern + "/houses", List.of(
                    entry(modern + "/house", 4),
                    entry(modern + "/store_general", 2),
                    entry(modern + "/store_food", 1),
                    entry(modern + "/store_tools", 1),
                    entry(modern + "/store_clothes", 1),
                    entry(modern + "/store_records", 1),
                    entry(modern + "/store_apotheosis", 1)));
            // The city-only pair of pools: the vendored cities' street
            // copies (VillageTemplates) chain here and hand houses to this
            // pool, so banks and luxury cases stay in cities (issue #18).
            pool(cache, "sprawl/modern/city/streets", List.of(
                    entry("sprawl/modern/city/grid_street_straight", 3),
                    entry("sprawl/modern/city/grid_street_corner", 2),
                    entry("sprawl/modern/city/grid_street_cross", 1)));
            pool(cache, "sprawl/modern/city/houses", List.of(
                    entry("sprawl/modern/house", 4),
                    entry("sprawl/modern/store_general", 2),
                    entry("sprawl/modern/store_food", 1),
                    entry("sprawl/modern/store_tools", 1),
                    entry("sprawl/modern/store_clothes", 1),
                    entry("sprawl/modern/store_records", 1),
                    entry("sprawl/modern/store_luxury", 1),
                    entry("sprawl/modern/store_bank", 1),
                    entry("sprawl/modern/store_apotheosis", 1)));
            return;
        }
        pool(cache, family + "/start", List.of(entry(family + "/center", 1)));
        pool(cache, family + "/streets", List.of(
                entry(family + "/street_straight", 3),
                entry(family + "/street_corner", 2)));
        final List<Element> biomeShops = new ArrayList<>(List.of(
                entry(family + "/shop_general", 2),
                entry(family + "/shop_food", 1),
                entry(family + "/shop_tools", 1),
                entry(family + "/shop_clothes", 1),
                entry(family + "/shop_apotheosis", 1)));
        if ("taiga".equals(biome)) {
            biomeShops.add(entry(family + "/shop_library", 1));
        }
        final List<Element> biomeHouses = new ArrayList<>();
        biomeHouses.add(entry(family + "/house", 4));
        biomeHouses.addAll(biomeShops);
        pool(cache, family + "/houses", biomeHouses);
        pool(cache, modern + "/start", List.of(
                entry(modern + "/grid/center", 1),
                entry(modern + "/organic/center", 1)));
        pool(cache, modern + "/grid/streets", List.of(
                entry(modern + "/grid/street_straight", 3),
                entry(modern + "/grid/street_corner", 2),
                entry(modern + "/grid/cross", 1)));
        pool(cache, modern + "/organic/streets", List.of(
                entry(modern + "/organic/street_straight", 3),
                entry(modern + "/organic/street_corner", 2),
                entry(modern + "/organic/dogleg", 2),
                entry(modern + "/organic/t_junction", 1)));
        pool(cache, modern + "/houses", List.of(
                entry(modern + "/house", 4),
                entry(modern + "/store_general", 2),
                entry(modern + "/store_food", 1),
                entry(modern + "/store_tools", 1),
                entry(modern + "/store_clothes", 1),
                entry(modern + "/store_records", 1),
                entry(modern + "/store_apotheosis", 1)));
    }

    private record Element(String template, int weight) {
    }

    private static Element entry(final String template, final int weight) {
        return new Element(template, weight);
    }

    private void pool(final CachedOutput cache, final String path,
                      final List<Element> elements) throws IOException {
        final JsonObject pool = new JsonObject();
        pool.addProperty("name", MOD + ":" + path);
        pool.addProperty("fallback", "minecraft:empty");
        final JsonArray entries = new JsonArray();
        for (final Element element : elements) {
            final JsonObject row = new JsonObject();
            row.addProperty("weight", element.weight());
            final JsonObject body = new JsonObject();
            body.addProperty("location", MOD + ":" + element.template());
            body.addProperty("processors", "minecraft:empty");
            body.addProperty("projection", "rigid");
            body.addProperty("element_type", "minecraft:single_pool_element");
            row.add("element", body);
            entries.add(row);
        }
        pool.add("elements", entries);
        this.pending.add(DataProvider.saveStable(cache, pool,
                this.pools.json(new ResourceLocation(MOD, path))));
    }
}
//?}
