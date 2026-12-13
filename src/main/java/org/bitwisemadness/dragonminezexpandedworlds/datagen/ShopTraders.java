package org.bitwisemadness.dragonminezexpandedworlds.datagen;

//? if forge {
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
//?}

//? if forge {
/**
 * Pre-configured Lightman's Currency traders and the per-world goods they
 * sell (issue #18).
 *
 * <p>The block-entity NBT is captured from Lightman's own 2.3.0.6 save
 * format: the block writes {@code TraderID} + a {@code CustomTrader}
 * payload, and on the first server tick the block entity deserialises it,
 * moves the trader to its own position (so {@code Location} is deliberately
 * omitted - writing the target position would skip registration) and
 * assigns a fresh id. Only three things are strictly required: {@code Type},
 * a valid {@code Price}, and a sell item in slot 0. Every trader ships in
 * creative mode ({@code Creative}) so stock never runs out, per the issue's
 * LC-creative-trader rule.</p>
 *
 * <p>Prices follow the currency matrix from {@code dragonminez-lightmans}:
 * the chain is the dimension's ladder and the coin item is that ladder's
 * tier coin ({@code coinItemId}'s contract - {@code <ns>:<chain>_<tier>}),
 * so one goods table serves every world and only the coin id changes. The
 * quest-exclusive goods (senzu family, kaioshin fruit, might tree fruit,
 * sacred water) are filtered from these tables by construction and asserted
 * against by the gametest.</p>
 */
public final class ShopTraders {

    /** The nine shop archetypes of issue #18's shop table. */
    public enum ShopType {
        GENERAL, FOOD, TOOLS, CLOTHES, RECORDS, LIBRARY, LUXURY, BANK, APOTHEOSIS
    }

    /** One priced line: item, stack size per trade, coin tier, coin count. */
    public record Offer(String item, int amount, String tier, int coins) {
    }

    /** The ladder chains, matching {@code CurrencyChainSpec} ids. */
    public static final String CHAIN_ZENI = "zeni";
    public static final String CHAIN_POL = "pol";
    public static final String CHAIN_DOKURO = "dokuro";

    /**
     * Quest- and boss-reward goods that may never enter a trade table
     * (issue #18): the senzu family is the same acquisition class as the
     * three named quest items - all flagged, all filtered.
     */
    public static final Set<String> EXCLUDED = Set.of(
            "dragonminez:senzu_bean",
            "dragonminez:senzu_bean_red",
            "dragonminez:senzu_bean_blue",
            "dragonminez:senzu_bean_yellow",
            "dragonminez:senzu_bean_bag",
            "dragonminez:senzu_bean_seeds_red",
            "dragonminez:senzu_bean_seeds_blue",
            "dragonminez:senzu_bean_seeds_yellow",
            "dragonminez:kaioshin_fruit",
            "dragonminez:might_tree_fruit",
            "dragonminez:sacred_water");

    private ShopTraders() {
    }

    /** The ladder coin of a chain - {@code CurrencyMatrix.coinItemId}'s id contract. */
    public static String coin(final String chain, final String tier) {
        return "dragonminez_lightmans:" + chain + "_" + tier;
    }

