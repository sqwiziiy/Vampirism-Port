package de.teamlapen.vampirism.network;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.ModRefinements;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.actions.ActionHandler;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.entity.player.vampire.actions.VampireActions;
import de.teamlapen.vampirism.entity.player.vampire.skills.VampireSkills;
import de.teamlapen.vampirism.items.RefinementItem;
import de.teamlapen.vampirism.util.RegUtil;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Production action-path characterization for Forge Freeze defaults and refinement. */
public final class FreezeParityGameTest {
    private static final ResourceLocation FREEZE_ID = new ResourceLocation("vampirism", "freeze");
    private static final ResourceLocation FREEZE_SET_ID = new ResourceLocation("vampirism", "freeze_duration");

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void freezeDefaultsMatchPinnedForge(GameTestHelper helper) {
        int durationSeconds = VampirismConfig.BALANCE.vaFreezeDuration.get();
        int cooldownSeconds = VampirismConfig.BALANCE.vaFreezeCooldown.get();
        double durationModifier = VampirismConfig.BALANCE.vrFreezeDurationMod.get();
        ServerPlayer owner = createVampireOwner(helper, false);
        VampirePlayer vampire = (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(owner);
        int actionCooldownTicks = VampireActions.FREEZE.getCooldown(vampire);
        System.out.println("[D06-FZ01/FZ03/FZ04] durationSeconds=" + durationSeconds
                + " cooldownSeconds=" + cooldownSeconds + " modifier=" + durationModifier
                + " actionCooldownTicks=" + actionCooldownTicks + " ForgeExpected=3/60/1.4/1200");
        helper.assertTrue(durationSeconds == 3 && cooldownSeconds == 60
                        && Double.compare(durationModifier, 1.4D) == 0 && actionCooldownTicks == 1200,
                "Freeze config/action defaults must match pinned Forge 3 seconds / 60 seconds / 1.4 / 1200 ticks; actual="
                        + durationSeconds + "/" + cooldownSeconds + "/" + durationModifier + "/" + actionCooldownTicks);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void freezeProductionActivationUsesForgeBaseDurationAndCooldown(GameTestHelper helper) {
        Fixture fixture = createFixture(helper, false);
        ServerboundToggleActionPacket.handle(new ServerboundToggleActionPacket(FREEZE_ID), fixture.owner());
        MobEffectInstance effect = fixture.target().getEffect(ModEffects.FREEZE.get());
        int effectTicks = effect == null ? -1 : effect.getDuration();
        int cooldownTicks = cooldownTicks(fixture.vampire());
        System.out.println("[D06-FZ03/FZ04] base activation target=" + fixture.target().getUUID()
                + " effectTicks=" + effectTicks + " cooldownTicks=" + cooldownTicks
                + " ForgeExpected=60/1200");
        helper.assertTrue(effectTicks == 60 && cooldownTicks == 1200,
                "registered Freeze action must apply 60 ticks and start a 1200 tick cooldown; actual="
                        + effectTicks + "/" + cooldownTicks);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void freezeProductionActivationUsesEquippedForgeDurationRefinement(GameTestHelper helper) {
        Fixture fixture = createFixture(helper, true);
        boolean refinementActive = fixture.vampire().getSkillHandler()
                .isRefinementEquipped(ModRefinements.FREEZE_DURATION.get());
        ServerboundToggleActionPacket.handle(new ServerboundToggleActionPacket(FREEZE_ID), fixture.owner());
        MobEffectInstance effect = fixture.target().getEffect(ModEffects.FREEZE.get());
        int effectTicks = effect == null ? -1 : effect.getDuration();
        int cooldownTicks = cooldownTicks(fixture.vampire());
        System.out.println("[D06-FZ05] refined activation target=" + fixture.target().getUUID()
                + " refinementActive=" + refinementActive + " effectTicks=" + effectTicks
                + " cooldownTicks=" + cooldownTicks + " ForgeExpected=84/1200");
        helper.assertTrue(refinementActive, "the real equipped refinement set must activate FREEZE_DURATION");
        helper.assertTrue(effectTicks == 84 && cooldownTicks == 1200,
                "Forge FREEZE_DURATION must produce 84 ticks without changing 1200 tick cooldown; actual="
                        + effectTicks + "/" + cooldownTicks);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void freezeUnrelatedRefinementSetKeepsBaseDuration(GameTestHelper helper) {
        Fixture fixture = createFixture(helper, false);
        equipSet(helper, fixture.vampire(), ModItems.AMULET, new ResourceLocation("vampirism", "rage_fury"));
        helper.assertTrue(!fixture.vampire().getSkillHandler().isRefinementEquipped(ModRefinements.FREEZE_DURATION.get()),
                "Rage Fury must not be mistaken for the Freeze duration refinement");
        ServerboundToggleActionPacket.handle(new ServerboundToggleActionPacket(FREEZE_ID), fixture.owner());
        int effectTicks = effectTicks(fixture.target());
        System.out.println("[D06-FZ06] unrelated=RAGE_FURY effectTicks=" + effectTicks);
        helper.assertTrue(effectTicks == 60, "a non-Freeze refinement set must retain the 60 tick base duration; got=" + effectTicks);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void freezeRemovingRefinementRestoresBaseDurationOnNextAllowedCast(GameTestHelper helper) {
        int previousCooldown = VampirismConfig.BALANCE.vaFreezeCooldown.get();
        try {
            VampirismConfig.BALANCE.vaFreezeCooldown.set(1);
            Fixture fixture = createFixture(helper, true);
            ServerboundToggleActionPacket.handle(new ServerboundToggleActionPacket(FREEZE_ID), fixture.owner());
            helper.assertTrue(effectTicks(fixture.target()) == 84, "equipped refinement must first produce 84 ticks");

            fixture.vampire().getSkillHandler().removeRefinementItem(
                    de.teamlapen.vampirism.api.items.IRefinementItem.AccessorySlotType.AMULET);
            helper.assertTrue(!fixture.vampire().getSkillHandler().isRefinementEquipped(ModRefinements.FREEZE_DURATION.get()),
                    "removing the equipped Amulet must remove the active Freeze refinement");
            ActionHandler<?> handler = (ActionHandler<?>) fixture.vampire().getActionHandler();
            for (int tick = 0; tick < 20; tick++) {
                handler.updateActionsServer();
            }
            Zombie nextTarget = createZombie(helper, fixture.owner(), 5.0D);
            ServerboundToggleActionPacket.handle(new ServerboundToggleActionPacket(FREEZE_ID), fixture.owner());
            int nextDuration = effectTicks(nextTarget);
            System.out.println("[D06-FZ07] refinement removed nextEffectTicks=" + nextDuration
                    + " cooldownTicks=" + cooldownTicks(fixture.vampire()));
            helper.assertTrue(nextDuration == 60, "the next permitted cast after removal must return to 60 ticks; got=" + nextDuration);
        } finally {
            VampirismConfig.BALANCE.vaFreezeCooldown.set(previousCooldown);
        }
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void freezeDuplicateEquippedSourcesUseForgeSetAggregation(GameTestHelper helper) {
        Fixture fixture = createFixture(helper, false);
        equipSet(helper, fixture.vampire(), ModItems.AMULET, FREEZE_SET_ID);
        equipSet(helper, fixture.vampire(), ModItems.RING, FREEZE_SET_ID);
        helper.assertTrue(fixture.vampire().getSkillHandler().isRefinementEquipped(ModRefinements.FREEZE_DURATION.get()),
                "both registered accessory slots must contribute to the existing active-refinement set");
        ServerboundToggleActionPacket.handle(new ServerboundToggleActionPacket(FREEZE_ID), fixture.owner());
        int effectTicks = effectTicks(fixture.target());
        System.out.println("[D06-FZ08] duplicateSources=2 effectTicks=" + effectTicks + " ForgeExpected=84");
        helper.assertTrue(effectTicks == 84,
                "Forge checks set membership, so duplicate equipped sources must not multiply the duration twice; got=" + effectTicks);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void freezeBaseEffectExpiresAtItsNaturalServerTickBoundary(GameTestHelper helper) {
        Fixture fixture = createFixture(helper, false);
        ServerboundToggleActionPacket.handle(new ServerboundToggleActionPacket(FREEZE_ID), fixture.owner());
        helper.assertTrue(effectTicks(fixture.target()) == 60, "base Freeze effect must start at 60 ticks");
        int castTick = fixture.target().tickCount;
        pollNaturalExpiry(helper, fixture.target(), castTick, 60, "base");
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 140)
    public void freezeRefinedEffectExpiresAtItsNaturalServerTickBoundary(GameTestHelper helper) {
        Fixture fixture = createFixture(helper, true);
        ServerboundToggleActionPacket.handle(new ServerboundToggleActionPacket(FREEZE_ID), fixture.owner());
        helper.assertTrue(effectTicks(fixture.target()) == 84, "refined Freeze effect must start at 84 ticks");
        int castTick = fixture.target().tickCount;
        pollNaturalExpiry(helper, fixture.target(), castTick, 84, "refined");
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void freezeCooldownExpiresOnThe1200thProductionHandlerTick(GameTestHelper helper) {
        Fixture fixture = createFixture(helper, false);
        ServerboundToggleActionPacket.handle(new ServerboundToggleActionPacket(FREEZE_ID), fixture.owner());
        ActionHandler<?> handler = (ActionHandler<?>) fixture.vampire().getActionHandler();
        helper.assertTrue(cooldownTicks(fixture.vampire()) == 1200, "successful cast must start at 1200 ticks");
        for (int tick = 0; tick < 1199; tick++) {
            handler.updateActionsServer();
        }
        helper.assertTrue(cooldownTicks(fixture.vampire()) == 1, "1199 production handler ticks must leave one cooldown tick");
        var early = fixture.vampire().getActionHandler().toggleAction(
                VampireActions.FREEZE, new ActionHandler.ActivationContext());
        helper.assertTrue(early == de.teamlapen.vampirism.api.entity.player.actions.IAction.PERM.COOLDOWN,
                "the action handler must reject an early recast at one remaining cooldown tick; result=" + early);
        handler.updateActionsServer();
        helper.assertTrue(cooldownTicks(fixture.vampire()) == 0,
                "the 1200th production handler tick must clear the cooldown");
        ServerboundToggleActionPacket.handle(new ServerboundToggleActionPacket(FREEZE_ID), fixture.owner());
        helper.assertTrue(cooldownTicks(fixture.vampire()) == 1200,
                "the registered action packet must permit recast after the production handler clears cooldown");
        System.out.println("[D06-FZ10] handlerTicks=1199/1200 early=COOLDOWN recastCooldown=" + cooldownTicks(fixture.vampire()));
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void freezeActionReadsInMemoryConfigOverridesAndTruncatesLikeForge(GameTestHelper helper) {
        int previousDuration = VampirismConfig.BALANCE.vaFreezeDuration.get();
        int previousCooldown = VampirismConfig.BALANCE.vaFreezeCooldown.get();
        double previousModifier = VampirismConfig.BALANCE.vrFreezeDurationMod.get();
        try {
            VampirismConfig.BALANCE.vaFreezeDuration.set(4);
            VampirismConfig.BALANCE.vaFreezeCooldown.set(7);
            VampirismConfig.BALANCE.vrFreezeDurationMod.set(1.41D);
            Fixture fixture = createFixture(helper, true);
            ServerboundToggleActionPacket.handle(new ServerboundToggleActionPacket(FREEZE_ID), fixture.owner());
            int effectTicks = effectTicks(fixture.target());
            int actionCooldown = cooldownTicks(fixture.vampire());
            System.out.println("[D06-FZ11] overrides duration=4s modifier=1.41 cooldown=7s -> effect="
                    + effectTicks + " cooldown=" + actionCooldown + " ForgeCompoundAssignmentExpected=112/140");
            helper.assertTrue(effectTicks == 112 && actionCooldown == 140,
                    "action must use in-memory config and Forge int compound-assignment truncation; actual="
                            + effectTicks + "/" + actionCooldown);
        } finally {
            VampirismConfig.BALANCE.vaFreezeDuration.set(previousDuration);
            VampirismConfig.BALANCE.vaFreezeCooldown.set(previousCooldown);
            VampirismConfig.BALANCE.vrFreezeDurationMod.set(previousModifier);
        }
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void freezeActionRequiresUnlockedVampireSkill(GameTestHelper helper) {
        ServerPlayer owner = createVampireOwner(helper, false);
        Zombie target = createZombie(helper, owner, 4.0D);
        ServerboundToggleActionPacket.handle(new ServerboundToggleActionPacket(FREEZE_ID), owner);
        int cooldown = cooldownTicks((VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(owner));
        System.out.println("[D06-FZ12] missingSkill unlocked=false effect=" + effectTicks(target) + " cooldown=" + cooldown);
        helper.assertTrue(effectTicks(target) == 0 && cooldown == 0,
                "the production packet/handler must reject Freeze without its registered Vampire skill");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void freezeActionPacketRejectsWrongFactionWithoutStateMutation(GameTestHelper helper) {
        helper.getLevel().setDayTime(13_000L);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(FactionPlayerHandler.getOpt(owner).orElseThrow()
                        .setFactionAndLevel(VReference.HUNTER_FACTION, 1),
                "negative-control owner must be an active Hunter");
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        owner.setPos(origin.getX() + 2.5D, origin.getY() + 2.0D, origin.getZ() + 2.5D);
        Zombie target = createZombie(helper, owner, 4.0D);
        ServerboundToggleActionPacket.handle(new ServerboundToggleActionPacket(FREEZE_ID), owner);
        System.out.println("[D06-FZ12] wrongFaction=HUNTER effect=" + effectTicks(target));
        helper.assertTrue(effectTicks(target) == 0,
                "the registered Freeze action packet must not activate for a Hunter owner");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void freezeActionLeavesOutOfAreaTargetsUnaffectedAndMatchesForgeCooldown(GameTestHelper helper) {
        ServerPlayer owner = createVampireOwner(helper, true);
        VampirePlayer vampire = (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(owner);
        Zombie outside = createZombie(helper, owner, 11.0D);
        boolean outsideProductionArea = !owner.getBoundingBox().inflate(10, 5, 10).intersects(outside.getBoundingBox());
        ServerboundToggleActionPacket.handle(new ServerboundToggleActionPacket(FREEZE_ID), owner);
        int effect = effectTicks(outside);
        int cooldown = cooldownTicks(vampire);
        System.out.println("[D06-FZ12] outOfArea=z+11 outsideProductionArea=" + outsideProductionArea
                + " effect=" + effect + " cooldown=" + cooldown + " ForgeExpected=0/1200");
        helper.assertTrue(outsideProductionArea && effect == 0 && cooldown == 1200,
                "the pinned Forge AABB must exclude the distant target; the action still starts cooldown because its queried list contains the owner");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void freezeActionLeavesNonFreezableTargetsUnaffected(GameTestHelper helper) {
        ServerPlayer owner = createVampireOwner(helper, true);
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        owner.setPos(origin.getX() + 2.5D, origin.getY() + 2.0D, origin.getZ() + 2.5D);
        Zombie target = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(target != null, "registered Zombie control must be constructible");
        target.setNoAi(true);
        target.setPos(owner.getX(), owner.getY(), owner.getZ() + 4.0D);
        target.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
        helper.assertTrue(helper.getLevel().addFreshEntity(target), "freeze-immune Zombie control must enter the live test level");
        helper.assertTrue(!target.canFreeze(), "the leather-booted Zombie must satisfy vanilla's freeze-immune wearable rule");
        ServerboundToggleActionPacket.handle(new ServerboundToggleActionPacket(FREEZE_ID), owner);
        VampirePlayer vampire = (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(owner);
        int cooldown = cooldownTicks(vampire);
        System.out.println("[D06-FZ12] nonFreezable=Zombie+leather_boots canFreeze=" + target.canFreeze()
                + " effect=" + effectTicks(target) + " cooldown=" + cooldown);
        helper.assertTrue(effectTicks(target) == 0 && cooldown == 1200,
                "the production action must leave a vanilla freeze-immune target unchanged while its nonempty entity list starts cooldown");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void freezeEffectRefreshUsesVanillaMergeAndPreservesOtherEffects(GameTestHelper helper) {
        Fixture fixture = createFixture(helper, false);
        fixture.target().addEffect(new MobEffectInstance(ModEffects.FREEZE.get(), 5));
        fixture.target().addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 100, 1));
        MobEffectInstance strongerFreeze = new MobEffectInstance(ModEffects.FREEZE.get(), 100, 0, true, false, false);
        Zombie strongerTarget = createZombie(helper, fixture.owner(), 5.0D);
        strongerTarget.addEffect(strongerFreeze);
        MobEffectInstance speedBefore = fixture.target().getEffect(MobEffects.MOVEMENT_SPEED);

        ServerboundToggleActionPacket.handle(new ServerboundToggleActionPacket(FREEZE_ID), fixture.owner());
        int refreshedTicks = effectTicks(fixture.target());
        int strongerTicks = effectTicks(strongerTarget);
        MobEffectInstance speedAfter = fixture.target().getEffect(MobEffects.MOVEMENT_SPEED);
        System.out.println("[D06-FZ13] shortExisting=" + refreshedTicks + " longerExisting=" + strongerTicks
                + " unrelatedSpeed=" + (speedBefore == speedAfter));
        helper.assertTrue(refreshedTicks == 60 && strongerTicks == 100
                        && speedBefore == speedAfter && speedAfter != null && speedAfter.getAmplifier() == 1,
                "vanilla effect merge must refresh a shorter Freeze, preserve a longer one, and leave unrelated effects intact");
        helper.succeed();
    }

    private static Fixture createFixture(GameTestHelper helper, boolean equipFreezeDuration) {
        ServerPlayer owner = createVampireOwner(helper, true);
        VampirePlayer vampire = (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(owner);

        if (equipFreezeDuration) {
            equipSet(helper, vampire, ModItems.AMULET, FREEZE_SET_ID);
        }

        Zombie target = createZombie(helper, owner, 4.0D);
        return new Fixture(owner, vampire, target);
    }

    private static ServerPlayer createVampireOwner(GameTestHelper helper, boolean unlockFreezeSkill) {
        helper.getLevel().setDayTime(13_000L);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(FactionPlayerHandler.getOpt(owner).orElseThrow()
                        .setFactionAndLevel(VReference.VAMPIRE_FACTION, 1),
                "fixture owner must join the registered Vampire faction");
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        owner.setPos(origin.getX() + 2.5D, origin.getY() + 2.0D, origin.getZ() + 2.5D);
        VampirePlayer vampire = (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(owner);
        if (unlockFreezeSkill) {
            vampire.getSkillHandler().enableSkill(VampireSkills.FREEZE);
            helper.assertTrue(vampire.getSkillHandler().isSkillEnabled(VampireSkills.FREEZE)
                            && vampire.getActionHandler().isActionUnlocked(VampireActions.FREEZE),
                    "the registered Freeze action must be unlocked by its real Vampire skill");
        }
        return owner;
    }

    private static void equipSet(GameTestHelper helper, VampirePlayer vampire, net.minecraft.world.item.Item item,
                                 ResourceLocation setId) {
        ItemStack accessory = new ItemStack(item);
        RefinementItem refinementItem = (RefinementItem) item;
        var set = RegUtil.getRefinementSet(setId);
        helper.assertTrue(set != null && refinementItem.applyRefinementSet(accessory, set),
                "registered refinement set " + setId + " must apply to item " + item);
        helper.assertTrue(vampire.getSkillHandler().equipRefinementItem(accessory),
                "production SkillHandler must equip refinement set " + setId);
        if (setId.equals(FREEZE_SET_ID)) {
            helper.assertTrue(vampire.getSkillHandler().isRefinementEquipped(ModRefinements.FREEZE_DURATION.get()),
                    "equipped set must activate the registered FREEZE_DURATION refinement");
        }
        int slot = refinementItem.getSlotType().getSlot();
        ItemStack equipped = vampire.getSkillHandler().getRefinementItems().get(slot);
        var equippedSet = refinementItem.getRefinementSet(equipped);
        helper.assertTrue(equipped.getItem() == item && equippedSet != null && setId.equals(RegUtil.id(equippedSet)),
                "SkillHandler must retain the exact registered accessory and set in slot " + slot);
    }

    private static Zombie createZombie(GameTestHelper helper, ServerPlayer owner, double zOffset) {
        Zombie target = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(target != null, "registered Zombie target must be constructible");
        target.setNoAi(true);
        target.setPos(owner.getX(), owner.getY(), owner.getZ() + zOffset);
        helper.assertTrue(helper.getLevel().addFreshEntity(target), "registered Zombie target must enter the live test level");
        helper.assertTrue(target.canFreeze(), "the live Zombie target must be eligible for the production freeze effect");
        return target;
    }

    private static void pollNaturalExpiry(GameTestHelper helper, Zombie target, int castTick, int duration,
                                          String label) {
        helper.runAfterDelay(1, () -> {
            int elapsed = target.tickCount - castTick;
            MobEffectInstance effect = target.getEffect(ModEffects.FREEZE.get());
            if (effect == null) {
                System.out.println("[D06-FZ09] " + label + " expiredAtEntityTickDelta=" + elapsed
                        + " initialDuration=" + duration);
                helper.assertTrue(elapsed == duration,
                        label + " Freeze should expire at the exact " + duration + " entity tick boundary; delta=" + elapsed);
                helper.succeed();
                return;
            }
            int remaining = effect.getDuration();
            helper.assertTrue(elapsed > 0 && elapsed < duration && remaining == duration - elapsed,
                    label + " effect duration must decrement with live entity ticks; elapsed=" + elapsed
                            + " remaining=" + remaining + " expected=" + (duration - elapsed));
            helper.runAfterDelay(1, () -> pollNaturalExpiryNow(helper, target, castTick, duration, label));
        });
    }

    private static void pollNaturalExpiryNow(GameTestHelper helper, Zombie target, int castTick, int duration,
                                              String label) {
        int elapsed = target.tickCount - castTick;
        MobEffectInstance effect = target.getEffect(ModEffects.FREEZE.get());
        if (effect == null) {
            System.out.println("[D06-FZ09] " + label + " expiredAtEntityTickDelta=" + elapsed
                    + " initialDuration=" + duration);
            helper.assertTrue(elapsed == duration,
                    label + " Freeze should expire at the exact " + duration + " entity tick boundary; delta=" + elapsed);
            helper.succeed();
            return;
        }
        int remaining = effect.getDuration();
        helper.assertTrue(elapsed > 0 && elapsed < duration && remaining == duration - elapsed,
                label + " effect duration must decrement with live entity ticks; elapsed=" + elapsed
                        + " remaining=" + remaining + " expected=" + (duration - elapsed));
        helper.runAfterDelay(1, () -> pollNaturalExpiryNow(helper, target, castTick, duration, label));
    }

    private static int effectTicks(Zombie target) { return effectTicks((net.minecraft.world.entity.LivingEntity) target); }

    private static int effectTicks(net.minecraft.world.entity.LivingEntity target) {
        MobEffectInstance effect = target.getEffect(ModEffects.FREEZE.get());
        return effect == null ? 0 : effect.getDuration();
    }

    private static int cooldownTicks(VampirePlayer vampire) {
        CompoundTag saved = new CompoundTag();
        ((ActionHandler<?>) vampire.getActionHandler()).saveToNbt(saved);
        return saved.getCompound("actions_cooldown").getInt(FREEZE_ID.toString());
    }

    private record Fixture(ServerPlayer owner, VampirePlayer vampire, Zombie target) { }
}
