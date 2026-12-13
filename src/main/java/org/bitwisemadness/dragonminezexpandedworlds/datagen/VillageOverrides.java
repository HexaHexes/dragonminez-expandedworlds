package org.bitwisemadness.dragonminezexpandedworlds.datagen;

//? if forge {

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraftforge.common.data.ExistingFileHelper;
import org.bitwisemadness.dragonminezexpandedworlds.DragonMineZExpandedWorlds;

/**
 * The "existing villages grow" batch (issue #18): same-path overrides for
 * DMZ's two namek villages - bigger, reachable further, eligible across all
 * three namek biomes - plus the namek worlds tag they now read, and the five
 * vanilla house pools gaining our biome-matched pieces.
 *
 * <p>Cross-version: the namek structure overrides are plain jigsaw JSON
 * behind our own optional-entry tag, and their pool overrides reference
 * templates by id only, so both files parse on the 1.21.1 node where DMZ is
 * absent. The vanilla pools are read from the classpath (identical input on
 * every node) and extended rather than transcribed, so a Minecraft bump
 * cannot silently diverge from the shipped vanilla list.</p>
 */
public final class VillageOverrides implements DataProvider {

    private static final String MOD = DragonMineZExpandedWorlds.MOD_ID;

    /** The five vanilla village families and our pieces for each. */
    private static final List<String> VANILLA_FAMILIES =
            List.of("plains", "desert", "savanna", "snowy", "taiga");

    private final PackOutput.PathProvider structures;
    private final PackOutput.PathProvider sets;
    private final PackOutput.PathProvider pools;
    private final PackOutput.PathProvider biomeTags;
    private final ExistingFileHelper files;
    private final List<CompletableFuture<?>> pending = new ArrayList<>();

    public VillageOverrides(final PackOutput output, final ExistingFileHelper files) {
        this.structures = output.createPathProvider(PackOutput.Target.DATA_PACK,
                "worldgen/structure");
        this.sets = output.createPathProvider(PackOutput.Target.DATA_PACK,
                "worldgen/structure_set");
        this.pools = output.createPathProvider(PackOutput.Target.DATA_PACK,
                "worldgen/template_pool");
        this.biomeTags = output.createPathProvider(PackOutput.Target.DATA_PACK,
                "tags/worldgen/biome");
        this.files = files;
    }

    @Override
    public CompletableFuture<?> run(final CachedOutput cache) {
        namekStructures(cache);
        namekPools(cache);
        namekWorldsTag(cache);
        vanillaHousePools(cache);
        vegetaSiteSets(cache);
        vegetaSiteTag(cache);
        demonVillageSet(cache);
        return CompletableFuture.allOf(this.pending.toArray(new CompletableFuture<?>[0]));
    }

    @Override
    public String getName() {
        return "Village overrides";
    }

    /** Both namek villages: size 7 (the codec max), reach 116, our tag. */
    private void namekStructures(final CachedOutput cache) {
        for (final String village : List.of("village_ajissa", "village_sacred")) {
            final JsonObject structure = new JsonObject();
            structure.addProperty("type", "minecraft:jigsaw");
            structure.addProperty("biomes", "#" + MOD + ":namek_worlds");
            structure.addProperty("max_distance_from_center", 116);
            structure.addProperty("project_start_to_heightmap", "WORLD_SURFACE_WG");
            structure.addProperty("size", 7);
            structure.add("spawn_overrides", new JsonObject());
            final JsonObject startHeight = new JsonObject();
            startHeight.addProperty("absolute", 0);
            structure.add("start_height", startHeight);
            structure.addProperty("start_pool", "dragonminez:" + village
                    + "/" + ("village_ajissa".equals(village) ? "ajissa" : "sacred")
                    + "_center");
            structure.addProperty("step", "surface_structures");
            structure.addProperty("terrain_adaptation", "beard_thin");
            structure.addProperty("use_expansion_hack", true);
            this.pending.add(DataProvider.saveStable(cache, structure,
                    this.structures.json(new ResourceLocation("dragonminez", village))));
        }
    }

    /**
     * The two building pools: their three entries as shipped, plus our new
     * house - DMZ's own door identity, so their streets draw it.
     */
    private void namekPools(final CachedOutput cache) {
        namekPool(cache, "village_ajissa", "ajissa_house_2", 4);
        namekPool(cache, "village_sacred", "sacred_house_2", 4);
    }

    private void namekPool(final CachedOutput cache, final String village,
                           final String ourHouse, final int weight) {
        final JsonObject pool = new JsonObject();
        pool.addProperty("name", "dragonminez:" + village + "/buildings");
        pool.addProperty("fallback", "minecraft:empty");
        final JsonArray elements = new JsonArray();
        // DMZ keeps the cc house under the ajissa path and reuses it from
        // the sacred pool too - the template exists only there.
        elements.add(poolElement("dragonminez:village_ajissa/houses/cc_namekian_house", 1));
        final String residence = "village_ajissa".equals(village) ? "ajissa" : "sacred";
        elements.add(poolElement("dragonminez:" + village + "/houses/residence/"
                + residence + "_house_small", 5));
        elements.add(poolElement("dragonminez:" + village + "/houses/residence/"
                + residence + "_house_big", 4));
        elements.add(poolElement(MOD + ":namek/" + ourHouse, weight));
        // The village's trader stalls: Dokuro-ladder goods on DMZ's door
        // identity, drawn by the same streets as every namek house.
        elements.add(poolElement(MOD + ":namek/" + residence + "_trader_food", 2));
        elements.add(poolElement(MOD + ":namek/" + residence + "_trader_clothes", 2));
        pool.add("elements", elements);
        this.pending.add(DataProvider.saveStable(cache, pool,
                this.pools.json(new ResourceLocation("dragonminez",
                        village + "/buildings"))));
    }

