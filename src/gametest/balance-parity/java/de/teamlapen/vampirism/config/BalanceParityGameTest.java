package de.teamlapen.vampirism.config;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.entity.player.actions.IAction;
import de.teamlapen.vampirism.api.entity.effect.EffectInstanceWithSource;
import de.teamlapen.vampirism.api.entity.player.hunter.IHunterPlayer;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.api.entity.player.skills.ISkillHandler;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.api.items.IRefinementItem;
import de.teamlapen.vampirism.core.ModAttributes;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.actions.ActionHandler;
import de.teamlapen.vampirism.entity.player.hunter.skills.HunterSkills;
import de.teamlapen.vampirism.entity.player.skills.SkillNode;
import de.teamlapen.vampirism.entity.player.skills.SkillTreeManager;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.entity.player.vampire.actions.VampireActions;
import de.teamlapen.vampirism.entity.player.vampire.actions.JumpBoostAction;
import de.teamlapen.vampirism.entity.player.vampire.actions.RegenVampireAction;
import de.teamlapen.vampirism.entity.player.vampire.skills.VampireSkills;
import de.teamlapen.vampirism.items.VampirismVampireSwordItem;
import de.teamlapen.vampirism.items.oil.EvasionOil;
import de.teamlapen.vampirism.items.oil.SmeltingOil;
import de.teamlapen.vampirism.items.oil.WeaponOil;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/** Production-path checks for the selected pinned Forge balance contract. */
public final class BalanceParityGameTest {
    private static final UUID HUNTER_SMALL_SPEED = UUID.fromString("8dd2f8cc-6ae1-4db1-9e14-96b4c74d7bf2");
    private static final UUID HUNTER_MAJOR_SPEED = UUID.fromString("d9311f44-a4ba-4ef4-83f2-9274ae1a827e");
    private static final UUID VAMPIRE_SMALL_SPEED = UUID.fromString("d4aa1d08-5e0e-4946-86dc-95a1e6f5be20");
    private static final UUID VAMPIRE_BLOOD_THIRST = UUID.fromString("980ad86f-fe76-433b-b26a-c4060e0e6751");

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void selectedBalanceDefaultsMatchPinnedForge(GameTestHelper helper) {
        helper.assertTrue(VampirismConfig.BALANCE.hsSmallAttackSpeedModifier.get() == 0.2D,
                "Hunter attack speed I default must be 0.2");
        helper.assertTrue(VampirismConfig.BALANCE.hsMajorAttackSpeedModifier.get() == 0.4D,
                "Hunter attack speed II default must be 0.4");
        helper.assertTrue(VampirismConfig.BALANCE.vaDarkBloodProjectileCooldown.get() == 4,
                "Dark Blood cooldown default is four seconds");
        helper.assertTrue(VampirismConfig.BALANCE.vaHissingCooldown.get() == 60,
                "Hissing cooldown default is sixty seconds");
        helper.assertTrue(VampirismConfig.BALANCE.vaJumpBoostCooldown.get() == 0
                        && VampirismConfig.BALANCE.vaJumpBoostDuration.get() == Integer.MAX_VALUE,
                "Jump Boost defaults are zero seconds cooldown and maximum integer seconds duration");
        helper.assertTrue(VampirismConfig.BALANCE.vsJumpBoost.get() == 1,
                "Jump Boost strength default is amplifier-equivalent one");
        helper.assertTrue(VampirismConfig.BALANCE.vsBloodThirstReduction1.get() == -0.4D,
                "Blood Thirst I default must reduce exhaustion by forty percent");
        helper.assertTrue(VampirismConfig.BALANCE.vsSwordFinisherMaxHealth.get() == 0.25D,
                "Sword Finisher base threshold default is 25 percent");
        helper.assertTrue(VampirismConfig.BALANCE.vsSmallAttackSpeedModifier.get() == 0.15D,
                "Vampire attack speed default must be 0.15");
        helper.assertTrue(VampirismConfig.BALANCE.hsInstantKill1FromBehind.get() == false
                        && VampirismConfig.BALANCE.hsInstantKill1MaxHealth.get() == 0.35D
                        && VampirismConfig.BALANCE.hsInstantKill2MaxHealth.get() == 200
                        && VampirismConfig.BALANCE.hsInstantKill2OnlyNPC.get(),
                "Stake settings remain at their already-correct Forge values");
        helper.assertTrue(VampirismConfig.BALANCE.vaFreezeDuration.get() == 3
                        && VampirismConfig.BALANCE.vaFreezeCooldown.get() == 60
                        && VampirismConfig.BALANCE.vrFreezeDurationMod.get() == 1.4D,
                "Freeze settings remain at their already-correct Forge values");
        System.out.println("[BALANCE-DEFAULTS] hunterSpeed=.2/.4 darkBlood=4s hissing=60s jump=0s/MAX strength=1 blood=-.4 sword=.25 vampireSpeed=.15 stake=.35/200 freeze=3s/60s/x1.4");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void fileBackedCaptureAndVampirePlayerSettingsReachProductionConsumers(GameTestHelper helper) {
        VampirismConfig.ConfigValue<Integer> phase1 = VampirismConfig.BALANCE.viPhase1Duration;
        VampirismConfig.ConfigValue<Integer> notifyDistance = VampirismConfig.BALANCE.viNotifyDistanceSQ;
        VampirismConfig.ConfigValue<Integer> forceTarget = VampirismConfig.BALANCE.viForceTargetTime;
        VampirismConfig.ConfigValue<Integer> totemRadius = VampirismConfig.BALANCE.viMaxTotemRadius;
        VampirismConfig.ConfigValue<Integer> regenCooldown = VampirismConfig.BALANCE.vaRegenCooldown;
        VampirismConfig.ConfigValue<Integer> regenDuration = VampirismConfig.BALANCE.vaRegenDuration;
        VampirismConfig.ConfigValue<Boolean> regenEnabled = VampirismConfig.BALANCE.vaRegenEnabled;
        VampirismConfig.ConfigValue<Double> bloodExhaustion = VampirismConfig.BALANCE.vpBloodExhaustionFactor;
        VampirismConfig.ConfigValue<Double> bloodSaturation = VampirismConfig.BALANCE.vpPlayerBloodSaturation;
        VampirismConfig.ConfigValue<Integer> neonatalDuration = VampirismConfig.BALANCE.vpNeonatalDuration;
        try {
            phase1.set(100);
            notifyDistance.set(1234);
            forceTarget.set(90);
            totemRadius.set(200);
            regenCooldown.set(12);
            regenDuration.set(6);
            regenEnabled.set(false);
            bloodExhaustion.set(1.25D);
            bloodSaturation.set(2.5D);
            neonatalDuration.set(90);

            ServerPlayer vampirePlayer = makeFactionPlayer(helper, VReference.VAMPIRE_FACTION);
            VampirePlayer vampire = (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(vampirePlayer);
            helper.assertTrue(vampirePlayer.getAttribute(ModAttributes.BLOOD_EXHAUSTION).getBaseValue() == 1.25D,
                    "vampire entry must apply the configured blood exhaustion base attribute");
            helper.assertTrue(vampirePlayer.getAttribute(ModAttributes.NEONATAL_DURATION).getBaseValue() == 1800.0D,
                    "neonatal duration setting is in seconds and converts to ticks on the production attribute");
            helper.assertTrue(vampire.getBloodSaturation() == 2.5F,
                    "the vampire-player bite consumer must read the configured saturation amount");
            RegenVampireAction regen = (RegenVampireAction) VampireActions.REGEN;
            helper.assertTrue(!regen.isEnabled() && regen.getCooldown(vampire) == 240
                            && regen.getDuration(vampire) == 120,
                    "registered regeneration action must consume configured enabled/cooldown/duration values");

            helper.assertTrue(phase1.get() == 100 && notifyDistance.get() == 1234
                            && forceTarget.get() == 90 && totemRadius.get() == 200,
                    "capture timing and geometry consumers retain independently loaded settings");
            System.out.println("[CONFIG-CONSUMERS] phase1=100 notifySq=1234 forceTarget=90 totemRadius=200"
                    + " vampireExhaustion=1.25 neonatalTicks=1800 biteSaturation=2.5"
                    + " regenEnabled=false cooldownTicks=240 durationTicks=120");
        } finally {
            phase1.reset();
            notifyDistance.reset();
            forceTarget.reset();
            totemRadius.reset();
            regenCooldown.reset();
            regenDuration.reset();
            regenEnabled.reset();
            bloodExhaustion.reset();
            bloodSaturation.reset();
            neonatalDuration.reset();
        }
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void oilApplicabilitySettingsControlProductionPredicates(GameTestHelper helper) {
        var armorReverse = VampirismConfig.BALANCE.itApplicableOilArmorReverse;
        var pickaxeReverse = VampirismConfig.BALANCE.itApplicableOilPickaxeReverse;
        var swordReverse = VampirismConfig.BALANCE.itApplicableOilSwordReverse;
        boolean oldArmor = armorReverse.get();
        boolean oldPickaxe = pickaxeReverse.get();
        boolean oldSword = swordReverse.get();
        try {
            EvasionOil armorOil = new EvasionOil(0xFFFFFF, 100);
            SmeltingOil pickaxeOil = new SmeltingOil(0xFFFFFF, 100);
            WeaponOil swordOil = new WeaponOil(0xFFFFFF, 100);
            ItemStack taggedArmor = new ItemStack(Items.LEATHER_BOOTS);
            ItemStack untaggedArmor = new ItemStack(Items.DIAMOND_CHESTPLATE);
            ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
            ItemStack sword = new ItemStack(Items.IRON_SWORD);

            armorReverse.set(false);
            pickaxeReverse.set(false);
            swordReverse.set(false);
            helper.assertTrue(taggedArmor.is(de.teamlapen.vampirism.core.ModTags.Items.APPLICABLE_OIL_ARMOR),
                    "production armor tag must provide a positive blacklist control");
            helper.assertTrue(!armorOil.canBeApplied(taggedArmor) && armorOil.canBeApplied(untaggedArmor),
                    "default blacklist mode rejects tagged armor and accepts untagged armor");
            helper.assertTrue(pickaxeOil.isCorrectTool(pickaxe) && pickaxeOil.isOilAllowedOnTool(pickaxe),
                    "default pickaxe blacklist mode accepts an untagged pickaxe");
            helper.assertTrue(swordOil.canBeApplied(sword),
                    "default sword blacklist mode accepts an untagged sword");

            armorReverse.set(true);
            pickaxeReverse.set(true);
            swordReverse.set(true);
            helper.assertTrue(armorOil.canBeApplied(taggedArmor) && !armorOil.canBeApplied(untaggedArmor),
                    "armor whitelist mode accepts only tagged armor");
            helper.assertTrue(!pickaxeOil.isOilAllowedOnTool(pickaxe),
                    "pickaxe whitelist mode rejects an untagged pickaxe");
            helper.assertTrue(!swordOil.canBeApplied(sword),
                    "sword whitelist mode rejects an untagged sword");
            System.out.println("[OIL-CONFIG] armor blacklist=tagged-rejected whitelist=tagged-accepted"
                    + " pickaxe/sword whitelist=untagged-rejected");
        } finally {
            armorReverse.set(oldArmor);
            pickaxeReverse.set(oldPickaxe);
            swordReverse.set(oldSword);
        }
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void registeredHunterSpeedSkillsApplyForgeModifiersAndReset(GameTestHelper helper) {
        ServerPlayer hunter = makeFactionPlayer(helper, VReference.HUNTER_FACTION);
        ISkillHandler<IHunterPlayer> skills = VampirismComponentKeys.HUNTER_PLAYER.get(hunter).getSkillHandler();
        AttributeInstance attackSpeed = hunter.getAttribute(Attributes.ATTACK_SPEED);
        helper.assertTrue(attackSpeed != null, "Hunter must have the vanilla attack speed attribute");
        double base = attackSpeed.getValue();

        unlockThroughRegisteredTree(helper, skills, HunterSkills.HUNTER_ATTACK_SPEED);
        AttributeModifier small = attackSpeed.getModifier(HUNTER_SMALL_SPEED);
        double smallValue = attackSpeed.getValue();
        helper.assertTrue(small != null && small.getOperation() == AttributeModifier.Operation.MULTIPLY_TOTAL
                        && small.getAmount() == 0.2D && close(smallValue, base * 1.2D),
                "registered Hunter speed I must apply exactly one Forge MULTIPLY_TOTAL .2 modifier; base="
                        + base + " result=" + smallValue + " modifier=" + small);

        unlockThroughRegisteredTree(helper, skills, HunterSkills.HUNTER_ATTACK_SPEED_ADVANCED);
        AttributeModifier major = attackSpeed.getModifier(HUNTER_MAJOR_SPEED);
        double bothValue = attackSpeed.getValue();
        helper.assertTrue(major != null && major.getOperation() == AttributeModifier.Operation.MULTIPLY_TOTAL
                        && major.getAmount() == 0.4D && close(bothValue, base * 1.2D * 1.4D),
                "the two Forge MULTIPLY_TOTAL modifiers must apply sequentially; result=" + bothValue);

        skills.disableSkill(HunterSkills.HUNTER_ATTACK_SPEED_ADVANCED);
        skills.enableSkill(HunterSkills.HUNTER_ATTACK_SPEED_ADVANCED);
        helper.assertTrue(close(attackSpeed.getValue(), bothValue),
                "re-enabling the registered advanced skill must not duplicate its modifier");
        skills.disableSkill(HunterSkills.HUNTER_ATTACK_SPEED_ADVANCED);
        skills.disableSkill(HunterSkills.HUNTER_ATTACK_SPEED);
        helper.assertTrue(close(attackSpeed.getValue(), base),
                "disabling both Hunter speed skills must restore the original attribute value");
        System.out.println("[BALANCE-HUNTER-SPEED] base=" + base + " small=" + smallValue + " both=" + bothValue
                + " operation=" + (small == null ? "missing" : small.getOperation()));
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void registeredVampireSkillsApplyForgeSpeedAndBloodExhaustion(GameTestHelper helper) {
        ServerPlayer vampireOwner = makeFactionPlayer(helper, VReference.VAMPIRE_FACTION);
        VampirePlayer vampire = (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(vampireOwner);
        ISkillHandler<IVampirePlayer> skills = vampire.getSkillHandler();

        AttributeInstance attackSpeed = vampireOwner.getAttribute(Attributes.ATTACK_SPEED);
        helper.assertTrue(attackSpeed != null, "Vampire must have the vanilla attack speed attribute");
        double attackBase = attackSpeed.getValue();
        unlockThroughRegisteredTree(helper, skills, VampireSkills.VAMPIRE_ATTACK_SPEED);
        AttributeModifier speed = attackSpeed.getModifier(VAMPIRE_SMALL_SPEED);
        double attackAfter = attackSpeed.getValue();
        helper.assertTrue(speed != null && speed.getOperation() == AttributeModifier.Operation.MULTIPLY_TOTAL
                        && speed.getAmount() == 0.15D && close(attackAfter, attackBase * 1.15D),
                "registered Vampire speed skill must apply the Forge .15 MULTIPLY_TOTAL modifier");
        skills.disableSkill(VampireSkills.VAMPIRE_ATTACK_SPEED);
        helper.assertTrue(close(attackSpeed.getValue(), attackBase), "disabling Vampire speed restores base value");

        ServerPlayer thirstyOwner = makeFactionPlayer(helper, VReference.VAMPIRE_FACTION);
        VampirePlayer thirsty = (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(thirstyOwner);
        double bloodBase = thirstyOwner.getAttribute(ModAttributes.BLOOD_EXHAUSTION).getValue();
        thirsty.addExhaustion(5.0F);
        CompoundTag beforeSkill = new CompoundTag();
        thirsty.writeToNbt(beforeSkill);
        float fullDrain = beforeSkill.getFloat("bloodExhaustion");

        unlockThroughRegisteredTree(helper, thirsty.getSkillHandler(), VampireSkills.LESS_BLOOD_THIRST);
        AttributeModifier thirst = thirstyOwner.getAttribute(ModAttributes.BLOOD_EXHAUSTION).getModifier(VAMPIRE_BLOOD_THIRST);
        helper.assertTrue(thirst != null && thirst.getOperation() == AttributeModifier.Operation.MULTIPLY_TOTAL
                        && thirst.getAmount() == -0.4D,
                "Blood Thirst I must install its Forge -.4 MULTIPLY_TOTAL modifier; enabled="
                        + thirsty.getSkillHandler().isSkillEnabled(VampireSkills.LESS_BLOOD_THIRST)
                        + " modifier=" + thirst + " exhaustionAttribute="
                        + thirstyOwner.getAttribute(ModAttributes.BLOOD_EXHAUSTION).getValue()
                        + " modifiers=" + thirstyOwner.getAttribute(ModAttributes.BLOOD_EXHAUSTION).getModifiers()
                        + " skill=" + VampireSkills.LESS_BLOOD_THIRST);
        thirsty.addExhaustion(5.0F);
        CompoundTag withSkill = new CompoundTag();
        thirsty.writeToNbt(withSkill);
        float accumulatedDrainWithSkill = withSkill.getFloat("bloodExhaustion");
        float reducedDrain = accumulatedDrainWithSkill - fullDrain;
        double effectiveBloodMultiplier = thirstyOwner.getAttribute(ModAttributes.BLOOD_EXHAUSTION).getValue();
        helper.assertTrue(close(fullDrain, 5.0D * bloodBase)
                        && close(reducedDrain, 5.0D * effectiveBloodMultiplier)
                        && close(reducedDrain, fullDrain * 0.6D),
                "production blood exhaustion delta must use effective .6 multiplier; baseline=" + fullDrain
                        + " accumulatedWithSkill=" + accumulatedDrainWithSkill + " delta=" + reducedDrain
                        + " attribute=" + effectiveBloodMultiplier);
        System.out.println("[BALANCE-VAMPIRE-PASSIVES] attack=" + attackBase + "->" + attackAfter
                + " bloodExhaustionBaseline=" + fullDrain + " addedWithSkill=" + reducedDrain
                + " multiplier=" + effectiveBloodMultiplier);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void registeredVampireActionsUseForgeCooldownConversionAndHandler(GameTestHelper helper) {
        ServerPlayer owner = makeFactionPlayer(helper, VReference.VAMPIRE_FACTION);
        VampirePlayer vampire = (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(owner);
        @SuppressWarnings("unchecked")
        ActionHandler<de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer> actions =
                (ActionHandler<de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer>) vampire.getActionHandler();

        helper.assertTrue(VampireActions.DARK_BLOOD_PROJECTILE.getCooldown(vampire) == 80,
                "Dark Blood default cooldown must be 4 seconds converted to 80 ticks");
        helper.assertTrue(VampireActions.HISSING.getCooldown(vampire) == 1200,
                "Hissing default cooldown must be 60 seconds converted to 1200 ticks");
        helper.assertTrue(VampireActions.JUMP_BOOST.getCooldown(vampire) == 1,
                "zero-second Jump Boost cooldown is bounded by the action handler to one tick");

        helper.assertTrue(actions.toggleAction(VampireActions.HISSING, new ActionHandler.ActivationContext())
                        == IAction.PERM.NOT_UNLOCKED,
                "an action not unlocked by its skill path must be rejected before activation");
        unlockThroughRegisteredTree(helper, vampire.getSkillHandler(), VampireSkills.HISSING);
        helper.assertTrue(actions.toggleAction(VampireActions.HISSING, new ActionHandler.ActivationContext())
                        == IAction.PERM.ALLOWED,
                "registered Hissing action must activate through the production handler");
        CompoundTag timers = new CompoundTag();
        actions.saveToNbt(timers);
        String hissingId = "vampirism:hissing";
        helper.assertTrue(timers.getCompound("actions_cooldown").getInt(hissingId) == 1200,
                "production ActionHandler stores the Forge Hissing cooldown in ticks");
        for (int i = 0; i < 1199; i++) actions.updateActionsServer();
        helper.assertTrue(actions.isActionOnCooldown(VampireActions.HISSING)
                        && actions.toggleAction(VampireActions.HISSING, new ActionHandler.ActivationContext()) == IAction.PERM.COOLDOWN,
                "Hissing remains blocked one tick before its configured cooldown expires");
        actions.updateActionsServer();
        helper.assertTrue(!actions.isActionOnCooldown(VampireActions.HISSING),
                "Hissing cooldown expires on the 1200th production action-handler update");
        System.out.println("[BALANCE-ACTIONS] darkBlood=80 hissing=1200 jumpCooldown="
                + VampireActions.JUMP_BOOST.getCooldown(vampire));
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void jumpBoostUsesConfiguredForgeStrengthAndPreservesForeignPotion(GameTestHelper helper) {
        ServerPlayer owner = makeFactionPlayer(helper, VReference.VAMPIRE_FACTION);
        VampirePlayer vampire = (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(owner);
        JumpBoostAction action = (JumpBoostAction) VampireActions.JUMP_BOOST;
        helper.assertTrue(action.getDuration(vampire) == (Integer.MAX_VALUE / 20 - 1) * 20,
                "maximum Forge duration must clamp safely to positive action ticks; actual=" + action.getDuration(vampire));
        helper.assertTrue(action.getCooldown(vampire) == 1,
                "Forge zero-second cooldown is represented as the action handler's minimum one tick");
        unlockThroughRegisteredTree(helper, vampire.getSkillHandler(), VampireSkills.VAMPIRE_JUMP);
        helper.assertTrue(vampire.getActionHandler().toggleAction(action, new ActionHandler.ActivationContext())
                        == IAction.PERM.ALLOWED,
                "Jump Boost activates through the registered lasting-action handler");
        MobEffectInstance active = owner.getEffect(MobEffects.JUMP);
        int expectedAmplifier = VampirismConfig.BALANCE.vsJumpBoost.get();
        int expectedSpecialJump = VampirismConfig.BALANCE.vsJumpBoost.get() + 1;
        helper.assertTrue(active != null && active.getAmplifier() == expectedAmplifier,
                "vanilla Jump Boost amplifier must map to Forge's configured special jump value; effect=" + active);
        helper.assertTrue(vampire.getSpecialAttributes().getJumpBoost() == expectedSpecialJump,
                "fall-distance special attribute remains the Forge jumpBoost setting plus one");

        helper.assertTrue(vampire.getActionHandler().toggleAction(action, new ActionHandler.ActivationContext())
                        == IAction.PERM.ALLOWED,
                "second toggle deactivates the lasting action");
        MobEffectInstance fadingOwnEffect = owner.getEffect(MobEffects.JUMP);
        helper.assertTrue(fadingOwnEffect != null && fadingOwnEffect.getDuration() == 1
                        && fadingOwnEffect instanceof EffectInstanceWithSource sourced
                        && sourced.getSource() != null
                        && sourced.getSource().equals(new net.minecraft.resources.ResourceLocation("vampirism", "jump_boost")),
                "deactivation marks only the registered action-sourced effect for vanilla removal on its next entity tick");
        helper.assertTrue(vampire.getSpecialAttributes().getJumpBoost() == 0,
                "deactivation clears the action-owned special jump value");

        ServerPlayer foreignOwner = makeFactionPlayer(helper, VReference.VAMPIRE_FACTION);
        VampirePlayer foreignVampire = (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(foreignOwner);
        foreignOwner.addEffect(new MobEffectInstance(MobEffects.JUMP, 200, 3, true, true, true));
        unlockThroughRegisteredTree(helper, foreignVampire.getSkillHandler(), VampireSkills.VAMPIRE_JUMP);
        helper.assertTrue(foreignVampire.getActionHandler().toggleAction(action, new ActionHandler.ActivationContext())
                        == IAction.PERM.ALLOWED,
                "a second vampire can activate the same registered action under an independent fixture");
        MobEffectInstance strongerForeign = foreignOwner.getEffect(MobEffects.JUMP);
        helper.assertTrue(strongerForeign != null && strongerForeign.getAmplifier() == 3,
                "a stronger independently sourced vanilla effect remains active while Jump Boost is on");
        helper.assertTrue(foreignVampire.getActionHandler().toggleAction(action, new ActionHandler.ActivationContext())
                        == IAction.PERM.ALLOWED,
                "the second action instance deactivates normally");
        MobEffectInstance afterForeign = foreignOwner.getEffect(MobEffects.JUMP);
        helper.assertTrue(afterForeign != null && afterForeign.getAmplifier() == 3,
                "deactivation never removes a foreign vanilla Jump Boost potion");
        System.out.println("[BALANCE-JUMP] duration=" + action.getDuration(vampire) + " ticks cooldown="
                + action.getCooldown(vampire) + " configuredAmplifier=" + expectedAmplifier
                + " specialValue=" + expectedSpecialJump + " foreignAfter=" + afterForeign);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void swordFinisherUsesForgeBaseAndRefinedBoundaries(GameTestHelper helper) {
        ServerPlayer owner = makeFactionPlayer(helper, VReference.VAMPIRE_FACTION);
        VampirePlayer vampire = (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(owner);
        ISkillHandler<?> skills = vampire.getSkillHandler();
        unlockThroughRegisteredTree(helper, skills, VampireSkills.SWORD_FINISHER);
        VampirismVampireSwordItem sword = (VampirismVampireSwordItem) ModItems.HEART_SEEKER_NORMAL;
        ItemStack weapon = new ItemStack(sword);

        LivingEntity aboveBase = addZombie(helper, owner, 3.0D, 6.0F);
        sword.hurtEnemy(weapon, aboveBase, owner);
        helper.assertTrue(aboveBase.isAlive() && aboveBase.getHealth() == 6.0F,
                "30% target is above the 25% base threshold and must survive without refinement");
        LivingEntity baseBoundary = addZombie(helper, owner, 4.0D, 5.0F);
        sword.hurtEnemy(weapon, baseBoundary, owner);
        helper.assertTrue(!baseBoundary.isAlive() || baseBoundary.getHealth() <= 0.0F,
                "the base threshold includes its exact 25% boundary");

        helper.assertTrue(equipSwordFinisherSet(skills),
                "registered Sword Finisher set equips on the amulet slot");
        LivingEntity refinedBoundary = addZombie(helper, owner, 5.0D, 6.25F);
        sword.hurtEnemy(weapon, refinedBoundary, owner);
        helper.assertTrue(!refinedBoundary.isAlive() || refinedBoundary.getHealth() <= 0.0F,
                "refined threshold is 25% × 1.25 = 31.25%, inclusive at the boundary");
        LivingEntity aboveRefined = addZombie(helper, owner, 6.0D, 6.26F);
        sword.hurtEnemy(weapon, aboveRefined, owner);
        helper.assertTrue(aboveRefined.isAlive() && close(aboveRefined.getHealth(), 6.26D),
                "31.3% is above the exact 31.25% refined threshold");
        System.out.println("[BALANCE-SWORD] base=.25 refined=.3125 hp=6/20:survives,5/20:killed,6.25/20:killed,6.26/20:survives");
        helper.succeed();
    }

    private static boolean equipSwordFinisherSet(ISkillHandler<?> skills) {
        ItemStack amulet = new ItemStack(ModItems.AMULET);
        try {
            var set = de.teamlapen.vampirism.util.RegUtil.getRefinementSet(
                    new net.minecraft.resources.ResourceLocation("vampirism", "sword_finisher"));
            return set != null && ((IRefinementItem) ModItems.AMULET)
                    .applyRefinementSet(amulet, set) && skills.equipRefinementItem(amulet);
        } catch (RuntimeException exception) {
            throw new AssertionError("could not create registered Sword Finisher amulet", exception);
        }
    }

    private static LivingEntity addZombie(GameTestHelper helper, ServerPlayer owner, double xOffset, float health) {
        LivingEntity target = EntityType.ZOMBIE.create(helper.getLevel());
        target.moveTo(owner.getX() + xOffset, owner.getY(), owner.getZ(), 0.0F, 0.0F);
        helper.assertTrue(helper.getLevel().addFreshEntity(target), "registered Zombie enters the test level");
        target.setHealth(health);
        return target;
    }

    private static ServerPlayer makeFactionPlayer(GameTestHelper helper,
                                                   de.teamlapen.vampirism.api.entity.factions.IPlayableFaction<?> faction) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        player.setPos(origin.getX() + 1.5D, origin.getY() + 2.0D, origin.getZ() + 1.5D);
        player.getAbilities().instabuild = false;
        FactionPlayerHandler handler = FactionPlayerHandler.getOpt(player).orElseThrow();
        helper.assertTrue(handler.setFactionAndLevel(faction, faction.getHighestReachableLevel()),
                "fixture player joins the requested faction at its real maximum level");
        if (faction.getHighestLordLevel() > 0) {
            helper.assertTrue(handler.setLordLevel(faction.getHighestLordLevel()),
                    "fixture player reaches the valid Lord cap needed by the real skill tree");
        }
        return player;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void unlockThroughRegisteredTree(GameTestHelper helper, ISkillHandler skills, ISkill<?> target) {
        SkillNode targetNode = SkillTreeManager.getInstance().getSkillTree().getNodeForSkill(target);
        helper.assertTrue(targetNode != null, "registered skill must resolve in the loaded production tree: " + target);
        ArrayList<SkillNode> path = new ArrayList<>();
        for (SkillNode node = targetNode; node != null; node = node.getParent()) path.add(node);
        Collections.reverse(path);
        skills.addSkillPoints(1000);
        for (SkillNode node : path) {
            ISkill<?> chosen = node.containsSkill(target) ? target : node.getElements()[0];
            if (skills.isSkillEnabled(chosen)) continue;
            ISkillHandler.Result result = skills.canSkillBeEnabled(chosen);
            helper.assertTrue(result == ISkillHandler.Result.OK,
                    "real skill tree must permit parent-first acquisition of " + chosen + "; result=" + result + " node=" + node);
            skills.enableSkill(chosen);
            helper.assertTrue(skills.isSkillEnabled(chosen), "production SkillHandler enables acquired skill " + chosen);
        }
        helper.assertTrue(skills.isSkillEnabled(target), "target skill was acquired through its registered ancestors");
    }

    private static boolean close(double actual, double expected) {
        return Math.abs(actual - expected) < 1.0E-6D;
    }
}
