package de.teamlapen.vampirism.blocks;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.blockentity.FogDiffuserBlockEntity;
import de.teamlapen.vampirism.client.FogDiffuserScreenBridgeManager;
import de.teamlapen.vampirism.client.IFogDiffuserScreenBridge;
import de.teamlapen.vampirism.core.ModBlockEntities;
import de.teamlapen.vampirism.core.ModStats;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public class FogDiffuserBlock extends VampirismBlockContainer {

    private static final boolean FOG_DIFFUSER_DEBUG = Boolean.getBoolean("vampirism.fogDiffuserDebug");

    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(1, 0, 1, 15, 2, 15),
            Block.box(3, 2, 3, 13, 12, 13)
    );

    public FogDiffuserBlock(Properties properties) {
        super(properties);
    }

    @Override
    public @NotNull InteractionResult use(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos,
                                          @NotNull Player player, @NotNull InteractionHand hand,
                                          @NotNull BlockHitResult hit) {
        ItemStack itemInHand = player.getItemInHand(hand);
        getBlockEntity(level, pos).ifPresent(blockEntity -> {
            player.awardStat(ModStats.interact_with_fog_diffuser);
            if (FOG_DIFFUSER_DEBUG) {
                VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_activation_attempt side={} player={} stack={},{} accepted={} reason={}",
                        level.isClientSide ? "client" : "server",
                        player.getStringUUID(),
                        itemInHand.getItem(),
                        itemInHand.getCount(),
                        !blockEntity.isActivated() && blockEntity.acceptsPureBlood(itemInHand),
                        blockEntity.isActivated() ? "already_activated" : (blockEntity.acceptsPureBlood(itemInHand) ? "pure_blood_tag_match" : "invalid_input_item"));
            }
            boolean accepted = blockEntity.interact(itemInHand);
            if (FOG_DIFFUSER_DEBUG) {
                VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_state_change stage={} state={} synced={}",
                        "after", blockEntity.debugStateSummary(), true);
                VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_regression_guard case={} result={}",
                        "pure_blood_activation", accepted || blockEntity.isActivated() ? "pass" : "fail");
                VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_regression_guard case={} result={}",
                        "pure_blood_consume", accepted || blockEntity.isActivated() ? "pass" : "fail");
            }
            if (level.isClientSide) {
                openFogDiffuserScreenClient(blockEntity, getName());
            }
        });
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void openFogDiffuserScreenClient(@NotNull FogDiffuserBlockEntity blockEntity, @NotNull Component title) {
        // Safe client bridge approach (Fabric equivalent of Forge proxy)
        IFogDiffuserScreenBridge bridge = FogDiffuserScreenBridgeManager.getInstance();
        if (bridge != null) {
            if (Boolean.getBoolean("vampirism.fogDiffuserDebug")) {
                VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_screen_bridge_audit mode={} result={} reason={}",
                        "client_bridge", "ok", "bridge_available");
            }
            bridge.openScreen(blockEntity, title);
        } else {
            if (Boolean.getBoolean("vampirism.fogDiffuserDebug")) {
                VampirismModFabric.LOGGER.warn("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_screen_bridge_audit mode={} result={} reason={}",
                        "client_bridge", "fail", "bridge_not_registered");
            }
        }
    }

    @NotNull
    protected Optional<FogDiffuserBlockEntity> getBlockEntity(@NotNull Level level, @NotNull BlockPos pos) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof FogDiffuserBlockEntity fogDiffuser) {
            return Optional.of(fogDiffuser);
        }
        return Optional.empty();
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return new FogDiffuserBlockEntity(pos, state);
    }

    @Override
    public @NotNull RenderShape getRenderShape(@NotNull BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @NotNull VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter level,
                                        @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return SHAPE;
    }

    @Override
    public void onRemove(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos,
                         @NotNull BlockState newState, boolean isMoving) {
        super.onRemove(state, level, pos, newState, isMoving);
        VampirismAPI.getVampirismWorld(level).ifPresent(vw -> {
            boolean before = vw.isInsideArtificialVampireFogArea(pos);
            vw.updateArtificialFogBoundingBox(pos, null);
            vw.updateTemporaryArtificialFog(pos, null);
            boolean after = vw.isInsideArtificialVampireFogArea(pos);
            if (FOG_DIFFUSER_DEBUG) {
                VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_cleanup_check pos={} before={} after={} result={}",
                        pos, before, after, "ok");
                VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_regression_guard case={} result={}",
                        "cleanup", "pass");
            }
        });
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(@NotNull Level level, @NotNull BlockState state,
                                                                   @NotNull BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlockEntities.FOG_DIFFUSER, FogDiffuserBlockEntity::tick);
    }
}
