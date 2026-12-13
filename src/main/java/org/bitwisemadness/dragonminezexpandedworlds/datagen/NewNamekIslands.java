package org.bitwisemadness.dragonminezexpandedworlds.datagen;

//? if forge {

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import org.bitwisemadness.dragonminezexpandedworlds.DragonMineZExpandedWorlds;

/**
 * New Namek's two island villages (issue #18, rebuilt by #19): one jigsaw
 * structure per island style so each scopes to its own biome - the ajissa
 * island only starts in {@code ajissa_island}, the sacred island only in
 * {@code sacred_island} - plus the start pools, the biome tags and the
 * structure set.
 *
 * <p>#19 alignment: the set carries an exclusion zone against
 * {@code dmzsparking:new_namek_dorf} so our islands can never overlap their
 * village island (their dorf is fixed at chunk (0,-1), radius ~200 blocks;
 * a 14-chunk square covers it). That reference is a holder, resolved
 * eagerly - so this set file is written only by the forge datagen and
 * excluded from the non-forge builds, like the dimension overrides.</p>
 *
 * <p>The islands are self-contained land - the structure brings its own
 * terrain - so placement is a plain random spread over the water; the biome
 * tags hold our two biomes as optional entries, which resolve on the 1.20.1
 * node and load empty where the biomes are absent (they are forge-only
 * files). Generation itself never runs there: an empty biome set fails the
 * valid-biome check before any pool is touched.</p>
 */
public final class NewNamekIslands implements DataProvider {

    private static final String MOD = DragonMineZExpandedWorlds.MOD_ID;

    /** Their fixed dorf island, in chunks;14 covers its ~200-block radius. */
    private static final String DORF_SET = "dmzsparking:new_namek_dorf";

    private final PackOutput.PathProvider structures;
    private final PackOutput.PathProvider sets;
    private final PackOutput.PathProvider pools;
    private final PackOutput.PathProvider biomeTags;
    private final List<CompletableFuture<?>> pending = new ArrayList<>();

    public NewNamekIslands(final PackOutput output) {
        this.structures = output.createPathProvider(PackOutput.Target.DATA_PACK,
                "worldgen/structure");
        this.sets = output.createPathProvider(PackOutput.Target.DATA_PACK,
                "worldgen/structure_set");
        this.pools = output.createPathProvider(PackOutput.Target.DATA_PACK,
                "worldgen/template_pool");
        this.biomeTags = output.createPathProvider(PackOutput.Target.DATA_PACK,
                "tags/worldgen/biome");
    }

    @Override
    public CompletableFuture<?> run(final CachedOutput cache) {
        biomeTag(cache, "new_namek_ajissa", MOD + ":ajissa_island");
        biomeTag(cache, "new_namek_sacred", MOD + ":sacred_island");
        startPool(cache, "new_namek/ajissa_start", "new_namek/ajissa_island");
        startPool(cache, "new_namek/sacred_start", "new_namek/sacred_island");
        structure(cache, "new_namek_ajissa_island", "#" + MOD + ":new_namek_ajissa",
                "new_namek/ajissa_start");
        structure(cache, "new_namek_sacred_island", "#" + MOD + ":new_namek_sacred",
                "new_namek/sacred_start");
        set(cache);
        return CompletableFuture.allOf(this.pending.toArray(new CompletableFuture<?>[0]));
    }

    @Override
    public String getName() {
        return "New Namek islands";
    }

    private void biomeTag(final CachedOutput cache, final String path,
                          final String biome) {
        final JsonObject tag = new JsonObject();
        tag.addProperty("replace", false);
        final JsonObject entry = new JsonObject();
        entry.addProperty("id", biome);
        entry.addProperty("required", false);
        final JsonArray values = new JsonArray();
        values.add(entry);
        tag.add("values", values);
        this.pending.add(DataProvider.saveStable(cache, tag,
                this.biomeTags.json(new ResourceLocation(MOD, path))));
    }

    private void startPool(final CachedOutput cache, final String path,
                           final String template) {
        final JsonObject pool = new JsonObject();
        pool.addProperty("name", MOD + ":" + path);
        pool.addProperty("fallback", "minecraft:empty");
        final JsonArray elements = new JsonArray();
        elements.add(element(template, 1));
        pool.add("elements", elements);
        this.pending.add(DataProvider.saveStable(cache, pool,
                this.pools.json(new ResourceLocation(MOD, path))));
    }

    private void structure(final CachedOutput cache, final String id,
                           final String biomes, final String startPool) {
        final JsonObject structure = new JsonObject();
        structure.addProperty("type", "minecraft:jigsaw");
        structure.addProperty("biomes", biomes);
        structure.addProperty("max_distance_from_center", 100);
        structure.addProperty("project_start_to_heightmap", "WORLD_SURFACE_WG");
        structure.addProperty("size", 7);
        structure.add("spawn_overrides", new JsonObject());
        final JsonObject startHeight = new JsonObject();
        startHeight.addProperty("absolute", 0);
        structure.add("start_height", startHeight);
        structure.addProperty("start_pool", MOD + ":" + startPool);
        structure.addProperty("step", "surface_structures");
        structure.addProperty("terrain_adaptation", "beard_thin");
        structure.addProperty("use_expansion_hack", true);
        this.pending.add(DataProvider.saveStable(cache, structure,
                this.structures.json(new ResourceLocation(MOD, id))));
    }

    private void set(final CachedOutput cache) {
        final JsonObject set = new JsonObject();
        final JsonObject placement = new JsonObject();
        placement.addProperty("type", "minecraft:random_spread");
        placement.addProperty("salt", 553091);
        placement.addProperty("separation", 16);
        placement.addProperty("spacing", 48);
        // Never overlap their village island (issue #19): the dorf is
        // fixed at chunk (0,-1) and a 14-chunk square covers its island;
        // the holder resolves eagerly, so this file is forge-only.
        final JsonObject exclusion = new JsonObject();
        exclusion.addProperty("other_set", DORF_SET);
        exclusion.addProperty("chunk_count", 14);
        placement.add("exclusion_zone", exclusion);
        set.add("placement", placement);
        final JsonArray entries = new JsonArray();
        entries.add(entry(MOD + ":new_namek_ajissa_island", 2));
        entries.add(entry(MOD + ":new_namek_sacred_island", 1));
        set.add("structures", entries);
        this.pending.add(DataProvider.saveStable(cache, set,
                this.sets.json(new ResourceLocation(MOD, "new_namek_islands"))));
    }

    private static JsonObject element(final String template, final int weight) {
        final JsonObject row = new JsonObject();
        row.addProperty("weight", weight);
        final JsonObject body = new JsonObject();
        body.addProperty("location", MOD + ":" + template);
        body.addProperty("processors", "minecraft:empty");
        body.addProperty("projection", "rigid");
        body.addProperty("element_type", "minecraft:single_pool_element");
        row.add("element", body);
        return row;
    }

    private static JsonObject entry(final String structure, final int weight) {
        final JsonObject row = new JsonObject();
        row.addProperty("structure", structure);
        row.addProperty("weight", weight);
        return row;
    }
}
//?}