    /** All three namek biomes, optional so 1.21.1 loads the tag empty. */
    private void namekWorldsTag(final CachedOutput cache) {
        final JsonObject tag = new JsonObject();
        tag.addProperty("replace", false);
        final JsonArray values = new JsonArray();
        for (final String biome : List.of("ajissa_plains", "sacred_land",
                "namekian_rivers")) {
            final JsonObject entry = new JsonObject();
            entry.addProperty("id", "dragonminez:" + biome);
            entry.addProperty("required", false);
            values.add(entry);
        }
        tag.add("values", values);
        this.pending.add(DataProvider.saveStable(cache, tag,
                this.biomeTags.json(new ResourceLocation(MOD, "namek_worlds"))));
    }

    /**
     * The five vanilla house pools with our biome-matched house and shops
     * appended - the vanilla entries are read from the classpath, never
     * transcribed.
     */
    private void vanillaHousePools(final CachedOutput cache) {
        for (final String family : VANILLA_FAMILIES) {
            final JsonObject pool = readVanillaPool(family);
            final JsonArray elements = pool.getAsJsonArray("elements");
            final String prefix = "plains".equals(family) ? "sprawl" : "sprawl/" + family;
            final String house = "plains".equals(family) ? "sprawl/house_oak"
                    : prefix + "/house";
            elements.add(poolElement(MOD + ":" + house, 3));
            // The essential shops plus clothes and the apotheosis stall; the
            // library only exists where we emit it (plains and taiga).
            for (final String shop : List.of("general", "food", "tools",
                    "clothes", "apotheosis")) {
                elements.add(poolElement(MOD + ":" + prefix + "/shop_" + shop, 1));
            }
            if ("plains".equals(family) || "taiga".equals(family)) {
                elements.add(poolElement(MOD + ":" + prefix + "/shop_library", 1));
            }
            this.pending.add(DataProvider.saveStable(cache, pool,
                    this.pools.json(new ResourceLocation("minecraft",
                            "village/" + family + "/houses"))));
        }
    }

    private JsonObject readVanillaPool(final String family) {
        final ResourceLocation id = new ResourceLocation("minecraft",
                "worldgen/template_pool/village/" + family + "/houses.json");
        try (InputStream in = this.files.getResource(id, PackType.SERVER_DATA)
                .open()) {
            final String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            return JsonParser.parseString(text).getAsJsonObject();
        } catch (final IOException failure) {
            throw new IllegalStateException("cannot read vanilla pool " + family, failure);
        }
    }

    private static JsonObject poolElement(final String location, final int weight) {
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

    /**
     * The six random-spread vegeta sites at three-quarters of their stock
     * spacing (44/14 -> 33/10 and the rest in the same ratio), so the
     * planet's settlements read denser. The three fixed-position sites
     * ({@code feste_lage}) have no spacing to change - fixed is already
     * exactly where they spawn - and stay untouched.
     */
    private void vegetaSiteSets(final CachedOutput cache) {
        final Site[] sites = {
                new Site("vegeta_dorf", 734011, 33, 10),
                new Site("vegeta_weiler", 734012, 19, 6),
                new Site("vegeta_aussenposten", 734013, 22, 7),
                new Site("vegeta_landeplatz", 734014, 27, 9),
                new Site("vegeta_trainingslager", 734015, 30, 9),
                new Site("vegeta_technikweiler", 734020, 42, 15),
        };
        for (final Site site : sites) {
            randomSet(cache, "dmzsparking", site.name(), site.salt(),
                    site.spacing(), site.separation());
        }
    }

    /**
     * The vegeta_orte tag widened by habitability (#18): meadow and river
     * join the six stock biomes, all optional so 1.21.1 loads it empty.
     */
    private void vegetaSiteTag(final CachedOutput cache) {
        final JsonObject tag = new JsonObject();
        tag.addProperty("replace", false);
        final JsonArray values = new JsonArray();
        for (final String biome : List.of("vegeta_steppe", "vegeta_green",
                "vegeta_crags", "vegeta_badlands", "vegeta_ostwald",
                "vegeta_violettwald", "vegeta_meadow", "vegeta_river")) {
            final JsonObject entry = new JsonObject();
            entry.addProperty("id", "dmzsparking:" + biome);
            entry.addProperty("required", false);
            values.add(entry);
        }
        tag.add("values", values);
        this.pending.add(DataProvider.saveStable(cache, tag,
                this.biomeTags.json(new ResourceLocation("dmzsparking", "vegeta_orte"))));
    }

    /** The demon village set, a quarter tighter than stock 24/8. */
    private void demonVillageSet(final CachedOutput cache) {
        randomSet(cache, "dragonminez", "demon_village", 73019284, 18, 6);
    }

    /** A random_spread structure set override keeping the stock salt. */
    private void randomSet(final CachedOutput cache, final String namespace,
                           final String name, final int salt, final int spacing,
                           final int separation) {
        final JsonObject set = new JsonObject();
        final JsonObject placement = new JsonObject();
        placement.addProperty("type", "minecraft:random_spread");
        placement.addProperty("salt", salt);
        placement.addProperty("separation", separation);
        placement.addProperty("spacing", spacing);
        set.add("placement", placement);
        final JsonArray entries = new JsonArray();
        final JsonObject entry = new JsonObject();
        entry.addProperty("structure", namespace + ":" + name);
        entry.addProperty("weight", 1);
        entries.add(entry);
        set.add("structures", entries);
        this.pending.add(DataProvider.saveStable(cache, set,
                this.sets.json(new ResourceLocation(namespace, name))));
    }

    private record Site(String name, int salt, int spacing, int separation) {
    }
}
//?}