    /**
     * The block-entity NBT for one pre-configured trader. The envelope is
     * what {@code TraderBlockEntity.saveAdditional} writes (id, trade slot
     * count, terminal flag) plus the {@code CustomTrader} payload the first
     * tick consumes.
     */
    public static CompoundTag trader(final String chain, final List<Offer> offers) {
        final CompoundTag custom = new CompoundTag();
        custom.putString("Type", "lightmanscurrency:item_trader");
        custom.putLong("ID", 0L);
        custom.putString("State", "NORMAL");
        custom.putBoolean("AlwaysShowOnTerminal", false);
        custom.put("RuleData", new ListTag());
        custom.put("Upgrades", new ListTag());
        custom.put("StoredMoney", new ListTag());
        final CompoundTag logger = new CompoundTag();
        logger.put("Notifications", new ListTag());
        custom.put("Logger", logger);
        custom.put("Stats", new CompoundTag());
        custom.putLong("LastInteraction", 0L);
        custom.putBoolean("Creative", true);
        custom.putBoolean("StoreCreativeMoney", false);
        custom.putString("Name", "");
        custom.putBoolean("LinkedToBank", false);
        custom.putBoolean("NotificationsEnabled", false);
        custom.putBoolean("ChatNotifications", true);
        custom.putInt("TeamNotifications", 0);
        custom.putBoolean("AlwaysShowSearchBox", false);
        custom.putInt("AcceptableTaxRate", 99);
        custom.putBoolean("IgnoreAllTaxCollectors", false);
        custom.put("IgnoreTaxCollectors", new LongArrayTag(new long[0]));
        custom.put("ItemStorage", new ListTag());
        custom.putInt("BaseTradeCount", offers.size());
        final ListTag trades = new ListTag();
        for (final Offer offer : offers) {
            trades.add(trade(chain, offer));
        }
        custom.put("Trades", trades);

        final CompoundTag blockEntity = new CompoundTag();
        blockEntity.putString("id", "lightmanscurrency:item_trader");
        blockEntity.putInt("TradeCount", offers.size());
        blockEntity.putBoolean("NetworkTrader", false);
        blockEntity.put("CustomTrader", custom);
        return blockEntity;
    }

    private static CompoundTag trade(final String chain, final Offer offer) {
        final CompoundTag price = new CompoundTag();
        price.putString("type", "lightmanscurrency:coins");
        price.putString("Chain", chain);
        final CompoundTag value = new CompoundTag();
        value.putString("Coin", coin(chain, offer.tier()));
        value.put("Amount", IntTag.valueOf(offer.coins()));
        final ListTag values = new ListTag();
        values.add(value);
        price.put("Value", values);

        final CompoundTag sell = new CompoundTag();
        sell.put("Slot", ByteTag.valueOf((byte) 0));
        sell.putString("id", offer.item());
        sell.put("Count", ByteTag.valueOf((byte) offer.amount()));
        final ListTag items = new ListTag();
        items.add(sell);

        final CompoundTag trade = new CompoundTag();
        trade.put("Price", price);
        trade.put("RuleData", new ListTag());
        trade.putString("Type", "lightmanscurrency:item");
        trade.put("Items", items);
        trade.putString("TradeDirection", "SALE");
        trade.putString("CustomName1", "");
        trade.putString("CustomName2", "");
        return trade;
    }

