package de.teamlapen.vampirism.gametest;

import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModEffects;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Production-path regression coverage for Forge's milk curative policy. */
public final class MilkEffectParityGameTest {

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void milkPreservesNeonatalInstance(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        MobEffectInstance neonatal = new MobEffectInstance(ModEffects.NEONATAL.get(), 600, 2, true, false, false);
        helper.assertTrue(player.addEffect(neonatal), "the registered Neonatal effect must be applied to the live server player");
        MobEffectInstance before = player.getEffect(ModEffects.NEONATAL.get());
        CompoundTag beforeNbt = before.save(new CompoundTag());

        drinkMilk(helper, player, false);

        MobEffectInstance after = player.getEffect(ModEffects.NEONATAL.get());
        System.out.println("[D01-M02] neonatal before=" + beforeNbt + " after=" + describe(after));
        helper.assertTrue(after == before,
                "actual MilkBucketItem.finishUsingItem removed or replaced Neonatal; before=" + beforeNbt + " after=" + describe(after));
        helper.assertTrue(after.save(new CompoundTag()).equals(beforeNbt),
                "milk must preserve Neonatal duration, amplifier and flags without reinstallation");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void milkPreservesDisguiseInstance(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        MobEffectInstance disguise = new MobEffectInstance(ModEffects.DISGUISE_AS_VAMPIRE.get(), 777, 1, true, false, true);
        helper.assertTrue(player.addEffect(disguise), "the registered Disguise effect must be applied to the live server player");
        MobEffectInstance before = player.getEffect(ModEffects.DISGUISE_AS_VAMPIRE.get());
        CompoundTag beforeNbt = before.save(new CompoundTag());

        drinkMilk(helper, player, false);

        MobEffectInstance after = player.getEffect(ModEffects.DISGUISE_AS_VAMPIRE.get());
        System.out.println("[D01-M02] disguise before=" + beforeNbt + " after=" + describe(after));
        helper.assertTrue(after == before,
                "actual MilkBucketItem.finishUsingItem removed or replaced Disguise; before=" + beforeNbt + " after=" + describe(after));
        helper.assertTrue(after.save(new CompoundTag()).equals(beforeNbt),
                "milk must preserve Disguise duration, amplifier and flags without reinstallation");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void milkPreservesAllForgeUncurableEffectsAndRemovesCurableEffects(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        MobEffect neonatalEffect = ModEffects.NEONATAL.get();
        MobEffectInstance weakerNeonatal = new MobEffectInstance(neonatalEffect, 900, 0, true, true, false);
        MobEffectInstance strongerNeonatal = new MobEffectInstance(neonatalEffect, 500, 2, false, false, true);
        player.addEffect(weakerNeonatal);
        player.addEffect(strongerNeonatal);
        MobEffectInstance neonatal = player.getEffect(neonatalEffect);
        CompoundTag neonatalBefore = neonatal.save(new CompoundTag());
        helper.assertTrue(neonatalBefore.contains("HiddenEffect"),
                "the fixture must include a real vanilla hidden-effect chain before milk is used: " + neonatalBefore);

        MobEffect armorEffect = ModEffects.ARMOR_REGENERATION.get();
        MobEffect disguiseEffect = ModEffects.DISGUISE_AS_VAMPIRE.get();
        player.addEffect(new MobEffectInstance(armorEffect, 845, 3, true, false, false));
        player.addEffect(new MobEffectInstance(disguiseEffect, 725, 1, false, true, false));
        MobEffectInstance armorBefore = player.getEffect(armorEffect);
        MobEffectInstance disguiseBefore = player.getEffect(disguiseEffect);
        CompoundTag armorNbt = armorBefore.save(new CompoundTag());
        CompoundTag disguiseNbt = disguiseBefore.save(new CompoundTag());
        player.addEffect(new MobEffectInstance(MobEffects.POISON, 333, 0));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 444, 1));

        drinkMilk(helper, player, false);

        MobEffectInstance neonatalAfter = player.getEffect(neonatalEffect);
        MobEffectInstance armorAfter = player.getEffect(armorEffect);
        MobEffectInstance disguiseAfter = player.getEffect(disguiseEffect);
        String details = "neonatal=" + describe(neonatalAfter) + " armor=" + describe(armorAfter)
                + " disguise=" + describe(disguiseAfter) + " poison=" + player.getEffect(MobEffects.POISON)
                + " speed=" + player.getEffect(MobEffects.MOVEMENT_SPEED);
        System.out.println("[D01-M07/M09] before neonatal=" + neonatalBefore + " armor=" + armorNbt
                + " disguise=" + disguiseNbt + " after=" + details);
        helper.assertTrue(neonatalAfter == neonatal && armorAfter == armorBefore && disguiseAfter == disguiseBefore,
                "all three Forge-uncurable effects must retain the exact active instances; " + details);
        helper.assertTrue(neonatalAfter.save(new CompoundTag()).equals(neonatalBefore)
                        && armorAfter.save(new CompoundTag()).equals(armorNbt)
                        && disguiseAfter.save(new CompoundTag()).equals(disguiseNbt),
                "milk must not change protected duration/amplifier/flags/hidden-chain NBT; " + details);
        helper.assertTrue(!player.hasEffect(MobEffects.POISON) && !player.hasEffect(MobEffects.MOVEMENT_SPEED),
                "ordinary vanilla curable effects must still be removed; " + details);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void sanguinareMilkPolicyFollowsConfiguredCureOption(GameTestHelper helper) {
        boolean previous = VampirismConfig.BALANCE.canCancelSanguinare.get();
        try {
            VampirismConfig.BALANCE.canCancelSanguinare.set(true);
            ServerPlayer cureEnabledPlayer = helper.makeMockServerPlayerInLevel();
            MobEffectInstance curedInstance = new MobEffectInstance(ModEffects.SANGUINARE.get(), 600, 0, false, true, true);
            cureEnabledPlayer.addEffect(curedInstance);
            drinkMilk(helper, cureEnabledPlayer, false);
            helper.assertTrue(!cureEnabledPlayer.hasEffect(ModEffects.SANGUINARE.get()),
                    "when the existing cure option is enabled, milk continues to remove Sanguinare");

            VampirismConfig.BALANCE.canCancelSanguinare.set(false);
            ServerPlayer cureDisabledPlayer = helper.makeMockServerPlayerInLevel();
            MobEffectInstance preservedInstance = new MobEffectInstance(ModEffects.SANGUINARE.get(), 601, 1, true, false, false);
            cureDisabledPlayer.addEffect(preservedInstance);
            MobEffectInstance before = cureDisabledPlayer.getEffect(ModEffects.SANGUINARE.get());
            CompoundTag beforeNbt = before.save(new CompoundTag());
            drinkMilk(helper, cureDisabledPlayer, false);
            MobEffectInstance after = cureDisabledPlayer.getEffect(ModEffects.SANGUINARE.get());
            helper.assertTrue(after == before && after.save(new CompoundTag()).equals(beforeNbt),
                    "when the existing cure option is disabled, Sanguinare remains the same instance; before=" + beforeNbt
                            + " after=" + describe(after));
        } finally {
            VampirismConfig.BALANCE.canCancelSanguinare.set(previous);
        }
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void milkRetainsVanillaBucketConsumptionReturnAndStatBehavior(GameTestHelper helper) {
        ServerPlayer survival = helper.makeMockServerPlayerInLevel();
        int survivalStatBefore = survival.getStats().getValue(Stats.ITEM_USED.get(Items.MILK_BUCKET));
        ItemStack survivalReturn = drinkMilk(helper, survival, false);
        helper.assertTrue(survivalReturn.is(Items.BUCKET) && survival.getMainHandItem().is(Items.BUCKET),
                "survival milk use returns and equips one empty bucket");
        helper.assertTrue(survival.getStats().getValue(Stats.ITEM_USED.get(Items.MILK_BUCKET)) == survivalStatBefore + 1,
                "the ServerPlayer milk-use statistic still increments exactly once");

        ServerPlayer creative = helper.makeMockServerPlayerInLevel();
        int creativeStatBefore = creative.getStats().getValue(Stats.ITEM_USED.get(Items.MILK_BUCKET));
        ItemStack creativeReturn = drinkMilk(helper, creative, true);
        helper.assertTrue(creativeReturn.is(Items.MILK_BUCKET) && creativeReturn.getCount() == 1
                        && creative.getMainHandItem() == creativeReturn,
                "creative milk use retains its one milk bucket and does not create an empty bucket");
        helper.assertTrue(creative.getStats().getValue(Stats.ITEM_USED.get(Items.MILK_BUCKET)) == creativeStatBefore + 1,
                "the creative ServerPlayer milk-use statistic still increments exactly once");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 110)
    public void emptyAndRepeatedMilkUseAndOtherRemovalRemainVanilla(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack firstReturn = drinkMilk(helper, player, false);
        helper.assertTrue(firstReturn.is(Items.BUCKET) && player.getActiveEffects().isEmpty(),
                "using milk with no active effects remains safe and returns a bucket");
        ItemStack secondReturn = drinkMilk(helper, player, false);
        helper.assertTrue(secondReturn.is(Items.BUCKET), "a subsequent normal milk use remains safe");

        player.addEffect(new MobEffectInstance(ModEffects.NEONATAL.get(), 80, 0));
        drinkMilk(helper, player, false);
        helper.assertTrue(player.hasEffect(ModEffects.NEONATAL.get()),
                "the protected effect remains after the milk path");
        helper.assertTrue(player.removeEffect(ModEffects.NEONATAL.get()) && !player.hasEffect(ModEffects.NEONATAL.get()),
                "ordinary explicit effect removal remains available; milk protection is not global immunity");

        Cow expiringEntity = EntityType.COW.create(helper.getLevel());
        helper.assertTrue(expiringEntity != null, "the ticking vanilla entity control must be constructible");
        BlockPos expiryPos = helper.absolutePos(new BlockPos(2, 1, 2));
        expiringEntity.setPos(expiryPos.getX() + 0.5D, expiryPos.getY(), expiryPos.getZ() + 0.5D);
        helper.assertTrue(helper.getLevel().addFreshEntity(expiringEntity),
                "the vanilla entity used for the expiry control must enter the live GameTest level");
        expiringEntity.addEffect(new MobEffectInstance(ModEffects.NEONATAL.get(), 1, 0));
        Items.MILK_BUCKET.finishUsingItem(new ItemStack(Items.MILK_BUCKET), helper.getLevel(), expiringEntity);
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(!expiringEntity.hasEffect(ModEffects.NEONATAL.get()),
                    "a protected effect still expires through normal duration ticking");
            helper.succeed();
        });
    }

    private static ItemStack drinkMilk(GameTestHelper helper, ServerPlayer player, boolean creative) {
        player.getAbilities().instabuild = creative;
        ItemStack milk = new ItemStack(Items.MILK_BUCKET);
        player.setItemInHand(InteractionHand.MAIN_HAND, milk);
        ItemStack returned = Items.MILK_BUCKET.finishUsingItem(milk, helper.getLevel(), player);
        player.setItemInHand(InteractionHand.MAIN_HAND, returned);
        return returned;
    }

    private static String describe(MobEffectInstance instance) {
        return instance == null ? "<removed>" : instance.save(new CompoundTag()).toString();
    }
}
