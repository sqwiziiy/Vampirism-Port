package de.teamlapen.vampirism.blocks;

import java.util.Optional;

/** Pure coordinate policy shared by the coffin respawn adapter and ordinary JVM tests. */
public final class CoffinRespawnPositionPolicy {

    private CoffinRespawnPositionPolicy() {
    }

    public static Optional<Position> resolve(boolean coffin, boolean forced, boolean vertical, boolean head,
                                             int x, int y, int z, Facing facing) {
        if (!coffin || forced) {
            return Optional.empty();
        }

        if (!vertical) {
            return Optional.of(center(x, y, z));
        }

        int footY = y - (head ? 1 : 0);
        int exitX = x - facing.xOffset;
        int exitZ = z - facing.zOffset;
        return Optional.of(center(exitX, footY, exitZ));
    }

    private static Position center(int x, int y, int z) {
        return new Position(x + 0.5, y + 0.5, z + 0.5);
    }

    public enum Facing {
        NORTH(0, -1),
        EAST(1, 0),
        SOUTH(0, 1),
        WEST(-1, 0);

        private final int xOffset;
        private final int zOffset;

        Facing(int xOffset, int zOffset) {
            this.xOffset = xOffset;
            this.zOffset = zOffset;
        }
    }

    public record Position(double x, double y, double z) {
    }
}
