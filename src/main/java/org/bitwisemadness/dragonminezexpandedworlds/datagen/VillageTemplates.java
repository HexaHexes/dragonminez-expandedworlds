package org.bitwisemadness.dragonminezexpandedworlds.datagen;

//? if forge {

import com.google.common.hash.Hashing;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import org.bitwisemadness.dragonminezexpandedworlds.DragonMineZExpandedWorlds;

/**
 * The vendored-town stage of the overworld sprawl (issue #18): Sparking's
 * city and town templates are monolithic - no jigsaw joints - so they cannot
 * grow streets. This provider reads the committed inputs under
 * {@code src/datagen/vendor/structures/}, injects a jigsaw block at every
 * door (the door itself becomes the joint's {@code final_state}, the vanilla
 * trick, so the doorway reappears after jigsaw processing), and writes the
 * result into our own namespace in both datapack layouts through the dual
 * layout cache.
 *
 * <p>The injected joint's fields follow the 1.20.1 contract decoded from
 * {@code JigsawPlacement}: {@code pool} is where the piece draws children
 * from (our streets pool), {@code target} must equal the child street's
 * {@code name}, and the front faces out through the doorway so a street can
 * attach. The original templates are never modified - their own spawns keep
 * working untouched.</p>
 */
public final class VillageTemplates implements DataProvider {

    /** Vendored towns by template name, each rooted in its style's street
     * pool: the village-shaped towns are rustic, the city templates modern.
     * west_city is a tile system and stays out. */
    /** The shops the plains (root) rustic pool grows: all essentials plus
     * the rustic-only library and the apotheosis stall. */
    private static final List<ShopTraders.ShopType> ROOT_RUSTIC_SHOPS = List.of(
            ShopTraders.ShopType.GENERAL, ShopTraders.ShopType.FOOD,
            ShopTraders.ShopType.TOOLS, ShopTraders.ShopType.CLOTHES,
            ShopTraders.ShopType.LIBRARY, ShopTraders.ShopType.APOTHEOSIS);

    /** Modern villages grow every modern shop except the city-only pair. */
    private static final List<ShopTraders.ShopType> MODERN_SHOPS = List.of(
            ShopTraders.ShopType.GENERAL, ShopTraders.ShopType.FOOD,
            ShopTraders.ShopType.TOOLS, ShopTraders.ShopType.CLOTHES,
            ShopTraders.ShopType.RECORDS, ShopTraders.ShopType.APOTHEOSIS);
    private static final Map<String, String> TOWNS = Map.of(
            "ginger_town", "sprawl/streets",
            "aru_village", "sprawl/streets",
            // The three cities grow their streets from the dedicated city
            // pool (issue #18): city streets carry the city house pool, so
            // the city-only bank and luxury shops never leak into villages.
            "central_city", "sprawl/modern/city/streets",
            "east_city", "sprawl/modern/city/streets",
            "satan_city", "sprawl/modern/city/streets");

    private static final String JOINT_POOL_PREFIX =
            DragonMineZExpandedWorlds.MOD_ID + ":";
    static final String JOINT_TARGET =
            DragonMineZExpandedWorlds.MOD_ID + ":sprawl_street";
    static final String JOINT_NAME =
            DragonMineZExpandedWorlds.MOD_ID + ":sprawl_landmark";
    private static final String JOINT_JOINT = "rollable";

    // House identity is vanilla's, so our streets draw vanilla houses and
    // vanilla streets draw ours; both styles share the identities while
    // their pools keep rustic and modern apart.
    private static final String ID_STREET = DragonMineZExpandedWorlds.MOD_ID + ":sprawl_street";
    private static final String ID_STREET_SIDE =
            DragonMineZExpandedWorlds.MOD_ID + ":sprawl_street_side";
    static final String ID_HOUSE = "minecraft:building_entrance";
    static final String ID_HOUSE_DMZ = "dragonminez:building_entrance";
    private static final String ID_CENTER = DragonMineZExpandedWorlds.MOD_ID + ":sprawl_center";
    private static final String POOL_STREETS = DragonMineZExpandedWorlds.MOD_ID + ":sprawl/streets";
    private static final String POOL_HOUSES = DragonMineZExpandedWorlds.MOD_ID + ":sprawl/houses";

    /** Per-biome materials for the rustic archetype: floor, wall, roof,
     * path, verge, plaza and window. */
    record Rustic(String floor, String wall, String roof, String path,
                  String verge, String plaza, String window) {
    }

    /** Per-biome materials for the modern archetype: road, sidewalk, wall,
     * window and fountain ring. */
    record Modern(String road, String walk, String wall, String window,
                          String ring) {
    }

    private record Palette(Rustic rustic, Modern modern) {
    }

    private static final Rustic PLAINS_RUSTIC = new Rustic(
            "minecraft:oak_planks", "minecraft:oak_planks", "minecraft:oak_slab",
            "minecraft:dirt_path", "minecraft:grass_block", "minecraft:cobblestone",
            "minecraft:glass_pane");

    // Namek styles, in DMZ's own blocks: the ajissa residence language and
    // the sacred-land mushroom-and-quartz language.
    private static final Rustic NAMEK_AJISSA = new Rustic(
            "dragonminez:namek_grass_block", "dragonminez:namek_block",
            "dragonminez:namek_ajissa_slab", "dragonminez:namek_block",
            "dragonminez:namek_grass_block", "dragonminez:namek_block",
            "minecraft:glass_pane");
    private static final Rustic NAMEK_SACRED = new Rustic(
            "dragonminez:namek_sacred_grass_block", "minecraft:mushroom_stem",
            "dragonminez:namek_sacred_slab", "dragonminez:namek_sacred_grass_block",
            "dragonminez:namek_sacred_grass_block", "dragonminez:namek_sacred_grass_block",
            "minecraft:glass_pane");
    private static final Modern PLAINS_MODERN = new Modern(
            "minecraft:gray_concrete", "minecraft:smooth_stone", "minecraft:white_concrete",
            "minecraft:glass_pane", "minecraft:quartz_block");

