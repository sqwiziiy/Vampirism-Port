package de.teamlapen.vampirism.entity.villager;

import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.entity.converted.ConvertedVillagerEntity;
import de.teamlapen.vampirism.items.BloodBottleItem;
import de.teamlapen.vampirism.util.TotemHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/** Forge 1.20.1 item listings for Vampirism villager professions. */
public final class VampirismVillagerTrades {
    private VampirismVillagerTrades() {
    }

    public static Map<Integer, VillagerTrades.ItemListing[]> priestTrades() {
        return Map.of(
                1, new VillagerTrades.ItemListing[]{
                        new VillagerTrades.EmeraldForItems(ModItems.PURE_SALT, 25, 2, 4),
                        new VillagerTrades.EmeraldForItems(ModItems.ITEM_GARLIC, 30, 6, 2)
                },
                2, new VillagerTrades.ItemListing[]{
                        new VillagerTrades.ItemsForEmeralds(ModItems.HOLY_WATER_BOTTLE_NORMAL, 3, 5, 4),
                        new VillagerTrades.EmeraldForItems(ModItems.SOUL_ORB_VAMPIRE, 10, 10, 4),
                        new VillagerTrades.EmeraldForItems(ModItems.VAMPIRE_BLOOD_BOTTLE, 9, 4, 5),
                        new VillagerTrades.ItemsForEmeralds(ModItems.CRUCIFIX_NORMAL, 1, 1, 1)
                },
                3, new VillagerTrades.ItemListing[]{
                        new VillagerTrades.ItemsForEmeralds(ModItems.HOLY_WATER_BOTTLE_ENHANCED, 2, 5, 4)
                },
                4, new VillagerTrades.ItemListing[]{
                        new VillagerTrades.ItemsForEmeralds(ModItems.HOLY_WATER_BOTTLE_ULTIMATE, 1, 4, 4)
                },
                5, new VillagerTrades.ItemListing[]{
                        new VillagerTrades.ItemsForEmeralds(ModItems.HOLY_WATER_BOTTLE_ENHANCED, 3, 4, 4)
                }
        );
    }

