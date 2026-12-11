package org.bitwisemadness.dragonminezexpandedworlds.datagen;

//? if forge {
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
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
 * feature tags it reads. The two halves are one migration: the modifier
 * strips every stock DMZ/Sparking ore step, and the profile re-expresses
 * each of those steps as an OreSpawn rule that places the same block over
 * the same hosts with the same Y window, vein budget, and attempt count.
 * Every rule ships with {@code retrogen: false} because the chunks those
 * steps already decorated still hold their ores.</p>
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
            json.addProperty("provider_revision", 2);
            json.add("ores", ores());
            return json;
        }

        // Rule IDs are stable ownership keys in the provider namespace, not
        // block IDs - OreSpawn merges by this ID across revisions.
        private static JsonObject ores() {
            final JsonObject ores = new JsonObject();
            namekOres(ores);
            namekSpecialOres(ores);
            majiliteOre(ores);
            bandOres(ores);
            vegetaOres(ores);
            fillers(ores);
            return ores;
        }

        // Namek's eight ores, one rule per host because a rule carries one
        // block: namek_stone takes the stone variant, namek_deepslate the
        // deep one. The dimension needs no biome filter (all three carry).
        private static void namekOres(final JsonObject ores) {
            for (final Feature feature : NAMEK_ORES) {
                add(ores, "stock/namek_stone_" + feature.name(), "dragonminez:namek_" + feature.stem(),
                        feature.stock(),
                        stock -> List.of(placement(NAMEK, Hosts.ofBlocks("dragonminez:namek_stone"), stock,
                                NO_FILTER)));
                add(ores, "stock/namek_deepslate_" + feature.name(),
                        "dragonminez:namek_deepslate_" + feature.stem(), feature.stock(),
                        stock -> List.of(placement(NAMEK, Hosts.ofBlocks("dragonminez:namek_deepslate"), stock,
                                NO_FILTER)));
            }
        }

        // The three Namek features that are not plain ores: kikono has
        // three hosts, both gete variants share one block. The large one
        // is a scattered_ore, whose nearest OreSpawn twin is normal_cloud.
        private static void namekSpecialOres(final JsonObject ores) {
            final Hosts hosts = Hosts.ofBlocks("dragonminez:namek_stone", "dragonminez:namek_deepslate");
            final Feature kikono = Feature.of("kikono", Stock.of(6.0, 8, -64, 32, 0.0, UNIFORM));
            add(ores, "stock/namek_kikono", "dragonminez:namek_" + kikono.stem(), kikono.stock(),
                    stock -> List.of(placement(NAMEK, Hosts.ofBlocks("dragonminez:namek_stone",
                            "dragonminez:namek_deepslate", "dragonminez:namek_dirt"), stock, NO_FILTER)));
            final Feature large = new Feature("gete_large", "gete_debris_ore",
                    new Stock(1.0, 3, -64, -16, 1.0, TRIANGLE, NORMAL_CLOUD));
            final Feature small = new Feature("gete_small", "gete_debris_ore",
                    Stock.of(1.0, 2, -64, -16, 1.0, UNIFORM));
            add(ores, "stock/namek_gete_large", "dragonminez:" + large.stem(), large.stock(),
                    stock -> List.of(placement(NAMEK, hosts, stock, NO_FILTER)));
            add(ores, "stock/namek_gete_small", "dragonminez:" + small.stem(), small.stock(),
                    stock -> List.of(placement(NAMEK, hosts, stock, NO_FILTER)));
        }

        // Majilite: turquoise_rock and namek_stone hosts, high absolute Y,
        // and only the second demon world ever carried the step - the other
        // two biomes of that dimension list no ore at all.
        private static void majiliteOre(final JsonObject ores) {
            final Feature feature = new Feature("demon_realm_majilite", "majilite_ore",
                    Stock.of(9.0, 7, 288, 348, 0.0, UNIFORM));
            add(ores, "stock/" + feature.name(), "dragonminez:" + feature.stem(), feature.stock(),
                    stock -> List.of(placement(DEMON, Hosts.ofBlocks("dragonminez:turquoise_rock",
                            "dragonminez:namek_stone"), stock, DEMON_ORE_BIOMES)));
        }

        // Vanilla's overworld ore set, run unchanged by both vegeta and
        // rocky. It splits by host like Namek's - stone rule plus deepslate
        // rule, each carrying both dimensions, differing only in biome scope.
        private static void bandOres(final JsonObject ores) {
            for (final Feature feature : BAND_ORES) {
                add(ores, "stock/" + feature.name() + "_stone", "minecraft:" + feature.stem(), feature.stock(),
                        stock -> List.of(placement(VEGETA, STONE_HOSTS, stock, VEGETA_ORE_BIOMES),
                                placement(OVERWORLD, STONE_HOSTS, stock, ROCKY_BIOMES)));
                add(ores, "stock/" + feature.name() + "_deepslate", "minecraft:deepslate_" + feature.stem(),
                        feature.stock(),
                        stock -> List.of(placement(VEGETA, DEEPSLATE_HOSTS, stock, VEGETA_ORE_BIOMES),
                                placement(OVERWORLD, DEEPSLATE_HOSTS, stock, ROCKY_BIOMES)));
            }
        }

        // The seven vegeta_ore_* steps: vanilla ore blocks dropped into the
        // vegeta_fels surface tag, which is the terracotta-and-rock band
        // the vegeta surface rule paints.
        private static void vegetaOres(final JsonObject ores) {
            for (final Feature feature : VEGETA_ORES) {
                add(ores, "stock/" + feature.name(), "minecraft:" + feature.stem(), feature.stock(),
                        stock -> List.of(placement(VEGETA, VEGETA_FELS_HOSTS, stock, VEGETA_ORE_BIOMES)));
            }
        }

        // The stone-band fillers migrate with the ores they share a band
        // with. Rocky carries none of them - its list stops at the fifteen
        // ores - so unlike the ores above these rules stay vegeta-only.
        private static void fillers(final JsonObject ores) {
            for (final Feature feature : FILLERS) {
                add(ores, "stock/filler_" + feature.name(), "minecraft:" + feature.stem(), feature.stock(),
                        stock -> List.of(placement(VEGETA, BASE_STONE_HOSTS, stock, VEGETA_ORE_BIOMES)));
            }
        }

        // OreSpawn caps a rule's frequency at 64 attempts per chunk, and
        // vanilla's iron_upper counts 90, so that feature ships as two
        // rules summing to 90 - attempts are independent either way.
        private static void add(final JsonObject ores, final String path, final String block, final Stock stock,
                final Function<Stock, List<Placement>> factory) {
            if (stock.frequency() <= MAX_FREQUENCY) {
                ores.add(id(path), rule(block, factory.apply(stock)));
                return;
            }
            ores.add(id(path + "_a"), rule(block, factory.apply(stock.withFrequency(MAX_FREQUENCY))));
            ores.add(id(path + "_b"),
                    rule(block, factory.apply(stock.withFrequency(stock.frequency() - MAX_FREQUENCY))));
        }

        // One dimension's copy of a rule: the stock feature's numbers over
        // that dimension's hosts and the biomes that listed the step. An
        // empty biome list means every biome of the dimension qualifies.
        private static Placement placement(final String dimension, final Hosts hosts, final Stock stock,
                final List<String> biomes) {
            final JsonObject body = new JsonObject();
            body.addProperty("enabled", true);
            body.addProperty("min_y", stock.minY());
            body.addProperty("max_y", stock.maxY());
            body.addProperty("frequency", stock.frequency());
            body.addProperty("quantity", stock.quantity());
            body.addProperty("height_distribution", stock.height());
            body.addProperty("discard_chance_on_air_exposure", stock.air());
            if (stock.pattern() != null) {
                body.addProperty("pattern", stock.pattern());
            }
            if (!biomes.isEmpty()) {
                body.add("biome_ids", array(biomes));
            }
            if (hosts.tags().isEmpty()) {
                body.add("host_blocks", array(hosts.blocks()));
            } else {
                body.add("host_tags", array(hosts.tags()));
            }
            return new Placement(dimension, body);
        }

        // A rule places one block through one or more dimensions. Both
        // flags stay on: suppression already removed the stock step, so
        // nothing here can double-generate.
        private static JsonObject rule(final String block, final List<Placement> placements) {
            final JsonObject dimensions = new JsonObject();
            for (final Placement placement : placements) {
                dimensions.add(placement.dimension(), placement.body());
            }
            final JsonObject rule = new JsonObject();
            rule.addProperty("block", block);
            rule.addProperty("enabled", true);
            rule.addProperty("retrogen", false);
            rule.add("dimensions", dimensions);
            return rule;
        }

        private static String id(final String path) {
            return DragonMineZExpandedWorlds.MOD_ID + ":" + path;
        }

        private static JsonArray array(final List<String> values) {
            final JsonArray array = new JsonArray();
            for (final String value : values) {
                array.add(value);
            }
            return array;
        }

        // Namek and vegeta share the overworld's -64..320 build range, so
        // a height copied from one means the same blocks in the other; the
        // demon realm is taller, but majilite's window sits well inside.
        private static final String NAMEK = "dragonminez:namek";
        private static final String DEMON = "dragonminez:demon_realm";
        private static final String VEGETA = "dmzsparking:vegeta";
        private static final String OVERWORLD = "minecraft:overworld";

        private static final String UNIFORM = "uniform";
        private static final String TRIANGLE = "triangle";
        private static final String NORMAL_CLOUD = "normal_cloud";

        private static final double MAX_FREQUENCY = 64.0; // OreSpawn's validation cap.

        private static final List<String> NO_FILTER = List.of();

        // Biome scope. Stock listed every Namek step in all three Namek
        // biomes, so the dimension needs no filter; the demon realm and
        // the vegeta dimension both hold biomes that carried no ore step.
        private static final List<String> DEMON_ORE_BIOMES = List.of("dragonminez:second_demon_world");
        private static final List<String> VEGETA_ORE_BIOMES = List.of(
                "dmzsparking:vegeta_badlands",
                "dmzsparking:vegeta_crags",
                "dmzsparking:vegeta_green",
                "dmzsparking:vegeta_meadow",
                "dmzsparking:vegeta_ostwald",
                "dmzsparking:vegeta_river",
                "dmzsparking:vegeta_sea",
                "dmzsparking:vegeta_steppe",
                "dmzsparking:vegeta_violettwald");
        private static final List<String> ROCKY_BIOMES = List.of("dragonminez:rocky");

        private static final Hosts STONE_HOSTS = Hosts.ofTags("minecraft:stone_ore_replaceables");
        private static final Hosts DEEPSLATE_HOSTS = Hosts.ofTags("minecraft:deepslate_ore_replaceables");
        private static final Hosts VEGETA_FELS_HOSTS = Hosts.ofTags("dmzsparking:vegeta_fels");
        private static final Hosts BASE_STONE_HOSTS = Hosts.ofTags("minecraft:base_stone_overworld");

        // Namek's eight ores: (rule fragment, block stem) over the numbers
        // of the shared namek_*_ore feature - attempts, vein budget,
        // min Y, max Y, air-exposure discard, height distribution.
        private static final List<Feature> NAMEK_ORES = List.of(
                Feature.of("coal", Stock.of(30.0, 17, 0, 256, 0.0, UNIFORM)),
                Feature.of("copper", Stock.of(20.0, 10, 0, 128, 0.0, UNIFORM)),
                Feature.of("iron", Stock.of(20.0, 9, -64, 128, 0.0, UNIFORM)),
                Feature.of("gold", Stock.of(10.0, 9, -64, 32, 0.0, UNIFORM)),
                Feature.of("redstone", Stock.of(8.0, 8, -64, 16, 0.0, UNIFORM)),
                Feature.of("lapis", Stock.of(10.0, 7, -64, 64, 0.0, TRIANGLE)),
                Feature.of("diamond", Stock.of(4.0, 8, -64, 16, 0.0, UNIFORM)),
                Feature.of("emerald", Stock.of(4.0, 3, -64, 128, 0.0, UNIFORM)));

        // Vanilla's fifteen ore features as vegeta and rocky ran them. Y
        // windows resolve above_bottom(n) = -64+n, below_top(n) = 320-n
        // against the shared range; iron_upper keeps its raw 384 ceiling.
        private static final List<Feature> BAND_ORES = List.of(
                new Feature("ore_coal_upper", "coal_ore", Stock.of(30.0, 17, 136, 320, 0.0, UNIFORM)),
                new Feature("ore_coal_lower", "coal_ore", Stock.of(20.0, 17, 0, 192, 0.5, TRIANGLE)),
                new Feature("ore_iron_upper", "iron_ore", Stock.of(90.0, 9, 80, 384, 0.0, TRIANGLE)),
                new Feature("ore_iron_middle", "iron_ore", Stock.of(10.0, 9, -24, 56, 0.0, TRIANGLE)),
                new Feature("ore_iron_small", "iron_ore", Stock.of(10.0, 4, -64, 72, 0.0, UNIFORM)),
                new Feature("ore_gold", "gold_ore", Stock.of(4.0, 9, -64, 32, 0.5, TRIANGLE)),
                new Feature("ore_gold_lower", "gold_ore", Stock.of(0.5, 9, -64, -48, 0.5, UNIFORM)),
                new Feature("ore_redstone", "redstone_ore", Stock.of(4.0, 8, -64, 15, 0.0, UNIFORM)),
                new Feature("ore_redstone_lower", "redstone_ore", Stock.of(8.0, 8, -96, -32, 0.0, TRIANGLE)),
                new Feature("ore_diamond", "diamond_ore", Stock.of(7.0, 4, -144, 16, 0.5, TRIANGLE)),
                new Feature("ore_diamond_large", "diamond_ore", Stock.of(1.0 / 9.0, 12, -144, 16, 0.7, TRIANGLE)),
                new Feature("ore_diamond_buried", "diamond_ore", Stock.of(4.0, 8, -144, 16, 1.0, TRIANGLE)),
                new Feature("ore_lapis", "lapis_ore", Stock.of(2.0, 7, -32, 32, 0.0, TRIANGLE)),
                new Feature("ore_lapis_buried", "lapis_ore", Stock.of(4.0, 7, -64, 64, 1.0, UNIFORM)),
                new Feature("ore_copper", "copper_ore", Stock.of(16.0, 10, -16, 112, 0.0, TRIANGLE)));

        // The seven vegeta_ore_* features. Every one discards on air
        // exposure, which is what distinguishes them from the vanilla
        // features sharing their blocks and bands.
        private static final List<Feature> VEGETA_ORES = List.of(
                new Feature("vegeta_ore_coal_upper", "coal_ore", Stock.of(30.0, 17, 136, 320, 1.0, UNIFORM)),
                new Feature("vegeta_ore_coal_lower", "coal_ore", Stock.of(20.0, 17, 0, 192, 1.0, TRIANGLE)),
                new Feature("vegeta_ore_iron_upper", "iron_ore", Stock.of(90.0, 9, 80, 384, 1.0, TRIANGLE)),
                new Feature("vegeta_ore_iron_middle", "iron_ore", Stock.of(10.0, 9, -24, 56, 1.0, TRIANGLE)),
                new Feature("vegeta_ore_iron_small", "iron_ore", Stock.of(10.0, 4, -64, 72, 1.0, UNIFORM)),
                new Feature("vegeta_ore_lapis_buried", "lapis_ore", Stock.of(4.0, 7, -64, 64, 1.0, UNIFORM)),
                new Feature("vegeta_ore_copper", "copper_ore", Stock.of(16.0, 10, -16, 112, 1.0, TRIANGLE)));

        // The fillers. The upper granite, diorite, and andesite bands carry
        // no count at all - a one-in-six rarity filter is their whole
        // placement - so their frequency is that fraction.
        private static final List<Feature> FILLERS = List.of(
                new Feature("granite_upper", "granite", Stock.of(1.0 / 6.0, 64, 64, 128, 0.0, UNIFORM)),
                new Feature("granite_lower", "granite", Stock.of(2.0, 64, 0, 60, 0.0, UNIFORM)),
                new Feature("diorite_upper", "diorite", Stock.of(1.0 / 6.0, 64, 64, 128, 0.0, UNIFORM)),
                new Feature("diorite_lower", "diorite", Stock.of(2.0, 64, 0, 60, 0.0, UNIFORM)),
                new Feature("andesite_upper", "andesite", Stock.of(1.0 / 6.0, 64, 64, 128, 0.0, UNIFORM)),
                new Feature("andesite_lower", "andesite", Stock.of(2.0, 64, 0, 60, 0.0, UNIFORM)),
                new Feature("dirt", "dirt", Stock.of(7.0, 33, 0, 160, 0.0, UNIFORM)),
                new Feature("gravel", "gravel", Stock.of(14.0, 33, -64, 320, 0.0, UNIFORM)));

        // One stock placed feature's numbers in absolute Y. frequency is
        // expected attempts per chunk (count modifier, or the reciprocal
        // rarity); quantity is the vein budget (vanilla's size).
        private record Stock(double frequency, int quantity, int minY, int maxY, double air, String height,
                String pattern) {
            static Stock of(final double frequency, final int quantity, final int minY, final int maxY, final double air,
                    final String height) {
                return new Stock(frequency, quantity, minY, maxY, air, height, null);
            }

            Stock withFrequency(final double frequency) {
                return new Stock(frequency, quantity, minY, maxY, air, height, pattern);
            }
        }

        // One stock feature: the fragment its rule ids are built from, the
        // block stem its output block is built from, and its numbers.
        private record Feature(String name, String stem, Stock stock) {
            /** Namek's stems are simply its name plus the ore suffix. */
            static Feature of(final String name, final Stock stock) {
                return new Feature(name, name + "_ore", stock);
            }
        }

        // Host selector. OreSpawn expands tags to blocks while baking, so a
        // tag host matches per block exactly as the stock feature's
        // tag_match target did.
        private record Hosts(List<String> blocks, List<String> tags) {
            static Hosts ofBlocks(final String... ids) {
                return new Hosts(List.of(ids), List.of());
            }

            static Hosts ofTags(final String... ids) {
                return new Hosts(List.of(), List.of(ids));
            }
        }

        // A dimension placement, keyed for the rule's dimensions object.
        private record Placement(String dimension, JsonObject body) {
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

        // The 42 unique steps: DMZ's Namek ore set, majilite, vanilla's
        // fifteen ores under rocky, and per vegeta biome the seven
        // vegeta_ore_* steps plus those fifteen ores and eight fillers.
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
