package org.bitwisemadness.dragonminezexpandedworlds;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
//? if neoforge {
/*import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
 *///?} elif forge {
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
 //?} else {
/*import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
 *///?}

/**
 * The ore variant blocks: the eight vanilla ores for every approved host
 * stone of the gap matrix, named {@code <host>_<ore>_ore} (for example
 * {@code rocky_stone_coal_ore}) so each id names its host outright.
 *
 * <p>All blocks share vanilla ore behaviour: strength 3/3, a pickaxe
 * required for drops, stone sound, and the vanilla ore texture until a
 * host-differentiated art pass lands. The datagen and GameTest sides read
 * the same host and ore lists here, so registration, tags and assertions
 * can never drift apart.</p>
 */
public final class OreVariants {

    private static final String[] HOSTS = {
        "rocky_stone",
        "demon_rock",
        "makai_stone",
        "makai_strata_stone",
        "turquoise_rock",
        "hell_stone",
        "hell_deepstone",
        "beehay_rock",
        "beehay_rock_dark",
        "beehay_rock_deep",
        "beerus_stone",
        "beerus_stone_trim",
        "vampa_porous_rock",
        "sandstone",
        "terracotta",
        "red_sand"
    };

    private static final String[] ORES = {
        "coal", "copper", "iron", "gold", "diamond", "emerald", "lapis", "redstone"
    };

    // The four ores a stone pickaxe already mines in vanilla.
    private static final Set<String> STONE_TOOL_ORES = Set.of("coal", "copper", "iron", "lapis");

    private static final Map<String, Block> BLOCKS = new LinkedHashMap<>();

    private OreVariants() {
    }

    /** Every approved host stone, in stable order. */
    public static List<String> hosts() {
        return List.of(HOSTS);
    }

    /** Every ore type, in stable order. */
    public static List<String> ores() {
        return List.of(ORES);
    }

    /** The registry path shared by a host's block, item, and all data files. */
    public static String pathOf(final String host, final String ore) {
        return host + "_" + ore + "_ore";
    }

    /** The registered block for one host/ore pair. */
    public static Block block(final String host, final String ore) {
        final String path = pathOf(host, ore);
        final Block block = BLOCKS.get(path);
        if (block == null) {
            throw new IllegalStateException("ore variant not registered: " + path);
        }
        return block;
    }

    /** Whether the ore needs only a stone pickaxe (else iron) to drop, as in vanilla. */
    public static boolean stoneToolTier(final String ore) {
        return STONE_TOOL_ORES.contains(ore);
    }

    /** The vanilla block tag carrying the ore type, e.g. {@code minecraft:coal_ores}. */
    public static TagKey<Block> blockTag(final String ore) {
        return switch (ore) {
            case "coal" -> BlockTags.COAL_ORES;
            case "copper" -> BlockTags.COPPER_ORES;
            case "iron" -> BlockTags.IRON_ORES;
            case "gold" -> BlockTags.GOLD_ORES;
            case "diamond" -> BlockTags.DIAMOND_ORES;
            case "emerald" -> BlockTags.EMERALD_ORES;
            case "lapis" -> BlockTags.LAPIS_ORES;
            case "redstone" -> BlockTags.REDSTONE_ORES;
            default -> throw new IllegalStateException("unknown ore " + ore);
        };
    }

    /** The vanilla item tag carrying the ore type, e.g. {@code minecraft:coal_ores}. */
    public static TagKey<Item> itemTag(final String ore) {
        return switch (ore) {
            case "coal" -> ItemTags.COAL_ORES;
            case "copper" -> ItemTags.COPPER_ORES;
            case "iron" -> ItemTags.IRON_ORES;
            case "gold" -> ItemTags.GOLD_ORES;
            case "diamond" -> ItemTags.DIAMOND_ORES;
            case "emerald" -> ItemTags.EMERALD_ORES;
            case "lapis" -> ItemTags.LAPIS_ORES;
            case "redstone" -> ItemTags.REDSTONE_ORES;
            default -> throw new IllegalStateException("unknown ore " + ore);
        };
    }

    /** The Forge interop block tag, e.g. {@code forge:ores/coal}. */
    public static TagKey<Block> forgeBlockTag(final String ore) {
        return TagKey.create(Registries.BLOCK, id("forge", "ores/" + ore));
    }

    /** The Forge interop item tag, e.g. {@code forge:ores/coal}. */
    public static TagKey<Item> forgeItemTag(final String ore) {
        return TagKey.create(Registries.ITEM, id("forge", "ores/" + ore));
    }

    /**
     * The namespace whose {@code textures/block/<host>.png} is this host's
     * stone, so the datagen can compose each ore texture from the real host.
     */
    public static String hostNamespace(final String host) {
        return switch (host) {
            case "rocky_stone", "demon_rock", "makai_stone", "makai_strata_stone",
                 "turquoise_rock", "hell_stone", "hell_deepstone" -> "dragonminez";
            case "beehay_rock", "beehay_rock_dark", "beehay_rock_deep",
                 "beerus_stone", "beerus_stone_trim", "vampa_porous_rock" -> "dmzsparking";
            case "sandstone", "terracotta", "red_sand" -> "minecraft";
            default -> throw new IllegalStateException("unknown host " + host);
        };
    }

    // 1.20.1 has the two-arg constructor only where Forge backported the
    // static factories; 1.21 made the constructor private.
    //? if 1.21.1 {
    /*private static ResourceLocation id(final String namespace, final String path) {
        return ResourceLocation.fromNamespaceAndPath(namespace, path);
    }
    *///?} else {
    private static ResourceLocation id(final String namespace, final String path) {
        return new ResourceLocation(namespace, path);
    }
     //?}

    // Created during LOAD_REGISTRIES, the one window where the block
    // registry accepts writes; the datagen reads the same instances back.
    private static Block createBlock(final String path) {
        final Block block = new Block(BlockBehaviour.Properties.of()
                .strength(3.0F, 3.0F)
                .requiresCorrectToolForDrops()
                .sound(SoundType.STONE));
        BLOCKS.put(path, block);
        return block;
    }

    //? if fabric {
    /*static void registerAll() {
        for (final String host : HOSTS) {
            for (final String ore : ORES) {
                final String path = pathOf(host, ore);
                final Block block = createBlock(path);
                Registry.register(BuiltInRegistries.BLOCK, id(DragonMineZExpandedWorlds.MOD_ID, path), block);
                Registry.register(BuiltInRegistries.ITEM, id(DragonMineZExpandedWorlds.MOD_ID, path), new BlockItem(block, new Item.Properties()));
            }
        }
    }
     *///?} else {
    private static final DeferredRegister<Block> BLOCKS_REGISTER =
            DeferredRegister.create(Registries.BLOCK, DragonMineZExpandedWorlds.MOD_ID);
    private static final DeferredRegister<Item> ITEMS_REGISTER =
            DeferredRegister.create(Registries.ITEM, DragonMineZExpandedWorlds.MOD_ID);

    static {
        for (final String host : HOSTS) {
            for (final String ore : ORES) {
                final String path = pathOf(host, ore);
                BLOCKS_REGISTER.register(path, () -> createBlock(path));
                ITEMS_REGISTER.register(path, () -> new BlockItem(BLOCKS.get(path), new Item.Properties()));
            }
        }
    }

    /** Wires both registries into the mod event bus (NeoForge/Forge entry points). */
    public static void register(final IEventBus modBus) {
        BLOCKS_REGISTER.register(modBus);
        ITEMS_REGISTER.register(modBus);
    }
     //?}
}
