package org.bitwisemadness.dragonminezexpandedworlds.datagen;

//? if forge {

import com.google.common.hash.Hashing;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import org.bitwisemadness.dragonminezexpandedworlds.DragonMineZExpandedWorlds;

/**
 * The new-world villages (issue #18, track 2), one provider owning every
 * pool, structure and set so they can never drift apart:
 *
 * <ul>
 *   <li><b>vegeta</b> - Sparking's thirty {@code vegeta_orte} building
 *   templates vendored and joint-injected (one joint per door, in DMZ's-free
 *   identities), our streets and centre carrying the saiyan palette;</li>
 *   <li><b>new vegeta</b> - the clean-white city language in the modern grid
 *   family: smooth quartz streets, diorite walks, quartz walls;</li>
 *   <li><b>yardrat</b> - quartz towers, purpur plazas and deepslate paths in
 *   the rustic family, coexisting with the code {@code YardratPlan};</li>
 *   <li><b>demon realm</b> - an adobe and makai village whose streets draw
 *   DMZ's own {@code demon_village} house pieces <i>in place</i>: their
 *   jigsaw name is {@code dragonminez:building_entrance}, so our streets
 *   target that identity and their joints (pool {@code minecraft:empty},
 *   which vanilla ships) terminate instead of expanding.</li>
 * </ul>
 *
 * <p>Doorless outdoor pieces (fountains, training posts, tents) yield no
 * joint and are simply not written - they cannot be houses, and a pool
 * entry pointing at a missing template would fail the gametest. The flat
 * worlds (new vegeta, yardrat) carry their dimension allowlists in
 * forge-only overrides written by {@link FlatDimensionOverrides}; vegeta is
 * a noise dimension and needs none.</p>
 */
public final class WorldVillages implements DataProvider {

    private static final String MOD = DragonMineZExpandedWorlds.MOD_ID;

    /** Saiyan-world materials: the sandstone and smooth stone their own
     * buildings use. */
    private static final VillageTemplates.Rustic VEGETA = new VillageTemplates.Rustic(
            "minecraft:smooth_stone", "minecraft:sandstone",
            "minecraft:sandstone_slab", "minecraft:smooth_stone",
            "minecraft:sandstone", "minecraft:cut_sandstone",
            "minecraft:glass_pane");

    /** New Planet Vegeta: the code city's clean-white language - smooth
     * quartz underfoot, polished diorite walks, quartz walls, and andesite
     * ringing the fountain. */
    private static final VillageTemplates.Modern NEW_VEGETA = new VillageTemplates.Modern(
            "minecraft:smooth_quartz_block", "minecraft:polished_diorite",
            "minecraft:quartz_block", "minecraft:glass_pane",
            "minecraft:polished_andesite");

    /** Yardrat: quartz towers with purpur roofs over deepslate paths, leaf
     * verges and blue glass - the YardratPlan tube-and-tower language. */
    private static final VillageTemplates.Rustic YARDRAT = new VillageTemplates.Rustic(
            "minecraft:polished_deepslate", "minecraft:quartz_block",
            "minecraft:purpur_block", "minecraft:polished_deepslate",
            "minecraft:oak_leaves", "minecraft:purpur_block",
            "minecraft:light_blue_stained_glass_pane");

    /** The demon realm: adobe walls over makai ground, ochre-lit interiors
     * behind orange glass - the palette of DMZ's own demon village. */
    private static final VillageTemplates.Rustic DEMON = new VillageTemplates.Rustic(
            "dragonminez:adobe", "dragonminez:adobe_bricks",
            "dragonminez:adobe_slab", "dragonminez:makai_stone",
            "dragonminez:makai_grass_block", "dragonminez:adobe_bricks",
            "minecraft:orange_stained_glass_pane");

    private static final String STREETS = MOD + ":vegeta/streets";
    private static final String HOUSES = MOD + ":vegeta/houses";

    /** The three essential shops every world's house pool grows (issue #18). */
    private static final List<ShopTraders.ShopType> WORLD_SHOPS = List.of(
            ShopTraders.ShopType.GENERAL, ShopTraders.ShopType.FOOD,
            ShopTraders.ShopType.TOOLS);

    private static String typeName(final ShopTraders.ShopType type) {
        return type.name().toLowerCase(java.util.Locale.ROOT);
    }
    /** Start-pool candidates among the injected buildings. */
    private static final List<String> BIG_BUILDINGS = List.of(
            "haus_gross_versorgung", "haus_gross_werkstatt",
            "haus_lang_gemeinschaft", "leitstand");

    /** DMZ's demon houses, referenced in place - never copied. */
    private static final List<Element> DEMON_HOUSES = List.of(
            new Element("dragonminez:demon_village/house_big", 2),
            new Element("dragonminez:demon_village/house_small", 2));

