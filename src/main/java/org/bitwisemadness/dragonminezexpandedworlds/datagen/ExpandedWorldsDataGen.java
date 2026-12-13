package org.bitwisemadness.dragonminezexpandedworlds.datagen;

//? if forge {
import com.google.common.hash.HashCode;
import com.google.common.hash.Hashing;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.zip.Adler32;
import java.util.zip.CRC32;
import javax.imageio.ImageIO;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.data.recipes.FinishedRecipe;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.SimpleCookingRecipeBuilder;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.data.tags.TagsProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraftforge.common.data.BlockTagsProvider;
import net.minecraftforge.common.data.ExistingFileHelper;
import net.minecraftforge.data.event.GatherDataEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModContainer;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import org.bitwisemadness.dragonminezexpandedworlds.DragonMineZExpandedWorlds;
import org.bitwisemadness.dragonminezexpandedworlds.OreVariants;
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
 * <p>The ore variant blocks from {@link OreVariants} get their content
 * here too: blockstates and models over the vanilla ore textures, vanilla
 * ore loot tables, the vanilla and Forge ore tags, and the smelting and
 * blasting recipes vanilla itself ships for its ores.</p>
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
        final PackOutput output = event.getGenerator().getPackOutput();
        event.getGenerator().addProvider(event.includeServer(), dual(new OreSpawnProfile(output)));
        event.getGenerator().addProvider(event.includeServer(), dual(new StockOreSuppression(output)));
        event.getGenerator().addProvider(event.includeClient(),
                new VariantAssets(output, event.getExistingFileHelper()));
        event.getGenerator().addProvider(event.includeServer(), dual(new LootTableProvider(output, Set.of(),
                List.of(new LootTableProvider.SubProviderEntry(VariantBlockLoot::new, LootContextParamSets.BLOCK)))));
        final BlockTagsProvider blockTags =
                new VariantBlockTags(output, event.getLookupProvider(), event.getExistingFileHelper());
        event.getGenerator().addProvider(event.includeServer(), dual(blockTags));
        event.getGenerator().addProvider(event.includeServer(), dual(new VariantItemTags(output,
                event.getLookupProvider(), blockTags.contentsGetter(), event.getExistingFileHelper())));
        event.getGenerator().addProvider(event.includeServer(), dual(new VariantRecipes(output)));
        // Structure templates are bytes, not JSON - the dual layout cache
        // twins them across the datapack layouts like everything else.
        event.getGenerator().addProvider(event.includeServer(), dual(new VillageTemplates(output)));
        event.getGenerator().addProvider(event.includeServer(), dual(new SprawlWorldgen(output)));
        event.getGenerator().addProvider(event.includeServer(),
                dual(new VillageOverrides(output, event.getExistingFileHelper())));
        // Forge-only: the tree configs carry DMZ block states, which resolve
        // eagerly - the neoforge node's datagen must not write them.
        if (DatagenSupport.dmzPresent()) {
            event.getGenerator().addProvider(event.includeServer(),
                    dual(new NamekTreeOverrides(output)));
        }
        event.getGenerator().addProvider(event.includeServer(),
                dual(new NewNamekIslands(output)));
        event.getGenerator().addProvider(event.includeServer(),
                dual(new WorldVillages(output)));
        // Forge-only: the flat dimension copies carry Sparking's biome ids,
        // which resolve eagerly - the neoforge node's datagen must not
        // write them (same rule as the tree configs above).
        if (DatagenSupport.sparkingPresent()) {
            event.getGenerator().addProvider(event.includeServer(),
                    dual(new FlatDimensionOverrides(output)));
        }
        // Forge-only: the island biomes list Sparking's land feature and
        // DragonMine Z's placed features, all eager registry refs.
        if (DatagenSupport.dmzPresent() && DatagenSupport.sparkingPresent()) {
            event.getGenerator().addProvider(event.includeServer(),
                    dual(new NamekIslandBiomes(output)));
        }
    }

    // 1.21.1 reads singular datapack directories where 1.20.1 reads plural
    // ones; wrapping every provider writes each file into both layouts so
    // this one data run serves every Stonecutter node.
    private static DataProvider dual(final DataProvider delegate) {
        return new DataProvider() {

            @Override
            public CompletableFuture<?> run(final CachedOutput cache) {
                return delegate.run(new DualLayoutCache(cache));
            }

            @Override
            public String getName() {
                return delegate.getName() + " (dual layout)";
            }
        };
    }

    private static final class DualLayoutCache implements CachedOutput {

        private static final Map<String, String> TOP_LEVEL = Map.of(
                "loot_tables", "loot_table",
                "recipes", "recipe",
                "advancements", "advancement",
                "structures", "structure");

        private final CachedOutput delegate;

        private DualLayoutCache(final CachedOutput delegate) {
            this.delegate = delegate;
        }

        @Override
        public void writeIfNeeded(final Path path, final byte[] content, final HashCode hash) throws IOException {
            this.delegate.writeIfNeeded(path, content, hash);
            final Path twin = singularTwin(path);
            if (twin != null) {
                this.delegate.writeIfNeeded(twin, content, hash);
            }
        }

        // Rewrites the first directory after data/<namespace>/, plus the
        // tag kind after data/<namespace>/tags/, where 1.21 renamed it.
        private static Path singularTwin(final Path path) {
            String text = path.toString().replace('\\', '/');
            final int data = text.indexOf("/data/");
            if (data < 0) {
                return null;
            }
            final int dir = data + "/data/".length();
            final int nsEnd = text.indexOf('/', dir);
            if (nsEnd < 0) {
                return null;
            }
            final String top = text.substring(nsEnd + 1, text.indexOf('/', nsEnd + 1) < 0 ? text.length()
                    : text.indexOf('/', nsEnd + 1));
            final String singular = TOP_LEVEL.get(top);
            if (singular != null) {
                return Path.of(text.substring(0, nsEnd + 1) + singular + text.substring(nsEnd + 1 + top.length()));
            }
            if ("tags".equals(top)) {
                final int kindStart = nsEnd + "tags/".length() + 1;
                final int kindEnd = text.indexOf('/', kindStart);
                if (kindEnd > 0) {
                    final String kind = text.substring(kindStart, kindEnd);
                    if ("blocks".equals(kind)) {
                        return Path.of(text.substring(0, kindStart) + "block" + text.substring(kindEnd));
                    }
                    if ("items".equals(kind)) {
                        return Path.of(text.substring(0, kindStart) + "item" + text.substring(kindEnd));
                    }
                }
            }
            return null;
        }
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
            json.addProperty("provider_revision", 3);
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
            gapRules(ores);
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

        // Gap rules (issue #5): new content for hosts that had no ore
        // generation at all. Every rule ships retrogen on; a named Y window
        // pins the attempts to the host's terrain band where it differs.
        private static void gapRules(final JsonObject ores) {
            for (final GapHost target : GAP_CUSTOM) {
                for (final Feature ore : GAP_ORES) {
                    final Stock stock = windowed(ore.stock(), target.minY(), target.maxY());
                    add(ores, "gap/" + target.host() + "_" + ore.name(),
                            DragonMineZExpandedWorlds.MOD_ID + ":" + OreVariants.pathOf(target.host(), ore.name()),
                            stock, true,
                            s -> List.of(placement(target.dimension(), Hosts.ofBlocks(target.blockId()), s,
                                    target.biomes())));
                }
            }
            for (final GapFar target : GAP_FAR) {
                for (final Feature ore : GAP_ORES) {
                    add(ores, "gap/" + target.path() + "_" + ore.name(), target.output(ore),
                            windowed(ore.stock(), target.minY(), target.maxY()), true,
                            s -> List.of(placement(target.dimension(), Hosts.ofBlocks(target.host()), s,
                                    NO_FILTER)));
                }
            }
        }

        // Null bounds keep the vanilla band's window (that host fills the
        // whole column); named bounds pin the window to the terrain band.
        private static Stock windowed(final Stock stock, final Integer minY, final Integer maxY) {
            return minY == null ? stock : stock.withY(minY, maxY);
        }

        /**
         * Custom hosts: one block each, one dimension each. A null window
         * keeps the vanilla band; turquoise is pinned to the band DMZ's own
         * majilite feature proves it occupies, hell spans the dimension
         * (its surface rule is noise-gated, not Y-banded), the flat far
         * worlds sit in y 0..64, and the beerus planet spans its range.
         */
        private record GapHost(String host, String dimension, Integer minY, Integer maxY,
                List<String> biomes) {
            String blockId() {
                return OreVariants.hostNamespace(host) + ":" + host;
            }
        }

        /**
         * Far worlds: only the plain host blocks the land features actually
         * place carry rules - stone and deepslate keep the vanilla ore
         * blocks (already host-matched), the other three use ours. m2 and
         * new_namek build no deepslate, and only yardrat carries it.
         */
        private record GapFar(String path, String dimension, String host, String family,
                int minY, int maxY) {
            String output(final Feature ore) {
                return switch (family) {
                    case "stone" -> "minecraft:" + ore.stem();
                    case "deepslate" -> "minecraft:deepslate_" + ore.stem();
                    default -> DragonMineZExpandedWorlds.MOD_ID + ":"
                            + OreVariants.pathOf(host.substring(host.indexOf(':') + 1), ore.name());
                };
            }
        }

        // OreSpawn caps a rule's frequency at 64 attempts per chunk, and
        // vanilla's iron_upper counts 90, so that feature ships as two
        // rules summing to 90 - attempts are independent either way.
        private static void add(final JsonObject ores, final String path, final String block, final Stock stock,
                final Function<Stock, List<Placement>> factory) {
            add(ores, path, block, stock, false, factory);
        }

        private static void add(final JsonObject ores, final String path, final String block, final Stock stock,
                final boolean retrogen, final Function<Stock, List<Placement>> factory) {
            if (stock.frequency() <= MAX_FREQUENCY) {
                ores.add(id(path), rule(block, factory.apply(stock), retrogen));
                return;
            }
            ores.add(id(path + "_a"), rule(block, factory.apply(stock.withFrequency(MAX_FREQUENCY)), retrogen));
            ores.add(id(path + "_b"),
                    rule(block, factory.apply(stock.withFrequency(stock.frequency() - MAX_FREQUENCY)), retrogen));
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

        // A rule places one block through one or more dimensions. Stock
        // rules keep retrogen off - their chunks already hold the ores;
        // gap rules flip it on - their chunks are empty and get backfilled.
        private static JsonObject rule(final String block, final List<Placement> placements,
                final boolean retrogen) {
            final JsonObject dimensions = new JsonObject();
            for (final Placement placement : placements) {
                dimensions.add(placement.dimension(), placement.body());
            }
            final JsonObject rule = new JsonObject();
            rule.addProperty("block", block);
            rule.addProperty("enabled", true);
            rule.addProperty("retrogen", retrogen);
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
        private static final String SACRED = "dragonminez:sacredkaiplanet";
        private static final String OTHERWORLD = "dragonminez:otherworld";
        private static final String BEEHAY = "dmzsparking:beehay";
        private static final String BEERUS = "dmzsparking:beerus_planet";
        private static final String VAMPA = "dmzsparking:vampa";
        private static final String YARDRAT = "dmzsparking:yardrat";
        private static final String M2 = "dmzsparking:m2";
        private static final String NEW_NAMEK = "dmzsparking:new_namek";
        private static final String IMECKA = "dmzsparking:imecka";
        private static final String TUFFLE = "dmzsparking:tuffle";
        private static final String LUUD = "dmzsparking:luud";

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

        // The vampa dimension's second biome carries no land feature, so
        // its rules name the one biome whose terrain actually forms.
        private static final List<String> VAMPA_BIOMES = List.of("dmzsparking:vampa");

        // The gap rules' per-ore numbers: the first-listed vanilla band of
        // each type, except emerald - vanilla's overworld has no emerald
        // band, so DMZ's namek emerald numbers stand in.
        private static final List<Feature> GAP_ORES = List.of(
                Feature.of("coal", Stock.of(30.0, 17, 136, 320, 0.0, UNIFORM)),
                Feature.of("copper", Stock.of(16.0, 10, -16, 112, 0.0, TRIANGLE)),
                Feature.of("iron", Stock.of(90.0, 9, 80, 384, 0.0, TRIANGLE)),
                Feature.of("gold", Stock.of(4.0, 9, -64, 32, 0.5, TRIANGLE)),
                Feature.of("redstone", Stock.of(4.0, 8, -64, 15, 0.0, UNIFORM)),
                Feature.of("lapis", Stock.of(2.0, 7, -32, 32, 0.0, TRIANGLE)),
                Feature.of("diamond", Stock.of(7.0, 4, -144, 16, 0.5, TRIANGLE)),
                Feature.of("emerald", Stock.of(4.0, 3, -64, 128, 0.0, UNIFORM)));

        private static final List<GapHost> GAP_CUSTOM = List.of(
                new GapHost("rocky_stone", SACRED, null, null, NO_FILTER),
                new GapHost("demon_rock", DEMON, null, null, NO_FILTER),
                new GapHost("makai_stone", DEMON, null, null, NO_FILTER),
                new GapHost("makai_strata_stone", DEMON, null, null, NO_FILTER),
                new GapHost("turquoise_rock", DEMON, 288, 348, NO_FILTER),
                new GapHost("hell_stone", OTHERWORLD, -64, 384, NO_FILTER),
                new GapHost("hell_deepstone", OTHERWORLD, -64, 384, NO_FILTER),
                new GapHost("beehay_rock", BEEHAY, 0, 64, NO_FILTER),
                new GapHost("beehay_rock_dark", BEEHAY, 0, 64, NO_FILTER),
                new GapHost("beehay_rock_deep", BEEHAY, 0, 64, NO_FILTER),
                new GapHost("beerus_stone", BEERUS, -64, 320, NO_FILTER),
                new GapHost("beerus_stone_trim", BEERUS, -64, 320, NO_FILTER),
                new GapHost("vampa_porous_rock", VAMPA, 0, 64, VAMPA_BIOMES));

        private static final List<GapFar> GAP_FAR = List.of(
                new GapFar("yardrat_stone", YARDRAT, "minecraft:stone", "stone", 0, 64),
                new GapFar("yardrat_deepslate", YARDRAT, "minecraft:deepslate", "deepslate", 0, 64),
                new GapFar("m2_stone", M2, "minecraft:stone", "stone", 0, 64),
                new GapFar("new_namek_stone", NEW_NAMEK, "minecraft:stone", "stone", 0, 64),
                new GapFar("new_namek_sandstone", NEW_NAMEK, "minecraft:sandstone", "ours", 0, 64),
                new GapFar("imecka_sandstone", IMECKA, "minecraft:sandstone", "ours", 0, 64),
                new GapFar("tuffle_sandstone", TUFFLE, "minecraft:sandstone", "ours", 0, 64),
                new GapFar("luud_terracotta", LUUD, "minecraft:terracotta", "ours", 0, 64),
                new GapFar("luud_red_sand", LUUD, "minecraft:red_sand", "ours", 0, 64));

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

            Stock withY(final int minY, final int maxY) {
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

    // Blockstates, models and the composed texture for every ore variant:
    // each texture is the host stone with the vanilla ore's specks stamped
    // over it, so the block reads as ore in its own surrounding stone.
    private static final class VariantAssets implements DataProvider {

        private final PackOutput.PathProvider blockstates;
        private final PackOutput.PathProvider blockModels;
        private final PackOutput.PathProvider itemModels;
        private final PackOutput.PathProvider textures;
        private final ExistingFileHelper existingFiles;

        private VariantAssets(final PackOutput output, final ExistingFileHelper existingFiles) {
            this.blockstates = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "blockstates");
            this.blockModels = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "models/block");
            this.itemModels = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "models/item");
            this.textures = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "textures/block");
            this.existingFiles = existingFiles;
        }

        @Override
        public CompletableFuture<?> run(final CachedOutput cache) {
            final List<CompletableFuture<?>> writes = new ArrayList<>();
            for (final String host : OreVariants.hosts()) {
                for (final String ore : OreVariants.ores()) {
                    final ResourceLocation block = new ResourceLocation(DragonMineZExpandedWorlds.MOD_ID,
                            OreVariants.pathOf(host, ore));
                    writes.add(DataProvider.saveStable(cache, blockstate(block), this.blockstates.json(block)));
                    writes.add(DataProvider.saveStable(cache, blockModel(block), this.blockModels.json(block)));
                    writes.add(DataProvider.saveStable(cache, itemModel(block), this.itemModels.json(block)));
                    writes.add(writePng(cache, this.textures.file(block, "png"), compose(host, ore)));
                }
            }
            return CompletableFuture.allOf(writes.toArray(CompletableFuture[]::new));
        }

        @Override
        public String getName() {
            return "Ore variant assets";
        }

        private static JsonObject blockstate(final ResourceLocation block) {
            final JsonObject model = new JsonObject();
            model.addProperty("model", DragonMineZExpandedWorlds.MOD_ID + ":block/" + block.getPath());
            final JsonObject variants = new JsonObject();
            variants.add("", model);
            final JsonObject json = new JsonObject();
            json.add("variants", variants);
            return json;
        }

        private static JsonObject blockModel(final ResourceLocation block) {
            final JsonObject textures = new JsonObject();
            textures.addProperty("all", DragonMineZExpandedWorlds.MOD_ID + ":block/" + block.getPath());
            final JsonObject json = new JsonObject();
            json.addProperty("parent", "minecraft:block/cube_all");
            json.add("textures", textures);
            return json;
        }

        private static JsonObject itemModel(final ResourceLocation block) {
            final JsonObject json = new JsonObject();
            json.addProperty("parent", DragonMineZExpandedWorlds.MOD_ID + ":block/" + block.getPath());
            return json;
        }

        // Host stone base with the vanilla ore's mineral pixels over it; the
        // speck mask is the pixel diff of the ore against vanilla stone.
        private byte[] compose(final String host, final String ore) {
            final BufferedImage base = asset(host, OreVariants.hostNamespace(host));
            final BufferedImage vanilla = asset(ore + "_ore", "minecraft");
            final BufferedImage stone = asset("stone", "minecraft");
            final int[] composed = new int[16 * 16];
            for (int i = 0; i < composed.length; i++) {
                final int x = i % 16;
                final int y = i / 16;
                final int speck = vanilla.getRGB(x, y);
                composed[i] = speck == stone.getRGB(x, y) ? base.getRGB(x, y) : speck;
            }
            return verifiedPng(composed);
        }

        // Round-trip check: a texture that does not decode back pixel for
        // pixel would break clients at load, far from any test here.
        private static byte[] verifiedPng(final int[] composed) {
            final byte[] encoded = png(composed);
            try (InputStream check = new ByteArrayInputStream(encoded)) {
                final BufferedImage decoded = ImageIO.read(check);
                if (decoded == null) {
                    throw new IllegalStateException("composed texture does not decode");
                }
                for (int i = 0; i < composed.length; i++) {
                    if (decoded.getRGB(i % 16, i / 16) != composed[i]) {
                        throw new IllegalStateException("composed texture round-trip mismatch at pixel " + i);
                    }
                }
            } catch (final IOException e) {
                throw new IllegalStateException("composed texture does not decode", e);
            }
            return encoded;
        }

        private BufferedImage asset(final String name, final String namespace) {
            final ResourceLocation id = new ResourceLocation(namespace, name);
            try (InputStream stream = new ByteArrayInputStream(source(id))) {
                final BufferedImage image = ImageIO.read(stream);
                if (image == null || image.getWidth() != 16 || image.getHeight() != 16) {
                    throw new IllegalStateException("source texture is not 16x16: " + id);
                }
                return image;
            } catch (final IOException e) {
                throw new IllegalStateException("unreadable source texture: " + id, e);
            }
        }

        // Vanilla textures live in the helper's packs, other mods' textures
        // on the datagen classpath or in the mod file FML already opened.
        private byte[] source(final ResourceLocation id) {
            try (InputStream stream = this.existingFiles.getResource(id, PackType.CLIENT_RESOURCES,
                    ".png", "textures/block").open()) {
                return stream.readAllBytes();
            } catch (final IOException fromHelper) {
                final String path = "assets/" + id.getNamespace() + "/textures/block/" + id.getPath() + ".png";
                final ClassLoader[] loaders = {VariantAssets.class.getClassLoader(),
                        Thread.currentThread().getContextClassLoader()};
                for (final ClassLoader loader : loaders) {
                    if (loader == null) {
                        continue;
                    }
                    final InputStream stream = loader.getResourceAsStream(path);
                    if (stream != null) {
                        try (InputStream in = stream) {
                            return in.readAllBytes();
                        } catch (final IOException e) {
                            throw new IllegalStateException("unreadable source texture: " + id, e);
                        }
                    }
                }
                final byte[] fromModFile = fromModFile(id, path);
                if (fromModFile != null) {
                    return fromModFile;
                }
                throw new IllegalStateException("missing source texture: " + id, fromHelper);
            }
        }

        private static byte[] fromModFile(final ResourceLocation id, final String path) {
            final ModContainer container = ModList.get().getModContainerById(id.getNamespace()).orElse(null);
            if (container == null) {
                return null;
            }
            final Path file = container.getModInfo().getOwningFile().getFile().getSecureJar()
                    .getPath("assets", id.getNamespace(), "textures", "block", id.getPath() + ".png");
            if (file == null || !Files.exists(file)) {
                return null;
            }
            try (InputStream stream = Files.newInputStream(file)) {
                return stream.readAllBytes();
            } catch (final IOException e) {
                throw new IllegalStateException("unreadable source texture: " + id, e);
            }
        }

        private static CompletableFuture<?> writePng(final CachedOutput cache, final Path path, final byte[] png) {
            try {
                cache.writeIfNeeded(path, png, Hashing.sha256().hashBytes(png));
                return CompletableFuture.completedFuture(null);
            } catch (final IOException e) {
                return CompletableFuture.failedFuture(e);
            }
        }

        // PNG of filter-0 rows inside zlib stored blocks: byte-identical on
        // every platform and JDK vendor, which the CI drift gate requires.
        private static byte[] png(final int[] argb) {
            final int width = 16;
            final int height = argb.length / width;
            final byte[] raw = new byte[height * (1 + width * 4)];
            int at = 0;
            for (int y = 0; y < height; y++) {
                raw[at++] = 0;
                for (int x = 0; x < width; x++) {
                    final int pixel = argb[y * width + x];
                    raw[at++] = (byte) (pixel >>> 16);
                    raw[at++] = (byte) (pixel >>> 8);
                    raw[at++] = (byte) pixel;
                    raw[at++] = (byte) (pixel >>> 24);
                }
            }
            if (raw.length > 0xFFFF) {
                throw new IllegalStateException("texture too large to encode");
            }
            final byte[] idat = new byte[7 + raw.length + 4];
            idat[0] = 0x78;
            idat[1] = 0x01;
            idat[2] = 0x01;
            idat[3] = (byte) raw.length;
            idat[4] = (byte) (raw.length >>> 8);
            idat[5] = (byte) ~raw.length;
            idat[6] = (byte) (~raw.length >>> 8);
            System.arraycopy(raw, 0, idat, 7, raw.length);
            final Adler32 adler = new Adler32();
            adler.update(raw);
            final long sum = adler.getValue();
            final int tail = 7 + raw.length;
            idat[tail] = (byte) (sum >>> 24);
            idat[tail + 1] = (byte) (sum >>> 16);
            idat[tail + 2] = (byte) (sum >>> 8);
            idat[tail + 3] = (byte) sum;
            final byte[] ihdr = new byte[13];
            ihdr[2] = (byte) (width >>> 8);
            ihdr[3] = (byte) width;
            ihdr[6] = (byte) (height >>> 8);
            ihdr[7] = (byte) height;
            ihdr[8] = 8;
            ihdr[9] = 6;
            return concat(PNG_SIGNATURE, chunk("IHDR", ihdr), chunk("IDAT", idat), chunk("IEND", new byte[0]));
        }

        private static byte[] chunk(final String type, final byte[] data) {
            final byte[] out = new byte[12 + data.length];
            out[0] = (byte) (data.length >>> 24);
            out[1] = (byte) (data.length >>> 16);
            out[2] = (byte) (data.length >>> 8);
            out[3] = (byte) data.length;
            for (int i = 0; i < 4; i++) {
                out[4 + i] = (byte) type.charAt(i);
            }
            System.arraycopy(data, 0, out, 8, data.length);
            final CRC32 crc = new CRC32();
            crc.update(out, 4, 4 + data.length);
            final long sum = crc.getValue();
            final int tail = 8 + data.length;
            out[tail] = (byte) (sum >>> 24);
            out[tail + 1] = (byte) (sum >>> 16);
            out[tail + 2] = (byte) (sum >>> 8);
            out[tail + 3] = (byte) sum;
            return out;
        }

        private static byte[] concat(final byte[]... parts) {
            int size = 0;
            for (final byte[] part : parts) {
                size += part.length;
            }
            final byte[] out = new byte[size];
            int at = 0;
            for (final byte[] part : parts) {
                System.arraycopy(part, 0, out, at, part.length);
                at += part.length;
            }
            return out;
        }

        private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
    }

    // Vanilla ore loot: silk touch yields the block, otherwise the drop with
    // fortune and explosion decay - the helpers are vanilla's own tables.
    private static final class VariantBlockLoot extends BlockLootSubProvider {

        private VariantBlockLoot() {
            super(Set.of(), FeatureFlags.REGISTRY.allFlags());
        }

        @Override
        protected void generate() {
            for (final String host : OreVariants.hosts()) {
                for (final String ore : OreVariants.ores()) {
                    final Block block = OreVariants.block(host, ore);
                    switch (ore) {
                        case "coal" -> add(block, b -> createOreDrop(b, Items.COAL));
                        case "copper" -> add(block, this::createCopperOreDrops);
                        case "iron" -> add(block, b -> createOreDrop(b, Items.RAW_IRON));
                        case "gold" -> add(block, b -> createOreDrop(b, Items.RAW_GOLD));
                        case "diamond" -> add(block, b -> createOreDrop(b, Items.DIAMOND));
                        case "emerald" -> add(block, b -> createOreDrop(b, Items.EMERALD));
                        case "lapis" -> add(block, this::createLapisOreDrops);
                        case "redstone" -> add(block, this::createRedstoneOreDrops);
                        default -> throw new IllegalStateException("unknown ore " + ore);
                    }
                }
            }
        }

        @Override
        protected Iterable<Block> getKnownBlocks() {
            final List<Block> blocks = new ArrayList<>();
            for (final String host : OreVariants.hosts()) {
                for (final String ore : OreVariants.ores()) {
                    blocks.add(OreVariants.block(host, ore));
                }
            }
            return blocks;
        }
    }

    // Block tags: the vanilla ore tag and tool tier tags, plus the Forge
    // per-ore interop tags other mods' processing reads.
    private static final class VariantBlockTags extends BlockTagsProvider {

        private VariantBlockTags(final PackOutput output, final CompletableFuture<HolderLookup.Provider> lookup,
                final ExistingFileHelper existingFileHelper) {
            super(output, lookup, DragonMineZExpandedWorlds.MOD_ID, existingFileHelper);
        }

        @Override
        protected void addTags(final HolderLookup.Provider provider) {
            for (final String host : OreVariants.hosts()) {
                for (final String ore : OreVariants.ores()) {
                    final Block block = OreVariants.block(host, ore);
                    tag(OreVariants.blockTag(ore)).add(block);
                    tag(OreVariants.forgeBlockTag(ore)).add(block);
                    tag(BlockTags.MINEABLE_WITH_PICKAXE).add(block);
                    tag(OreVariants.stoneToolTier(ore)
                            ? BlockTags.NEEDS_STONE_TOOL : BlockTags.NEEDS_IRON_TOOL).add(block);
                }
            }
        }
    }

    // Item tags: the vanilla ore tag and the Forge interop tag per ore type.
    private static final class VariantItemTags extends ItemTagsProvider {

        private VariantItemTags(final PackOutput output, final CompletableFuture<HolderLookup.Provider> lookup,
                final CompletableFuture<TagsProvider.TagLookup<Block>> blockTags,
                final ExistingFileHelper existingFileHelper) {
            super(output, lookup, blockTags, DragonMineZExpandedWorlds.MOD_ID, existingFileHelper);
        }

        @Override
        protected void addTags(final HolderLookup.Provider provider) {
            for (final String host : OreVariants.hosts()) {
                for (final String ore : OreVariants.ores()) {
                    tag(OreVariants.itemTag(ore)).add(OreVariants.block(host, ore).asItem());
                    tag(OreVariants.forgeItemTag(ore)).add(OreVariants.block(host, ore).asItem());
                }
            }
        }
    }

    // Smelting and blasting for the ore blocks vanilla itself can smelt;
    // copper, iron and gold smelt from their raw drops instead.
    private static final class VariantRecipes extends RecipeProvider {

        private static final Map<String, Smelt> SMELTABLE = Map.of(
                "coal", new Smelt(Items.COAL, 0.1F),
                "lapis", new Smelt(Items.LAPIS_LAZULI, 0.2F),
                "diamond", new Smelt(Items.DIAMOND, 1.0F),
                "emerald", new Smelt(Items.EMERALD, 1.0F),
                "redstone", new Smelt(Items.REDSTONE, 0.7F));

        private VariantRecipes(final PackOutput output) {
            super(output);
        }

        @Override
        protected void buildRecipes(final Consumer<FinishedRecipe> consumer) {
            for (final String host : OreVariants.hosts()) {
                for (final String ore : OreVariants.ores()) {
                    final Smelt smelt = SMELTABLE.get(ore);
                    if (smelt == null) {
                        continue;
                    }
                    final String path = OreVariants.pathOf(host, ore);
                    final Block block = OreVariants.block(host, ore);
                    SimpleCookingRecipeBuilder.smelting(Ingredient.of(block), RecipeCategory.MISC,
                                    smelt.result(), smelt.experience(), 200)
                            .group(ore)
                            .unlockedBy("has_" + path, has(block))
                            .save(consumer, new ResourceLocation(DragonMineZExpandedWorlds.MOD_ID,
                                    ore + "_from_smelting_" + path));
                    SimpleCookingRecipeBuilder.blasting(Ingredient.of(block), RecipeCategory.MISC,
                                    smelt.result(), smelt.experience(), 100)
                            .group(ore)
                            .unlockedBy("has_" + path, has(block))
                            .save(consumer, new ResourceLocation(DragonMineZExpandedWorlds.MOD_ID,
                                    ore + "_from_blasting_" + path));
                }
            }
        }

        private record Smelt(Item result, float experience) {
        }
    }
}
//?} else {
/*public final class ExpandedWorldsDataGen {
}
 *///?}
