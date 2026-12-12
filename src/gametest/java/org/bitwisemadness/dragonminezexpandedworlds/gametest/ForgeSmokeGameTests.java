package org.bitwisemadness.dragonminezexpandedworlds.gametest;

//? if forge {
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.bitwisemadness.dragonminezexpandedworlds.DragonMineZExpandedWorlds;
import org.bitwisemadness.dragonminezexpandedworlds.OreVariants;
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