    /**
     * The four remaining overworld village biomes, paired rustic and modern.
     * The plains pair lives at the root above, so it is not in this map.
     */
    private static final Map<String, Palette> BIOMES = Map.of(
            "desert", new Palette(
                    new Rustic("minecraft:sandstone", "minecraft:sandstone",
                            "minecraft:sandstone_slab", "minecraft:gravel", "minecraft:sand",
                            "minecraft:sandstone", "minecraft:glass_pane"),
                    new Modern("minecraft:smooth_sandstone", "minecraft:cut_sandstone",
                            "minecraft:sandstone", "minecraft:glass_pane",
                            "minecraft:cut_sandstone")),
            "savanna", new Palette(
                    new Rustic("minecraft:acacia_planks", "minecraft:acacia_planks",
                            "minecraft:acacia_slab", "minecraft:dirt_path",
                            "minecraft:grass_block", "minecraft:coarse_dirt",
                            "minecraft:glass_pane"),
                    new Modern("minecraft:gray_concrete", "minecraft:smooth_stone",
                            "minecraft:yellow_terracotta", "minecraft:glass_pane",
                            "minecraft:smooth_sandstone")),
            "snowy", new Palette(
                    new Rustic("minecraft:spruce_planks", "minecraft:spruce_planks",
                            "minecraft:spruce_slab", "minecraft:dirt_path",
                            "minecraft:snow_block", "minecraft:snow_block",
                            "minecraft:glass_pane"),
                    new Modern("minecraft:gray_concrete", "minecraft:packed_ice",
                            "minecraft:white_concrete", "minecraft:light_blue_stained_glass",
                            "minecraft:packed_ice")),
            "taiga", new Palette(
                    new Rustic("minecraft:spruce_planks", "minecraft:spruce_planks",
                            "minecraft:spruce_slab", "minecraft:coarse_dirt",
                            "minecraft:podzol", "minecraft:mossy_cobblestone",
                            "minecraft:glass_pane"),
                    new Modern("minecraft:gray_concrete", "minecraft:stone_bricks",
                            "minecraft:dark_oak_planks", "minecraft:glass_pane",
                            "minecraft:mossy_stone_bricks")));

    private final PackOutput output;
    private final Path vendorRoot;

    public VillageTemplates(final PackOutput output) {
        this.output = output;
        this.vendorRoot = locateVendorRoot();
    }

    @Override
    public CompletableFuture<?> run(final CachedOutput cache) {
        try {
            for (final Map.Entry<String, String> town : TOWNS.entrySet()) {
                final Path source = this.vendorRoot.resolve(town.getKey() + ".nbt");
                if (!Files.isRegularFile(source)) {
                    throw new IllegalStateException("vendored town missing: " + source);
                }
                try (InputStream in = Files.newInputStream(source)) {
                    final CompoundTag root = NbtIo.readCompressed(in);
                    final int joints = injectDoorJoints(root,
                            JOINT_POOL_PREFIX + town.getValue(), JOINT_NAME, false);
                    if (joints < 1) {
                        throw new IllegalStateException(
                                town.getKey() + " has no door with a facing - nothing to joint");
                    }
                    writeTemplate(cache, "sprawl/" + town.getKey() + ".nbt", root);
                }
            }
            // Plains lives at the root as the neutral default (the town
            // joints pool into it); every other overworld village biome
            // gets its own palette variant under sprawl/<biome>/.
            writeTemplate(cache, "sprawl/street_straight.nbt",
                    rusticStreet(PLAINS_RUSTIC, POOL_STREETS, POOL_HOUSES, ID_HOUSE).toTag());
            writeTemplate(cache, "sprawl/street_corner.nbt",
                    rusticCorner(PLAINS_RUSTIC, POOL_STREETS, POOL_HOUSES, ID_HOUSE).toTag());
            writeTemplate(cache, "sprawl/house_oak.nbt",
                    rusticHouse(PLAINS_RUSTIC, ID_HOUSE).toTag());
            for (final ShopTraders.ShopType type : ROOT_RUSTIC_SHOPS) {
                writeTemplate(cache, "sprawl/shop_" + typeName(type) + ".nbt",
                        rusticShop(PLAINS_RUSTIC, ID_HOUSE, type,
                                ShopTraders.CHAIN_ZENI, "overworld").toTag());
            }
            writeTemplate(cache, "sprawl/center.nbt",
                    rusticCenter(PLAINS_RUSTIC, POOL_STREETS).toTag());
            writeModernFamily(cache, "sprawl/", PLAINS_MODERN);
            // The three vendored cities grow their streets from the city
            // pool; the street copies hand houses to the city-only pool so
            // banks and luxury cases never leak into villages (issue #18).
            final String cityStreets = JOINT_POOL_PREFIX + "sprawl/modern/city/streets";
            final String cityHouses = JOINT_POOL_PREFIX + "sprawl/modern/city/houses";
            writeTemplate(cache, "sprawl/modern/city/grid_street_straight.nbt",
                    modernStreet(PLAINS_MODERN, cityStreets, cityHouses).toTag());
            writeTemplate(cache, "sprawl/modern/city/grid_street_corner.nbt",
                    modernCorner(PLAINS_MODERN, cityStreets, cityHouses).toTag());
            writeTemplate(cache, "sprawl/modern/city/grid_street_cross.nbt",
                    modernCross(PLAINS_MODERN, cityStreets, cityHouses).toTag());
            // The two city-only shops ride the city house pool alone (issue #18).
            for (final ShopTraders.ShopType type
                    : List.of(ShopTraders.ShopType.LUXURY, ShopTraders.ShopType.BANK)) {
                writeTemplate(cache, "sprawl/modern/store_" + typeName(type) + ".nbt",
                        modernStore(PLAINS_MODERN, type,
                                ShopTraders.CHAIN_ZENI, "overworld").toTag());
            }
            for (final Map.Entry<String, Palette> biome : BIOMES.entrySet()) {
                final String path = "sprawl/" + biome.getKey() + "/";
                final Rustic rustic = biome.getValue().rustic();
                // Each biome pools into its own streets and houses; the
                // root stays plains/neutral because the vendored towns
                // joint into it (the palette-leak fix, issue #18).
                final String streets = JOINT_POOL_PREFIX + path + "streets";
                final String houses = JOINT_POOL_PREFIX + path + "houses";
                writeTemplate(cache, path + "street_straight.nbt",
                        rusticStreet(rustic, streets, houses, ID_HOUSE).toTag());
                writeTemplate(cache, path + "street_corner.nbt",
                        rusticCorner(rustic, streets, houses, ID_HOUSE).toTag());
                writeTemplate(cache, path + "house.nbt", rusticHouse(rustic, ID_HOUSE).toTag());
                for (final ShopTraders.ShopType type : biomeShops(biome.getKey())) {
                    writeTemplate(cache, path + "shop_" + typeName(type) + ".nbt",
                            rusticShop(rustic, ID_HOUSE, type,
                                    ShopTraders.CHAIN_ZENI, "overworld").toTag());
                }
                writeTemplate(cache, path + "center.nbt", rusticCenter(rustic, streets).toTag());
                writeModernFamily(cache, path, biome.getValue().modern());
            }
            // Namek additions: houses in DMZ's own door identity, so the
            // ajissa and sacred village pools can draw them from their
            // streets once the pool overrides land.
            writeTemplate(cache, "namek/ajissa_house_2.nbt",
                    rusticHouse(NAMEK_AJISSA, ID_HOUSE_DMZ).toTag());
            writeTemplate(cache, "namek/sacred_house_2.nbt",
                    rusticHouse(NAMEK_SACRED, ID_HOUSE_DMZ).toTag());
            // Namek trader stalls: the villages' own goods (Dokuro ladder)
            // on DMZ's door identity, so their streets draw the stalls like
            // every other namek house (issue #18).
            for (final String village : List.of("ajissa", "sacred")) {
                final VillageTemplates.Rustic palette =
                        "ajissa".equals(village) ? NAMEK_AJISSA : NAMEK_SACRED;
                for (final ShopTraders.ShopType type
                        : List.of(ShopTraders.ShopType.FOOD, ShopTraders.ShopType.CLOTHES)) {
                    writeTemplate(cache, "namek/" + village + "_trader_" + typeName(type)
                            + ".nbt", rusticShop(palette, ID_HOUSE_DMZ, type,
                            ShopTraders.CHAIN_DOKURO, "namek").toTag());
                }
            }
            // New Namek islands: self-contained land that grows straight
            // into DMZ's village system - our centre joint speaks their
            // street identity and pools.
            writeTemplate(cache, "new_namek/ajissa_island.nbt",
                    namekIsland("dragonminez:namek_grass_block",
                            "dragonminez:namek_block", "dragonminez:village_ajissa/streets",
                            List.of(new Tree(8, 8, "dragonminez:namek_ajissa_log",
                                            "dragonminez:namek_ajissa_leaves", 12, 4),
                                    new Tree(31, 9, "dragonminez:namek_ajissa_log",
                                            "dragonminez:namek_ajissa_leaves", 13, 4),
                                    new Tree(9, 31, "dragonminez:namek_ajissa_log",
                                            "dragonminez:namek_ajissa_leaves", 11, 4),
                                    new Tree(31, 31, "dragonminez:namek_ajissa_log",
                                            "dragonminez:namek_ajissa_leaves", 12, 4)))
                    .toTag());
            writeTemplate(cache, "new_namek/sacred_island.nbt",
                    namekIsland("dragonminez:namek_sacred_grass_block",
                            "dragonminez:namek_sacred_planks",
                            "dragonminez:village_sacred/streets",
                            List.of(new Tree(9, 9, "dragonminez:namek_sacred_log",
                                            "dragonminez:namek_sacred_leaves", 14, 5),
                                    new Tree(31, 30, "dragonminez:namek_sacred_log",
                                            "dragonminez:namek_sacred_leaves", 13, 5),
                                    new Tree(30, 31, "dragonminez:namek_sacred_log",
                                            "dragonminez:namek_sacred_leaves", 15, 5)))
                    .toTag());
        } catch (final IOException failure) {
            throw new IllegalStateException("cannot write sprawl templates", failure);
        }
        return CompletableFuture.completedFuture(null);
    }

