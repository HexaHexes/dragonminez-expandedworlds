package org.bitwisemadness.dragonminezexpandedworlds.gametest;

//? if forge {
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.biome.CheckerboardColumnBiomeSource;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.bitwisemadness.dragonminezexpandedworlds.DragonMineZExpandedWorlds;
import org.bitwisemadness.dragonminezexpandedworlds.OreVariants;
import org.bitwisemadness.dragonminezexpandedworlds.datagen.ShopTraders;
//?}

/**
 * The release-gate suite (issue #6): this node is where DragonMine Z, DMZ
 * Sparking and OreSpawn actually load, so these tests can see what they
 * assert - the variant blocks and their tags, the packaged provider
 * profile, and the suppression set that keeps stock generation dead.
 *
 * <p>Keep the {@code expectedTests} count in {@code build.forge.gradle} in
 * sync with the number of {@code @GameTest} methods here, or the harness
 * fails the run.</p>
 */
//? if forge {
@GameTestHolder(DragonMineZExpandedWorlds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ForgeSmokeGameTests {

    private ForgeSmokeGameTests() {
    }

    // The mod is loaded and the empty structure template resolves.
    @GameTest(template = "empty")
    public static void mod_loads(GameTestHelper helper) {
        helper.succeed();
    }

    // Every host x ore variant registers its block and item with its tags.
    @GameTest(template = "empty")
    public static void ore_variants_registered(GameTestHelper helper) {
        for (final String host : OreVariants.hosts()) {
            for (final String ore : OreVariants.ores()) {
                final String path = OreVariants.pathOf(host, ore);
                final ResourceLocation id =
                        ResourceLocation.fromNamespaceAndPath(DragonMineZExpandedWorlds.MOD_ID, path);
                final Optional<Holder.Reference<Block>> blockHolder = BuiltInRegistries.BLOCK
                        .getHolder(ResourceKey.create(Registries.BLOCK, id));
                helper.assertTrue(blockHolder.isPresent(), "block not registered: " + id);
                final Holder.Reference<Block> block = blockHolder.orElseThrow();
                helper.assertTrue(block.is(OreVariants.blockTag(ore)),
                        "missing " + OreVariants.blockTag(ore) + " on " + path);
                helper.assertTrue(block.is(OreVariants.forgeBlockTag(ore)),
                        "missing forge ore tag on " + path);
                helper.assertTrue(block.is(BlockTags.MINEABLE_WITH_PICKAXE),
                        "missing mineable/pickaxe on " + path);
                helper.assertTrue(block.is(OreVariants.stoneToolTier(ore)
                        ? BlockTags.NEEDS_STONE_TOOL : BlockTags.NEEDS_IRON_TOOL),
                        "missing tool tier tag on " + path);
                final Optional<Holder.Reference<Item>> itemHolder = BuiltInRegistries.ITEM
                        .getHolder(ResourceKey.create(Registries.ITEM, id));
                helper.assertTrue(itemHolder.isPresent(), "item not registered: " + id);
                final Holder.Reference<Item> item = itemHolder.orElseThrow();
                helper.assertTrue(item.is(OreVariants.itemTag(ore)),
                        "missing item ore tag on " + path);
                helper.assertTrue(item.is(OreVariants.forgeItemTag(ore)),
                        "missing forge item ore tag on " + path);
            }
        }
        helper.succeed();
    }

    // Every ore variant ships its composed host-matched texture.
    @GameTest(template = "empty")
    public static void ore_textures_exist(GameTestHelper helper) {
        for (final String host : OreVariants.hosts()) {
            for (final String ore : OreVariants.ores()) {
                final String path = "/assets/dragonminez_expandedworlds/textures/block/"
                        + OreVariants.pathOf(host, ore) + ".png";
                helper.assertTrue(ForgeSmokeGameTests.class.getResource(path) != null,
                        "missing texture " + path);
            }
        }
        helper.succeed();
    }

    // The suppression modifier and both strip tags ship and carry steps.
    @GameTest(template = "empty")
    public static void suppression_steps_stripped(GameTestHelper helper) {
        final JsonObject modifier = readJson(helper,
                "/data/dragonminez_expandedworlds/forge/biome_modifier/strip_stock_ores.json");
        helper.assertTrue("forge:remove_features".equals(modifier.get("type").getAsString()),
                "suppression modifier has the wrong type");
        helper.assertTrue(modifier.get("features").getAsString().startsWith("#"),
                "suppression should target its feature tag, not a bare list");
        final JsonArray biomes = readJson(helper,
                "/data/dragonminez_expandedworlds/tags/worldgen/biome/strip_stock_ores.json")
                .getAsJsonArray("values");
        helper.assertTrue(biomes.size() >= 10, "biome strip tag lost the stock biomes");
        final JsonArray features = readJson(helper,
                "/data/dragonminez_expandedworlds/tags/worldgen/placed_feature/strip_stock_ores.json")
                .getAsJsonArray("values");
        helper.assertTrue(features.size() >= 30, "feature strip tag lost the stock steps");
        helper.succeed();
    }

    // The packaged OreSpawn provider parses and carries both rule families.
    @GameTest(template = "empty")
    public static void provider_profile_parses(GameTestHelper helper) {
        final JsonObject provider = readJson(helper,
                "/data/dragonminez_expandedworlds/orespawn/provider.json");
        final JsonObject ores = provider.getAsJsonObject("ores");
        helper.assertTrue(ores != null && ores.size() >= 200, "provider carries too few rules");
        helper.assertTrue(ores.has("dragonminez_expandedworlds:stock/namek_stone_coal"),
                "stock rule family missing from the provider");
        helper.assertTrue(ores.has("dragonminez_expandedworlds:gap/rocky_stone_coal"),
                "gap rule family missing from the provider");
        helper.succeed();
    }

    // ---- Issue #18: the seven-world village expansion --------------------

    // Our same-path copies must be the ones the server reads: vanilla sits
    // at the pack-list bottom and our required priority pack must beat DMZ's
    // and Sparking's files (the probe names the winning pack on failure).
    @GameTest(template = "empty")
    public static void village_overrides_take_priority(GameTestHelper helper) {
        final ResourceManager resources =
                helper.getLevel().getServer().getResourceManager();
        final List<String> probes = List.of(
                "minecraft:worldgen/template_pool/village/plains/houses.json",
                "dmzsparking:dimension/new_namek.json",
                "dmzsparking:dimension/new_planet_vegeta.json",
                "dmzsparking:dimension/yardrat.json",
                "dragonminez:worldgen/structure_set/demon_village.json",
                "dmzsparking:worldgen/structure_set/vegeta_dorf.json");
        final List<String> problems = new ArrayList<>();
        for (final String probe : probes) {
            final Optional<Resource> resource =
                    resources.getResource(ResourceLocation.parse(probe));
            if (resource.isEmpty()) {
                problems.add(probe + " MISSING");
                continue;
            }
            final String pack = resource.get().sourcePackId();
            // Our files load from the base mod pack (its id is the mod file
            // name, "main" in dev) or from the priority pack; anything else
            // means a foreign pack won the same-path contest.
            if (!pack.contains(DragonMineZExpandedWorlds.MOD_ID)
                    && !"main".equals(pack)) {
                problems.add(probe + " loaded from " + pack + ", expected our pack");
            }
        }
        if (!problems.isEmpty()) {
            final List<String> packs = new ArrayList<>();
            resources.listPacks().forEach(pack -> packs.add(pack.packId()));
            problems.add("pack order (first = checked last): " + packs);
        }
        helper.assertTrue(problems.isEmpty(), String.join(" ;; ", problems));
        helper.succeed();
    }

    // Every structure and set this issue ships is registered. A set or pool
    // that failed to parse would have stopped the boot, so registration is
    // the parse gate for the whole village program.
    @GameTest(template = "empty")
    public static void village_structures_registered(GameTestHelper helper) {
        final RegistryAccess access = helper.getLevel().registryAccess();
        final Registry<StructureSet> sets =
                access.registryOrThrow(Registries.STRUCTURE_SET);
        for (final String set : List.of("sprawl", "new_namek_islands",
                "vegeta_village", "new_vegeta_village", "yardrat_village",
                "demon_realm_village")) {
            helper.assertTrue(sets.getHolder(structureKey(Registries.STRUCTURE_SET, set))
                    .isPresent(), "structure set not registered: " + set);
        }
        final Registry<Structure> structures =
                access.registryOrThrow(Registries.STRUCTURE);
        for (final String structure : List.of("new_namek_ajissa_island",
                "new_namek_sacred_island", "vegeta_village",
                "new_vegeta_village", "yardrat_village", "demon_realm_village")) {
            helper.assertTrue(structures.getHolder(structureKey(Registries.STRUCTURE, structure))
                    .isPresent(), "structure not registered: " + structure);
        }
        for (final String biome : List.of("plains", "desert", "savanna", "snowy", "taiga")) {
            for (final String style : List.of("rustic", "modern")) {
                final String id = "sprawl_" + biome + "_" + style;
                helper.assertTrue(structures.getHolder(structureKey(Registries.STRUCTURE, id))
                        .isPresent(), "sprawl structure not registered: " + id);
            }
        }
        helper.succeed();
    }

    // Every template pool in every pack resolves its single-pool elements to
    // loadable NBT - ours, the vendored pieces, DMZ's in-place houses, the
    // vanilla village pieces - via the server resource manager.
    @GameTest(template = "empty")
    public static void village_pools_resolve_templates(GameTestHelper helper) {
        final StructureTemplateManager templates =
                helper.getLevel().getServer().getStructureManager();
        final ResourceManager resources =
                helper.getLevel().getServer().getResourceManager();
        final Map<ResourceLocation, Resource> pools = resources.listResources(
                "worldgen/template_pool", id -> id.getPath().endsWith(".json"));
        // The pools this issue owns must be among them (presence is asserted
        // by stripped id; the map keys carry the file extension).
        final List<String> required = List.of(
                "dragonminez_expandedworlds:worldgen/template_pool/sprawl/start",
                "dragonminez_expandedworlds:worldgen/template_pool/vegeta/start",
                "dragonminez_expandedworlds:worldgen/template_pool/new_vegeta/start",
                "dragonminez_expandedworlds:worldgen/template_pool/yardrat/start",
                "dragonminez_expandedworlds:worldgen/template_pool/demon/start",
                "dragonminez_expandedworlds:worldgen/template_pool/new_namek/ajissa_start",
                "dragonminez_expandedworlds:worldgen/template_pool/new_namek/sacred_start",
                "dragonminez:worldgen/template_pool/village_ajissa/buildings",
                "minecraft:worldgen/template_pool/village/plains/houses");
        final List<String> present = new ArrayList<>();
        pools.keySet().forEach(id -> present.add(
                id.getPath().endsWith(".json")
                        ? id.withPath(id.getPath().substring(0,
                                id.getPath().length() - ".json".length())).toString()
                        : id.toString()));
        for (final String pool : required) {
            helper.assertTrue(present.contains(pool),
                    "pool not loaded: " + pool);
        }
        int resolved = 0;
        for (final Map.Entry<ResourceLocation, Resource> entry : pools.entrySet()) {
            try {
                final JsonObject pool = JsonParser.parseReader(entry.getValue().openAsReader())
                        .getAsJsonObject();
                // Resolution is asserted for the pools this issue owns;
                // vanilla's untouched pools are out of scope (1.20.1 ships
                // its own dangling ancient-city element, skipped at gen).
                final ResourceLocation poolId = entry.getKey();
                final boolean ours = poolId.getNamespace().equals(VillageIdentity.MOD)
                        || poolId.getNamespace().equals("dragonminez")
                        || poolId.getNamespace().equals("dmzsparking")
                        || poolId.getPath().startsWith("worldgen/template_pool/village/");
                if (ours) {
                    for (final JsonElement row : pool.getAsJsonArray("elements")) {
                        final JsonObject element =
                                row.getAsJsonObject().getAsJsonObject("element");
                        if (!"minecraft:single_pool_element".equals(
                                element.get("element_type").getAsString())) {
                            continue;
                        }
                        final ResourceLocation location =
                                ResourceLocation.parse(element.get("location").getAsString());
                        helper.assertTrue(templates.get(location).isPresent(),
                                poolId + " references missing template " + location);
                    }
                }
                resolved++;
            } catch (final IOException e) {
                throw new IllegalStateException("unreadable pool " + entry.getKey(), e);
            }
        }
        helper.assertTrue(resolved >= 50, "expected the full pool set, found " + resolved);
        helper.succeed();
    }

    // Content contracts: per-world palettes, demon streets on DMZ's door
    // identity, optional-only tags, and the flat allowlists holding our
    // sets at runtime (the pack-order proof for the dimension copies).
    @GameTest(template = "empty")
    public static void village_worlds_content(GameTestHelper helper) {
        assertPalette(helper, "demon/house.nbt",
                "dragonminez:adobe_bricks", "minecraft:orange_stained_glass_pane");
        assertPalette(helper, "yardrat/house.nbt",
                "minecraft:quartz_block", "minecraft:purpur_block");
        assertPalette(helper, "new_vegeta/street_straight.nbt",
                "minecraft:smooth_quartz_block");
        assertPalette(helper, "vegeta/street_straight.nbt", "minecraft:sandstone");
        assertPalette(helper, "new_namek/ajissa_island.nbt",
                "dragonminez:namek_grass_block");
        helper.assertTrue(hasJigsawTarget(helper, "demon/street_straight.nbt",
                        VillageIdentity.DMZ_DOOR),
                "demon streets no longer target " + VillageIdentity.DMZ_DOOR);
        assertOptionalTag(helper, "demon_worlds", 3);
        assertOptionalTag(helper, "new_vegeta_worlds", 1);
        assertOptionalTag(helper, "yardrat_worlds", 1);
        final Registry<LevelStem> stems =
                helper.getLevel().registryAccess().registryOrThrow(Registries.LEVEL_STEM);
        final List<String> allowlists = new ArrayList<>();
        collectAllowlist(helper, stems, allowlists, "dmzsparking:yardrat",
                VillageIdentity.MOD + ":yardrat_village");
        collectAllowlist(helper, stems, allowlists, "dmzsparking:new_planet_vegeta",
                VillageIdentity.MOD + ":new_vegeta_village");
        helper.assertTrue(allowlists.isEmpty(), String.join(" ;; ", allowlists));
        helper.succeed();
    }

    /** Identities and ids the village content is contracted by. */
    private static final class VillageIdentity {
        private static final String MOD = DragonMineZExpandedWorlds.MOD_ID;
        private static final String DMZ_DOOR = "dragonminez:building_entrance";

        private VillageIdentity() {
        }
    }

    private static <T> ResourceKey<T> structureKey(final ResourceKey<Registry<T>> registry,
                                                   final String path) {
        return ResourceKey.create(registry,
                ResourceLocation.fromNamespaceAndPath(VillageIdentity.MOD, path));
    }

    /** Asserts the template's palette carries the given block ids. */
    private static void assertPalette(final GameTestHelper helper, final String template,
                                      final String... blocks) {
        final CompoundTag root = readTemplate(helper, template);
        final ListTag palette = root.getList("palette", Tag.TAG_COMPOUND);
        final Set<String> names = new HashSet<>();
        for (int i = 0; i < palette.size(); i++) {
            names.add(palette.getCompound(i).getString("Name"));
        }
        for (final String block : blocks) {
            helper.assertTrue(names.contains(block),
                    template + " palette is missing " + block);
        }
    }

    /** Whether any jigsaw block in the template targets the given identity. */
    private static boolean hasJigsawTarget(final GameTestHelper helper,
                                           final String template, final String target) {
        final CompoundTag root = readTemplate(helper, template);
        final ListTag blocks = root.getList("blocks", Tag.TAG_COMPOUND);
        for (int i = 0; i < blocks.size(); i++) {
            final CompoundTag nbt = blocks.getCompound(i).getCompound("nbt");
            if (nbt.contains("target") && target.equals(nbt.getString("target"))) {
                return true;
            }
        }
        return false;
    }

    private static CompoundTag readTemplate(final GameTestHelper helper,
                                            final String template) {
        final String path = "/data/" + VillageIdentity.MOD + "/structures/" + template;
        try (InputStream stream = ForgeSmokeGameTests.class.getResourceAsStream(path)) {
            helper.assertTrue(stream != null, "missing template " + path);
            return NbtIo.readCompressed(stream);
        } catch (final IOException e) {
            throw new IllegalStateException("unreadable template " + path, e);
        }
    }

    /** A shipped biome tag binds the given count of optional-only entries. */
    private static void assertOptionalTag(final GameTestHelper helper, final String tag,
                                          final int expected) {
        final JsonObject json = readJson(helper,
                "/data/" + VillageIdentity.MOD + "/tags/worldgen/biome/" + tag + ".json");
        final JsonArray values = json.getAsJsonArray("values");
        helper.assertTrue(values.size() == expected,
                tag + " tag carries " + values.size() + " entries, expected " + expected);
        for (final JsonElement value : values) {
            helper.assertTrue(value.getAsJsonObject().has("required")
                            && !value.getAsJsonObject().get("required").getAsBoolean(),
                    tag + " tag entry is not optional: " + value);
        }
    }

    /** The flat dimension's runtime allowlist holds the given structure sets. */
    private static void collectAllowlist(final GameTestHelper helper,
                                         final Registry<LevelStem> stems,
                                         final List<String> problems,
                                         final String dimension,
                                         final String... expected) {
        final Optional<Holder.Reference<LevelStem>> stem =
                stems.getHolder(ResourceKey.create(Registries.LEVEL_STEM,
                        ResourceLocation.parse(dimension)));
        if (stem.isEmpty()) {
            problems.add(dimension + " not registered");
            return;
        }
        if (!(stem.get().value().generator() instanceof FlatLevelSource flat)) {
            problems.add(dimension + " is no longer a flat world");
            return;
        }
        final Optional<HolderSet<StructureSet>> overrides =
                flat.settings().structureOverrides();
        if (overrides.isEmpty()) {
            problems.add(dimension + " has no structure allowlist - is our override missing?");
            return;
        }
        for (final String set : expected) {
            final ResourceKey<StructureSet> key = ResourceKey.create(
                    Registries.STRUCTURE_SET, ResourceLocation.parse(set));
            if (overrides.get().stream().noneMatch(holder -> holder.is(key))) {
                final List<String> actual = new ArrayList<>();
                overrides.get().stream().forEach(holder -> actual.add(
                        holder.value().toString()));
                problems.add(dimension + " allowlist is missing " + set
                        + " (holds: " + actual + ")");
            }
        }
    }

    // Issue #18: traders well-formed, no quest-exclusive good leaked into
    // a trade table. Shops are found by palette so new types stay covered;
    // the wiring pins prove the city pools and per-biome fix landed.
    @GameTest(template = "empty")
    public static void shop_traders_baked(GameTestHelper helper) {
        final ResourceManager resources =
                helper.getLevel().getServer().getResourceManager();
        final Map<ResourceLocation, Resource> templates = resources.listResources(
                "structures",
                id -> DragonMineZExpandedWorlds.MOD_ID.equals(id.getNamespace()));
        int shops = 0;
        for (final Map.Entry<ResourceLocation, Resource> entry : templates.entrySet()) {
            try (InputStream stream = entry.getValue().open()) {
                final CompoundTag root = NbtIo.readCompressed(stream);
                if (!paletteHasLc(root)) {
                    continue;
                }
                shops++;
                assertShopTraders(helper, entry.getKey(), root);
            } catch (final IOException e) {
                throw new IllegalStateException("unreadable template " + entry.getKey(), e);
            }
        }
        helper.assertTrue(shops >= 70, "expected the full shop set, found " + shops);
        // The city-only pools exist and the vendored cities joint into them;
        // a biome centre reaches its own streets, not the plains root.
        final Registry<StructureTemplatePool> pools = helper.getLevel().registryAccess()
                .registryOrThrow(Registries.TEMPLATE_POOL);
        for (final String pool : List.of("sprawl/modern/city/streets",
                "sprawl/modern/city/houses")) {
            helper.assertTrue(pools.getHolder(ResourceKey.create(Registries.TEMPLATE_POOL,
                            ResourceLocation.fromNamespaceAndPath(
                                    DragonMineZExpandedWorlds.MOD_ID, pool)))
                    .isPresent(), "city pool not registered: " + pool);
        }
        helper.assertTrue(hasJigsawPool(helper, "sprawl/desert/center.nbt",
                        VillageIdentity.MOD + ":sprawl/desert/streets"),
                "desert centre no longer reaches the desert street pool");
        helper.succeed();
    }

    // Issue #19: the rebuilt new namek - noise generator, checkerboard
    // grid, their fixed dorf chunk still on their biome. Cells are 512
    // blocks (scale 5), index = floorMod(cellX + cellZ, 5) over the list.
    @GameTest(template = "empty")
    public static void new_namek_biome_alignment(GameTestHelper helper) {
        final ServerLevel level = helper.getLevel().getServer().getLevel(
                ResourceKey.create(Registries.DIMENSION,
                        ResourceLocation.parse("dmzsparking:new_namek")));
        helper.assertTrue(level != null, "new namek dimension is not loaded");
        final ChunkGenerator generator = level.getChunkSource().getGenerator();
        helper.assertTrue(generator instanceof NoiseBasedChunkGenerator,
                "new namek is no longer a noise generator");
        final BiomeSource source = generator.getBiomeSource();
        helper.assertTrue(source instanceof CheckerboardColumnBiomeSource,
                "new namek's biome source is not a checkerboard");
        // Their dorf plaza (14,-6) and arrival pad (-62,70) - the dorf's
        // own valid-biome gate sits on the plaza.
        assertBiome(helper, source, 14, -6, "dmzsparking:new_namek");
        assertBiome(helper, source, -62, 70, "dmzsparking:new_namek");
        // Our island stripes: cells (1,0) and (2,0) at 512 blocks each.
        assertBiome(helper, source, 600, 100,
                VillageIdentity.MOD + ":ajissa_island");
        assertBiome(helper, source, 1100, 100,
                VillageIdentity.MOD + ":sacred_island");
        // Without the land feature at step 0 their island cells would be
        // bare noise floor - both shipped biomes must carry it.
        for (final String biome : List.of("ajissa_island", "sacred_island")) {
            final JsonObject json = readJson(helper, "/data/" + VillageIdentity.MOD
                    + "/worldgen/biome/" + biome + ".json");
            final JsonArray land =
                    json.getAsJsonArray("features").get(0).getAsJsonArray();
            helper.assertTrue(land.size() == 1
                            && "dmzsparking:new_namek_land"
                            .equals(land.get(0).getAsString()),
                    biome + " does not carry the land feature at step 0");
        }
        // Generate the dorf chunk: noise floor, their land feature and
        // the dorf's fixed placement must all run; the exclusion zone
        // keeps our islands off this column, so it is only their terrain.
        level.getChunk(0, -1);
        helper.assertTrue(!level.getBlockState(new BlockPos(14, 70, -6)).isAir(),
                "the dorf plaza column has no terrain after generation");
        helper.succeed();
    }

    private static void assertBiome(final GameTestHelper helper,
                                    final BiomeSource source,
                                    final int blockX, final int blockZ,
                                    final String expected) {
        final Holder<Biome> biome =
                source.getNoiseBiome(blockX >> 2, 70 >> 2, blockZ >> 2,
                Climate.empty());
        final String id = biome.unwrapKey().map(key -> key.location().toString())
                .orElse("<unkeyed>");
        helper.assertTrue(expected.equals(id),
                "biome at (" + blockX + "," + blockZ + ") is " + id
                        + ", expected " + expected);
    }

    private static boolean paletteHasLc(final CompoundTag root) {
        final ListTag palette = root.getList("palette", Tag.TAG_COMPOUND);
        for (int i = 0; i < palette.size(); i++) {
            if (palette.getCompound(i).getString("Name")
                    .startsWith("lightmanscurrency:")) {
                return true;
            }
        }
        return false;
    }

    private static void assertShopTraders(final GameTestHelper helper,
                                          final ResourceLocation template,
                                          final CompoundTag root) {
        final ListTag blocks = root.getList("blocks", Tag.TAG_COMPOUND);
        int traders = 0;
        for (int i = 0; i < blocks.size(); i++) {
            final CompoundTag nbt = blocks.getCompound(i).getCompound("nbt");
            if (!nbt.contains("CustomTrader")) {
                continue;
            }
            traders++;
            final CompoundTag custom = nbt.getCompound("CustomTrader");
            helper.assertTrue("lightmanscurrency:item_trader"
                            .equals(custom.getString("Type")),
                    template + ": wrong trader Type " + custom.getString("Type"));
            helper.assertTrue(custom.getBoolean("Creative"),
                    template + ": trader is not creative");
            helper.assertTrue(!custom.contains("Location"),
                    template + ": baked Location would skip registration");
            final ListTag trades = custom.getList("Trades", Tag.TAG_COMPOUND);
            helper.assertTrue(nbt.getInt("TradeCount") == trades.size(),
                    template + ": TradeCount disagrees with the trade list");
            helper.assertTrue(!trades.isEmpty(), template + ": trader has no trades");
            for (int t = 0; t < trades.size(); t++) {
                final CompoundTag trade = trades.getCompound(t);
                final CompoundTag price = trade.getCompound("Price");
                helper.assertTrue("lightmanscurrency:coins"
                                .equals(price.getString("type")),
                        template + ": price is not coin-denominated");
                final String chain = price.getString("Chain");
                helper.assertTrue(ShopTraders.CHAIN_ZENI.equals(chain)
                                || ShopTraders.CHAIN_POL.equals(chain)
                                || ShopTraders.CHAIN_DOKURO.equals(chain),
                        template + ": unexpected price chain " + chain);
                final String coin = price.getList("Value", Tag.TAG_COMPOUND)
                        .getCompound(0).getString("Coin");
                helper.assertTrue(coin.startsWith("dragonminez_lightmans:" + chain + "_")
                                || coin.startsWith("lightmanscurrency:coin_"),
                        template + ": coin " + coin + " does not belong to " + chain);
                final String item = trade.getList("Items", Tag.TAG_COMPOUND)
                        .getCompound(0).getString("id");
                helper.assertTrue(!item.isEmpty(), template + ": empty sell item");
                helper.assertTrue(!ShopTraders.EXCLUDED.contains(item),
                        template + ": quest-exclusive good in a trade: " + item);
                helper.assertTrue("SALE".equals(trade.getString("TradeDirection")),
                        template + ": unexpected trade direction");
            }
        }
        helper.assertTrue(traders > 0, template + ": shop palette without traders");
    }

    /** Whether any jigsaw joint in the template pools into the given pool. */
    private static boolean hasJigsawPool(final GameTestHelper helper,
                                         final String template, final String pool) {
        final CompoundTag root = readTemplate(helper, template);
        final ListTag blocks = root.getList("blocks", Tag.TAG_COMPOUND);
        for (int i = 0; i < blocks.size(); i++) {
            final CompoundTag nbt = blocks.getCompound(i).getCompound("nbt");
            if (nbt.contains("pool") && pool.equals(nbt.getString("pool"))) {
                return true;
            }
        }
        return false;
    }

    private static JsonObject readJson(final GameTestHelper helper, final String path) {
        try (InputStream stream = ForgeSmokeGameTests.class.getResourceAsStream(path)) {
            if (stream == null) {
                helper.fail("missing packaged resource " + path);
            }
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
                    .getAsJsonObject();
        } catch (final IOException e) {
            throw new IllegalStateException("unreadable packaged resource " + path, e);
        }
    }
}
//?}
