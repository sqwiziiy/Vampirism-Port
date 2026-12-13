package de.teamlapen.vampirism.blocks.mother;

import de.teamlapen.vampirism.blockentity.MotherBlockEntity;
import de.teamlapen.vampirism.blocks.VampirismBlock;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModTags;
import de.teamlapen.vampirism.util.DamageHandler;
import de.teamlapen.vampirism.world.ModDamageSources;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Arrays;
import java.util.Optional;

public class RemainsBlock extends VampirismBlock implements BonemealableBlock, IRemainsBlock {

    private final boolean vulnerable;
    private final boolean vulnerability;

    public RemainsBlock(Properties properties, boolean vulnerable, boolean vulnerability) {
        super(properties);
        this.vulnerable = vulnerable;
        this.vulnerability = vulnerability;
    }

    @Override
    public boolean isMother(BlockState state) {
        return false;
    }

    @Override
    public boolean isVulnerability(BlockState state) {
        return vulnerability;
    }

    @Override
    public boolean isVulnerable(BlockState state) {
        return vulnerable;
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, boolean isClient) {
        return level.getBlockState(pos.below()).isAir();
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        level.setBlockAndUpdate(pos.below(), ModBlocks.CURSED_HANGING_ROOTS.defaultBlockState());
    }

    @Override
    public void attack(BlockState state, Level level, BlockPos pos, Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            getMotherEntity(level, pos).ifPresent(mother -> mother.informAboutAttacker(serverPlayer));
        }
        DamageHandler.hurtModded(player, ModDamageSources::mother, 1);
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        getMotherEntity(level, pos).ifPresent(MotherBlockEntity::onStructureBlockRemoved);
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(100) != 0) {
            return;
        }
        if (MotherTreeStructure.findMother(level, pos).isEmpty()) {
            level.setBlockAndUpdate(pos, ModBlocks.CURSED_EARTH.defaultBlockState());
        }
        if (state.is(ModTags.Blocks.VULNERABLE_REMAINS)
                && Arrays.stream(Direction.values()).allMatch(direction ->
                level.getBlockState(pos.relative(direction)).is(ModTags.Blocks.REMAINS))) {
            level.setBlockAndUpdate(pos, ModBlocks.CURSED_EARTH.defaultBlockState());
        }
    }

    private Optional<MotherBlockEntity> getMotherEntity(LevelAccessor level, BlockPos pos) {
        return MotherTreeStructure.findMother(level, pos).map(pair -> {
            BlockEntity blockEntity = level.getBlockEntity(pair.getLeft());
            return blockEntity instanceof MotherBlockEntity mother ? mother : null;
        });
    }
}
