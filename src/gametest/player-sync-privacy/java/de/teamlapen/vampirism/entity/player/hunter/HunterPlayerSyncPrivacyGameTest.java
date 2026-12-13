package de.teamlapen.vampirism.entity.player.hunter;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.hunter.actions.HunterActions;
import de.teamlapen.vampirism.entity.player.sync.SyncPrivacyGameTestSupport;
import de.teamlapen.vampirism.util.RegUtil;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Set;

/** Checks owner/private skill-action snapshots and observer-only presentation fields. */
public final class HunterPlayerSyncPrivacyGameTest {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "f55_component_sync_privacy", timeoutTicks = 120)
    public void hunterSnapshotSeparatesSkillsTasksCooldownsFromPublicDisguise(GameTestHelper helper) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        ServerPlayer observer = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(!owner.getUUID().equals(observer.getUUID()), "owner and observer UUIDs must differ");
        helper.assertTrue(FactionPlayerHandler.getOpt(owner).orElseThrow()
                        .setFactionAndLevel(VReference.HUNTER_FACTION, VReference.HUNTER_FACTION.getHighestReachableLevel()),
                "the owner fixture must use the registered Hunter faction");
        helper.assertTrue(HunterActions.DISGUISE_HUNTER != null, "the registered Hunter action must be available");

        HunterPlayer ownerHunter = (HunterPlayer) VampirismComponentKeys.HUNTER_PLAYER.get(owner);
        CompoundTag ownerState = privateHunterSentinel(73, false);
        ownerHunter.readFromNbt(ownerState);
        ownerHunter.getActionHandler().unlockActions(List.of(HunterActions.DISGUISE_HUNTER));
        de.teamlapen.vampirism.api.entity.player.actions.IAction.PERM actionPermission = HunterActions.DISGUISE_HUNTER.canUse(ownerHunter);
        de.teamlapen.vampirism.api.entity.player.actions.IAction.PERM activationPermission =
                ownerHunter.getActionHandler().toggleAction(HunterActions.DISGUISE_HUNTER, null);
        helper.assertTrue(ownerHunter.getSkillHandler().getMaxSkillPoints() == 73
                        && actionPermission == de.teamlapen.vampirism.api.entity.player.actions.IAction.PERM.ALLOWED
                        && ownerHunter.getActionHandler().isActionUnlocked(HunterActions.DISGUISE_HUNTER)
                        && activationPermission == de.teamlapen.vampirism.api.entity.player.actions.IAction.PERM.ALLOWED
                        && ownerHunter.getActionHandler().isActionActive(HunterActions.DISGUISE_HUNTER)
                        && ownerHunter.getSpecialAttributes().isDisguised(),
                "the registered production Hunter action must activate and produce public disguise state; skillPoints="
                        + ownerHunter.getSkillHandler().getMaxSkillPoints() + " enabled=" + HunterActions.DISGUISE_HUNTER.isEnabled()
                        + " actionPermission=" + actionPermission + " unlocked="
                        + ownerHunter.getActionHandler().isActionUnlocked(HunterActions.DISGUISE_HUNTER)
                        + " activationPermission=" + activationPermission + " active="
                        + ownerHunter.getActionHandler().isActionActive(HunterActions.DISGUISE_HUNTER)
                        + " disguised=" + ownerHunter.getSpecialAttributes().isDisguised());
        ownerHunter.onServerTick();

        SyncPrivacyGameTestSupport.Captured ownerCapture = SyncPrivacyGameTestSupport.capture(ownerHunter, owner);
        SyncPrivacyGameTestSupport.Captured firstObserver = SyncPrivacyGameTestSupport.capture(ownerHunter, observer);
        ServerPlayer secondObserverPlayer = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(!secondObserverPlayer.getUUID().equals(owner.getUUID())
                        && !secondObserverPlayer.getUUID().equals(observer.getUUID()),
                "the second tracking fixture must have a third UUID");
        SyncPrivacyGameTestSupport.Captured secondObserver = SyncPrivacyGameTestSupport.capture(ownerHunter, secondObserverPlayer);
        helper.assertTrue("owner".equals(ownerCapture.payload().kind())
                        && ownerCapture.payload().data().getInt("skill_points") == 73
                        && ownerCapture.payload().data().contains("actions_cooldown")
                        && ownerCapture.payload().data().contains("actions_cooldown_expected"),
                "owner payload must retain actual skill and private action serialization fields");
        Set<String> publicKeys = Set.of("actions_active", "actions_duration_expected", "disguised");
        helper.assertTrue("public".equals(firstObserver.payload().kind())
                        && firstObserver.payload().data().getAllKeys().equals(publicKeys)
                        && secondObserver.payload().data().getAllKeys().equals(publicKeys)
                        && firstObserver.byteCount() < ownerCapture.byteCount()
                        && !firstObserver.payload().data().contains("skills")
                        && !firstObserver.payload().data().contains("skill_points")
                        && !firstObserver.payload().data().contains("actions_cooldown")
                        && !firstObserver.payload().data().contains("taskWrapper"),
                "two distinct tracking UUIDs must receive only the bounded public Hunter projection; keys="
                        + firstObserver.payload().data().getAllKeys());

        HunterPlayer observerHunter = (HunterPlayer) VampirismComponentKeys.HUNTER_PLAYER.get(observer);
        observerHunter.readFromNbt(privateHunterSentinel(11, false));
        observerHunter.applySyncPayload(firstObserver.payload());
        helper.assertTrue(observerHunter.getSkillHandler().getMaxSkillPoints() == 11
                        && !observerHunter.getActionHandler().isActionOnCooldown(HunterActions.DISGUISE_HUNTER)
                        && observerHunter.getActionHandler().isActionActive(HunterActions.DISGUISE_HUNTER)
                        && observerHunter.getSpecialAttributes().isDisguised(),
                "public action apply must update active disguise and clear stale cooldowns without overwriting local private skills");

        ownerHunter.getActionHandler().deactivateAction(HunterActions.DISGUISE_HUNTER);
        ownerHunter.onServerTick();
        SyncPrivacyGameTestSupport.Captured cleared = SyncPrivacyGameTestSupport.capture(ownerHunter, observer);
        observerHunter.applySyncPayload(cleared.payload());
        helper.assertTrue(!observerHunter.getActionHandler().isActionActive(HunterActions.DISGUISE_HUNTER)
                        && !observerHunter.getSpecialAttributes().isDisguised(),
                "a public action deactivation snapshot must clear the prior observer active timer and disguise");
        helper.succeed();
    }

    private static CompoundTag privateHunterSentinel(int skillPoints, boolean disguised) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("skill_points", skillPoints);
        CompoundTag cooldowns = new CompoundTag();
        cooldowns.putInt(RegUtil.id(HunterActions.AWARENESS_HUNTER).toString(), 47);
        tag.put("actions_cooldown", cooldowns);
        tag.putBoolean("disguised", disguised);
        return tag;
    }
}
