package org.bitwisemadness.dragonminezexpandedworlds.datagen;

//? if forge {

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;

/**
 * The ajissa and sacred tree overhaul (issue #18): DMZ's two namek trees
 * grow the way the issue asks - a thick two-by-two trunk far taller than
 * stock, under a canopy that reads as a sphere.
 *
 * <p>Shape only: the dirt, foliage and trunk providers, the size guard and
 * the placement stay DMZ's, so the trees still plant from their saplings in
 * the same counts. {@code dark_oak_trunk_placer} is vanilla's two-by-two
 * trunk (dark oak itself uses it) - no custom code - and a blob placer with
 * its height near twice its radius tapers into the sphere.</p>
 *
 * <p>Forge-only by construction: the block states reference DMZ blocks,
 * which resolve eagerly at datapack load - the caller gates this provider
 * on {@link DatagenSupport#dmzPresent()}.</p>
 */
public final class NamekTreeOverrides implements DataProvider {

    private final PackOutput.PathProvider features;

    public NamekTreeOverrides(final PackOutput output) {
        this.features = output.createPathProvider(PackOutput.Target.DATA_PACK,
                "worldgen/configured_feature");
    }

    @Override
    public CompletableFuture<?> run(final CachedOutput cache) {
        final List<CompletableFuture<?>> pending = new ArrayList<>();
        pending.add(DataProvider.saveStable(cache, tree(
                "dragonminez:namek_dirt",
                "dragonminez:namek_ajissa_log",
                "dragonminez:namek_ajissa_leaves",
                26, 4, 4, 7, 1),
                this.features.json(new ResourceLocation("dragonminez",
                        "namek_ajissa_tree"))));
        pending.add(DataProvider.saveStable(cache, tree(
                "dragonminez:namek_dirt",
                "dragonminez:namek_sacred_log",
                "dragonminez:namek_sacred_leaves",
                30, 6, 5, 9, 2),
                this.features.json(new ResourceLocation("dragonminez",
                        "namek_sacred_tree"))));
        return CompletableFuture.allOf(pending.toArray(new CompletableFuture<?>[0]));
    }

    @Override
    public String getName() {
        return "Namek tree overrides";
    }

    /**
     * The shared tree shape: two-by-two trunk of {@code trunkHeight} blocks
     * and a blob canopy whose height is roughly twice its radius, which is
     * what makes the blob read as a sphere.
     */
    private static JsonObject tree(final String dirt, final String log,
                                   final String leaves, final int trunkHeight,
                                   final int trunkRandom, final int canopyRadius,
                                   final int canopyHeight, final int canopyOffset) {
        final JsonObject config = new JsonObject();
        config.add("decorators", new com.google.gson.JsonArray());
        config.add("dirt_provider", provider(dirt, null));
        final JsonObject foliage = new JsonObject();
        foliage.addProperty("type", "minecraft:blob_foliage_placer");
        foliage.addProperty("height", canopyHeight);
        foliage.addProperty("offset", canopyOffset);
        foliage.addProperty("radius", canopyRadius);
        config.add("foliage_placer", foliage);
        config.add("foliage_provider", provider(leaves, leafProperties()));
        config.addProperty("force_dirt", false);
        config.addProperty("ignore_vines", false);
        final JsonObject size = new JsonObject();
        size.addProperty("type", "minecraft:two_layers_feature_size");
        size.addProperty("limit", 1);
        size.addProperty("lower_size", 0);
        size.addProperty("upper_size", 1);
        config.add("minimum_size", size);
        final JsonObject trunk = new JsonObject();
        trunk.addProperty("type", "minecraft:dark_oak_trunk_placer");
        trunk.addProperty("base_height", trunkHeight);
        trunk.addProperty("height_rand_a", trunkRandom);
        trunk.addProperty("height_rand_b", 0);
        config.add("trunk_placer", trunk);
        config.add("trunk_provider", provider(log, axisProperties()));
        final JsonObject root = new JsonObject();
        root.addProperty("type", "minecraft:tree");
        root.add("config", config);
        return root;
    }

    private static JsonObject provider(final String block, final JsonObject properties) {
        final JsonObject provider = new JsonObject();
        provider.addProperty("type", "minecraft:simple_state_provider");
        final JsonObject state = new JsonObject();
        state.addProperty("Name", block);
        if (properties != null) {
            state.add("Properties", properties);
        }
        provider.add("state", state);
        return provider;
    }

    private static JsonObject axisProperties() {
        final JsonObject properties = new JsonObject();
        properties.addProperty("facing", "north");
        return properties;
    }

    private static JsonObject leafProperties() {
        final JsonObject properties = new JsonObject();
        properties.addProperty("distance", "7");
        properties.addProperty("persistent", "false");
        properties.addProperty("waterlogged", "false");
        return properties;
    }
}
//?}
