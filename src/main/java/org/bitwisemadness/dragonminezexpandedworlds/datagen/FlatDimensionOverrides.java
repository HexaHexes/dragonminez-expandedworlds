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
 * The flat-world dimension overrides (issue #18): new namek, new vegeta and
 * yardrat run the vanilla flat generator whose {@code structure_overrides}
 * allowlist decides what may generate at all - without these files our
 * villages never spawn there (the stock lists hold only Sparking's dorf, or
 * nothing).
 *
 * <p>These files are forge-only by construction and written behind
 * {@link DatagenSupport#sparkingPresent()} at registration: each one
 * reproduces a Sparking dimension file verbatim with our set appended, and
 * its flat {@code biome} field resolves eagerly
 * ({@code RegistryFileCodec}), so it must never ship on the 1.21.1 node
 * where Sparking is absent. Datagen never deletes stale output, so the
 * drift gate stays green whichever node runs. The new-namek copy keeps
 * listing {@code dmzsparking:new_namek_dorf} - an id that does not exist
 * on 1.21.1, and another reason it can never cross versions.</p>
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
        // New namek: Sparking's file with our islands joining the dorf.
        final JsonObject namek = flat("dmzsparking:new_namek", true, bedrock());
        structureOverrides(namek, "dmzsparking:new_namek_dorf",
                MOD + ":new_namek_islands");
        write(cache, "new_namek", namek);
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

    private void write(final CachedOutput cache, final String path,
                       final JsonObject dimension) {
        final ResourceLocation id = new ResourceLocation("dmzsparking", path);
        this.pending.add(DataProvider.saveStable(cache, dimension,
                this.output.getOutputFolder().resolve("data/" + id.getNamespace()
                        + "/dimension/" + id.getPath() + ".json")));
    }
}
//?}