    /**
     * The modern family for one biome root: the grid network (straight,
     * corner, cross) and the organic one (straight, corner, dogleg, T),
     * each with its own centre pulling its street pool, plus the shared
     * house and store.
     */
    private void writeModernFamily(final CachedOutput cache, final String root,
                                   final Modern palette) throws IOException {
        final String modern = root + "modern/";
        final String grid = DragonMineZExpandedWorlds.MOD_ID + ":" + modern + "grid/streets";
        final String organic =
                DragonMineZExpandedWorlds.MOD_ID + ":" + modern + "organic/streets";
        // Streets hand houses to their own family's pool - per biome, so a
        // desert city block grows desert storefronts (issue #18 wiring fix).
        final String houses = DragonMineZExpandedWorlds.MOD_ID + ":" + modern + "houses";
        writeTemplate(cache, modern + "grid/street_straight.nbt",
                modernStreet(palette, grid, houses).toTag());
        writeTemplate(cache, modern + "grid/street_corner.nbt",
                modernCorner(palette, grid, houses).toTag());
        writeTemplate(cache, modern + "grid/cross.nbt",
                modernCross(palette, grid, houses).toTag());
        writeTemplate(cache, modern + "grid/center.nbt",
                modernCenter(palette, grid).toTag());
        writeTemplate(cache, modern + "organic/street_straight.nbt",
                modernStreet(palette, organic, houses).toTag());
        writeTemplate(cache, modern + "organic/street_corner.nbt",
                modernCorner(palette, organic, houses).toTag());
        writeTemplate(cache, modern + "organic/dogleg.nbt",
                modernDogleg(palette, organic, houses).toTag());
        writeTemplate(cache, modern + "organic/t_junction.nbt",
                modernT(palette, organic, houses).toTag());
        writeTemplate(cache, modern + "organic/center.nbt",
                modernCenter(palette, organic).toTag());
        writeTemplate(cache, modern + "house.nbt", modernHouse(palette).toTag());
        for (final ShopTraders.ShopType type : MODERN_SHOPS) {
            writeTemplate(cache, modern + "store_" + typeName(type) + ".nbt",
                    modernStore(palette, type, ShopTraders.CHAIN_ZENI, "overworld").toTag());
        }
    }

