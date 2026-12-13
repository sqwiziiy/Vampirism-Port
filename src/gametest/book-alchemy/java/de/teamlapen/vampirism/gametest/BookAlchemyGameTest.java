package de.teamlapen.vampirism.gametest;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.blockentity.AlchemicalCauldronBlockEntity;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.ModVillage;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.player.hunter.skills.HunterSkills;
import de.teamlapen.vampirism.entity.villager.VampirismVillagerTrades;
import de.teamlapen.vampirism.inventory.AlchemicalCauldronMenu;
import de.teamlapen.vampirism.items.BlessableItem;
import de.teamlapen.vampirism.items.VampireBookItem;
import de.teamlapen.vampirism.util.VampireBookManager;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Focused production-path evidence for F43 book offers and existing alchemy contracts. */
public final class BookAlchemyGameTest {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 160)
    public void hunterExpertSellsForgeDefinedGenericBookThroughRealMerchantMenu(GameTestHelper helper) {
        Map<Integer, VillagerTrades.ItemListing[]> hunter = VillagerTrades.TRADES.get(ModVillage.HUNTER_EXPERT);
        Map<Integer, VillagerTrades.ItemListing[]> vampire = VillagerTrades.TRADES.get(ModVillage.VAMPIRE_EXPERT);
        List<VillagerTrades.ItemListing> bookListings = findBookListings(helper.getLevel(), hunter);
        boolean vampireHasBook = !findBookListings(helper.getLevel(), vampire).isEmpty();
        boolean convertedHasBook = findBookListings(helper.getLevel(),
                Map.of(1, ModVillage.CONVERTED_TRADES)).size() > 0;

        helper.assertTrue(bookListings.size() == 1 && !vampireHasBook && !convertedHasBook,
                "Forge has one Vampire Book listing on Hunter Expert level 3; Vampire Expert and converted-villager offers do not sell one");

        VillagerTrades.ItemListing listing = bookListings.get(0);
        MerchantOffer sample = listing.getOffer(EntityType.VILLAGER.create(helper.getLevel()), RandomSource.create(4301));
        helper.assertTrue(sample != null
                        && sample.getResult().is(ModItems.VAMPIRE_BOOK)
                        && sample.getResult().getCount() == 1
                        && !sample.getResult().hasTag()
                        && sample.getCostA().is(ModItems.SOUL_ORB_VAMPIRE)
                        && sample.getCostA().getCount() >= 40 && sample.getCostA().getCount() < 64
                        && sample.getCostB().isEmpty()
                        && sample.getMaxUses() == 1 && sample.getXp() == 10
                        && Math.abs(sample.getPriceMultiplier() - 0.2F) < 0.0001F,
                "Forge Hunter Expert listing is 40-63 vampire soul orbs for one generic book, XP 10, max uses 1, multiplier .2");

        List<ItemStack> generatedBooks = VampireBookManager.getInstance().getAllBookItems();
        boolean namedCorpusValid = !generatedBooks.isEmpty() && generatedBooks.stream().allMatch(stack -> {
            CompoundTag tag = stack.getTag();
            if (!stack.is(ModItems.VAMPIRE_BOOK) || tag == null
                    || !tag.contains("id", net.minecraft.nbt.Tag.TAG_STRING)
                    || !tag.contains("author", net.minecraft.nbt.Tag.TAG_STRING)
                    || !tag.contains("title", net.minecraft.nbt.Tag.TAG_STRING)) {
                return false;
            }
            VampireBookManager.BookContext context = VampireBookManager.getInstance()
                    .getBookContextById(tag.getString("id"));
            return !"error".equals(context.id())
                    && tag.getString("title").equals(context.book().title())
                    && stack.getHoverName().getString().equals(context.book().title());
        });
        ItemStack genericBook = new ItemStack(ModItems.VAMPIRE_BOOK);
        boolean genericNameValid = genericBook.getHoverName().equals(ModItems.VAMPIRE_BOOK.getName(genericBook));
        boolean normalPurchase = executeBookPurchase(helper, listing, false, 4302);
        boolean quickMovePurchase = executeBookPurchase(helper, listing, true, 4303);

        helper.assertTrue(namedCorpusValid && genericNameValid && normalPurchase && quickMovePurchase,
                "named corpus=" + namedCorpusValid + " genericName=" + genericNameValid
                        + " normalPurchase=" + normalPurchase + " quickMovePurchase=" + quickMovePurchase
                        + "; named loot/creative variants must resolve their stored title while both real MerchantMenu pickup paths preserve the generic Forge trade result");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 390)
    public void cleansingAltarEnforcesHunterStartGateAnd316TickDuration(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos altarPos = helper.absolutePos(new BlockPos(3, 1, 3));
        level.setBlock(altarPos, ModBlocks.ALTAR_CLEANSING.defaultBlockState(), 3);

        ServerPlayer normal = hunter(helper, altarPos, 1);
        ServerPlayer enhanced = hunter(helper, altarPos.offset(2, 0, 0), 3);
        VampirismComponentKeys.HUNTER_PLAYER.get(enhanced).getSkillHandler().enableSkill(HunterSkills.ENHANCED_BLESSING);

        ServerPlayer neutral = helper.makeMockServerPlayerInLevel();
        neutral.setPos(altarPos.getX() + 0.5D, altarPos.getY() + 1.0D, altarPos.getZ() + 1.5D);
        neutral.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PURE_SALT_WATER));
        InteractionResult use = ((BlessableItem) ModItems.PURE_SALT_WATER).useOn(context(neutral, altarPos));
        helper.assertTrue(use == InteractionResult.PASS && !neutral.isUsingItem()
                        && neutral.getItemInHand(InteractionHand.MAIN_HAND).is(ModItems.PURE_SALT_WATER),
                "non-Hunters cannot start or consume the altar blessing input");

        normal.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PURE_SALT_WATER));
        enhanced.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PURE_SALT_WATER));
        InteractionResult normalStarted = ((BlessableItem) ModItems.PURE_SALT_WATER).useOn(context(normal, altarPos));
        InteractionResult enhancedStarted = ((BlessableItem) ModItems.PURE_SALT_WATER).useOn(context(enhanced, altarPos));
        helper.assertTrue(normalStarted.consumesAction() && enhancedStarted.consumesAction()
                        && normal.isUsingItem() && enhanced.isUsingItem()
                        && ((BlessableItem) ModItems.PURE_SALT_WATER).getUseDuration(normal.getUseItem()) == 316,
                "the real altar path must start the 316-tick use action for both supported Hunter tiers");

        // GameTest's mock ServerPlayer remains in the use state but does not
        // decrement its use timer as a connected client would. F41 separately
        // covers finishUsingItem; this fixture only verifies the production start gate.
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 520)
    public void cauldronWorldTicksConsumeRecipeAndNormalOrQuickMoveCollectionAwardsOnce(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos normalPos = helper.absolutePos(new BlockPos(2, 1, 2));
        BlockPos quickPos = helper.absolutePos(new BlockPos(13, 1, 2));
        CauldronFixture normal = createCauldron(helper, normalPos);
        CauldronFixture quick = createCauldron(helper, quickPos);
        AlchemicalCauldronBlockEntity normalCauldron = normal.cauldron();
        AlchemicalCauldronBlockEntity quickCauldron = quick.cauldron();
        ResourceLocation recipeId = new ResourceLocation("vampirism", "alchemical_cauldron/garlic_diffuser_core_improved");

        helper.runAfterDelay(215, () -> {
            ItemStack expected = new ItemStack(ModItems.GARLIC_DIFFUSER_CORE_IMPROVED);
            CompoundTag normalBeforeTake = normalCauldron.saveWithoutMetadata();
            CompoundTag quickBeforeTake = quickCauldron.saveWithoutMetadata();
            helper.assertTrue(ItemStack.isSameItemSameTags(normalCauldron.getItem(2), expected)
                            && ItemStack.isSameItemSameTags(quickCauldron.getItem(2), expected)
                            && normalCauldron.getItem(1).isEmpty() && quickCauldron.getItem(1).isEmpty()
                            && normalBeforeTake.getCompound("RecipesUsed").getInt(recipeId.toString()) == 1
                            && quickBeforeTake.getCompound("RecipesUsed").getInt(recipeId.toString()) == 1,
                    "normal result=" + normalCauldron.getItem(2) + " quick result=" + quickCauldron.getItem(2)
                            + " normal ingredient=" + normalCauldron.getItem(1) + " quick ingredient=" + quickCauldron.getItem(1)
                            + " recipe counts=" + normalBeforeTake.getCompound("RecipesUsed") + '/' + quickBeforeTake.getCompound("RecipesUsed")
                            + "; registered cauldron block tick must cook the real recipe, consume one ingredient, and persist one pending recipe award");

            ServerPlayer normalOwner = normal.owner();
            ServerPlayer quickOwner = quick.owner();
            AlchemicalCauldronMenu normalMenu = openCauldronMenu(normalCauldron, normalOwner);
            AlchemicalCauldronMenu quickMenu = openCauldronMenu(quickCauldron, quickOwner);
            ExperienceOrb mergeProbe = new ExperienceOrb(level, normalOwner.getX(), normalOwner.getY(), normalOwner.getZ(), 1);
            helper.assertTrue(level.addFreshEntity(mergeProbe), "XP merge probe must enter the test level");
            int mergeResidue = Math.floorMod(mergeProbe.getId(), 40);
            long mergeSeed = seedForConsecutiveOrbMerges(level, mergeResidue);
            Map<UUID, ExperienceOrbSnapshot> normalOrbsBeforeTake = experienceOrbsNear(level, normalOwner);
            Map<UUID, ExperienceOrbSnapshot> quickOrbsBeforeTake = experienceOrbsNear(level, quickOwner);
            logExperienceReadback("PICKUP", "before", normalOwner, normalOrbsBeforeTake, normal.xpBefore());
            logExperienceReadback("QUICK_MOVE", "before", quickOwner, quickOrbsBeforeTake, quick.xpBefore());
            level.getRandom().setSeed(mergeSeed);
            normalMenu.clicked(2, 0, ClickType.PICKUP, normalOwner);
            Map<UUID, ExperienceOrbSnapshot> normalOrbsImmediatelyAfterTake = experienceOrbsNear(level, normalOwner);
            Map<UUID, ExperienceOrbSnapshot> normalTrackedOrbs = trackedExperienceOrbs(
                    normalOrbsBeforeTake, normalOrbsImmediatelyAfterTake);
            int normalImmediateXp = normalOwner.totalExperience - normal.xpBefore()
                    + experienceOrbDelta(normalOrbsBeforeTake, normalOrbsImmediatelyAfterTake);
            int legacyNormalImmediateXp = normalOwner.totalExperience - normal.xpBefore()
                    + legacyValueOnlyExperience(level, normalOwner);
            boolean mergeReproduced = normalOrbsImmediatelyAfterTake.containsKey(mergeProbe.getUUID())
                    && normalOrbsImmediatelyAfterTake.get(mergeProbe.getUUID()).value() == 1
                    && normalOrbsImmediatelyAfterTake.get(mergeProbe.getUUID()).multiplicity() == 3
                    && legacyNormalImmediateXp == 1 && normalImmediateXp == 2;
            logExperienceReadback("PICKUP", "immediate", normalOwner, normalOrbsImmediatelyAfterTake, normal.xpBefore());
            ItemStack normalReceived = normalMenu.getCarried();
            quickMenu.clicked(2, 0, ClickType.QUICK_MOVE, quickOwner);
            Map<UUID, ExperienceOrbSnapshot> quickOrbsImmediatelyAfterTake = experienceOrbsNear(level, quickOwner);
            Map<UUID, ExperienceOrbSnapshot> quickTrackedOrbs = trackedExperienceOrbs(
                    quickOrbsBeforeTake, quickOrbsImmediatelyAfterTake);
            int quickImmediateXp = quickOwner.totalExperience - quick.xpBefore()
                    + experienceOrbDelta(quickOrbsBeforeTake, quickOrbsImmediatelyAfterTake);
            logExperienceReadback("QUICK_MOVE", "immediate", quickOwner, quickOrbsImmediatelyAfterTake, quick.xpBefore());

            int quickMoveCount = 0;
            for (int i = 0; i < quickOwner.getInventory().getContainerSize(); i++) {
                ItemStack stack = quickOwner.getInventory().getItem(i);
                if (stack.is(ModItems.GARLIC_DIFFUSER_CORE_IMPROVED)) {
                    quickMoveCount += stack.getCount();
                }
            }
            CompoundTag normalAfterTake = normalCauldron.saveWithoutMetadata();
            CompoundTag quickAfterTake = quickCauldron.saveWithoutMetadata();
            boolean collected = normalReceived.is(ModItems.GARLIC_DIFFUSER_CORE_IMPROVED)
                    && normalReceived.getCount() == 1
                    && quickMoveCount == 1
                    && normalCauldron.getItem(2).isEmpty() && quickCauldron.getItem(2).isEmpty()
                    && normalOwner.getRecipeBook().contains(recipeId) && quickOwner.getRecipeBook().contains(recipeId)
                    && normalAfterTake.getCompound("RecipesUsed").isEmpty()
                    && quickAfterTake.getCompound("RecipesUsed").isEmpty();
            int quickCountAfterTransfer = quickMoveCount;
            helper.runAfterDelay(5, () -> {
                Map<UUID, ExperienceOrbSnapshot> normalOrbsAfterTicks = resolveExperienceOrbs(level, normalTrackedOrbs);
                Map<UUID, ExperienceOrbSnapshot> quickOrbsAfterTicks = resolveExperienceOrbs(level, quickTrackedOrbs);
                int normalXp = normalOwner.totalExperience - normal.xpBefore()
                        + experienceOrbDelta(normalOrbsBeforeTake, normalOrbsAfterTicks);
                int quickXp = quickOwner.totalExperience - quick.xpBefore()
                        + experienceOrbDelta(quickOrbsBeforeTake, quickOrbsAfterTicks);
                logExperienceReadback("PICKUP", "after_5_ticks", normalOwner, normalOrbsAfterTicks, normal.xpBefore());
                logExperienceReadback("QUICK_MOVE", "after_5_ticks", quickOwner, quickOrbsAfterTicks, quick.xpBefore());
                boolean experienceAwarded = normalXp == 2 && quickXp == 2;
                helper.assertTrue(collected && mergeReproduced && normalImmediateXp == 2 && quickImmediateXp == 2
                                && experienceAwarded,
                        "collected=" + collected + " experience=" + experienceAwarded + " normalReceived=" + normalReceived
                                + " quickCount=" + quickCountAfterTransfer + " normalUnlocked=" + normalOwner.getRecipeBook().contains(recipeId)
                                + " quickUnlocked=" + quickOwner.getRecipeBook().contains(recipeId)
                                + " mergeReproduced=" + mergeReproduced + " legacyNormalImmediateXp=" + legacyNormalImmediateXp
                                + " normalImmediateXp=" + normalImmediateXp + " quickImmediateXp=" + quickImmediateXp
                                + " normalXpConservedAfter5Ticks=" + normalXp + " quickXpConservedAfter5Ticks=" + quickXp
                                + " normalOrbsAfter5Ticks=" + normalOrbsAfterTicks + " quickOrbsAfter5Ticks=" + quickOrbsAfterTicks
                                + "; normal pickup and QUICK_MOVE must each consume one output, unlock the recipe, drain the saved award once, and grant the recipe's exact 2 XP");
                normalMenu.removed(normalOwner);
                quickMenu.removed(quickOwner);
                helper.succeed();
            });
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void cauldronWorldlyContainerTransfersUseTheLiveHopperPath(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos cauldronPos = helper.absolutePos(new BlockPos(4, 2, 4));
        level.setBlock(cauldronPos, ModBlocks.ALCHEMICAL_CAULDRON.defaultBlockState(), 3);
        AlchemicalCauldronBlockEntity cauldron = (AlchemicalCauldronBlockEntity) level.getBlockEntity(cauldronPos);
        BlockPos topPos = cauldronPos.above();
        BlockPos sidePos = cauldronPos.west();
        BlockPos rejectPos = cauldronPos.east();
        placeHopper(level, topPos, Direction.DOWN, new ItemStack(ModItems.PURE_SALT_WATER));
        placeHopper(level, sidePos, Direction.EAST, new ItemStack(Items.GUNPOWDER));
        placeHopper(level, rejectPos, Direction.WEST, new ItemStack(Items.STONE));

        helper.runAfterDelay(20, () -> {
            HopperBlockEntity top = (HopperBlockEntity) level.getBlockEntity(topPos);
            HopperBlockEntity side = (HopperBlockEntity) level.getBlockEntity(sidePos);
            HopperBlockEntity sideFuel = (HopperBlockEntity) level.getBlockEntity(rejectPos);
            helper.assertTrue(cauldron.getItem(0).is(ModItems.PURE_SALT_WATER)
                            && cauldron.getItem(1).is(Items.GUNPOWDER)
                            && top.getItem(0).isEmpty() && side.getItem(0).isEmpty()
                            && sideFuel.getItem(0).isEmpty() && cauldron.getItem(3).is(Items.STONE),
                    "actual top/side hoppers must follow Forge face lists; inherited furnace insertion permits a non-fuel in exposed slot 3");

            ItemStack movedLiquid = cauldron.removeItem(0, cauldron.getItem(0).getCount());
            ItemStack movedIngredient = cauldron.removeItem(1, cauldron.getItem(1).getCount());
            ItemStack movedSlot3 = cauldron.removeItem(3, cauldron.getItem(3).getCount());
            helper.assertTrue(movedLiquid.is(ModItems.PURE_SALT_WATER) && movedLiquid.getCount() == 1
                            && movedIngredient.is(Items.GUNPOWDER) && movedIngredient.getCount() == 1
                            && movedSlot3.is(Items.STONE) && movedSlot3.getCount() == 1,
                    "inserted top and side items must remain exactly conserved when read back from their exposed slots");

            cauldron.setItem(2, new ItemStack(ModItems.ITEM_ALCHEMICAL_FIRE, 4));
            HopperBlockEntity extractor = placeHopper(level, cauldronPos.below(), Direction.DOWN, ItemStack.EMPTY);
            helper.runAfterDelay(12, () -> {
                helper.assertTrue(extractor.getItem(0).is(ModItems.ITEM_ALCHEMICAL_FIRE)
                            && extractor.getItem(0).getCount() + cauldron.getItem(2).getCount() == 4
                            && extractor.getItem(0).getCount() > 0,
                        "bottom hopper item=" + extractor.getItem(0) + " cauldron output=" + cauldron.getItem(2)
                                + " hopper state=" + level.getBlockState(cauldronPos.below())
                                + " slotsDown=" + java.util.Arrays.toString(cauldron.getSlotsForFace(Direction.DOWN))
                                + " canTake=" + cauldron.canTakeItemThroughFace(2, new ItemStack(ModItems.ITEM_ALCHEMICAL_FIRE), Direction.DOWN)
                                + "; bottom hopper must extract the four-item output stack once after other exposed slots are empty");
                helper.succeed();
            });
        });
    }

    private static boolean executeBookPurchase(GameTestHelper helper, VillagerTrades.ItemListing listing,
                                              boolean quickMove, int id) {
        ServerLevel level = helper.getLevel();
        BlockPos anchor = helper.absolutePos(new BlockPos(3 + id % 3, 1, 3));
        Villager villager = EntityType.VILLAGER.create(level);
        villager.setPos(anchor.getX() + 0.5D, anchor.getY() + 1.0D, anchor.getZ() + 0.5D);
        villager.setVillagerData(new VillagerData(VillagerType.PLAINS, ModVillage.HUNTER_EXPERT, 3));
        MerchantOffer offer = listing.getOffer(villager, RandomSource.create(id));
        if (offer == null || !offer.getResult().is(ModItems.VAMPIRE_BOOK) || !offer.getCostB().isEmpty()) {
            return false;
        }
        MerchantOffers offers = new MerchantOffers();
        offers.add(offer);
        villager.setOffers(offers);
        level.addFreshEntity(villager);

        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setPos(anchor.getX() + 0.5D, anchor.getY() + 1.0D, anchor.getZ() + 1.5D);
        player.getInventory().setItem(0, offer.getCostA().copy());
        MerchantMenu menu = new MerchantMenu(id, player.getInventory(), villager);
        player.containerMenu = menu;
        int xpBefore = villager.getVillagerXp();
        menu.clicked(30, 0, ClickType.PICKUP, player);
        menu.clicked(0, 0, ClickType.PICKUP, player);
        boolean ready = menu.getSlot(2).hasItem()
                && ItemStack.isSameItemSameTags(menu.getSlot(2).getItem(), offer.getResult());
        if (ready) {
            menu.clicked(2, 0, quickMove ? ClickType.QUICK_MOVE : ClickType.PICKUP, player);
        }

        ItemStack received = quickMove ? findBook(player) : menu.getCarried();
        boolean outputMatches = received.is(ModItems.VAMPIRE_BOOK) && received.getCount() == 1 && !received.hasTag();
        boolean paid = menu.getSlot(0).getItem().isEmpty() && menu.getSlot(1).getItem().isEmpty();
        boolean progressed = offer.getUses() == 1 && offer.isOutOfStock() && villager.getVillagerXp() > xpBefore;
        MerchantOffer restored = new MerchantOffer(offer.createTag());
        boolean roundTrip = restored.getUses() == 1 && restored.getResult().is(ModItems.VAMPIRE_BOOK)
                && restored.getResult().getCount() == 1 && !restored.getResult().hasTag()
                && restored.getMaxUses() == 1 && restored.getXp() == 10;
        menu.removed(player);
        return ready && outputMatches && paid && progressed && roundTrip;
    }

    private static List<VillagerTrades.ItemListing> findBookListings(ServerLevel level,
                                                                      Map<Integer, VillagerTrades.ItemListing[]> table) {
        List<VillagerTrades.ItemListing> found = new ArrayList<>();
        if (table == null) {
            return found;
        }
        int seed = 500;
        for (VillagerTrades.ItemListing[] entries : table.values()) {
            for (VillagerTrades.ItemListing listing : entries) {
                Villager villager = EntityType.VILLAGER.create(level);
                MerchantOffer offer = listing.getOffer(villager, RandomSource.create(seed++));
                if (offer != null && offer.getResult().is(ModItems.VAMPIRE_BOOK)) {
                    found.add(listing);
                }
            }
        }
        return found;
    }

    private static ServerPlayer hunter(GameTestHelper helper, BlockPos pos, int level) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setPos(pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 1.5D);
        helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(player)
                        .setFactionAndLevel(VReference.HUNTER_FACTION, level),
                "test fixture must be a Hunter at the configured level");
        return player;
    }

    private static BlockHitResult contextHit(BlockPos altarPos) {
        return new BlockHitResult(Vec3.atCenterOf(altarPos), Direction.UP, altarPos, false);
    }

    private static net.minecraft.world.item.context.UseOnContext context(ServerPlayer player, BlockPos altarPos) {
        return new net.minecraft.world.item.context.UseOnContext(player, InteractionHand.MAIN_HAND, contextHit(altarPos));
    }

    private static CauldronFixture createCauldron(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        level.setBlock(pos, ModBlocks.ALCHEMICAL_CAULDRON.defaultBlockState(), 3);
        AlchemicalCauldronBlockEntity cauldron = (AlchemicalCauldronBlockEntity) level.getBlockEntity(pos);
        ServerPlayer owner = hunter(helper, pos, 2);
        VampirismComponentKeys.HUNTER_PLAYER.get(owner).getSkillHandler().enableSkill(HunterSkills.BASIC_ALCHEMY);
        VampirismComponentKeys.HUNTER_PLAYER.get(owner).getSkillHandler().enableSkill(HunterSkills.GARLIC_DIFFUSER_IMPROVED);
        helper.assertTrue(cauldron != null && cauldron.canOpen(owner),
                "fixture owner must pass the cauldron faction/skill gate and become the production owner");
        cauldron.setItem(0, new ItemStack(ModItems.HOLY_WATER_BOTTLE_ULTIMATE));
        cauldron.setItem(1, new ItemStack(ModItems.GARLIC_DIFFUSER_CORE));
        cauldron.setItem(3, new ItemStack(Items.COAL));
        return new CauldronFixture(cauldron, owner, owner.totalExperience);
    }

    private static AlchemicalCauldronMenu openCauldronMenu(AlchemicalCauldronBlockEntity cauldron,
                                                            ServerPlayer owner) {
        owner.openMenu(cauldron);
        if (owner.containerMenu instanceof AlchemicalCauldronMenu menu) {
            return menu;
        }
        throw new AssertionError("production cauldron MenuProvider did not open AlchemicalCauldronMenu");
    }

    private static Map<UUID, ExperienceOrbSnapshot> experienceOrbsNear(ServerLevel level, ServerPlayer player) {
        Map<UUID, ExperienceOrbSnapshot> result = new LinkedHashMap<>();
        AABB bounds = AABB.ofSize(player.position(), 8.0D, 8.0D, 8.0D);
        for (ExperienceOrb orb : level.getEntitiesOfClass(ExperienceOrb.class, bounds)) {
            result.put(orb.getUUID(), experienceOrbSnapshot(orb));
        }
        return result;
    }

    private static Map<UUID, ExperienceOrbSnapshot> resolveExperienceOrbs(ServerLevel level,
                                                                          Map<UUID, ExperienceOrbSnapshot> tracked) {
        Map<UUID, ExperienceOrbSnapshot> result = new LinkedHashMap<>();
        for (UUID uuid : tracked.keySet()) {
            if (level.getEntity(uuid) instanceof ExperienceOrb orb) {
                result.put(uuid, experienceOrbSnapshot(orb));
            }
        }
        return result;
    }

    private static Map<UUID, ExperienceOrbSnapshot> trackedExperienceOrbs(
            Map<UUID, ExperienceOrbSnapshot> before, Map<UUID, ExperienceOrbSnapshot> after) {
        Map<UUID, ExperienceOrbSnapshot> result = new LinkedHashMap<>(before);
        result.putAll(after);
        return result;
    }

    private static ExperienceOrbSnapshot experienceOrbSnapshot(ExperienceOrb orb) {
        int multiplicity = Math.max(1, orb.saveWithoutId(new CompoundTag()).getInt("Count"));
        return new ExperienceOrbSnapshot(orb.getUUID(), orb.position(), orb.getValue(), multiplicity);
    }

    private static int experienceOrbDelta(Map<UUID, ExperienceOrbSnapshot> before,
                                          Map<UUID, ExperienceOrbSnapshot> after) {
        return experienceFromOrbs(after) - experienceFromOrbs(before);
    }

    private static int experienceFromOrbs(Map<UUID, ExperienceOrbSnapshot> orbs) {
        return orbs.values().stream().mapToInt(ExperienceOrbSnapshot::totalExperience).sum();
    }

    private static void logExperienceReadback(String path, String stage, ServerPlayer player,
                                              Map<UUID, ExperienceOrbSnapshot> orbs, int xpBefore) {
        VampirismModFabric.LOGGER.info("[F47 XP] path={} stage={} playerXpBefore={} playerXpNow={} xpOrbTotal={} orbs={}",
                path, stage, xpBefore, player.totalExperience, experienceFromOrbs(orbs), orbs.values());
    }

    private static int legacyValueOnlyExperience(ServerLevel level, ServerPlayer player) {
        AABB bounds = new AABB(player.blockPosition()).inflate(2.0D);
        return level.getEntitiesOfClass(ExperienceOrb.class, bounds).stream().mapToInt(ExperienceOrb::getValue).sum();
    }

    private static long seedForConsecutiveOrbMerges(ServerLevel level, int residue) {
        RandomSource random = level.getRandom();
        for (long seed = 0; seed < 1_000_000L; seed++) {
            random.setSeed(seed);
            if (random.nextInt(40) == residue && random.nextInt(40) == residue) {
                return seed;
            }
        }
        throw new AssertionError("could not find deterministic XP merge seed for entity id residue " + residue);
    }

    private record ExperienceOrbSnapshot(UUID uuid, Vec3 position, int value, int multiplicity) {
        private int totalExperience() {
            return value * multiplicity;
        }
    }

    private static HopperBlockEntity placeHopper(ServerLevel level, BlockPos pos, Direction facing, ItemStack item) {
        level.setBlock(pos, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, facing), 3);
        HopperBlockEntity hopper = (HopperBlockEntity) level.getBlockEntity(pos);
        if (!item.isEmpty()) {
            hopper.setItem(0, item);
        }
        return hopper;
    }

    private static ItemStack findBook(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(ModItems.VAMPIRE_BOOK)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    private record CauldronFixture(AlchemicalCauldronBlockEntity cauldron, ServerPlayer owner, int xpBefore) {
    }
}