    public static Map<Integer, VillagerTrades.ItemListing[]> hunterExpertTrades() {
        return Map.of(
                1, new VillagerTrades.ItemListing[]{
                        new ItemsForSouls(new Price(10, 20), ModItems.ITEM_GARLIC, new Price(2, 5)),
                        new ItemsForSouls(new Price(30, 40), ModItems.ARMOR_OF_SWIFTNESS_CHEST_NORMAL, new Price(1, 1), 8, 1),
                        new ItemsForSouls(new Price(25, 35), ModItems.ARMOR_OF_SWIFTNESS_LEGS_NORMAL, new Price(1, 1), 7, 1),
                        new ItemsForSouls(new Price(10, 15), ModItems.ARMOR_OF_SWIFTNESS_FEET_NORMAL, new Price(1, 1), 5, 1),
                        new ItemsForSouls(new Price(20, 30), ModItems.ARMOR_OF_SWIFTNESS_HEAD_NORMAL, new Price(1, 1), 6, 1),
                        new VampireForestMapTrade(5, 3, 2)
                },
                2, new VillagerTrades.ItemListing[]{
                        new ItemsForSouls(new Price(25, 45), Items.DIAMOND, new Price(1, 1), 2, 5),
                        new ItemsForSouls(new Price(10, 20), ModItems.CROSSBOW_ARROW_NORMAL, new Price(5, 15)),
                        new VillagerTrades.ItemsForEmeralds(ModItems.SOUL_ORB_VAMPIRE, 10, 10, 4),
                        new ItemsForSouls(new Price(30, 40), ModItems.HUNTER_COAT_CHEST_NORMAL, new Price(1, 1), 8, 1),
                        new ItemsForSouls(new Price(25, 35), ModItems.HUNTER_COAT_LEGS_NORMAL, new Price(1, 1), 7, 1),
                        new ItemsForSouls(new Price(10, 15), ModItems.HUNTER_COAT_FEET_NORMAL, new Price(1, 1), 5, 1),
                        new ItemsForSouls(new Price(20, 30), ModItems.HUNTER_COAT_HEAD_NORMAL, new Price(1, 1), 6, 1),
                        new ItemsForSouls(new Price(30, 40), ModItems.ARMOR_OF_SWIFTNESS_CHEST_ENHANCED, new Price(1, 1), 8, 1),
                        new ItemsForSouls(new Price(25, 35), ModItems.ARMOR_OF_SWIFTNESS_LEGS_ENHANCED, new Price(1, 1), 7, 1),
                        new ItemsForSouls(new Price(10, 15), ModItems.ARMOR_OF_SWIFTNESS_FEET_ENHANCED, new Price(1, 1), 5, 1),
                        new ItemsForSouls(new Price(20, 30), ModItems.ARMOR_OF_SWIFTNESS_HEAD_ENHANCED, new Price(1, 1), 6, 1)
                },
                3, new VillagerTrades.ItemListing[]{
                        new ItemsForSouls(new Price(40, 64), ModItems.VAMPIRE_BOOK, new Price(1, 1), 10, 1),
                        new ItemsForSouls(new Price(30, 40), ModItems.HUNTER_COAT_CHEST_ENHANCED, new Price(1, 1), 8, 1),
                        new ItemsForSouls(new Price(25, 35), ModItems.HUNTER_COAT_LEGS_ENHANCED, new Price(1, 1), 7, 1),
                        new ItemsForSouls(new Price(10, 15), ModItems.HUNTER_COAT_FEET_ENHANCED, new Price(1, 1), 5, 1),
                        new ItemsForSouls(new Price(20, 30), ModItems.HUNTER_COAT_HEAD_ENHANCED, new Price(1, 1), 6, 1),
                        new ItemsForSouls(new Price(30, 45), ModItems.ARMOR_OF_SWIFTNESS_CHEST_ULTIMATE, new Price(1, 1), 8, 1),
                        new ItemsForSouls(new Price(25, 45), ModItems.ARMOR_OF_SWIFTNESS_LEGS_ULTIMATE, new Price(1, 1), 7, 1),
                        new ItemsForSouls(new Price(15, 30), ModItems.ARMOR_OF_SWIFTNESS_FEET_ULTIMATE, new Price(1, 1), 5, 1),
                        new ItemsForSouls(new Price(20, 30), ModItems.ARMOR_OF_SWIFTNESS_HEAD_ULTIMATE, new Price(1, 1), 6, 1)
                },
                4, new VillagerTrades.ItemListing[]{
                        new ItemsForSouls(new Price(20, 32), Items.DIAMOND, new Price(1, 2))
                },
                5, new VillagerTrades.ItemListing[]{
                        new ItemsForSouls(new Price(30, 55), ModItems.HUNTER_COAT_CHEST_ULTIMATE, new Price(1, 1), 8, 1),
                        new ItemsForSouls(new Price(25, 55), ModItems.HUNTER_COAT_LEGS_ULTIMATE, new Price(1, 1), 7, 1),
                        new ItemsForSouls(new Price(20, 35), ModItems.HUNTER_COAT_FEET_ULTIMATE, new Price(1, 1), 5, 1),
                        new ItemsForSouls(new Price(20, 35), ModItems.HUNTER_COAT_HEAD_ULTIMATE, new Price(1, 1), 6, 1)
                }
        );
    }

