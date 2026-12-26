package de.teamlapen.vampirism.gametest;

import com.mojang.authlib.GameProfile;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.blocks.CoffinBlock;
import de.teamlapen.vampirism.blocks.CoffinSleepPlacement;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.items.TentItem;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** Use actual registered coffin states, vanilla player travel and sleep lifecycle. */
public final class CoffinSleepTravelGameTest {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 80)
    public void occupiedCoffinIgnoresOrdinaryTravelButWakeRestoresPhysics(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var players = level.getServer().getPlayerList();
        var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "coffin-motion"));
        players.placeNewPlayer(new Connection(PacketFlow.SERVERBOUND), player);
        try {
            player.setGameMode(GameType.SURVIVAL);
            h.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(player).setFactionAndLevel(VReference.VAMPIRE_FACTION, 1),
                    "registered survival vampire fixture");
            BlockPos foot = h.absolutePos(new BlockPos(4, 2, 4));
            for (boolean upright : new boolean[]{false, true}) {
                for (Direction facing : Direction.Plane.HORIZONTAL) {
                    BlockPos head = upright ? foot.above() : foot.relative(facing);
                    level.setBlock(foot.below(), Blocks.STONE.defaultBlockState(), 3);
                    if (!upright) level.setBlock(head.below(), Blocks.STONE.defaultBlockState(), 3);
                    BlockState footState = ModBlocks.COFFIN_BLACK.defaultBlockState()
                            .setValue(CoffinBlock.PART, CoffinBlock.CoffinPart.FOOT)
                            .setValue(CoffinBlock.VERTICAL, upright)
                            .setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
                    level.setBlock(foot, footState, 3);
                    level.setBlock(head, footState.setValue(CoffinBlock.PART, CoffinBlock.CoffinPart.HEAD), 3);
                    CoffinSleepPlacement placement = CoffinSleepPlacement.atHead(head, upright, facing);
                    h.assertTrue(placement != null, "coffin anchor must exist");
                    // Simulate entry from a higher adjacent block. startSleeping is
                    // the successful interaction's real vanilla/Fabric transition;
                    // eligibility/day/path checks are covered elsewhere, not here.
                    player.setPos(foot.getX() + 1.5, placement.y() + 1.0, foot.getZ() + 0.5);
                    player.startSleeping(upright ? foot : head);
                    CoffinBlock.setCoffinSleepPosition(player, head, level.getBlockState(head));
                    h.assertTrue(player.isSleeping() && CoffinSleepPlacement.occupiedFor(player) != null,
                            "Fabric must confirm both occupied closed halves after sleep entry");
                    Vec3 anchor = player.position();
                    Pose acceptedPose = player.getPose();
                    AABB box = player.getBoundingBox();
                    player.setNoGravity(false);
                    player.setDeltaMovement(0.1, -0.5, -0.1);
                    player.fallDistance = 7.5F;
                    for (int tick = 0; tick < 32; tick++) {
                        player.travel(Vec3.ZERO);
                        h.assertTrue(anchor.equals(player.position()) && box.equals(player.getBoundingBox())
                                        && player.getDeltaMovement().equals(Vec3.ZERO) && player.fallDistance == 0
                                        && player.getPose() == acceptedPose && !player.isNoGravity() && player.isSleeping(),
                                "valid coffin sleep must not descend or accumulate fall state: upright=" + upright
                                        + " facing=" + facing + " tick=" + tick);
                    }
                    float health = player.getHealth();
                    player.setHealth(0);
                    h.assertTrue(!player.isAlive(), "dead-sleeper negative control");
                    assertUnchangedWhenUnconfirmed(h, player, "dead sleeper");
                    player.setHealth(health);
                    h.assertTrue(CoffinSleepPlacement.occupiedFor(player) != null,
                            "live occupied coffin still valid after negative-control health restore");
                    BlockState closed = level.getBlockState(head);
                    level.setBlock(head, closed.setValue(CoffinBlock.CLOSED, false), 2);
                    assertUnchangedWhenUnconfirmed(h, player, "one open half");
                    level.setBlock(head, closed, 2);
                    h.assertTrue(CoffinSleepPlacement.occupiedFor(player) != null, "restored matched closed halves");

                    // Ordinary sleeping state outside the correction radius is not
                    // pinned back or granted immunity to travel.
                    player.setPos(anchor.x + 5.0, anchor.y + 3.0, anchor.z);
                    assertUnchangedWhenUnconfirmed(h, player, "distant/teleported sleeper");
                    player.setPos(anchor);
                    // Real wake path must clear the guard; its previous placement
                    // and respawn behavior remain the established coffin rules.
                    player.stopSleeping();
                    h.assertTrue(!player.isSleeping(), "coffin wake clears sleeping position");
                    assertUnchangedWhenUnconfirmed(h, player, "awake after coffin wake");
                    level.removeBlock(head, false);
                    level.removeBlock(foot, false);
                }
            }

            // A sleeping enum without a real bed position is DBNO-like, not an
            // occupied coffin. Actual ordinary movement remains available to physics.
            player.clearSleepingPos();
            player.setPose(Pose.SLEEPING);
            player.setPos(foot.getX() + 0.5, foot.getY() + 5.0, foot.getZ() + 0.5);
            player.setOnGround(false);
            assertUnchangedWhenUnconfirmed(h, player, "pose-only/DBNO");
            double y = player.getY();
            player.travel(Vec3.ZERO);
            h.assertTrue(player.getY() < y, "ordinary fall must still move outside confirmed coffin sleep");

            BlockPos bed = foot;
            BlockState bedFoot = Blocks.RED_BED.defaultBlockState()
                    .setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.FOOT)
                    .setValue(BedBlock.OCCUPIED, true);
            level.setBlock(bed, bedFoot, 3);
            level.setBlock(bed.north(), bedFoot.setValue(BedBlock.PART, BedPart.HEAD), 3);
            h.assertTrue(level.getBlockState(bed).is(Blocks.RED_BED), "real ordinary bed negative control");
            player.setSleepingPos(bed);
            player.setPos(bed.getX() + 0.5, bed.getY() + 0.7, bed.getZ() + 0.5);
            assertUnchangedWhenUnconfirmed(h, player, "ordinary bed");
            player.clearSleepingPos();
            level.removeBlock(bed.north(), false);
            level.removeBlock(bed, false);

            BlockPos tent = foot.offset(7, 0, 0);
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    level.setBlock(tent.offset(dx, -1, dz), Blocks.STONE.defaultBlockState(), 3);
                }
            }
            h.assertTrue(TentItem.placeAt(level, tent, Direction.NORTH, true, false), "real tent negative control");
            player.setSleepingPos(tent);
            player.setPos(tent.getX() + 0.5, tent.getY() + 0.5, tent.getZ() + 0.5);
            assertUnchangedWhenUnconfirmed(h, player, "hunter tent");
            player.clearSleepingPos();

            // Broken/unconfirmed pair: same real metadata and nearby position are
            // insufficient without both matching closed and occupied halves.
            BlockState invalid = ModBlocks.COFFIN_BLACK.defaultBlockState()
                    .setValue(CoffinBlock.CLOSED, true).setValue(BedBlock.OCCUPIED, true);
            level.setBlock(foot, invalid, 2);
            player.setSleepingPos(foot);
            player.setPos(foot.getX() + 0.5, foot.getY() + 0.2, foot.getZ() + 0.5);
            assertUnchangedWhenUnconfirmed(h, player, "missing half");
            player.clearSleepingPos();
        } finally {
            players.remove(player);
        }
        h.succeed();
    }

    private static void assertUnchangedWhenUnconfirmed(GameTestHelper h, ServerPlayer player, String context) {
        Vec3 velocity = new Vec3(0, -0.2, 0);
        player.setDeltaMovement(velocity);
        player.fallDistance = 1.25F;
        Vec3 position = player.position();
        h.assertTrue(!CoffinSleepPlacement.suspendOrdinaryTravel(player)
                        && player.getDeltaMovement().equals(velocity) && player.fallDistance == 1.25F
                        && player.position().equals(position),
                "ordinary physics state must be untouched when the coffin is unconfirmed: " + context);
    }
}
