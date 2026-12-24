package de.teamlapen.vampirism.entity.player.vampire;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.entity.player.actions.IAction;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.PlayerStealthHelper;
import de.teamlapen.vampirism.entity.player.actions.ActionHandler;
import de.teamlapen.vampirism.entity.player.sync.SyncPrivacyGameTestSupport;
import de.teamlapen.vampirism.entity.player.vampire.actions.VampireActions;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.item.Items;

import java.util.List;

/** Exercises the action and the vanilla effect/targeting paths, not a mock visibility boolean. */
public final class VampireCloakGameTest {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "f55_component_sync_privacy", timeoutTicks = 120)
    public void cloakSurvivesEffectRefreshAndPreservesPotion(GameTestHelper helper) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        VampirePlayer vampire = activate(helper, owner);
        helper.assertTrue(owner.isInvisible(), "the active server action must hide its owner immediately");

        owner.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60));
        owner.baseTick(); // LivingEntity.tickEffects -> updateInvisibilityStatus writes false.
        helper.assertTrue(owner.isInvisible(), "an unrelated vanilla effect refresh must not expose the player");

        owner.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 60));
        owner.baseTick();
        vampire.getActionHandler().resetTimer(VampireActions.VAMPIRE_INVISIBILITY);
        helper.assertTrue(!PlayerStealthHelper.isVampireInvisible(owner) && owner.isInvisible(),
                "turning off the ability must not clear an independently active invisibility potion");
        owner.removeEffect(MobEffects.INVISIBILITY);
        owner.baseTick();
        helper.assertTrue(!owner.isInvisible(), "visible again once both invisibility sources end");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "f55_component_sync_privacy", timeoutTicks = 120)
    public void trackingSnapshotsAndSavedTimersAreAuthoritative(GameTestHelper helper) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        ServerPlayer observer = helper.makeMockServerPlayerInLevel();
        VampirePlayer source = activate(helper, owner);
        VampirePlayer mirror = (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(observer);
        var active = SyncPrivacyGameTestSupport.capture(source, observer).payload();
        for (int i = 0; i < 3; i++) {
            mirror.applySyncPayload(active);
            helper.assertTrue(observer.isInvisible(), "replaying a public action snapshot cannot uncloak a tracker");
        }
        var ownerSnapshot = SyncPrivacyGameTestSupport.capture(source, owner).payload();
        helper.assertTrue(ownerSnapshot.data().getCompound("actions_active")
                        .contains("vampirism:vampire_invisibility"), "the owning client also receives the active action");

        source.getActionHandler().resetTimer(VampireActions.VAMPIRE_INVISIBILITY);
        var ended = SyncPrivacyGameTestSupport.capture(source, observer).payload();
        mirror.applySyncPayload(ended);
        helper.assertTrue(!observer.isInvisible() && !owner.isInvisible(),
                "end snapshot must remove only the action from the observing player");
        ended.data().putBoolean("invisible", true); // stale legacy NBT must not confer a permanent action
        mirror.readFromNbt(ended.data());
        helper.assertTrue(!observer.isInvisible(), "an orphaned saved flag without an active timer must be harmless");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "f55_component_sync_privacy", timeoutTicks = 120)
    public void cloakUsesVanillaDetectionRange(GameTestHelper helper) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        owner.getAbilities().invulnerable = false;
        owner.getAbilities().instabuild = false;
        var mob = helper.spawn(EntityType.ZOMBIE, 1, 2, 1);
        mob.setNoAi(true);
        var targets = TargetingConditions.forNonCombat().range(16).ignoreLineOfSight();
        owner.setPos(mob.getX() + 6, mob.getY(), mob.getZ());
        mob.setTarget(owner);
        helper.assertTrue(targets.test(mob, owner), "visible control is detectable at six blocks");
        activate(helper, owner);
        helper.assertTrue(mob.getTarget() == owner, "activating the cloak must not forcibly wipe existing aggro");
        helper.assertTrue(!targets.test(mob, owner), "unarmored cloak must reduce normal detection range");
        owner.setPos(mob.getX() + 1, mob.getY(), mob.getZ());
        helper.assertTrue(targets.test(mob, owner), "a very close target remains detectable by vanilla");
        owner.setPos(mob.getX() + 6, mob.getY(), mob.getZ());
        owner.setItemSlot(EquipmentSlot.HEAD, Items.LEATHER_HELMET.getDefaultInstance());
        owner.setItemSlot(EquipmentSlot.CHEST, Items.LEATHER_CHESTPLATE.getDefaultInstance());
        owner.setItemSlot(EquipmentSlot.LEGS, Items.LEATHER_LEGGINGS.getDefaultInstance());
        owner.setItemSlot(EquipmentSlot.FEET, Items.LEATHER_BOOTS.getDefaultInstance());
        helper.assertTrue(targets.test(mob, owner), "armor must affect detection as in the Forge reference");
        helper.succeed();
    }

    private static VampirePlayer activate(GameTestHelper helper, ServerPlayer player) {
        helper.assertTrue(FactionPlayerHandler.getOpt(player).orElseThrow()
                .setFactionAndLevel(VReference.VAMPIRE_FACTION, 1), "vampire fixture");
        VampirePlayer vampire = (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(player);
        vampire.getActionHandler().unlockActions(List.of(VampireActions.VAMPIRE_INVISIBILITY));
        helper.assertTrue(vampire.getActionHandler().toggleAction(VampireActions.VAMPIRE_INVISIBILITY,
                new ActionHandler.ActivationContext()) == IAction.PERM.ALLOWED, "registered action must activate");
        return vampire;
    }
}
