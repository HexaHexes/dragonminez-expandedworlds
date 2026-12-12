package org.bitwisemadness.dragonminezexpandedworlds.datagen;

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
 * The new-world villages (issue #18, track 2). First up: vegeta - Sparking's
 * thirty `vegeta_orte` building templates are vendored and joint-injected
 * (one joint per door, in DMZ's-free identities), our streets and centre
 * carry the saiyan palette, and the pools, structure and set are emitted
 * here so the injected set and the pool contents can never drift apart.
 *
 * <p>Doorless outdoor pieces (fountains, training posts, tents) yield no
 * joint and are simply not written - they cannot be houses, and a pool
 * entry pointing at a missing template would fail the gametest. Vegeta is a
 * noise dimension, so unlike the flat worlds it needs no structure-override
 * file.</p>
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

    private static final String STREETS = MOD + ":vegeta/streets";
    private static final String HOUSES = MOD + ":vegeta/houses";

    /** Start-pool candidates among the injected buildings. */
    private static final List<String> BIG_BUILDINGS = List.of(
            "haus_gross_versorgung", "haus_gross_werkstatt",
            "haus_lang_gemeinschaft", "leitstand");

    private final PackOutput output;
    private final PackOutput.PathProvider structures;
    private final PackOutput.PathProvider sets;
    private final PackOutput.PathProvider pools;
    private final List<CompletableFuture<?>> pending = new ArrayList<>();

    public WorldVillages(final PackOutput output) {
        this.output = output;
        this.structures = output.createPathProvider(PackOutput.Target.DATA_PACK,
                "worldgen/structure");
        this.sets = output.createPathProvider(PackOutput.Target.DATA_PACK,
                "worldgen/structure_set");
        this.pools = output.createPathProvider(PackOutput.Target.DATA_PACK,
                "worldgen/template_pool");
    }

    @Override
    public CompletableFuture<?> run(final CachedOutput cache) {
        final List<String> buildings = injectVegetaBuildings(cache);
        writeTemplate(cache, "vegeta/street_straight.nbt",
                VillageTemplates.rusticStreet(VEGETA, STREETS, HOUSES).toTag());
        writeTemplate(cache, "vegeta/street_corner.nbt",
                VillageTemplates.rusticCorner(VEGETA, STREETS, HOUSES).toTag());
        writeTemplate(cache, "vegeta/center.nbt",
                VillageTemplates.rusticCenter(VEGETA, STREETS).toTag());
        vegetaPools(cache, buildings);
        vegetaStructure(cache);
        vegetaSet(cache);
        return CompletableFuture.allOf(this.pending.toArray(new CompletableFuture<?>[0]));
    }

    @Override
    public String getName() {
        return "World villages";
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
                    .filter(file -> file.getFileName().toString().endsWith(".nbt"))
                    .sorted().toList();
            for (final Path file : templates) {
                final String name = file.getFileName().toString()
                        .replace(".nbt", "");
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

    private void vegetaPools(final CachedOutput cache, final List<String> buildings) {
        pool(cache, "vegeta/streets", List.of(
                new Element("vegeta/street_straight", 3),
                new Element("vegeta/street_corner", 2)));
        final List<Element> houseElements = new ArrayList<>();
        for (final String building : buildings) {
            houseElements.add(new Element("vegeta/buildings/" + building, 3));
        }
        pool(cache, "vegeta/houses", houseElements);
        final List<Element> starts = new ArrayList<>();
        starts.add(new Element("vegeta/center", 3));
        for (final String building : buildings) {
            if (BIG_BUILDINGS.stream().anyMatch(building::contains)) {
                starts.add(new Element("vegeta/buildings/" + building, 1));
            }
        }
        pool(cache, "vegeta/start", starts);
    }

    private void vegetaStructure(final CachedOutput cache) {
        final JsonObject structure = new JsonObject();
        structure.addProperty("type", "minecraft:jigsaw");
        structure.addProperty("biomes", "#dmzsparking:vegeta_orte");
        structure.addProperty("max_distance_from_center", 100);
        structure.addProperty("project_start_to_heightmap", "WORLD_SURFACE_WG");
        structure.addProperty("size", 8);
        structure.add("spawn_overrides", new JsonObject());
        final JsonObject startHeight = new JsonObject();
        startHeight.addProperty("absolute", 0);
        structure.add("start_height", startHeight);
        structure.addProperty("start_pool", MOD + ":vegeta/start");
        structure.addProperty("step", "surface_structures");
        structure.addProperty("terrain_adaptation", "beard_thin");
        structure.addProperty("use_expansion_hack", true);
        this.pending.add(DataProvider.saveStable(cache, structure,
                this.structures.json(new ResourceLocation(MOD, "vegeta_village"))));
    }

    private void vegetaSet(final CachedOutput cache) {
        final JsonObject set = new JsonObject();
        final JsonObject placement = new JsonObject();
        placement.addProperty("type", "minecraft:random_spread");
        placement.addProperty("salt", 610331);
        placement.addProperty("separation", 14);
        placement.addProperty("spacing", 40);
        set.add("placement", placement);
        final JsonArray entries = new JsonArray();
        final JsonObject entry = new JsonObject();
        entry.addProperty("structure", MOD + ":vegeta_village");
        entry.addProperty("weight", 1);
        entries.add(entry);
        set.add("structures", entries);
        this.pending.add(DataProvider.saveStable(cache, set,
                this.sets.json(new ResourceLocation(MOD, "vegeta_village"))));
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