    /** Every trade table for one shop type in one world (issue #18). */
    public static List<Offer> offers(final ShopType type, final String world) {
        return switch (type) {
            case GENERAL -> List.of(
                    o("minecraft:torch", 8, "copper", 2),
                    o("minecraft:glass", 4, "copper", 3),
                    o("minecraft:bucket", 1, "copper", 12),
                    o("minecraft:crafting_table", 1, "copper", 12),
                    o("minecraft:furnace", 1, "copper", 16),
                    o("minecraft:ladder", 4, "copper", 6));
            case FOOD -> food(world);
            case TOOLS -> List.of(
                    o("minecraft:stone_pickaxe", 1, "copper", 24),
                    o("minecraft:stone_axe", 1, "copper", 24),
                    o("minecraft:stone_sword", 1, "copper", 20),
                    o("minecraft:stone_shovel", 1, "copper", 16),
                    o("minecraft:iron_pickaxe", 1, "iron", 2),
                    o("minecraft:iron_axe", 1, "iron", 2),
                    o("minecraft:iron_sword", 1, "iron", 3),
                    o("minecraft:iron_shovel", 1, "iron", 1),
                    o("minecraft:iron_hoe", 1, "iron", 1),
                    o("minecraft:diamond_pickaxe", 1, "gold", 1),
                    o("minecraft:diamond_sword", 1, "gold", 2),
                    o("minecraft:bow", 1, "iron", 4),
                    o("minecraft:arrow", 16, "copper", 16),
                    o("minecraft:shield", 1, "iron", 5),
                    o("minecraft:flint_and_steel", 1, "copper", 20));
            case CLOTHES -> clothes(world);
            case RECORDS -> records();
            case LIBRARY -> List.of(
                    o("minecraft:book", 1, "copper", 8),
                    o("minecraft:paper", 4, "copper", 4),
                    o("minecraft:bookshelf", 1, "iron", 2),
                    o("minecraft:lectern", 1, "iron", 3),
                    o("minecraft:writable_book", 1, "copper", 6),
                    o("minecraft:enchanted_book", 1, "emerald", 2));
            case LUXURY -> List.of(
                    o("minecraft:golden_apple", 1, "emerald", 1),
                    o("minecraft:diamond", 1, "gold", 6),
                    o("minecraft:emerald", 1, "gold", 4),
                    o("minecraft:gold_block", 1, "iron", 8),
                    o("minecraft:netherite_scrap", 1, "emerald", 2));
            case BANK -> List.of(
                    o("lightmanscurrency:coin_iron", 4, "copper", 350),
                    o("lightmanscurrency:coin_gold", 1, "iron", 9000),
                    o("lightmanscurrency:coin_emerald", 1, "gold", 90_000));
            case APOTHEOSIS -> List.of(
                    o("apotheosis:gem", 1, "emerald", 4),
                    o("apotheosis:gem_dust", 4, "iron", 8),
                    o("apotheosis:common_material", 1, "iron", 4),
                    o("apotheosis:rare_material", 1, "gold", 1),
                    o("apotheosis:sigil_of_socketing", 1, "gold", 2),
                    o("apotheosis:weapon_tome", 1, "gold", 3),
                    o("apotheosis:potion_charm", 1, "emerald", 2));
        };
    }

    /** Per-dimension food with generic filler so the stall is never empty. */
    private static List<Offer> food(final String world) {
        final List<Offer> offers = new ArrayList<>(List.of(
                o("minecraft:bread", 4, "copper", 4),
                o("minecraft:cooked_beef", 2, "copper", 6),
                o("minecraft:carrot", 4, "copper", 2)));
        switch (world) {
            case "overworld" -> offers.addAll(List.of(
                    o("dragonminez:cooked_dino_meat", 1, "copper", 12),
                    o("dragonminez:giant_fish_cooked", 1, "copper", 10),
                    o("dragonminez:giant_turtle_cooked", 1, "copper", 14),
                    o("dragonminez:dino_tail_cooked", 1, "copper", 8),
                    o("dmzsparking:hearty_meal", 1, "iron", 1)));
            case "namek", "new_namek" -> offers.addAll(List.of(
                    o("dragonminez:frog_legs_cooked", 1, "copper", 10),
                    o("dragonminez:giant_fish_cooked", 1, "copper", 10)));
            case "demon" -> offers.addAll(List.of(
                    o("dragonminez:medi_bug_worm", 1, "iron", 2),
                    o("dragonminez:medi_bug_rhino", 1, "iron", 3),
                    o("dragonminez:medi_bug_ant", 1, "iron", 2)));
            case "vegeta", "new_vegeta" -> offers.addAll(List.of(
                    o("dmzsparking:hearty_meal", 1, "iron", 1),
                    o("dmzsparking:saiyan_feast", 1, "iron", 3)));
            default -> {
                // Yardrat ships no food of its own - filler keeps the stall alive.
            }
        }
        return offers;
    }

