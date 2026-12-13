package de.teamlapen.vampirism.blocks.mother;

import de.teamlapen.vampirism.core.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import org.apache.commons.lang3.tuple.Pair;
import org.apache.commons.lang3.tuple.Triple;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.stream.Stream;

public class MotherTreeStructure {

    // Covers the complete 260-remains + Mother graph and findMother's finite neighbor visits.
    private static final int MAX_TRAVERSED_BLOCKS = 287;
    private static final int MAX_DISTANCE_FROM_ORIGIN = 32;

    public static MotherTreeStructure empty() {
        return new MotherTreeStructure(new LinkedHashSet<>(), new LinkedHashSet<>(), new Set[0]);
    }

    public static MotherTreeStructure getTreeView(Level level, BlockPos start) {
        Builder builder = new Builder(start);
        Queue<Pair<Integer, BlockPos>> queue = new ArrayDeque<>();
        BlockState mother = safeGetBlockState(level, start);
        if (mother.getBlock() instanceof IRemainsBlock remainsBlock && remainsBlock.isMother(mother)) {
            builder.addBlock(start, remainsBlock, mother, 0);
            queue.add(Pair.of(0, start));
        }

        while (!queue.isEmpty() && builder.getBlockCount() < MAX_TRAVERSED_BLOCKS) {
            Pair<Integer, BlockPos> current = queue.poll();
            nextTreeStep(level, current.getRight(), current.getLeft() + 1, queue, builder);
        }
        return builder.build();
    }

    public static Optional<Pair<BlockPos, BlockState>> findMother(LevelAccessor level, BlockPos pos) {
        Set<BlockPos> visited = new HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        queue.add(pos);

        while (!queue.isEmpty() && visited.size() < MAX_TRAVERSED_BLOCKS) {
            BlockPos current = queue.poll();
            if (!visited.add(current) || !isWithinBounds(pos, current) || !isPositionLoaded(level, current)) {
                continue;
            }

            BlockState blockState = safeGetBlockState(level, current);
            if (!(blockState.getBlock() instanceof IRemainsBlock remainsBlock)) {
                continue;
            }
            if (remainsBlock.isMother(blockState) && blockState.is(ModBlocks.MOTHER)) {
                return Optional.of(Pair.of(current, blockState));
            }

            for (Direction direction : Direction.values()) {
                queue.add(current.relative(direction));
            }
        }
        return Optional.empty();
    }

    private static void nextTreeStep(Level level, BlockPos currentPos, int nextDepth, Queue<Pair<Integer, BlockPos>> queue, Builder builder) {
        for (Direction direction : Direction.values()) {
            BlockPos next = currentPos.relative(direction);
            if (builder.contains(next) || !isWithinBounds(builder.origin, next) || !isPositionLoaded(level, next)) {
                continue;
            }
            BlockState state = safeGetBlockState(level, next);
            if (state.getBlock() instanceof IRemainsBlock remainsBlock) {
                builder.addBlock(next, remainsBlock, state, nextDepth);
                if (builder.getBlockCount() < MAX_TRAVERSED_BLOCKS) {
                    queue.add(Pair.of(nextDepth, next));
                }
            }
        }
    }

    private static boolean isPositionLoaded(LevelAccessor level, BlockPos pos) {
        if (level instanceof LevelReader) {
            return ((LevelReader) level).hasChunkAt(pos);
        }
        return true;
    }

    private static boolean isWithinBounds(BlockPos origin, BlockPos pos) {
        return Math.abs(pos.getX() - origin.getX()) <= MAX_DISTANCE_FROM_ORIGIN
                && Math.abs(pos.getY() - origin.getY()) <= MAX_DISTANCE_FROM_ORIGIN
                && Math.abs(pos.getZ() - origin.getZ()) <= MAX_DISTANCE_FROM_ORIGIN;
    }

    private static BlockState safeGetBlockState(LevelAccessor level, BlockPos pos) {
        return level.getBlockState(pos);
    }

    private final Set<BlockPos> allBlocks;
    private final Set<BlockPos> vulnerabilities;
    private final Set<BlockPos>[] hierarchy;
    private int validHierarchy;

    private MotherTreeStructure(Set<BlockPos> allBlocks, Set<BlockPos> vulnerabilities, Set<BlockPos>[] hierarchy) {
        this.allBlocks = allBlocks;
        this.vulnerabilities = vulnerabilities;
        this.hierarchy = hierarchy;
        this.validHierarchy = hierarchy.length - 1;
    }

    public Set<BlockPos> getCachedBlocks() {
        return allBlocks;
    }

    public Stream<Triple<BlockPos, BlockState, IRemainsBlock>> getVerifiedVulnerabilities(Level level) {
        return vulnerabilities.stream()
                .filter(pos -> isPositionLoaded(level, pos))
                .map(pos -> {
                    BlockState state = level.getBlockState(pos);
                    if (state.getBlock() instanceof IRemainsBlock remainsBlock && remainsBlock.isVulnerability(state)) {
                        return Triple.of(pos, state, remainsBlock);
                    }
                    return null;
                })
                .filter(Objects::nonNull);
    }

    public Optional<Set<BlockPos>> popHierarchy() {
        if (validHierarchy > 0) {
            Set<BlockPos> layer = hierarchy[validHierarchy];
            allBlocks.removeAll(layer);
            vulnerabilities.removeAll(layer);
            validHierarchy--;
            return Optional.of(layer);
        }
        return Optional.empty();
    }

    private static final class Builder {
        private final BlockPos origin;
        private final Set<BlockPos> allBlocks = new LinkedHashSet<>();
        private final Set<BlockPos> vulnerabilities = new LinkedHashSet<>();
        private final ArrayList<Set<BlockPos>> hierarchy = new ArrayList<>();

        private Builder(BlockPos origin) {
            this.origin = origin.immutable();
        }

        private void addBlock(BlockPos pos, IRemainsBlock block, BlockState state, int depth) {
            BlockPos immutablePos = pos.immutable();
            allBlocks.add(immutablePos);
            if (block.isVulnerability(state)) {
                vulnerabilities.add(immutablePos);
            }
            while (hierarchy.size() <= depth) {
                hierarchy.add(new LinkedHashSet<>());
            }
            hierarchy.get(depth).add(immutablePos);
        }

        private boolean contains(BlockPos pos) {
            return allBlocks.contains(pos);
        }

        private int getBlockCount() {
            return allBlocks.size();
        }

        @SuppressWarnings("unchecked")
        private MotherTreeStructure build() {
            return new MotherTreeStructure(allBlocks, vulnerabilities, hierarchy.toArray(new Set[0]));
        }
    }
}
