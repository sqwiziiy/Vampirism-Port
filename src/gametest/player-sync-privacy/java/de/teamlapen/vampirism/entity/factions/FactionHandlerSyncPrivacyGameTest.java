package de.teamlapen.vampirism.entity.factions;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.player.vampire.actions.VampireActions;
import de.teamlapen.vampirism.entity.player.sync.SyncPrivacyGameTestSupport;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

import java.util.Set;

/** Captures the real CCA writer and applies its production public receiver logic. */
public final class FactionHandlerSyncPrivacyGameTest {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "f55_component_sync_privacy", timeoutTicks = 120)
    public void factionSnapshotKeepsPublicLevelAndClearsPrivateProgressionOnFactionExit(GameTestHelper helper) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        ServerPlayer observer = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(!owner.getUUID().equals(observer.getUUID()), "owner and observer UUIDs must differ");

        FactionPlayerHandler ownerHandler = (FactionPlayerHandler) VampirismComponentKeys.FACTION_HANDLER.get(owner);
        int ownerLevel = VReference.VAMPIRE_FACTION.getHighestReachableLevel();
        helper.assertTrue(ownerLevel > 0 && ownerHandler.setFactionAndLevel(VReference.VAMPIRE_FACTION, ownerLevel),
                "the owner fixture must enter the registered Vampire faction");
        helper.assertTrue(ownerHandler.setLordLevel(Math.min(2, VReference.VAMPIRE_FACTION.getHighestLordLevel())),
                "owner fixture must carry a private Lord progression sentinel");
        helper.assertTrue(VampireActions.BAT != null, "the registered Vampire action must be available");
        ownerHandler.setBoundAction(0, VampireActions.BAT, false, false);
        ownerHandler.setTitleGender(true);

        SyncPrivacyGameTestSupport.Captured ownerCapture = SyncPrivacyGameTestSupport.capture(ownerHandler, owner);
        SyncPrivacyGameTestSupport.Captured observerCapture = SyncPrivacyGameTestSupport.capture(ownerHandler, observer);
        helper.assertTrue("owner".equals(ownerCapture.payload().kind())
                        && ownerCapture.payload().data().contains("lord_level")
                        && ownerCapture.payload().data().contains("bound_actions"),
                "owner snapshot must retain the full Forge-equivalent private faction state");
        helper.assertTrue("public".equals(observerCapture.payload().kind())
                        && observerCapture.payload().data().getAllKeys().equals(Set.of("faction", "level", "title_gender"))
                        && !observerCapture.payload().data().contains("lord_level")
                        && !observerCapture.payload().data().contains("bound_actions"),
                "observer snapshot must contain exactly the required public faction, level, and title fields; keys="
                        + observerCapture.payload().data().getAllKeys());

        FactionPlayerHandler observerHandler = (FactionPlayerHandler) VampirismComponentKeys.FACTION_HANDLER.get(observer);
        helper.assertTrue(observerHandler.setFactionAndLevel(VReference.VAMPIRE_FACTION, ownerLevel)
                        && observerHandler.setLordLevel(Math.min(1, VReference.VAMPIRE_FACTION.getHighestLordLevel())),
                "observer copy must start with stale faction and private progression to exercise clearing");
        observerHandler.setBoundAction(0, VampireActions.BAT, false, false);
        observerHandler.applySyncPayload(observerCapture.payload());
        helper.assertTrue(observerHandler.getCurrentFaction() == VReference.VAMPIRE_FACTION
                        && observerHandler.getCurrentLevel() == ownerLevel
                        && observerHandler.getLordLevel() == 0
                        && observerHandler.getBoundAction(0) == null,
                "public apply must preserve Forge-visible faction/level while clearing private Lord/bind state");

        helper.assertTrue(ownerHandler.setFactionAndLevel(null, 0), "owner fixture must leave its faction through production handler");
        SyncPrivacyGameTestSupport.Captured neutral = SyncPrivacyGameTestSupport.capture(ownerHandler, observer);
        observerHandler.applySyncPayload(neutral.payload());
        helper.assertTrue(observerHandler.getCurrentFaction() == null
                        && observerHandler.getCurrentLevel() == 0
                        && observerHandler.getLordLevel() == 0
                        && observerHandler.getBoundAction(0) == null,
                "neutral public sync must clear stale faction and progression presentation");
        helper.succeed();
    }
}
