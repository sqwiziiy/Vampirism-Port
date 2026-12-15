package de.teamlapen.vampirism.entity.player.vampire;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.entity.player.actions.IAction;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.PlayerComponentSyncPayload;
import de.teamlapen.vampirism.entity.player.sync.SyncPrivacyGameTestSupport;
import de.teamlapen.vampirism.entity.player.vampire.actions.VampireActions;
import de.teamlapen.vampirism.util.RegUtil;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

import java.util.Set;

/** Exercises the production vampire writer, payload dispatch, and biter-directed blood projection. */
public final class VampirePlayerSyncPrivacyGameTest {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "f55_component_sync_privacy", timeoutTicks = 120)
    public void vampireOwnerAndObserverSnapshotsSeparatePrivateStateFromPresentation(GameTestHelper helper) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        ServerPlayer observer = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(!owner.getUUID().equals(observer.getUUID()), "owner and observer UUIDs must differ");
        helper.assertTrue(FactionPlayerHandler.getOpt(owner).orElseThrow()
                        .setFactionAndLevel(VReference.VAMPIRE_FACTION, 1),
                "the owner fixture must enter the registered Vampire faction");
        helper.assertTrue(VampireActions.BAT != null, "the registered Vampire action must be available");

        VampirePlayer ownerVampire = (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(owner);
        ownerVampire.readFromNbt(privateVampireSentinel(VampireActions.BAT, 19, 31, 73));
        ownerVampire.getSpecialAttributes().eyeType = 2;
        ownerVampire.getSpecialAttributes().fangType = 1;
        ownerVampire.getSpecialAttributes().glowingEyes = true;
        ownerVampire.getSpecialAttributes().invisible = true;
        ownerVampire.getSpecialAttributes().disguised = true;
        helper.assertTrue(ownerVampire.getBloodLevel() == 19
                        && ownerVampire.useBlood(7, true)
                        && ownerVampire.getBloodLevel() == 12
                        && ownerVampire.getSkillHandler().getMaxSkillPoints() == 73,
                "production vampire state must carry distinguishable blood and skill sentinels");

        CompoundTag persistentBeforeSync = new CompoundTag();
        ownerVampire.writeToNbt(persistentBeforeSync);
        SyncPrivacyGameTestSupport.Captured ownerCapture = SyncPrivacyGameTestSupport.capture(ownerVampire, owner);
        SyncPrivacyGameTestSupport.Captured observerCapture = SyncPrivacyGameTestSupport.capture(ownerVampire, observer);
        CompoundTag persistentAfterSync = new CompoundTag();
        ownerVampire.writeToNbt(persistentAfterSync);
        helper.assertTrue(persistentBeforeSync.equals(persistentAfterSync),
                "serializing owner/public snapshots must not mutate the persistent component NBT");
        helper.assertTrue("owner".equals(ownerCapture.payload().kind())
                        && ownerCapture.payload().data().getLong("dbno_owner_sync_sequence") > 0
                        && ownerCapture.payload().data().getInt("bloodLevel") == 12
                        && ownerCapture.payload().data().getInt("maxBlood") == 31
                        && ownerCapture.payload().data().getInt("skill_points") == 73
                        && ownerCapture.payload().data().contains("bloodSaturation")
                        && ownerCapture.payload().data().contains("bloodExhaustion")
                        && ownerCapture.payload().data().contains("actions_cooldown"),
                "owner payload must retain full private blood, skills and action state");

        Set<String> publicKeys = Set.of("actions_active", "actions_duration_expected", "eye_type", "fang_type",
                "glowing_eyes", "feed_victim", "dbno", "bat", "invisible", "disguised");
        helper.assertTrue("public".equals(observerCapture.payload().kind())
                        && !observerCapture.payload().data().contains("dbno_owner_sync_sequence")
                        && observerCapture.payload().data().getAllKeys().equals(publicKeys)
                        && !observerCapture.payload().data().contains("bloodLevel")
                        && !observerCapture.payload().data().contains("maxBlood")
                        && !observerCapture.payload().data().contains("bloodSaturation")
                        && !observerCapture.payload().data().contains("skills")
                        && !observerCapture.payload().data().contains("skill_points")
                        && !observerCapture.payload().data().contains("taskWrapper")
                        && !observerCapture.payload().data().contains("vision")
                        && !observerCapture.payload().data().contains("actions_cooldown")
                        && observerCapture.byteCount() < ownerCapture.byteCount(),
                "observer payload must be a smaller allowlisted presentation snapshot; keys="
                        + observerCapture.payload().data().getAllKeys());

        VampirePlayer observerVampire = (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(observer);
        helper.assertTrue(ownerVampire.isBloodViewRecipient(observerVampire, observer)
                        && !ownerVampire.isBloodViewRecipient(observerVampire, owner),
                "the active biter UUID alone must pass the production directed blood-view predicate");
        observerVampire.readFromNbt(privateVampireSentinel(VampireActions.BAT, 4, 22, 17));
        observerVampire.applySyncPayload(observerCapture.payload());
        CompoundTag observerAfter = new CompoundTag();
        observerVampire.writeToNbt(observerAfter);
        helper.assertTrue(observerVampire.getBloodLevel() == 4
                        && observerVampire.getSkillHandler().getMaxSkillPoints() == 17
                        && observerVampire.getSpecialAttributes().eyeType == 2
                        && observerVampire.getSpecialAttributes().fangType == 1
                        && observerVampire.getSpecialAttributes().glowingEyes
                        && observerVampire.getSpecialAttributes().invisible
                        && observerVampire.getSpecialAttributes().disguised
                        && !observerVampire.getActionHandler().isActionOnCooldown(VampireActions.BAT)
                        && observerAfter.getInt("bloodLevel") == 4
                        && observerAfter.getInt("skill_points") == 17,
                "public apply must update presentation, clear stale observer cooldowns, and leave private blood/skill values unchanged");

        FriendlyByteBuf directedBuffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            ownerVampire.writeBloodViewSyncPacket(directedBuffer, observer);
            PlayerComponentSyncPayload.Decoded bloodView = PlayerComponentSyncPayload.readAny(directedBuffer);
            helper.assertTrue(bloodView != null && "blood_view".equals(bloodView.kind())
                            && bloodView.data().getAllKeys().equals(Set.of("bloodLevel", "maxBlood"))
                            && bloodView.data().getInt("bloodLevel") == 12,
                    "Forge's active-biter blood display path must carry only bloodLevel/maxBlood to its selected recipient");
            VampirePlayer targetView = new VampirePlayer(observer);
            targetView.applySyncPayload(bloodView);
            helper.assertTrue(targetView.getBloodLevel() == 12,
                    "the production blood_view apply branch must update the remote target presentation");
        } finally {
            directedBuffer.release();
        }
        helper.succeed();
    }

    private static CompoundTag privateVampireSentinel(IAction<?> action, int blood, int maxBlood, int skillPoints) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("bloodLevel", blood);
        tag.putInt("bloodTimer", 29);
        tag.putFloat("bloodSaturation", 8.5F);
        tag.putFloat("bloodExhaustion", 3.25F);
        tag.putInt("maxBlood", maxBlood);
        tag.putInt("skill_points", skillPoints);
        CompoundTag cooldowns = new CompoundTag();
        cooldowns.putInt(RegUtil.id(action).toString(), 41);
        tag.put("actions_cooldown", cooldowns);
        return tag;
    }
}
