package org.bitwisemadness.dragonminezexpandedworlds.datagen;

//? if forge {
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.concurrent.CompletableFuture;
import net.minecraftforge.data.event.GatherDataEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import org.bitwisemadness.dragonminezexpandedworlds.DragonMineZExpandedWorlds;
//?} else {
/*// No data generator outside the 1.20.1 forge node.
 *///?}

/**
 * Hooks this addon's datapack into {@code gradlew runData}.
 *
 * <p>Everything under {@code src/generated/resources} is generated here and
 * committed; CI's drift gate fails the moment the committed copy stops
 * matching what this provider writes. {@code runData} stays out of
 * {@code build} on purpose - booting the registry to rewrite one small file
 * is not a cost every build should pay.</p>
 *
 * <p>The one file it writes is the OreSpawn provider profile,
 * {@code data/dragonminez_expandedworlds/orespawn/provider.json} (provider
 * schema 5). Its single rule is a <em>disabled seed</em>: issue #1 proves the
 * pipeline end to end - Gradle resolves OreSpawn, datagen emits a
 * schema-valid profile, the jar ships it - without generating a single block.
 * Issue #2 suppresses the stock features and issue #3 enables this rule and
 * adds the rest of the stock set, so nothing here can double-generate ahead
 * of that suppression.</p>
 *
 * <p>The versioned comments above and below carry the loader split: OreSpawn,
 * and with it this data run, exists only on the 1.20.1 forge node, so the
 * other Stonecutter nodes compile an empty shell of this class.</p>
 */
//? if forge {
@Mod.EventBusSubscriber(modid = DragonMineZExpandedWorlds.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ExpandedWorldsDataGen {

    private ExpandedWorldsDataGen() {
    }

    @SubscribeEvent
    public static void gatherData(final GatherDataEvent event) {
        event.getGenerator().addProvider(event.includeServer(),
                new OreSpawnProfile(event.getGenerator().getPackOutput()));
    }

    // Writes data/<modid>/orespawn/provider.json - the packaged provider
    // contribution OreSpawn reads (see its PROVIDERS.md).
    private static final class OreSpawnProfile implements DataProvider {

        private final PackOutput.PathProvider ores;

        private OreSpawnProfile(final PackOutput output) {
            this.ores = output.createPathProvider(PackOutput.Target.DATA_PACK, "orespawn");
        }

        @Override
        public CompletableFuture<?> run(final CachedOutput cache) {
            return DataProvider.saveStable(cache, profile(),
                    this.ores.json(new ResourceLocation(DragonMineZExpandedWorlds.MOD_ID, "provider")));
        }

        @Override
        public String getName() {
            return "OreSpawn provider profile";
        }

        // Provider envelope: schema 5, our mod id, one contribution. The
        // revision is what tells OreSpawn the profile changed.
        private static JsonObject profile() {
            final JsonObject json = new JsonObject();
            json.addProperty("schema_version", 5);
            json.addProperty("provider_modid", DragonMineZExpandedWorlds.MOD_ID);
            json.addProperty("provider_revision", 1);
            json.add("ores", ores());
            return json;
        }

        // Rule IDs are stable ownership keys in the provider namespace, not
        // block IDs - OreSpawn merges by this ID across revisions.
        private static JsonObject ores() {
            final JsonObject ores = new JsonObject();
            ores.add(DragonMineZExpandedWorlds.MOD_ID + ":stock/namek_stone_coal", namekCoal());
            return ores;
        }

        // Mirrors DMZ's own namek coal feature: 30 attempts per chunk,
        // uniform over Y 0-256, a 17-block budget, no air-exposure discard.
        // Both enabled flags stay off until #2 suppresses and #3 enables.
        private static JsonObject namekCoal() {
            final JsonObject dimension = new JsonObject();
            dimension.addProperty("enabled", false);
            dimension.addProperty("min_y", 0);
            dimension.addProperty("max_y", 256);
            dimension.addProperty("frequency", 30);
            dimension.addProperty("quantity", 17);
            dimension.addProperty("height_distribution", "uniform");
            dimension.addProperty("discard_chance_on_air_exposure", 0.0);
            final JsonArray hosts = new JsonArray();
            hosts.add("dragonminez:namek_stone");
            dimension.add("host_blocks", hosts);

            final JsonObject dimensions = new JsonObject();
            dimensions.add("dragonminez:namek", dimension);

            final JsonObject rule = new JsonObject();
            rule.addProperty("block", "dragonminez:namek_coal_ore");
            rule.addProperty("enabled", false);
            rule.addProperty("retrogen", false);
            rule.add("dimensions", dimensions);
            return rule;
        }
    }
}
//?} else {
/*public final class ExpandedWorldsDataGen {
}
 *///?}