    /** The essential shops plus the overworld's rustic-only library. */
    private static List<ShopTraders.ShopType> biomeShops(final String biome) {
        final List<ShopTraders.ShopType> types = new ArrayList<>(List.of(
                ShopTraders.ShopType.GENERAL, ShopTraders.ShopType.FOOD,
                ShopTraders.ShopType.TOOLS, ShopTraders.ShopType.CLOTHES,
                ShopTraders.ShopType.APOTHEOSIS));
        if ("taiga".equals(biome)) {
            types.add(ShopTraders.ShopType.LIBRARY);
        }
        return types;
    }

    private static String typeName(final ShopTraders.ShopType type) {
        return type.name().toLowerCase(java.util.Locale.ROOT);
    }

    @Override
    public String getName() {
        return "Sprawl town joints";
    }

    /** Serializes one template into both datapack layouts via the cache. */
    private void writeTemplate(final CachedOutput cache, final String relative,
                               final CompoundTag tag) throws IOException {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (OutputStream out = bytes) {
            NbtIo.writeCompressed(tag, out);
        }
        final byte[] content = bytes.toByteArray();
        final Path target = this.output.getOutputFolder().resolve(
                "data/" + DragonMineZExpandedWorlds.MOD_ID + "/structures/" + relative);
        cache.writeIfNeeded(target, content, Hashing.sha1().hashBytes(content));
    }

    /**
     * A straight street: three road blocks wide with verges, joints at both
     * ends for more street and on the verges for houses.
     */
    static VillageScene rusticStreet(final Rustic palette, final String streetPool,
            final String housePool, final String houseIdentity) {
        final VillageScene scene = new VillageScene();
        scene.box(1, 0, 0, 3, 0, 8, palette.path());
        scene.box(0, 0, 0, 0, 0, 8, palette.verge());
        scene.box(4, 0, 0, 4, 0, 8, palette.verge());
        scene.joint(2, 0, VillageScene.Front.NORTH, ID_STREET, ID_STREET, streetPool,
                palette.path());
        scene.joint(2, 8, VillageScene.Front.SOUTH, ID_STREET, ID_STREET, streetPool,
                palette.path());
        scene.joint(0, 4, VillageScene.Front.WEST, ID_STREET_SIDE, houseIdentity, housePool,
                palette.verge());
        scene.joint(4, 4, VillageScene.Front.EAST, ID_STREET_SIDE, houseIdentity, housePool,
                palette.verge());
        return scene;
    }

    /**
     * An L corner joining the two street directions, with house joints on
     * the open verges.
     */
    static VillageScene rusticCorner(final Rustic palette, final String streetPool,
            final String housePool, final String houseIdentity) {
        final VillageScene scene = new VillageScene();
        scene.box(0, 0, 1, 8, 0, 3, palette.path());
        scene.box(1, 0, 4, 3, 0, 8, palette.path());
        scene.box(0, 0, 0, 8, 0, 0, palette.verge());
        scene.box(0, 0, 4, 0, 0, 4, palette.verge());
        scene.box(4, 0, 4, 8, 0, 4, palette.verge());
        scene.box(0, 0, 5, 0, 0, 8, palette.verge());
        scene.box(4, 0, 5, 4, 0, 8, palette.verge());
        scene.joint(8, 2, VillageScene.Front.EAST, ID_STREET, ID_STREET, streetPool,
                palette.path());
        scene.joint(2, 8, VillageScene.Front.SOUTH, ID_STREET, ID_STREET, streetPool,
                palette.path());
        scene.joint(4, 0, VillageScene.Front.NORTH, ID_STREET_SIDE, houseIdentity, housePool,
                palette.verge());
        scene.joint(6, 4, VillageScene.Front.SOUTH, ID_STREET_SIDE, houseIdentity, housePool,
                palette.verge());
        scene.joint(0, 6, VillageScene.Front.WEST, ID_STREET_SIDE, houseIdentity, housePool,
                palette.verge());
        scene.joint(4, 6, VillageScene.Front.EAST, ID_STREET_SIDE, houseIdentity, housePool,
                palette.verge());
        return scene;
    }

    /**
     * A rustic house on the ground plane: floor, three wall courses with
     * window bands, a slab roof and a north door on the threshold joint.
     * The door identity decides whose streets can draw it - vanilla's for
     * the overworld, DMZ's for the namek villages.
     */
    static VillageScene rusticHouse(final Rustic palette, final String identity) {
        final VillageScene scene = new VillageScene();
        scene.box(0, 0, 0, 6, 0, 6, palette.floor());
        scene.box(0, 1, 5, 6, 3, 5, palette.wall());
        scene.box(0, 1, 1, 0, 3, 4, palette.wall());
        scene.box(6, 1, 1, 6, 3, 4, palette.wall());
        scene.box(0, 1, 0, 2, 3, 0, palette.wall());
        scene.box(4, 1, 0, 6, 3, 0, palette.wall());
        scene.box(0, 4, 0, 6, 4, 6, palette.roof());
        scene.box(2, 2, 5, 4, 2, 5, palette.window());
        scene.box(0, 2, 2, 0, 2, 4, palette.window());
        scene.box(6, 2, 2, 6, 2, 4, palette.window());
        scene.block(3, 1, 0, "minecraft:oak_door", "facing=north", "half=lower",
                "hinge=left", "open=false");
        scene.block(3, 2, 0, "minecraft:oak_door", "facing=north", "half=upper",
                "hinge=left", "open=false");
        scene.joint(3, 0, VillageScene.Front.NORTH, identity, identity, "minecraft:empty",
                palette.floor());
        return scene;
    }

    /**
     * A rustic shop: an open shopfront with a counter under the roof. The
     * {@code type} decides which Lightman's trader blocks furnish the
     * interior and which goods table they carry (issue #18); goods differ
     * per world through {@code world}, the coin ladder through {@code chain}.
     */
    static VillageScene rusticShop(final Rustic palette, final String identity,
                                   final ShopTraders.ShopType type, final String chain,
                                   final String world) {
        final VillageScene scene = new VillageScene();
        scene.box(0, 0, 0, 6, 0, 6, palette.floor());
        scene.box(0, 1, 5, 6, 3, 5, palette.wall());
        scene.box(0, 1, 1, 0, 3, 4, palette.wall());
        scene.box(6, 1, 1, 6, 3, 4, palette.wall());
        scene.box(0, 1, 0, 1, 3, 0, palette.wall());
        scene.box(5, 1, 0, 6, 3, 0, palette.wall());
        scene.box(0, 4, 0, 6, 4, 6, palette.roof());
        scene.box(2, 1, 1, 4, 1, 1, palette.roof());
        scene.box(2, 2, 5, 4, 2, 5, palette.window());
        scene.box(0, 2, 2, 0, 2, 4, palette.window());
        scene.box(6, 2, 2, 6, 2, 4, palette.window());
        shopFittings(scene, type, chain, world, 4, 3, 5, 1);
        scene.joint(3, 0, VillageScene.Front.NORTH, identity, identity, "minecraft:empty",
                palette.floor());
        return scene;
    }

