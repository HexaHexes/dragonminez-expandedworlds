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
 * The two island biomes of new namek (issue #19): {@code ajissa_island}
 * and {@code sacred_island}, the biome half of the generator rebuild.
 *
 * <p>These files are forge-only by construction and registered behind
 * {@link DatagenSupport}: every feature they list resolves eagerly - the
 * land feature is Sparking's {@code dmzsparking:new_namek_land} and the
 * trees and ores are DragonMine Z's placed features - so on a node without
 * those mods the biome registry would fail to parse. Datagen on the forge
 * node writes them once and the committed copies ship everywhere; the
 * non-forge builds exclude them from the jar (see build.neoforge.gradle
 * and build.fabric.gradle).</p>
 *
 * <p>The load-bearing entry is step 0: {@code new_namek_land} is a pure
 * X/Z function of the world, but it only <b>runs</b> where the biome lists
 * it - omit it from these biomes and their island cells become bare noise
 * floor with the village island truncated at every biome border. Step 6
 * carries DragonMine Z's namek ores (including kikono and gete debris,
 * which #20 moves to new namek anyway), step 9 the biome's own trees.
 * Everything else copies Sparking's {@code new_namek} biome so the whole
 * dimension reads as one place: same fog, sky and water, same sea life.</p>
 */
public final class NamekIslandBiomes implements DataProvider {

    private static final String MOD = DragonMineZExpandedWorlds.MOD_ID;

    /** DragonMine Z's namek ore set, as placed features. */
    private static final List<String> NAMEK_ORES = List.of(
            "dragonminez:namek_coal_ore_placed",
            "dragonminez:namek_copper_ore_placed",
            "dragonminez:namek_iron_ore_placed",
            "dragonminez:namek_gold_ore_placed",
            "dragonminez:namek_redstone_ore_placed",
            "dragonminez:namek_emerald_ore_placed",
            "dragonminez:namek_lapis_ore_placed",
            "dragonminez:namek_diamond_ore_placed",
            "dragonminez:namek_kikono_ore_placed",
            "dragonminez:namek_gete_debris_large_placed",
            "dragonminez:namek_gete_debris_small_placed");

    private final PackOutput.PathProvider biomes;
    private final List<CompletableFuture<?>> pending = new ArrayList<>();

    public NamekIslandBiomes(final PackOutput output) {
        this.biomes = output.createPathProvider(PackOutput.Target.DATA_PACK,
                "worldgen/biome");
    }

    @Override
    public CompletableFuture<?> run(final CachedOutput cache) {
        this.pending.add(DataProvider.saveStable(cache, biome("ajissa",
                        List.of("dragonminez:namek_patch_grass_placed",
                                "dragonminez:namek_plains_flowers_placed",
                                "dragonminez:namek_ajissa_tree_placed")),
                this.biomes.json(new ResourceLocation(MOD, "ajissa_island"))));
        this.pending.add(DataProvider.saveStable(cache, biome("sacred",
                        List.of("dragonminez:namek_patch_sacred_grass_placed",
                                "dragonminez:namek_sacred_flowers_placed",
                                "dragonminez:namek_sacred_tree_placed")),
                this.biomes.json(new ResourceLocation(MOD, "sacred_island"))));
        return CompletableFuture.allOf(this.pending.toArray(new CompletableFuture<?>[0]));
    }

    @Override
    public String getName() {
        return "New Namek island biomes";
    }

    /**
     * One island biome: Sparking's new_namek envelope (same colours and sea
     * life, so the dimension reads as one place) with the land feature at
     * step 0, the namek ores at step 6 and this island's vegetation at
     * step 9 (the Decoration ordinals of 1.20.1).
     */
    private static JsonObject biome(final String style, final List<String> vegetation) {
        final JsonObject biome = new JsonObject();
        biome.addProperty("has_precipitation", false);
        biome.addProperty("temperature", 0.8);
        biome.addProperty("downfall", 0.0);
        final JsonObject effects = new JsonObject();
        effects.addProperty("fog_color", 12638463);
        effects.addProperty("sky_color", 6530427);
        effects.addProperty("water_color", 9956722);
        effects.addProperty("water_fog_color", 329011);
        biome.add("effects", effects);
        biome.add("carvers", new JsonObject());

        final JsonArray features = new JsonArray();
        features.add(stringList(List.of("dmzsparking:new_namek_land")));
        for (int step = 1; step <= 5; step++) {
            features.add(new JsonArray());
        }
        features.add(stringList(NAMEK_ORES));
        features.add(new JsonArray());
        features.add(new JsonArray());
        features.add(stringList(vegetation));
        biome.add("features", features);

        biome.add("spawn_costs", new JsonObject());
        final JsonObject spawners = new JsonObject();
        spawners.add("ambient", new JsonArray());
        spawners.add("axolotls", new JsonArray());
        spawners.add("creature", new JsonArray());
        spawners.add("misc", new JsonArray());
        spawners.add("monster", new JsonArray());
        spawners.add("underground_water_creature", new JsonArray());
        spawners.add("water_ambient", spawnerList(
                entry("minecraft:salmon", 15, 1, 5),
                entry("minecraft:cod", 10, 1, 5),
                entry("minecraft:tropical_fish", 8, 4, 4)));
        spawners.add("water_creature", spawnerList(
                entry("minecraft:squid", 10, 1, 4)));
        biome.add("spawners", spawners);
        return biome;
    }

    private static JsonArray stringList(final List<String> ids) {
        final JsonArray array = new JsonArray();
        for (final String id : ids) {
            array.add(id);
        }
        return array;
    }

    private static JsonArray spawnerList(final JsonObject... entries) {
        final JsonArray array = new JsonArray();
        for (final JsonObject entry : entries) {
            array.add(entry);
        }
        return array;
    }

    private static JsonObject entry(final String type, final int weight,
                                    final int min, final int max) {
        final JsonObject entry = new JsonObject();
        entry.addProperty("type", type);
        entry.addProperty("weight", weight);
        entry.addProperty("minCount", min);
        entry.addProperty("maxCount", max);
        return entry;
    }
}
//?}
