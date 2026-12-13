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
 * The dimension overrides (issue #18, generator rebuild in #19): new
 * vegeta and yardrat keep the vanilla flat generator whose
 * {@code structure_overrides} allowlist decides what may generate at all -
 * without these files our villages never spawn there (the stock lists hold
 * only Sparking's dorf, or nothing). New namek is the #19 rebuild: noise
 * with a checkerboard biome source so the island biomes can exist, where
 * structure gating moves to the structures' own biome lists (the dorf
 * lists {@code dmzsparking:new_namek}, our islands list theirs) and no
 * allowlist field exists on a noise generator.
 *
 * <p>These files are forge-only by construction and written behind
 * {@link DatagenSupport#sparkingPresent()} at registration: each one
 * reproduces a Sparking dimension file, and its eager foreign ids
 * ({@code biome}, the checkerboard's biome list, the dimension type) must
 * never ship on the 1.21.1 node where Sparking is absent. Datagen never
 * deletes stale output, so the drift gate stays green whichever node runs.</p>
 */
public final class FlatDimensionOverrides implements DataProvider {

    private static final String MOD = DragonMineZExpandedWorlds.MOD_ID;

    private final PackOutput output;
    private final List<CompletableFuture<?>> pending = new ArrayList<>();

    public FlatDimensionOverrides(final PackOutput output) {
        this.output = output;
    }

    @Override
    public CompletableFuture<?> run(final CachedOutput cache) {
        // New namek (#19): flat replaced by noise with a checkerboard
        // biome source - flat has no biome source, so the island biomes
        // could not exist otherwise; gating moves to the structures' biomes.
        write(cache, "new_namek", namekNoise());
        // New vegeta: their city keeps its own code generation; our village
        // is the dimension's only structure set.
        final JsonObject newVegeta = flat("dmzsparking:new_planet_vegeta", false,
                bedrock(), layer("minecraft:stone", 39), layer("minecraft:dirt", 2),
                layer("minecraft:grass_block", 1));
        structureOverrides(newVegeta, MOD + ":new_vegeta_village");
        write(cache, "new_planet_vegeta", newVegeta);
        // Yardrat: the YardratPlan settlements are a feature, not a
        // structure, so our village is the allowlist's only entry.
        final JsonObject yardrat = flat("dmzsparking:yardrat", true, bedrock());
        structureOverrides(yardrat, MOD + ":yardrat_village");
        write(cache, "yardrat", yardrat);
        return CompletableFuture.allOf(this.pending.toArray(new CompletableFuture<?>[0]));
    }

    @Override
    public String getName() {
        return "Flat dimension overrides";
    }

    /** A verbatim copy of Sparking's flat dimension envelope. */
    private static JsonObject flat(final String biome, final boolean features,
                                   final JsonObject... layers) {
        final JsonObject generator = new JsonObject();
        generator.addProperty("type", "minecraft:flat");
        final JsonObject settings = new JsonObject();
        settings.addProperty("biome", biome);
        settings.addProperty("features", features);
        settings.addProperty("lakes", false);
        final JsonArray layerArray = new JsonArray();
        for (final JsonObject layer : layers) {
            layerArray.add(layer);
        }
        settings.add("layers", layerArray);
        generator.add("settings", settings);
        final JsonObject dimension = new JsonObject();
        dimension.addProperty("type", biome);
        dimension.add("generator", generator);
        return dimension;
    }

    private static JsonObject layer(final String block, final int height) {
        final JsonObject layer = new JsonObject();
        layer.addProperty("block", block);
        layer.addProperty("height", height);
        return layer;
    }

    private static JsonObject bedrock() {
        return layer("minecraft:bedrock", 1);
    }

    /** Appends our set to the dimension's structure allowlist, keeping
     * every stock entry that was there. */
    private static void structureOverrides(final JsonObject dimension,
                                           final String... sets) {
        final JsonArray overrides = new JsonArray();
        for (final String set : sets) {
            overrides.add(set);
        }
        dimension.getAsJsonObject("generator").getAsJsonObject("settings")
                .add("structure_overrides", overrides);
    }

    /**
     * New namek rebuilt on noise (issue #19): a checkerboard biome source
     * whose index is {@code floorMod(cellX + cellZ, 5)} over cells of
     * {@code 2^(scale+4)} = 512 blocks, ordered so their island, village,
     * dorf and arrival pad - all within one cell of the origin - land on
     * {@code dmzsparking:new_namek} (indices 0, 3 and 4), while the outer
     * stripes carry our two island biomes for our structures to start in.
     */
    private static JsonObject namekNoise() {
        final JsonObject biomeSource = new JsonObject();
        biomeSource.addProperty("type", "minecraft:checkerboard");
        biomeSource.addProperty("scale", 5);
        final JsonArray biomes = new JsonArray();
        biomes.add("dmzsparking:new_namek");
        biomes.add(MOD + ":ajissa_island");
        biomes.add(MOD + ":sacred_island");
        biomes.add("dmzsparking:new_namek");
        biomes.add("dmzsparking:new_namek");
        biomeSource.add("biomes", biomes);

        final JsonObject generator = new JsonObject();
        generator.addProperty("type", "minecraft:noise");
        generator.add("biome_source", biomeSource);
        generator.add("settings", noiseSettings());

        final JsonObject dimension = new JsonObject();
        dimension.addProperty("type", "dmzsparking:new_namek");
        dimension.add("generator", generator);
        return dimension;
    }

    /**
     * A flat floor beneath their land feature: density is positive only in
     * the first two cells, so y0 and y1 come out as bedrock - the feature
     * overwrites y1 upward with its own stone, dirt and water, exactly as
     * it did on the flat generator - and everything above is fluid below
     * sea level 63 and air above. Aquifers and ores off: the feature does
     * all the work, this generator only keeps the floor and the sky clear.
     */
    private static JsonObject noiseSettings() {
        final JsonObject noise = new JsonObject();
        noise.addProperty("min_y", 0);
        noise.addProperty("height", 320);
        noise.addProperty("size_horizontal", 1);
        noise.addProperty("size_vertical", 1);

        final JsonObject defaultBlock = new JsonObject();
        defaultBlock.addProperty("Name", "minecraft:bedrock");
        final JsonObject defaultFluid = new JsonObject();
        defaultFluid.addProperty("Name", "minecraft:water");

        final JsonObject gradient = new JsonObject();
        gradient.addProperty("type", "minecraft:y_clamped_gradient");
        gradient.addProperty("from_y", 0);
        gradient.addProperty("from_value", 1.0);
        gradient.addProperty("to_y", 2);
        gradient.addProperty("to_value", -1.0);

        final JsonObject router = new JsonObject();
        router.addProperty("barrier", 0);
        router.addProperty("fluid_level_spread", 0);
        router.addProperty("lava", 0);
        router.addProperty("temperature", 0);
        router.addProperty("vegetation", 0);
        router.addProperty("continents", 0);
        router.addProperty("erosion", 0);
        router.addProperty("depth", 0);
        router.addProperty("ridges", 0);
        router.addProperty("fluid_level_floodedness", 0);
        router.addProperty("initial_density_without_jaggedness", 0);
        router.add("final_density", gradient);
        router.addProperty("vein_toggle", 0);
        router.addProperty("vein_gap", 0);
        router.addProperty("vein_ridged", 0);

        final JsonObject surfaceRule = new JsonObject();
        surfaceRule.addProperty("type", "minecraft:block");
        final JsonObject bedrock = new JsonObject();
        bedrock.addProperty("Name", "minecraft:bedrock");
        surfaceRule.add("result_state", bedrock);

        final JsonObject settings = new JsonObject();
        settings.addProperty("sea_level", 63);
        settings.addProperty("disable_mob_generation", false);
        settings.addProperty("aquifers_enabled", false);
        settings.addProperty("ore_veins_enabled", false);
        settings.addProperty("legacy_random_source", false);
        settings.add("noise", noise);
        settings.add("default_block", defaultBlock);
        settings.add("default_fluid", defaultFluid);
        settings.add("noise_router", router);
        settings.add("surface_rule", surfaceRule);
        settings.add("spawn_target", new JsonArray());
        return settings;
    }

    private void write(final CachedOutput cache, final String path,
                       final JsonObject dimension) {
        final ResourceLocation id = new ResourceLocation("dmzsparking", path);
        this.pending.add(DataProvider.saveStable(cache, dimension,
                this.output.getOutputFolder().resolve("data/" + id.getNamespace()
                        + "/dimension/" + id.getPath() + ".json")));
    }
}
//?}