    public static Map<Integer, VillagerTrades.ItemListing[]> vampireExpertTrades() {
        ItemLike[] cloaks = {
                ModItems.VAMPIRE_CLOAK_BLACK_BLUE,
                ModItems.VAMPIRE_CLOAK_BLACK_RED,
                ModItems.VAMPIRE_CLOAK_BLACK_WHITE,
                ModItems.VAMPIRE_CLOAK_RED_BLACK,
                ModItems.VAMPIRE_CLOAK_WHITE_BLACK
        };
        return Map.of(
                1, new VillagerTrades.ItemListing[]{
                        new ItemsForHeart(new Price(10, 15), ModItems.PURE_BLOOD_0, new Price(1, 1)),
                        new BloodBottleForHeart(new Price(3, 12), new Price(1, 15), 9),
                        new VillagerTrades.EmeraldForItems(ModBlocks.VAMPIRE_ORCHID, 4, 1, 3),
                        new VampireForestMapTrade(5, 3, 2)
                },
                2, new VillagerTrades.ItemListing[]{
                        new ItemsForHeart(new Price(25, 30), ModItems.PURE_BLOOD_1, new Price(1, 1), 10, 1),
                        new ItemsForHeart(new Price(1, 5), ModBlocks.COFFIN_RED, new Price(1, 1), 2, 2),
                        new ItemsForHeart(new Price(10, 25), ModItems.BLOOD_INFUSED_IRON_INGOT, new Price(1, 3))
                },
                3, new VillagerTrades.ItemListing[]{
                        new ItemsForHeart(new Price(30, 40), ModItems.PURE_BLOOD_2, new Price(1, 1), 10, 1),
                        new ItemsForHeart(new Price(15, 30), ModItems.BLOOD_INFUSED_ENHANCED_IRON_INGOT, new Price(1, 2))
                },
                4, new VillagerTrades.ItemListing[]{
                        new ItemsForHeart(new Price(20, 30), ModItems.PURE_BLOOD_3, new Price(1, 1), 10, 1),
                        new ItemsForHeart(new Price(10, 30), cloaks, new Price(1, 1), 10, 2)
                },
                5, new VillagerTrades.ItemListing[]{
                        new ItemsForHeart(new Price(30, 40), ModItems.PURE_BLOOD_4, new Price(1, 1), 10, 1),
                        new ItemsForHeart(new Price(10, 30), cloaks, new Price(1, 1), 10, 2),
                        new VillagerTrades.ItemsForEmeralds(ModItems.HEART_SEEKER_ULTIMATE, 40, 1, 15),
                        new VillagerTrades.ItemsForEmeralds(ModItems.HEART_STRIKER_ULTIMATE, 40, 1, 15)
                }
        );
    }

    public static VillagerTrades.ItemListing[] convertedVillagerTrades() {
        return new VillagerTrades.ItemListing[]{
                new VillagerTrades.EmeraldForItems(ModItems.HUMAN_HEART, 9, 2, 2),
                new VillagerTrades.ItemsForEmeralds(ModItems.HUMAN_HEART, 3, 9, 2),
                new ItemsForEmeraldsTradeWithDamage(BloodBottleItem.getStackWithDamage(9), 1, 1, 20, 2)
        };
    }

    public static final class Price {
        private final int min;
        private final int max;

        public Price(int min, int max) {
            this.min = min;
            this.max = max;
        }

        public int roll(RandomSource random) {
            return min >= max ? min : min + random.nextInt(max - min);
        }
    }

    private static final class ItemsForSouls implements VillagerTrades.ItemListing {
        private final Price price;
        private final ItemLike[] results;
        private final Price resultCount;
        private final int xp;
        private final int maxUses;

        private ItemsForSouls(Price price, ItemLike result, Price resultCount) {
            this(price, new ItemLike[]{result}, resultCount, 2, 8);
        }

        private ItemsForSouls(Price price, ItemLike result, Price resultCount, int xp, int maxUses) {
            this(price, new ItemLike[]{result}, resultCount, xp, maxUses);
        }

        private ItemsForSouls(Price price, ItemLike[] results, Price resultCount, int xp, int maxUses) {
            this.price = price;
            this.results = results;
            this.resultCount = resultCount;
            this.xp = xp;
            this.maxUses = maxUses;
        }

        @Override
        public MerchantOffer getOffer(Entity entity, RandomSource random) {
            ItemLike result = results[random.nextInt(results.length)];
            return new MerchantOffer(new ItemStack(ModItems.SOUL_ORB_VAMPIRE, price.roll(random)),
                    new ItemStack(result.asItem(), resultCount.roll(random)), maxUses, xp, 0.2F);
        }
    }

    private static final class ItemsForHeart implements VillagerTrades.ItemListing {
        private final Price price;
        private final ItemLike[] results;
        private final Price resultCount;
        private final int xp;
        private final int maxUses;

        private ItemsForHeart(Price price, ItemLike result, Price resultCount) {
            this(price, new ItemLike[]{result}, resultCount, 2, 8);
        }

