package org.bitwisemadness.dragonminezexpandedworlds.gametest;

//? if neoforge {
/*import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.bitwisemadness.dragonminezexpandedworlds.DragonMineZExpandedWorlds;
import org.bitwisemadness.dragonminezexpandedworlds.OreVariants;
 *///?}

/**
 * Smoke tests: the mod loads, and every ore variant block exists in the
 * registries with the tags that make it a first-class ore.
 *
 * <p>Keep the {@code expectedTests} count in {@code build.gradle} in sync
 * with the number of {@code @GameTest} methods here, or the harness fails
 * the run.</p>
 */
//? if neoforge {
/*@GameTestHolder(DragonMineZExpandedWorlds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SmokeGameTests {

    private SmokeGameTests() {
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
                final Optional<Holder.Reference<Block>> blockHolder = BuiltInRegistries.BLOCK.getHolder(id);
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
                final Optional<Holder.Reference<Item>> itemHolder = BuiltInRegistries.ITEM.getHolder(id);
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
                helper.assertTrue(SmokeGameTests.class.getResource(path) != null,
                        "missing texture " + path);
            }
        }
        helper.succeed();
    }
}
*///?}