    /**
     * The Lightman's fittings for one shop type: block placement plus the
     * baked trader NBT. The register, ATM and terminal carry no trades (a
     * cash register links to its traders by absolute world position, which
     * a structure cannot know - it ships unlinked and stays linkable in
     * game); the paygate is omitted because an unlinked gate's passability
     * cannot be verified from the mod's bytecode.
     */
    private static void shopFittings(final VillageScene scene,
                                     final ShopTraders.ShopType type,
                                     final String chain, final String world,
                                     final int backZ, final int midX,
                                     final int rightX, final int registerZ) {
        switch (type) {
            case GENERAL -> {
                scene.blockEntity(midX, 1, registerZ, "lightmanscurrency:cash_register",
                        new CompoundTag());
                traderBlock(scene, 1, backZ, "lightmanscurrency:shelf_oak", chain, type, world);
            }
            case FOOD -> {
                traderBlock(scene, 1, backZ, "lightmanscurrency:freezer", chain, type, world);
                traderBlock(scene, rightX, backZ, "lightmanscurrency:vending_machine",
                        chain, type, world);
            }
            case TOOLS -> traderBlock(scene, midX, backZ, "lightmanscurrency:shelf_oak",
                    chain, type, world);
            case CLOTHES -> traderBlock(scene, midX, backZ, "lightmanscurrency:armor_display",
                    chain, type, world);
            case RECORDS -> traderBlock(scene, midX, backZ, "lightmanscurrency:shelf_oak",
                    chain, type, world);
            case LIBRARY -> traderBlock(scene, midX, backZ,
                    "lightmanscurrency:bookshelf_trader_oak", chain, type, world);
            case LUXURY -> traderBlock(scene, midX, backZ, "lightmanscurrency:display_case",
                    chain, type, world);
            case BANK -> {
                scene.blockEntity(1, 1, backZ, "lightmanscurrency:atm", new CompoundTag());
                scene.blockEntity(midX, 1, backZ, "lightmanscurrency:terminal",
                        new CompoundTag());
                traderBlock(scene, rightX, backZ, "lightmanscurrency:display_case",
                        chain, type, world);
            }
            case APOTHEOSIS -> traderBlock(scene, midX, backZ,
                    "lightmanscurrency:display_case", chain, type, world);
            default -> {
            }
        }
    }

    private static void traderBlock(final VillageScene scene, final int x, final int z,
                                    final String block, final String chain,
                                    final ShopTraders.ShopType type, final String world) {
        scene.blockEntity(x, 1, z, block,
                ShopTraders.trader(chain, ShopTraders.offers(type, world)));
    }

    /**
     * The rustic plaza: a paved square with a water pool, street joints on
     * all four sides so the village grows outward from here.
     */
    static VillageScene rusticCenter(final Rustic palette, final String streetPool) {
        final VillageScene scene = new VillageScene();
        scene.box(0, 0, 0, 12, 0, 12, palette.plaza());
        scene.box(5, 0, 5, 7, 0, 7, "minecraft:water");
        scene.joint(6, 0, VillageScene.Front.NORTH, ID_CENTER, ID_STREET, streetPool,
                palette.plaza());
        scene.joint(6, 12, VillageScene.Front.SOUTH, ID_CENTER, ID_STREET, streetPool,
                palette.plaza());
        scene.joint(0, 6, VillageScene.Front.WEST, ID_CENTER, ID_STREET, streetPool,
                palette.plaza());
        scene.joint(12, 6, VillageScene.Front.EAST, ID_CENTER, ID_STREET, streetPool,
                palette.plaza());
        return scene;
    }

    // ---- New Namek islands (issue #18, track 2) --------------------------

    /** One baked tree: a two-by-two trunk under a spherical leaf mass. */
    private record Tree(int x, int z, String trunk, String leaves,
                        int height, int radius) {
    }

    /**
     * An island start piece: sand rim, grass interior and a paved centre on
     * the waterline plane, whose joints speak DMZ's street identity and
     * pool - so the village that grows off it is DMZ's own street,
     * building and entity system, with our house additions already in those
     * pools. Trees are baked in the #18 style: thick, tall, near-spherical
     * canopy.
     */
    private static VillageScene namekIsland(final String grass, final String plaza,
                                            final String streetsPool,
                                            final List<Tree> trees) {
        final VillageScene scene = new VillageScene();
        circle(scene, 20, "minecraft:sand");
        circle(scene, 17, grass);
        circle(scene, 5, plaza);
        scene.joint(20, 15, VillageScene.Front.NORTH, ID_CENTER, "dragonminez:street",
                streetsPool, plaza);
        scene.joint(20, 25, VillageScene.Front.SOUTH, ID_CENTER, "dragonminez:street",
                streetsPool, plaza);
        scene.joint(15, 20, VillageScene.Front.WEST, ID_CENTER, "dragonminez:street",
                streetsPool, plaza);
        scene.joint(25, 20, VillageScene.Front.EAST, ID_CENTER, "dragonminez:street",
                streetsPool, plaza);
        for (final Tree spec : trees) {
            tree(scene, spec);
        }
        return scene;
    }

