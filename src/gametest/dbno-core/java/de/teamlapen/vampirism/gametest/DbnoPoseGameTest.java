package de.teamlapen.vampirism.gametest;

import com.mojang.authlib.GameProfile;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.core.ModAttributes;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** Check the conflicting vanilla writer between DBNO ticks, not just the end-of-tick pose. */
public final class DbnoPoseGameTest {
    private static final class PoseProbe extends ServerPlayer {
        PoseProbe(ServerLevel level) {
            super(level.getServer(), level, new GameProfile(UUID.randomUUID(), "dbno-pose"));
        }
        void vanillaPoseTick() { super.updatePlayerPose(); }
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 80)
    public void sleepingGeometrySurvivesPoseSelectionUntilRevival(GameTestHelper h) {
        var world = h.getLevel();
        var players = world.getServer().getPlayerList();
        PoseProbe player = new PoseProbe(world);
        players.placeNewPlayer(new Connection(PacketFlow.SERVERBOUND), player);
        try {
            player.setGameMode(GameType.SURVIVAL);
            h.assertTrue(FactionPlayerHandler.getOpt(player).orElseThrow()
                    .setFactionAndLevel(VReference.VAMPIRE_FACTION, 1), "vampire fixture");
            var vampire = (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(player);
            player.getAttribute(ModAttributes.DBNO_DURATION).setBaseValue(1);
            BlockPos floor = new BlockPos(1, 1, 1);
            h.setBlock(floor, Blocks.STONE_SLAB); // bottom half
            h.setBlock(floor.above(), Blocks.AIR);
            h.setBlock(floor.above(2), Blocks.AIR);
            BlockPos slab = h.absolutePos(floor);
            player.setPos(slab.getX() + 0.5, slab.getY() + 0.5, slab.getZ() + 0.5);
            player.setOnGround(true);

            // Non-DBNO control: a bare SLEEPING pose (no sleeping position) must still clear.
            player.setPose(Pose.SLEEPING);
            player.vanillaPoseTick();
            h.assertTrue(player.getPose() == Pose.STANDING, "open headroom: vanilla baseline stands");
            h.assertTrue(vampire.onDeadlyHit(world.damageSources().magic()), "DBNO entry expected");
            int timer = vampire.getDbnoTimer();
            for (int step = 0; step < 2; step++) {
                if (step == 1) {
                    player.setPos(player.getX(), player.getY() + 0.25, player.getZ());
                    player.setOnGround(false);
                    player.setDeltaMovement(0, -0.15, 0);
                }
                Vec3 pos = player.position(), motion = player.getDeltaMovement();
                player.getEntityData().packDirty(); // discard entry snapshot, observe pose selector only
                player.vanillaPoseTick();
                h.assertTrue(player.getPose() == Pose.SLEEPING && !player.isSleeping()
                                && player.getBbHeight() == player.getDimensions(Pose.SLEEPING).height
                                && player.getEyeHeight() == player.getEyeHeight(Pose.SLEEPING),
                        "confirmed DBNO geometry must not expand during vanilla pose selection");
                h.assertTrue(player.getEntityData().packDirty() == null,
                        "pose selection must not enqueue a contradictory metadata update");
                h.assertTrue(pos.equals(player.position()) && motion.equals(player.getDeltaMovement())
                                && timer == vampire.getDbnoTimer(),
                        "fix must neither move the player nor change vertical motion or readiness");
            }
            vampire.onServerTick(); // duration one: reaches ready state without ending DBNO
            h.assertTrue(vampire.getDbnoTimer() == 0, "awaiting revive");
            player.vanillaPoseTick();
            h.assertTrue(player.getPose() == Pose.SLEEPING, "ready is still downed");
            vampire.tryResurrect();
            player.vanillaPoseTick();
            h.assertTrue(!vampire.isDBNO() && player.getPose() == Pose.STANDING
                            && player.getEyeHeight() == player.getEyeHeight(Pose.STANDING),
                    "revival restores ordinary pose selection and eye height");
        } finally {
            players.remove(player);
        }
        h.succeed();
    }
}
