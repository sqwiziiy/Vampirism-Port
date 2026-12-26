package de.teamlapen.vampirism.client.renderer;

import de.teamlapen.vampirism.blocks.CoffinSleepPlacement;
import de.teamlapen.vampirism.blocks.CoffinSleepPlacement.Half;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class LocalCoffinSleepAlignmentTest {
    private static final BlockPos HEAD = new BlockPos(-27, 73, 16);
    private static final Object WHITE = new Object();
    private static final Object RED = new Object();

    @Test
    void eitherSyncedHalfResolvesToTheSameHorizontalSleepingHeadForAllFacings() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            BlockPos foot = HEAD.relative(facing.getOpposite());
            Map<BlockPos, Half> pair = pair(false, facing);
            CoffinSleepPlacement headPlacement = CoffinSleepPlacement.resolveOccupiedPair(HEAD, pair::get);
            assertNotNull(headPlacement);
            assertEquals(headPlacement, CoffinSleepPlacement.resolveOccupiedPair(foot, pair::get));
            assertEquals(Pose.SLEEPING, headPlacement.pose());
            assertEquals(HEAD, headPlacement.head());
            assertTrue(headPlacement.positionMatches(-26.5, 73.2, 16.5));
            assertFalse(headPlacement.positionMatches(-26.5, 73.6875, 16.5)); // on top of lid
        }
    }

    @Test
    void eitherSyncedHalfResolvesToTheSameVerticalStandingHeadForAllFacings() {
        Map<Direction, double[]> expected = Map.of(
                Direction.NORTH, new double[]{-26.5, 16.3, 0},
                Direction.EAST, new double[]{-26.3, 16.5, 90},
                Direction.SOUTH, new double[]{-26.5, 16.7, 180},
                Direction.WEST, new double[]{-26.7, 16.5, 270});
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            Map<BlockPos, Half> pair = pair(true, facing);
            CoffinSleepPlacement placement = CoffinSleepPlacement.resolveOccupiedPair(HEAD.below(), pair::get);
            assertNotNull(placement);
            assertEquals(placement, CoffinSleepPlacement.resolveOccupiedPair(HEAD, pair::get));
            assertEquals(Pose.STANDING, placement.pose());
            assertEquals(HEAD, placement.head());
            double[] anchor = expected.get(facing);
            assertEquals(anchor[0], placement.x(), 1e-9);
            assertEquals(72.95, placement.y(), 1e-9);
            assertEquals(anchor[1], placement.z(), 1e-9);
            assertEquals(anchor[2], placement.bodyYaw(), 1e-9);
            AABB box = placement.verticalBounds();
            assertEquals(73.15, box.minY, 1e-9);
            assertEquals(74.3, box.maxY, 1e-9);
            assertEquals(0.4, box.getXsize(), 1e-9);
        }
    }

    @Test
    void horizontalBoxIsRebuiltFromSleepingDimensionsWithoutProgressiveDeflation() {
        CoffinSleepPlacement placement = CoffinSleepPlacement.resolveOccupiedPair(
                HEAD, pair(false, Direction.NORTH)::get);
        assertNotNull(placement);
        EntityDimensions sleeping = EntityDimensions.fixed(0.2F, 0.2F);
        AABB expected = sleeping.makeBoundingBox(placement.x(), placement.y(), placement.z()).deflate(0.3);
        AABB box = sleeping.makeBoundingBox(placement.x(), placement.y() + 0.6875, placement.z());
        for (int tick = 0; tick < 40; tick++) {
            box = placement.horizontalBounds(sleeping);
            assertEquals(expected, box);
        }
    }

    @Test
    void staleMetadataAfterWakeOrBreakingOrUnloadingEitherHalfDoesNotReanchor() {
        for (boolean upright : new boolean[]{true, false}) {
            BlockPos foot = upright ? HEAD.below() : HEAD.south();
            Map<BlockPos, Half> pair = pair(upright, Direction.NORTH);
            for (BlockPos half : new BlockPos[]{HEAD, foot}) {
                Half valid = pair.get(half);
                pair.put(half, new Half(WHITE, valid.head(), upright, Direction.NORTH, false, true));
                assertNull(CoffinSleepPlacement.resolveOccupiedPair(HEAD, pair::get));
                assertNull(CoffinSleepPlacement.resolveOccupiedPair(foot, pair::get));
                pair.put(half, new Half(WHITE, valid.head(), upright, Direction.NORTH, true, false));
                assertNull(CoffinSleepPlacement.resolveOccupiedPair(HEAD, pair::get));
                pair.remove(half); // missing, unloaded or changed into a non-coffin block
                assertNull(CoffinSleepPlacement.resolveOccupiedPair(foot, pair::get));
                assertNull(CoffinSleepPlacement.resolveOccupiedPair(HEAD, pair::get));
                pair.put(half, valid);
            }
        }
        assertNull(CoffinSleepPlacement.resolveOccupiedPair(HEAD, pos -> null));
    }

    @Test
    void invalidPairColorDirectionTypeOrDuplicateHalfDoesNotReanchor() {
        Map<BlockPos, Half> pair = pair(false, Direction.NORTH);
        BlockPos foot = HEAD.south();
        pair.put(foot, new Half(RED, false, false, Direction.NORTH, true, true));
        assertNull(CoffinSleepPlacement.resolveOccupiedPair(HEAD, pair::get));
        pair.put(foot, new Half(WHITE, false, false, Direction.SOUTH, true, true));
        assertNull(CoffinSleepPlacement.resolveOccupiedPair(HEAD, pair::get));
        pair.put(foot, new Half(WHITE, false, true, Direction.NORTH, true, true));
        assertNull(CoffinSleepPlacement.resolveOccupiedPair(HEAD, pair::get));
        pair.put(foot, new Half(WHITE, true, false, Direction.NORTH, true, true));
        assertNull(CoffinSleepPlacement.resolveOccupiedPair(HEAD, pair::get));
        pair.put(HEAD, new Half(WHITE, true, false, Direction.UP, true, true));
        assertNull(CoffinSleepPlacement.resolveOccupiedPair(HEAD, pair::get));
    }

    @Test
    void ordinaryPredictionDriftCanReanchorButDistantOrInvalidPositionsCannot() {
        CoffinSleepPlacement placement = CoffinSleepPlacement.resolveOccupiedPair(
                HEAD, pair(false, Direction.NORTH)::get);
        assertNotNull(placement);
        assertTrue(placement.withinLocalCorrectionRange(placement.x(), placement.y() + 2.0, placement.z()));
        assertFalse(placement.withinLocalCorrectionRange(placement.x() + 4.01, placement.y(), placement.z()));
        assertFalse(placement.withinLocalCorrectionRange(Double.NaN, placement.y(), placement.z()));
    }

    private static Map<BlockPos, Half> pair(boolean vertical, Direction facing) {
        Map<BlockPos, Half> blocks = new HashMap<>();
        blocks.put(HEAD, new Half(WHITE, true, vertical, facing, true, true));
        blocks.put(vertical ? HEAD.below() : HEAD.relative(facing.getOpposite()),
                new Half(WHITE, false, vertical, facing, true, true));
        return blocks;
    }
}
