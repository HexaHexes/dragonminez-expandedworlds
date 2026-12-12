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
 * New Namek's island villages (issue #18, track 2): one jigsaw structure
 * whose start pool carries the two island templates, a set to place them in
 * the flat ocean dimension, the start pool itself, and the biome tag that
 * scopes it all.
 *
 * <p>The islands are self-contained land - the structure brings its own
 * terrain - so placement is a plain random spread over the water; the
 * biome tag holds {@code dmzsparking:new_namek} as an optional entry, which
 * resolves on the 1.20.1 node and loads empty where Sparking is absent.
 * Generation itself never runs there: an empty biome set fails the valid-
 * biome check before any pool is touched.</p>
 */
public final class NewNamekIslands implements DataProvider {

    private static final String MOD = DragonMineZExpandedWorlds.MOD_ID;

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
        biomeTag(cache);
        startPool(cache);
        structure(cache);
        set(cache);
        return CompletableFuture.allOf(this.pending.toArray(new CompletableFuture<?>[0]));
    }

    @Override
    public String getName() {
        return "New Namek islands";
    }

    private void biomeTag(final CachedOutput cache) {
        final JsonObject tag = new JsonObject();
        tag.addProperty("replace", false);
        final JsonArray values = new JsonArray();
        final JsonObject entry = new JsonObject();
        entry.addProperty("id", "dmzsparking:new_namek");
        entry.addProperty("required", false);
        values.add(entry);
        tag.add("values", values);
        this.pending.add(DataProvider.saveStable(cache, tag,
                this.biomeTags.json(new ResourceLocation(MOD, "new_namek_worlds"))));
    }

    private void startPool(final CachedOutput cache) {
        final JsonObject pool = new JsonObject();
        pool.addProperty("name", MOD + ":new_namek/start");
        pool.addProperty("fallback", "minecraft:empty");
        final JsonArray elements = new JsonArray();
        elements.add(element(MOD + ":new_namek/ajissa_island", 2));
        elements.add(element(MOD + ":new_namek/sacred_island", 1));
        pool.add("elements", elements);
        this.pending.add(DataProvider.saveStable(cache, pool,
                this.pools.json(new ResourceLocation(MOD, "new_namek/start"))));
    }

    private void structure(final CachedOutput cache) {
        final JsonObject structure = new JsonObject();
        structure.addProperty("type", "minecraft:jigsaw");
        structure.addProperty("biomes", "#" + MOD + ":new_namek_worlds");
        structure.addProperty("max_distance_from_center", 100);
        structure.addProperty("project_start_to_heightmap", "WORLD_SURFACE_WG");
        structure.addProperty("size", 7);
        structure.add("spawn_overrides", new JsonObject());
        final JsonObject startHeight = new JsonObject();
        startHeight.addProperty("absolute", 0);
        structure.add("start_height", startHeight);
        structure.addProperty("start_pool", MOD + ":new_namek/start");
        structure.addProperty("step", "surface_structures");
        structure.addProperty("terrain_adaptation", "beard_thin");
        structure.addProperty("use_expansion_hack", true);
        this.pending.add(DataProvider.saveStable(cache, structure,
                this.structures.json(new ResourceLocation(MOD, "new_namek_islands"))));
    }

    private void set(final CachedOutput cache) {
        final JsonObject set = new JsonObject();
        final JsonObject placement = new JsonObject();
        placement.addProperty("type", "minecraft:random_spread");
        placement.addProperty("salt", 553091);
        placement.addProperty("separation", 16);
        placement.addProperty("spacing", 48);
        set.add("placement", placement);
        final JsonArray entries = new JsonArray();
        final JsonObject entry = new JsonObject();
        entry.addProperty("structure", MOD + ":new_namek_islands");
        entry.addProperty("weight", 1);
        entries.add(entry);
        set.add("structures", entries);
        this.pending.add(DataProvider.saveStable(cache, set,
                this.sets.json(new ResourceLocation(MOD, "new_namek_islands"))));
    }

    private static JsonObject element(final String location, final int weight) {
        final JsonObject row = new JsonObject();
        row.addProperty("weight", weight);
        final JsonObject body = new JsonObject();
        body.addProperty("location", location);
        body.addProperty("processors", "minecraft:empty");
        body.addProperty("projection", "rigid");
        body.addProperty("element_type", "minecraft:single_pool_element");
        row.add("element", body);
        return row;
    }
}
//?}