    /** Per-dimension clothes with vanilla sets as filler (issue #18). */
    private static List<Offer> clothes(final String world) {
        return switch (world) {
            case "vegeta", "new_vegeta" -> List.of(
                    o("dmzsparking:bardock_armor_chestplate", 1, "gold", 1),
                    o("dmzsparking:bardock_armor_leggings", 1, "iron", 8),
                    o("dmzsparking:bardock_armor_boots", 1, "iron", 5),
                    o("dmzsparking:fasha_armor_chestplate", 1, "gold", 1),
                    o("dmzsparking:fasha_armor_leggings", 1, "iron", 8),
                    o("dragonminez:vegeta_saiyan_armor_chestplate", 1, "gold", 2),
                    o("dragonminez:vegeta_saiyan_armor_leggings", 1, "iron", 10),
                    o("dragonminez:vegeta_saiyan_armor_boots", 1, "iron", 6));
            case "namek", "new_namek" -> List.of(
                    o("dragonminez:slug_armor_chestplate", 1, "gold", 1),
                    o("dragonminez:slug_armor_helmet", 1, "iron", 5),
                    o("dragonminez:slug_armor_leggings", 1, "iron", 8),
                    o("dragonminez:slug_armor_boots", 1, "iron", 5),
                    o("minecraft:leather_chestplate", 1, "copper", 16),
                    o("minecraft:leather_leggings", 1, "copper", 12),
                    o("minecraft:leather_boots", 1, "copper", 8));
            case "yardrat" -> List.of(
                    o("dmzsparking:space_suit", 1, "iron", 8),
                    o("dmzsparking:space_suit_helmet", 1, "iron", 5),
                    o("dmzsparking:space_suit_leggings", 1, "iron", 6),
                    o("dmzsparking:space_suit_boots", 1, "iron", 4),
                    o("dragonminez:yardrat_armor_chestplate", 1, "gold", 1),
                    o("dragonminez:yardrat_armor_leggings", 1, "iron", 8),
                    o("dragonminez:yardrat_armor_boots", 1, "iron", 5));
            case "demon" -> List.of(
                    o("dragonminez:demon_gi_blue_armor_chestplate", 1, "gold", 1),
                    o("dragonminez:demon_gi_blue_armor_leggings", 1, "iron", 8),
                    o("dragonminez:demon_gi_blue_armor_boots", 1, "iron", 5),
                    o("dragonminez:piccolo_armor_chestplate", 1, "gold", 2),
                    o("dragonminez:piccolo_armor_helmet", 1, "iron", 6),
                    o("dragonminez:piccolo_armor_leggings", 1, "iron", 10),
                    o("dragonminez:piccolo_armor_boots", 1, "iron", 6));
            default -> List.of(
                    o("dmzsparking:citizen_clothes_chestplate", 1, "iron", 6),
                    o("dmzsparking:citizen_clothes_leggings", 1, "iron", 4),
                    o("dragonminez:a18_tournament_armor_chestplate", 1, "gold", 1),
                    o("dragonminez:a18_tournament_armor_leggings", 1, "iron", 8),
                    o("dragonminez:a18_tournament_armor_boots", 1, "iron", 5),
                    o("dragonminez:a17_armor_chestplate", 1, "gold", 1),
                    o("dragonminez:a17_armor_leggings", 1, "iron", 8),
                    o("dragonminez:a17_armor_boots", 1, "iron", 5));
        };
    }

    /** The sixteen vanilla discs; the two rarest quote at emerald tier. */
    private static List<Offer> records() {
        return List.of(
                o("minecraft:music_disc_13", 1, "gold", 1),
                o("minecraft:music_disc_11", 1, "gold", 1),
                o("minecraft:music_disc_cat", 1, "gold", 1),
                o("minecraft:music_disc_blocks", 1, "gold", 1),
                o("minecraft:music_disc_chirp", 1, "gold", 1),
                o("minecraft:music_disc_far", 1, "gold", 1),
                o("minecraft:music_disc_mall", 1, "gold", 1),
                o("minecraft:music_disc_mellohi", 1, "gold", 1),
                o("minecraft:music_disc_otherside", 1, "gold", 2),
                o("minecraft:music_disc_pigstep", 1, "emerald", 1),
                o("minecraft:music_disc_relic", 1, "emerald", 1),
                o("minecraft:music_disc_stal", 1, "gold", 1),
                o("minecraft:music_disc_strad", 1, "gold", 1),
                o("minecraft:music_disc_ward", 1, "gold", 1),
                o("minecraft:music_disc_wait", 1, "gold", 1),
                o("minecraft:music_disc_5", 1, "gold", 1));
    }

    private static Offer o(final String item, final int amount, final String tier,
                           final int coins) {
        return new Offer(item, amount, tier, coins);
    }
}
//?}