    /** A filled disc centred on (20, 20) of the island's 41x41 footprint. */
    private static void circle(final VillageScene scene, final int radius,
                               final String block) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz <= radius * radius) {
                    scene.block(20 + dx, 0, 20 + dz, block);
                }
            }
        }
    }

    /**
     * Bakes one tree: the canopy goes down first so the trunk pokes through
     * its centre, and each leaf layer is a circle whose radius follows the
     * sphere equation - the near-sphere the issue asks for.
     */
    private static void tree(final VillageScene scene, final Tree spec) {
        for (int dy = -spec.radius() + 1; dy <= spec.radius(); dy++) {
            final int layer = (int) Math.round(
                    Math.sqrt((double) (spec.radius() * spec.radius() - dy * dy)));
            if (layer < 1) {
                continue;
            }
            scene.box(spec.x() - (layer - 1), spec.height() + dy,
                    spec.z() - (layer - 1), spec.x() + layer,
                    spec.height() + dy, spec.z() + layer, spec.leaves());
        }
        scene.box(spec.x(), 1, spec.z(), spec.x() + 1, spec.height(),
                spec.z() + 1, spec.trunk());
    }

    // ---- Modern set: large and modern - concrete, glass, stone ----------

    /**
     * A modern straight street: five lanes between sidewalks, joints at
     * both ends and on both sidewalks. The pool carries the layout family,
     * so grid and organic copies differ only there.
     */
    static VillageScene modernStreet(final Modern palette, final String streetPool,
            final String housePool) {
        final VillageScene scene = new VillageScene();
        scene.box(1, 0, 0, 5, 0, 8, palette.road());
        scene.box(0, 0, 0, 0, 0, 8, palette.walk());
        scene.box(6, 0, 0, 6, 0, 8, palette.walk());
        scene.joint(3, 0, VillageScene.Front.NORTH, ID_STREET, ID_STREET, streetPool,
                palette.road());
        scene.joint(3, 8, VillageScene.Front.SOUTH, ID_STREET, ID_STREET, streetPool,
                palette.road());
        scene.joint(0, 4, VillageScene.Front.WEST, ID_STREET_SIDE, ID_HOUSE, housePool,
                palette.walk());
        scene.joint(6, 4, VillageScene.Front.EAST, ID_STREET_SIDE, ID_HOUSE, housePool,
                palette.walk());
        return scene;
    }

    /** A modern L corner: the horizontal leg turns south at its east end. */
    static VillageScene modernCorner(final Modern palette, final String streetPool,
            final String housePool) {
        final VillageScene scene = new VillageScene();
        scene.box(0, 0, 1, 10, 0, 5, palette.road());
        scene.box(6, 0, 6, 10, 0, 14, palette.road());
        scene.box(0, 0, 0, 10, 0, 0, palette.walk());
        scene.box(0, 0, 6, 5, 0, 6, palette.walk());
        scene.box(5, 0, 7, 5, 0, 14, palette.walk());
        scene.box(11, 0, 6, 11, 0, 14, palette.walk());
        scene.joint(0, 3, VillageScene.Front.WEST, ID_STREET, ID_STREET, streetPool,
                palette.road());
        scene.joint(8, 14, VillageScene.Front.SOUTH, ID_STREET, ID_STREET, streetPool,
                palette.road());
        scene.joint(4, 0, VillageScene.Front.NORTH, ID_STREET_SIDE, ID_HOUSE,
                housePool, palette.walk());
        scene.joint(2, 6, VillageScene.Front.SOUTH, ID_STREET_SIDE, ID_HOUSE,
                housePool, palette.walk());
        scene.joint(5, 10, VillageScene.Front.WEST, ID_STREET_SIDE, ID_HOUSE,
                housePool, palette.walk());
        scene.joint(11, 10, VillageScene.Front.EAST, ID_STREET_SIDE, ID_HOUSE,
                housePool, palette.walk());
        return scene;
    }

    /** The grid family's four-way crossing. */
    static VillageScene modernCross(final Modern palette, final String streetPool,
            final String housePool) {
        final VillageScene scene = new VillageScene();
        scene.box(1, 0, 0, 5, 0, 10, palette.road());
        scene.box(0, 0, 1, 10, 0, 5, palette.road());
        scene.box(0, 0, 0, 0, 0, 0, palette.walk());
        scene.box(6, 0, 0, 10, 0, 0, palette.walk());
        scene.box(0, 0, 6, 0, 0, 10, palette.walk());
        scene.box(6, 0, 6, 10, 0, 10, palette.walk());
        scene.joint(3, 0, VillageScene.Front.NORTH, ID_STREET, ID_STREET, streetPool,
                palette.road());
        scene.joint(3, 10, VillageScene.Front.SOUTH, ID_STREET, ID_STREET, streetPool,
                palette.road());
        scene.joint(0, 3, VillageScene.Front.WEST, ID_STREET, ID_STREET, streetPool,
                palette.road());
        scene.joint(10, 3, VillageScene.Front.EAST, ID_STREET, ID_STREET, streetPool,
                palette.road());
        scene.joint(0, 0, VillageScene.Front.WEST, ID_STREET_SIDE, ID_HOUSE,
                housePool, palette.walk());
        scene.joint(10, 0, VillageScene.Front.EAST, ID_STREET_SIDE, ID_HOUSE,
                housePool, palette.walk());
        scene.joint(0, 10, VillageScene.Front.WEST, ID_STREET_SIDE, ID_HOUSE,
                housePool, palette.walk());
        scene.joint(10, 10, VillageScene.Front.EAST, ID_STREET_SIDE, ID_HOUSE,
                housePool, palette.walk());
        return scene;
    }

    /** The organic family's axis step: the street shifts two blocks sideways. */
    static VillageScene modernDogleg(final Modern palette, final String streetPool,
            final String housePool) {
        final VillageScene scene = new VillageScene();
        scene.box(1, 0, 0, 5, 0, 4, palette.road());
        scene.box(3, 0, 4, 7, 0, 8, palette.road());
        scene.box(0, 0, 0, 0, 0, 4, palette.walk());
        scene.box(6, 0, 0, 6, 0, 4, palette.walk());
        scene.box(2, 0, 5, 2, 0, 8, palette.walk());
        scene.box(8, 0, 5, 8, 0, 8, palette.walk());
        scene.joint(3, 0, VillageScene.Front.NORTH, ID_STREET, ID_STREET, streetPool,
                palette.road());
        scene.joint(5, 8, VillageScene.Front.SOUTH, ID_STREET, ID_STREET, streetPool,
                palette.road());
        scene.joint(0, 2, VillageScene.Front.WEST, ID_STREET_SIDE, ID_HOUSE,
                housePool, palette.walk());
        scene.joint(6, 2, VillageScene.Front.EAST, ID_STREET_SIDE, ID_HOUSE,
                housePool, palette.walk());
        scene.joint(2, 6, VillageScene.Front.WEST, ID_STREET_SIDE, ID_HOUSE,
                housePool, palette.walk());
        scene.joint(8, 6, VillageScene.Front.EAST, ID_STREET_SIDE, ID_HOUSE,
                housePool, palette.walk());
        return scene;
    }

    /** The organic family's T: one street ends against a through road. */
    static VillageScene modernT(final Modern palette, final String streetPool,
            final String housePool) {
        final VillageScene scene = new VillageScene();
        scene.box(1, 0, 0, 5, 0, 8, palette.road());
        scene.box(6, 0, 1, 10, 0, 5, palette.road());
        scene.box(0, 0, 0, 0, 0, 8, palette.walk());
        scene.box(6, 0, 0, 6, 0, 0, palette.walk());
        scene.box(0, 0, 6, 5, 0, 6, palette.walk());
        scene.box(11, 0, 1, 11, 0, 5, palette.walk());
        scene.box(6, 0, 6, 10, 0, 6, palette.walk());
        scene.joint(3, 0, VillageScene.Front.NORTH, ID_STREET, ID_STREET, streetPool,
                palette.road());
        scene.joint(0, 3, VillageScene.Front.WEST, ID_STREET, ID_STREET, streetPool,
                palette.road());
        scene.joint(10, 3, VillageScene.Front.EAST, ID_STREET, ID_STREET, streetPool,
                palette.road());
        scene.joint(4, 0, VillageScene.Front.NORTH, ID_STREET_SIDE, ID_HOUSE,
                housePool, palette.walk());
        scene.joint(6, 6, VillageScene.Front.SOUTH, ID_STREET_SIDE, ID_HOUSE,
                housePool, palette.walk());
        return scene;
    }

    /**
     * A modern house: nine wide, two storeys with a glass band, flat slab
     * roof and an iron door on the threshold joint.
     */
    static VillageScene modernHouse(final Modern palette) {
        final VillageScene scene = new VillageScene();
        // Floors and roof first: the walls overwrite their perimeter, the
        // glass bands overwrite the walls.
        scene.box(0, 0, 0, 8, 0, 8, palette.walk());
        scene.box(0, 4, 0, 8, 4, 8, palette.walk());
        scene.box(0, 7, 0, 8, 7, 8, "minecraft:quartz_slab");
        scene.box(0, 1, 7, 8, 6, 7, palette.wall());
        scene.box(0, 1, 1, 0, 6, 6, palette.wall());
        scene.box(8, 1, 1, 8, 6, 6, palette.wall());
        scene.box(0, 1, 0, 3, 6, 0, palette.wall());
        scene.box(5, 1, 0, 8, 6, 0, palette.wall());
        scene.box(1, 2, 0, 3, 2, 0, palette.window());
        scene.box(5, 2, 0, 7, 2, 0, palette.window());
        scene.box(2, 2, 7, 6, 2, 7, palette.window());
        scene.box(0, 5, 2, 0, 5, 6, palette.window());
        scene.box(8, 5, 2, 8, 5, 6, palette.window());
        scene.block(4, 1, 0, "minecraft:iron_door", "facing=north", "half=lower",
                "hinge=left", "open=false", "powered=false");
        scene.block(4, 2, 0, "minecraft:iron_door", "facing=north", "half=upper",
                "hinge=left", "open=false", "powered=false");
        scene.joint(4, 0, VillageScene.Front.NORTH, ID_HOUSE, ID_HOUSE, "minecraft:empty",
                palette.walk());
        return scene;
    }

    /**
     * A modern store: the front is a glass storefront with the door in it.
     * Fittings and goods follow the same shop-type contract as
     * {@link #rusticShop}.
     */
    static VillageScene modernStore(final Modern palette, final ShopTraders.ShopType type,
                                    final String chain, final String world) {
        final VillageScene scene = new VillageScene();
        scene.box(0, 0, 0, 8, 0, 8, palette.walk());
        scene.box(0, 4, 0, 8, 4, 8, palette.walk());
        scene.box(0, 7, 0, 8, 7, 8, "minecraft:quartz_slab");
        scene.box(0, 1, 7, 8, 6, 7, palette.wall());
        scene.box(0, 1, 1, 0, 6, 6, palette.wall());
        scene.box(8, 1, 1, 8, 6, 6, palette.wall());
        scene.box(0, 1, 0, 8, 6, 0, palette.wall());
        scene.box(1, 1, 0, 7, 3, 0, palette.window());
        scene.box(1, 4, 0, 7, 5, 0, palette.window());
        scene.block(4, 1, 0, "minecraft:iron_door", "facing=north", "half=lower",
                "hinge=left", "open=false", "powered=false");
        scene.block(4, 2, 0, "minecraft:iron_door", "facing=north", "half=upper",
                "hinge=left", "open=false", "powered=false");
        shopFittings(scene, type, chain, world, 6, 4, 6, 2);
        scene.joint(4, 0, VillageScene.Front.NORTH, ID_HOUSE, ID_HOUSE, "minecraft:empty",
                palette.walk());
        return scene;
    }

    /**
     * The modern plaza: a broad square with a rimmed fountain and street
     * joints on all four sides; the pool carries the layout family.
     */
    static VillageScene modernCenter(final Modern palette, final String streetPool) {
        final VillageScene scene = new VillageScene();
        scene.box(0, 0, 0, 20, 0, 20, palette.road());
        scene.box(2, 0, 2, 18, 0, 18, palette.walk());
        scene.box(8, 0, 8, 12, 0, 12, palette.ring());
        scene.box(9, 0, 9, 11, 0, 11, "minecraft:water");
        scene.joint(10, 0, VillageScene.Front.NORTH, ID_CENTER, ID_STREET, streetPool,
                palette.road());
        scene.joint(10, 20, VillageScene.Front.SOUTH, ID_CENTER, ID_STREET, streetPool,
                palette.road());
        scene.joint(0, 10, VillageScene.Front.WEST, ID_CENTER, ID_STREET, streetPool,
                palette.road());
        scene.joint(20, 10, VillageScene.Front.EAST, ID_CENTER, ID_STREET, streetPool,
                palette.road());
        return scene;
    }

    /**
     * Swaps every door block for a jigsaw block carrying the door as its
     * final state. Returns how many joints were written.
     */
    static int injectDoorJoints(final CompoundTag root, final String pool,
            final String name, final boolean edgeFallback) {
        final ListTag palette = root.getList("palette", Tag.TAG_COMPOUND);
        final ListTag blocks = root.getList("blocks", Tag.TAG_COMPOUND);

        // One jigsaw palette entry per facing - orientation is a blockstate
        // property, so a shared entry would point every joint the first
        // door's way.
        final Map<String, Integer> jigsawStates = new HashMap<>();
        int joints = 0;
        for (int i = 0; i < blocks.size(); i++) {
            final CompoundTag block = blocks.getCompound(i);
            final int state = block.getInt("state");
            if (state < 0 || state >= palette.size()) {
                continue;
            }
            final CompoundTag entry = palette.getCompound(state);
            final String blockName = entry.getString("Name");
            if (!blockName.endsWith("_door")) {
                continue;
            }
            final CompoundTag properties = entry.contains("Properties")
                    ? entry.getCompound("Properties") : new CompoundTag();
            final String facing = properties.getString("facing");
            if (facing.isEmpty()) {
                continue;
            }
            final int jigsawState = jigsawStates.computeIfAbsent(facing,
                    key -> appendJigsawPalette(palette, key));
            final CompoundTag joint = new CompoundTag();
            joint.putString("name", name);
            joint.putString("target", JOINT_TARGET);
            joint.putString("pool", pool);
            joint.putString("joint", JOINT_JOINT);
            joint.putString("final_state", blockStateString(entry));
            block.putInt("state", jigsawState);
            block.put("nbt", joint);
            blocks.set(i, block);
            joints++;
        }
        if (joints == 0 && edgeFallback) {
            joints = injectEdgeJoint(root, pool, name, palette, blocks);
        }
        return joints;
    }

    /**
     * The two-tier fallback (#24): a template with no door gets one joint
     * on its west edge at ground level - whatever block sits there becomes
     * the joint's final state, so the road meets the building's edge and
     * the block comes back after placement.
     */
    private static int injectEdgeJoint(final CompoundTag root, final String pool,
            final String name, final ListTag palette, final ListTag blocks) {
        final ListTag size = root.getList("size", Tag.TAG_INT);
        if (size.size() < 3) {
            return 0;
        }
        final int edgeZ = size.getInt(2) / 2;
        final CompoundTag joint = new CompoundTag();
        joint.putString("name", name);
        joint.putString("target", JOINT_TARGET);
        joint.putString("pool", pool);
        joint.putString("joint", JOINT_JOINT);
        int existing = -1;
        for (int i = 0; i < blocks.size(); i++) {
            final CompoundTag block = blocks.getCompound(i);
            final ListTag pos = block.getList("pos", Tag.TAG_INT);
            if (pos.size() == 3 && pos.getInt(0) == 0 && pos.getInt(1) == 0
                    && pos.getInt(2) == edgeZ) {
                existing = i;
                break;
            }
        }
        final int state = appendJigsawPalette(palette, "west");
        if (existing >= 0) {
            final CompoundTag block = blocks.getCompound(existing);
            final CompoundTag old = palette.getCompound(block.getInt("state"));
            joint.putString("final_state", blockStateString(old));
            block.putInt("state", state);
            block.put("nbt", joint);
            blocks.set(existing, block);
        } else {
            joint.putString("final_state", "minecraft:air");
            final CompoundTag block = new CompoundTag();
            final ListTag pos = new ListTag();
            pos.add(net.minecraft.nbt.IntTag.valueOf(0));
            pos.add(net.minecraft.nbt.IntTag.valueOf(0));
            pos.add(net.minecraft.nbt.IntTag.valueOf(edgeZ));
            block.put("pos", pos);
            block.put("state", net.minecraft.nbt.IntTag.valueOf(state));
            block.put("nbt", joint);
            blocks.add(block);
        }
        return 1;
    }

    /**
     * Appends the jigsaw palette entry oriented through the doorway and
     * returns its state index.
     */
    private static int appendJigsawPalette(final ListTag palette, final String facing) {
        final CompoundTag jigsaw = new CompoundTag();
        jigsaw.putString("Name", "minecraft:jigsaw");
        final CompoundTag properties = new CompoundTag();
        properties.putString("orientation", facing + "_up");
        jigsaw.put("Properties", properties);
        palette.add(jigsaw);
        return palette.size() - 1;
    }

    /** {@code minecraft:oak_door[facing=east,half=lower,...]} - the door as final state. */
    private static String blockStateString(final CompoundTag paletteEntry) {
        final StringBuilder text = new StringBuilder(paletteEntry.getString("Name"));
        if (paletteEntry.contains("Properties")) {
            final CompoundTag properties = paletteEntry.getCompound("Properties");
            final Map<String, String> sorted = new TreeMap<>();
            for (final String key : properties.getAllKeys()) {
                sorted.put(key, properties.getString(key));
            }
            text.append('[');
            boolean first = true;
            for (final Map.Entry<String, String> property : sorted.entrySet()) {
                if (!first) {
                    text.append(',');
                }
                first = false;
                text.append(property.getKey()).append('=').append(property.getValue());
            }
            text.append(']');
        }
        return text.toString();
    }

    /**
     * The vendor tree lives at the repository root, but the datagen JVM may
     * start in the root, a node directory or a run directory - walk up until
     * the committed inputs show up.
     */
    static Path locateVendorRoot() {
        Path probe = Path.of("").toAbsolutePath();
        for (int depth = 0; depth < 8; depth++) {
            final Path candidate = probe.resolve(Path.of("src", "datagen", "vendor", "structures"));
            if (Files.isDirectory(candidate)) {
                return candidate;
            }
            final Path parent = probe.getParent();
            if (parent == null) {
                break;
            }
            probe = parent;
        }
        throw new IllegalStateException(
                "vendored structures not found walking up from " + Path.of("").toAbsolutePath());
    }
}
//?}