        private ItemsForHeart(Price price, ItemLike result, Price resultCount, int xp, int maxUses) {
            this(price, new ItemLike[]{result}, resultCount, xp, maxUses);
        }

        private ItemsForHeart(Price price, ItemLike[] results, Price resultCount, int xp, int maxUses) {
            this.price = price;
            this.results = results;
            this.resultCount = resultCount;
            this.xp = xp;
            this.maxUses = maxUses;
        }

        @Override
        public MerchantOffer getOffer(Entity entity, RandomSource random) {
            ItemLike result = results[random.nextInt(results.length)];
            return new MerchantOffer(new ItemStack(ModItems.HUMAN_HEART, price.roll(random)),
                    new ItemStack(result.asItem(), resultCount.roll(random)), maxUses, xp, 0.2F);
        }
    }

    private static final class BloodBottleForHeart implements VillagerTrades.ItemListing {
        private final Price heartCount;
        private final Price bottleCount;
        private final int damage;

        private BloodBottleForHeart(Price heartCount, Price bottleCount, int damage) {
            this.heartCount = heartCount;
            this.bottleCount = bottleCount;
            this.damage = damage;
        }

        @Override
        public MerchantOffer getOffer(Entity entity, RandomSource random) {
            ItemStack bottle = new ItemStack(ModItems.BLOOD_BOTTLE, bottleCount.roll(random));
            bottle.setDamageValue(damage);
            return new MerchantOffer(new ItemStack(ModItems.HUMAN_HEART, heartCount.roll(random)),
                    bottle, 8, 2, 0.2F);
        }
    }

    private static final class ItemsForEmeraldsTradeWithDamage implements VillagerTrades.ItemListing {
        private final ItemStack result;
        private final int emeraldCost;
        private final int resultCount;
        private final int maxUses;
        private final int xp;
        private final float priceMultiplier;

        private ItemsForEmeraldsTradeWithDamage(ItemStack result, int emeraldCost, int resultCount,
                                                int maxUses, int xp) {
            this.result = result.copy();
            this.emeraldCost = emeraldCost;
            this.resultCount = resultCount;
            this.maxUses = maxUses;
            this.xp = xp;
            this.priceMultiplier = 0.05F;
        }

        @Override
        public MerchantOffer getOffer(Entity entity, RandomSource random) {
            ItemStack output = result.copy();
            output.setCount(resultCount);
            return new MerchantOffer(new ItemStack(Items.EMERALD, emeraldCost), output,
                    maxUses, xp, priceMultiplier);
        }
    }

    private static final class VampireForestMapTrade implements VillagerTrades.ItemListing {
        private final int emeraldCost;
        private final int maxUses;
        private final int villagerXp;

        private VampireForestMapTrade(int emeraldCost, int maxUses, int villagerXp) {
            this.emeraldCost = emeraldCost;
            this.maxUses = maxUses;
            this.villagerXp = villagerXp;
        }

        @Nullable
        @Override
        public MerchantOffer getOffer(Entity trader, RandomSource random) {
            if (!(trader instanceof ConvertedVillagerEntity)
                    || !(trader.level() instanceof ServerLevel serverLevel)) {
                return null;
            }
            return TotemHelper.getTotemNearPos(serverLevel, trader.blockPosition(), true)
                    .flatMap(totem -> totem.getVampireForestLocation().map(forest -> mapOffer(serverLevel, forest)))
                    .orElse(null);
        }

        private MerchantOffer mapOffer(ServerLevel serverLevel, BlockPos forest) {
            ItemStack map = MapItem.create(serverLevel, forest.getX(), forest.getZ(), (byte) 3, true, true);
            MapItem.renderBiomePreviewMap(serverLevel, map);
            MapItemSavedData.addTargetDecoration(map, forest, "+", MapDecoration.Type.TARGET_POINT);
            map.setHoverName(Component.translatable("biome.vampirism.vampire_forest"));
            return new MerchantOffer(new ItemStack(Items.EMERALD, emeraldCost), new ItemStack(Items.COMPASS),
                    map, maxUses, villagerXp, 0.2F);
        }
    }
}
