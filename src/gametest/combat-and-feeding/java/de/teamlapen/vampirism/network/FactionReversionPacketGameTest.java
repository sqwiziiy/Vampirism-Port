package de.teamlapen.vampirism.network;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

/** Regression control for the retained legacy packet ordinal. */
public final class FactionReversionPacketGameTest {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 80)
    public void contextFreeLegacyRevertPacketDoesNotMutateFaction(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(FactionPlayerHandler.getOpt(player).orElseThrow()
                        .setFactionAndLevel(VReference.VAMPIRE_FACTION, 2),
                "fixture joins the Vampire faction");
        ServerboundSimpleInputPacket.handle(
                new ServerboundSimpleInputPacket(ServerboundSimpleInputPacket.Type.REVERT_BACK), player);
        helper.assertTrue(FactionPlayerHandler.getOpt(player).orElseThrow().getCurrentFaction() == VReference.VAMPIRE_FACTION,
                "legacy context-free packet cannot leave a faction");
        helper.succeed();
    }
}