    private final PackOutput output;
    private final PackOutput.PathProvider structures;
    private final PackOutput.PathProvider sets;
    private final PackOutput.PathProvider pools;
    private final PackOutput.PathProvider biomeTags;
    private final List<CompletableFuture<?>> pending = new ArrayList<>();

    public WorldVillages(final PackOutput output) {
        this.output = output;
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
        vegeta(cache);
        newVegeta(cache);
        yardrat(cache);
        demon(cache);
        return CompletableFuture.allOf(this.pending.toArray(new CompletableFuture<?>[0]));
    }

    @Override
    public String getName() {
        return "World villages";
    }

    // ---- Vegeta: Sparking's buildings, jointed in place ------------------

    private void vegeta(final CachedOutput cache) {
        final List<String> buildings = injectVegetaBuildings(cache);
        writeTemplate(cache, "vegeta/street_straight.nbt",
                VillageTemplates.rusticStreet(VEGETA, STREETS, HOUSES,
                        VillageTemplates.ID_HOUSE).toTag());
        writeTemplate(cache, "vegeta/street_corner.nbt",
                VillageTemplates.rusticCorner(VEGETA, STREETS, HOUSES,
                        VillageTemplates.ID_HOUSE).toTag());
        writeTemplate(cache, "vegeta/center.nbt",
                VillageTemplates.rusticCenter(VEGETA, STREETS).toTag());
        for (final ShopTraders.ShopType type : WORLD_SHOPS) {
            writeTemplate(cache, "vegeta/shop_" + typeName(type) + ".nbt",
                    VillageTemplates.rusticShop(VEGETA, VillageTemplates.ID_HOUSE, type,
                            ShopTraders.CHAIN_POL, "vegeta").toTag());
        }
        final List<Element> streets = List.of(
                new Element("vegeta/street_straight", 3),
                new Element("vegeta/street_corner", 2));
        final List<Element> houses = new ArrayList<>();
        for (final String building : buildings) {
            houses.add(new Element("vegeta/buildings/" + building, 3));
        }
        for (final ShopTraders.ShopType type : WORLD_SHOPS) {
            houses.add(new Element("vegeta/shop_" + typeName(type), 1));
        }
        final List<Element> starts = new ArrayList<>();
        starts.add(new Element("vegeta/center", 3));
        for (final String building : buildings) {
            if (BIG_BUILDINGS.stream().anyMatch(building::contains)) {
                starts.add(new Element("vegeta/buildings/" + building, 1));
            }
        }
        village(cache, "vegeta_village", "vegeta", "#dmzsparking:vegeta_orte",
                610331, 40, 14, starts, streets, houses);
    }

    /**
     * Joints every vendored vegeta building that has a door. The joint
     * carries both roles: as a child its name is the house identity our
     * streets target, as a parent its target and pool grow more streets.
     */
    private List<String> injectVegetaBuildings(final CachedOutput cache) {
        final Path root = VillageTemplates.locateVendorRoot().resolve("vegeta_orte");
        if (!Files.isDirectory(root)) {
            throw new IllegalStateException("vendored vegeta pieces missing: " + root);
        }
        final List<String> written = new ArrayList<>();
        try (Stream<Path> files = Files.list(root)) {
            final List<Path> templates = files
                    .filter(file -> {
                        final Path fileName = file.getFileName();
                        return fileName != null && fileName.toString().endsWith(".nbt");
                    })
                    .sorted().toList();
            for (final Path file : templates) {
                final Path fileName = file.getFileName();
                if (fileName == null) {
                    continue;
                }
                final String name = fileName.toString().replace(".nbt", "");
                try (InputStream in = Files.newInputStream(file)) {
                    final CompoundTag template = NbtIo.readCompressed(in);
                    final int joints = VillageTemplates.injectDoorJoints(
                            template, STREETS, VillageTemplates.ID_HOUSE, true);
                    if (joints < 1) {
                        continue;
                    }
                    writeTemplate(cache, "vegeta/buildings/" + name + ".nbt", template);
                    written.add(name);
                }
            }
        } catch (final IOException failure) {
            throw new IllegalStateException("cannot joint vegeta buildings", failure);
        }
        if (written.isEmpty()) {
            throw new IllegalStateException("no vendored vegeta piece yielded a joint");
        }
        return written;
    }

    // ---- New vegeta: our own clean-white city blocks ---------------------

