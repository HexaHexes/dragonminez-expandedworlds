package org.bitwisemadness.dragonminezexpandedworlds.datagen;

//? if forge {
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.List;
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
 * <p>It writes the OreSpawn provider profile,
 * {@code data/dragonminez_expandedworlds/orespawn/provider.json} (provider
 * schema 5), and the stock ore step suppression: one
 * {@code forge:remove_features} biome modifier plus the biome and placed
 * feature tags it reads. The profile's single rule stays a <em>disabled
 * seed</em> until issue #3 enables it and adds the rest of the stock set;
 * the suppression already strips every stock DMZ/Sparking ore step, so the
 * two halves can never double-generate.</p>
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
        event.getGenerator().addProvider(event.includeServer(),
                new StockOreSuppression(event.getGenerator().getPackOutput()));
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
        // Both flags stay off until #3 enables; stock steps are suppressed.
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

    // Writes the forge:remove_features modifier and its two tags: every
    // stock DMZ/Sparking ore step stripped from every biome that carries
    // one. The lists encode the exhaustive scan of both production jars.
    private static final class StockOreSuppression implements DataProvider {

        private final PackOutput.PathProvider modifiers;
        private final PackOutput.PathProvider biomeTags;
        private final PackOutput.PathProvider featureTags;

        private StockOreSuppression(final PackOutput output) {
            this.modifiers = output.createPathProvider(PackOutput.Target.DATA_PACK, "forge/biome_modifier");
            this.biomeTags = output.createPathProvider(PackOutput.Target.DATA_PACK, "tags/worldgen/biome");
            this.featureTags = output.createPathProvider(PackOutput.Target.DATA_PACK, "tags/worldgen/placed_feature");
        }

        @Override
        public CompletableFuture<?> run(final CachedOutput cache) {
            final ResourceLocation id =
                    new ResourceLocation(DragonMineZExpandedWorlds.MOD_ID, "strip_stock_ores");
            return CompletableFuture.allOf(
                    DataProvider.saveStable(cache, modifier(), this.modifiers.json(id)),
                    DataProvider.saveStable(cache, tag(STOCK_ORE_BIOMES), this.biomeTags.json(id)),
                    DataProvider.saveStable(cache, tag(STOCK_ORE_FEATURES), this.featureTags.json(id)));
        }

        @Override
        public String getName() {
            return "Stock ore step suppression";
        }

        // One modifier over the union: pairs that never co-occur are
        // no-ops, and with both mods absent the tags bind empty, so it
        // changes nothing.
        private static JsonObject modifier() {
            final JsonObject json = new JsonObject();
            json.addProperty("type", "forge:remove_features");
            json.addProperty("biomes", "#" + DragonMineZExpandedWorlds.MOD_ID + ":strip_stock_ores");
            json.addProperty("features", "#" + DragonMineZExpandedWorlds.MOD_ID + ":strip_stock_ores");
            return json;
        }

        // Optional entries are the missing-mod safety: the tag file must
        // load for the modifier to decode, so an absent mod's entries
        // skip; a plain id ref to a missing id would fail the reload.
        private static JsonObject tag(final List<String> ids) {
            final JsonObject json = new JsonObject();
            json.addProperty("replace", false);
            final JsonArray values = new JsonArray();
            for (final String id : ids) {
                final JsonObject entry = new JsonObject();
                entry.addProperty("id", id);
                entry.addProperty("required", false);
                values.add(entry);
            }
            json.add("values", values);
            return json;
        }

        // The 14 biomes carrying at least one stock ore step: the three
        // Namek biomes, rocky, the second demon world, nine vegeta ones.
        // vegeta_capital and vegeta_wall_foot carry none and stay out.
        private static final List<String> STOCK_ORE_BIOMES = List.of(
                "dragonminez:ajissa_plains",
                "dragonminez:namekian_rivers",
                "dragonminez:sacred_land",
                "dragonminez:rocky",
                "dragonminez:second_demon_world",
                "dmzsparking:vegeta_badlands",
                "dmzsparking:vegeta_crags",
                "dmzsparking:vegeta_green",
                "dmzsparking:vegeta_meadow",
                "dmzsparking:vegeta_ostwald",
                "dmzsparking:vegeta_river",
                "dmzsparking:vegeta_sea",
                "dmzsparking:vegeta_steppe",
                "dmzsparking:vegeta_violettwald");

        // The 42 unique steps they carry: DMZ's Namek ore set plus
        // majilite, rocky's dead vanilla ore steps, and per vegeta biome
        // the seven vegeta_ore_* steps plus vanilla's ores and fillers.
        private static final List<String> STOCK_ORE_FEATURES = List.of(
                "dragonminez:namek_coal_ore_placed",
                "dragonminez:namek_copper_ore_placed",
                "dragonminez:namek_diamond_ore_placed",
                "dragonminez:namek_emerald_ore_placed",
                "dragonminez:namek_gold_ore_placed",
                "dragonminez:namek_iron_ore_placed",
                "dragonminez:namek_lapis_ore_placed",
                "dragonminez:namek_redstone_ore_placed",
                "dragonminez:namek_kikono_ore_placed",
                "dragonminez:namek_gete_debris_large_placed",
                "dragonminez:namek_gete_debris_small_placed",
                "dragonminez:demon_realm_majilite_ore_placed",
                "dmzsparking:vegeta_ore_coal_upper",
                "dmzsparking:vegeta_ore_coal_lower",
                "dmzsparking:vegeta_ore_iron_upper",
                "dmzsparking:vegeta_ore_iron_middle",
                "dmzsparking:vegeta_ore_iron_small",
                "dmzsparking:vegeta_ore_lapis_buried",
                "dmzsparking:vegeta_ore_copper",
                "minecraft:ore_coal_upper",
                "minecraft:ore_coal_lower",
                "minecraft:ore_iron_upper",
                "minecraft:ore_iron_middle",
                "minecraft:ore_iron_small",
                "minecraft:ore_gold",
                "minecraft:ore_gold_lower",
                "minecraft:ore_redstone",
                "minecraft:ore_redstone_lower",
                "minecraft:ore_diamond",
                "minecraft:ore_diamond_large",
                "minecraft:ore_diamond_buried",
                "minecraft:ore_lapis",
                "minecraft:ore_lapis_buried",
                "minecraft:ore_copper",
                "minecraft:ore_granite_upper",
                "minecraft:ore_granite_lower",
                "minecraft:ore_diorite_upper",
                "minecraft:ore_diorite_lower",
                "minecraft:ore_andesite_upper",
                "minecraft:ore_andesite_lower",
                "minecraft:ore_dirt",
                "minecraft:ore_gravel");
    }
}
//?} else {
/*public final class ExpandedWorldsDataGen {
}
 *///?}