    private void newVegeta(final CachedOutput cache) {
        final String streets = MOD + ":new_vegeta/streets";
        final String houses = MOD + ":new_vegeta/houses";
        writeTemplate(cache, "new_vegeta/street_straight.nbt",
                VillageTemplates.modernStreet(NEW_VEGETA, streets, houses).toTag());
        writeTemplate(cache, "new_vegeta/street_corner.nbt",
                VillageTemplates.modernCorner(NEW_VEGETA, streets, houses).toTag());
        writeTemplate(cache, "new_vegeta/cross.nbt",
                VillageTemplates.modernCross(NEW_VEGETA, streets, houses).toTag());
        writeTemplate(cache, "new_vegeta/center.nbt",
                VillageTemplates.modernCenter(NEW_VEGETA, streets).toTag());
        writeTemplate(cache, "new_vegeta/house.nbt",
                VillageTemplates.modernHouse(NEW_VEGETA).toTag());
        for (final ShopTraders.ShopType type : WORLD_SHOPS) {
            writeTemplate(cache, "new_vegeta/store_" + typeName(type) + ".nbt",
                    VillageTemplates.modernStore(NEW_VEGETA, type,
                            ShopTraders.CHAIN_POL, "new_vegeta").toTag());
        }
        biomeTag(cache, "new_vegeta_worlds", "dmzsparking:new_planet_vegeta");
        final List<Element> storeElements = new ArrayList<>();
        storeElements.add(new Element("new_vegeta/house", 3));
        for (final ShopTraders.ShopType type : WORLD_SHOPS) {
            storeElements.add(new Element("new_vegeta/store_" + typeName(type), 1));
        }
        village(cache, "new_vegeta_village", "new_vegeta",
                "#" + MOD + ":new_vegeta_worlds", 730117, 40, 14,
                List.of(new Element("new_vegeta/center", 3)),
                List.of(new Element("new_vegeta/street_straight", 3),
                        new Element("new_vegeta/street_corner", 2),
                        new Element("new_vegeta/cross", 1)),
                storeElements);
    }

    // ---- Yardrat: quartz and purpur halls --------------------------------

    private void yardrat(final CachedOutput cache) {
        final String streets = MOD + ":yardrat/streets";
        final String houses = MOD + ":yardrat/houses";
        writeTemplate(cache, "yardrat/street_straight.nbt",
                VillageTemplates.rusticStreet(YARDRAT, streets, houses,
                        VillageTemplates.ID_HOUSE).toTag());
        writeTemplate(cache, "yardrat/street_corner.nbt",
                VillageTemplates.rusticCorner(YARDRAT, streets, houses,
                        VillageTemplates.ID_HOUSE).toTag());
        writeTemplate(cache, "yardrat/center.nbt",
                VillageTemplates.rusticCenter(YARDRAT, streets).toTag());
        writeTemplate(cache, "yardrat/house.nbt",
                VillageTemplates.rusticHouse(YARDRAT, VillageTemplates.ID_HOUSE).toTag());
        for (final ShopTraders.ShopType type : WORLD_SHOPS) {
            writeTemplate(cache, "yardrat/shop_" + typeName(type) + ".nbt",
                    VillageTemplates.rusticShop(YARDRAT, VillageTemplates.ID_HOUSE, type,
                            ShopTraders.CHAIN_ZENI, "yardrat").toTag());
        }
        biomeTag(cache, "yardrat_worlds", "dmzsparking:yardrat");
        final List<Element> yardratHouses = new ArrayList<>();
        yardratHouses.add(new Element("yardrat/house", 3));
        for (final ShopTraders.ShopType type : WORLD_SHOPS) {
            yardratHouses.add(new Element("yardrat/shop_" + typeName(type), 1));
        }
        village(cache, "yardrat_village", "yardrat",
                "#" + MOD + ":yardrat_worlds", 845209, 40, 14,
                List.of(new Element("yardrat/center", 3),
                        new Element("yardrat/house", 1)),
                List.of(new Element("yardrat/street_straight", 3),
                        new Element("yardrat/street_corner", 2)),
                yardratHouses);
    }

    // ---- Demon realm: our streets drawing DMZ's houses in place ----------

    private void demon(final CachedOutput cache) {
        final String streets = MOD + ":demon/streets";
        final String houses = MOD + ":demon/houses";
        // DMZ's door identity, so the same streets draw both our adobe
        // houses and their vendored-in-place demon houses.
        writeTemplate(cache, "demon/street_straight.nbt",
                VillageTemplates.rusticStreet(DEMON, streets, houses,
                        VillageTemplates.ID_HOUSE_DMZ).toTag());
        writeTemplate(cache, "demon/street_corner.nbt",
                VillageTemplates.rusticCorner(DEMON, streets, houses,
                        VillageTemplates.ID_HOUSE_DMZ).toTag());
        writeTemplate(cache, "demon/center.nbt",
                VillageTemplates.rusticCenter(DEMON, streets).toTag());
        writeTemplate(cache, "demon/house.nbt",
                VillageTemplates.rusticHouse(DEMON, VillageTemplates.ID_HOUSE_DMZ).toTag());
        for (final ShopTraders.ShopType type : WORLD_SHOPS) {
            writeTemplate(cache, "demon/shop_" + typeName(type) + ".nbt",
                    VillageTemplates.rusticShop(DEMON, VillageTemplates.ID_HOUSE_DMZ, type,
                            ShopTraders.CHAIN_DOKURO, "demon").toTag());
        }
        biomeTag(cache, "demon_worlds", "dragonminez:first_demon_world",
                "dragonminez:second_demon_world", "dragonminez:third_demon_world");
        final List<Element> houseElements = new ArrayList<>();
        houseElements.add(new Element("demon/house", 3));
        houseElements.addAll(DEMON_HOUSES);
        for (final ShopTraders.ShopType type : WORLD_SHOPS) {
            houseElements.add(new Element("demon/shop_" + typeName(type), 1));
        }
        village(cache, "demon_realm_village", "demon",
                "#" + MOD + ":demon_worlds", 917353, 40, 14,
                List.of(new Element("demon/center", 3),
                        new Element("dragonminez:demon_village/house_big", 1)),
                List.of(new Element("demon/street_straight", 3),
                        new Element("demon/street_corner", 2)),
                houseElements);
    }

    // ---- Shared emission: pools, structure, set, tags ---------------------

    /**
     * Emits one world's three pools, its jigsaw structure and its structure
     * set together - a pool can never reference a template the writer
     * skipped, because both come from this one call.
     */
    private void village(final CachedOutput cache, final String structureId,
                         final String poolRoot, final String biomes, final int salt,
                         final int spacing, final int separation,
                         final List<Element> start, final List<Element> streets,
                         final List<Element> houses) {
        pool(cache, poolRoot + "/streets", streets);
        pool(cache, poolRoot + "/houses", houses);
        pool(cache, poolRoot + "/start", start);
        structure(cache, structureId, biomes, poolRoot + "/start");
        set(cache, structureId, salt, spacing, separation);
    }

    private void structure(final CachedOutput cache, final String structureId,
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
                this.structures.json(new ResourceLocation(MOD, structureId))));
    }

    private void set(final CachedOutput cache, final String structureId,
                     final int salt, final int spacing, final int separation) {
        final JsonObject set = new JsonObject();
        final JsonObject placement = new JsonObject();
        placement.addProperty("type", "minecraft:random_spread");
        placement.addProperty("salt", salt);
        placement.addProperty("separation", separation);
        placement.addProperty("spacing", spacing);
        set.add("placement", placement);
        final JsonArray entries = new JsonArray();
        final JsonObject entry = new JsonObject();
        entry.addProperty("structure", MOD + ":" + structureId);
        entry.addProperty("weight", 1);
        entries.add(entry);
        set.add("structures", entries);
        this.pending.add(DataProvider.saveStable(cache, set,
                this.sets.json(new ResourceLocation(MOD, structureId))));
    }

    /** A biome tag whose entries are all optional - the missing-mod safety
     * that keeps the structure parseable where the dependency is absent. */
    private void biomeTag(final CachedOutput cache, final String path,
                          final String... ids) {
        final JsonObject tag = new JsonObject();
        tag.addProperty("replace", false);
        final JsonArray values = new JsonArray();
        for (final String id : ids) {
            final JsonObject entry = new JsonObject();
            entry.addProperty("id", id);
            entry.addProperty("required", false);
            values.add(entry);
        }
        tag.add("values", values);
        this.pending.add(DataProvider.saveStable(cache, tag,
                this.biomeTags.json(new ResourceLocation(MOD, path))));
    }

    private record Element(String template, int weight) {
    }

    private void pool(final CachedOutput cache, final String path,
                      final List<Element> elements) {
        final JsonObject pool = new JsonObject();
        pool.addProperty("name", MOD + ":" + path);
        pool.addProperty("fallback", "minecraft:empty");
        final JsonArray entries = new JsonArray();
        for (final Element element : elements) {
            final JsonObject row = new JsonObject();
            row.addProperty("weight", element.weight());
            final JsonObject body = new JsonObject();
            // Dependency pieces are addressed by their own id - referenced
            // in place, never copied into our namespace.
            final String location = element.template().contains(":")
                    ? element.template() : MOD + ":" + element.template();
            body.addProperty("location", location);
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

    private void writeTemplate(final CachedOutput cache, final String relative,
                               final CompoundTag tag) {
        try {
            final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (OutputStream out = bytes) {
                NbtIo.writeCompressed(tag, out);
            }
            final byte[] content = bytes.toByteArray();
            final Path target = this.output.getOutputFolder().resolve(
                    "data/" + DragonMineZExpandedWorlds.MOD_ID + "/structures/"
                            + relative);
            cache.writeIfNeeded(target, content,
                    Hashing.sha1().hashBytes(content));
        } catch (final IOException failure) {
            throw new IllegalStateException("cannot write " + relative, failure);
        }
    }
}
//?}
