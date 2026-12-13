package de.teamlapen.vampirism.mixin.client;

import de.teamlapen.vampirism.blocks.CoffinBlock;
import de.teamlapen.vampirism.client.renderer.CoffinCameraAlignment;
import de.teamlapen.vampirism.client.renderer.CoffinPlayerRenderOffset;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin(Camera.class)
public abstract class CameraCoffinSleepMixin {

    @Shadow
    private float eyeHeight;

    @Shadow
    private float eyeHeightOld;

    @Shadow
    public abstract Vec3 getPosition();

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Inject(
            method = "setup(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/world/entity/Entity;ZZF)V",
            at = @At("TAIL")
    )
    private void vampirism$alignVerticalCoffinCamera(
            BlockGetter level,
            Entity cameraEntity,
            boolean detached,
            boolean mirrored,
            float partialTick,
            CallbackInfo ci
    ) {
        if (!(cameraEntity instanceof Player player)) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        boolean localPlayer = minecraft.player == player && minecraft.getCameraEntity() == player;
        boolean firstPerson = !detached && minecraft.options.getCameraType().isFirstPerson();
        BlockPos sleepingPos = player.getSleepingPos().orElse(null);
        Direction facing = sleepingPos == null ? null : vampirism$getVerticalCoffinFacing(level, sleepingPos);
        boolean validPair = facing != null;
        boolean verticalCoffin = sleepingPos != null
                && level.getBlockState(sleepingPos).getBlock() instanceof CoffinBlock
                && level.getBlockState(sleepingPos).getValue(CoffinBlock.VERTICAL);

        CoffinCameraAlignment.Context context = new CoffinCameraAlignment.Context(
                localPlayer,
                firstPerson,
                player.isSleeping(),
                player.getPose() == Pose.STANDING,
                player.isSpectator(),
                sleepingPos != null,
                validPair,
                verticalCoffin,
                facing == null ? null : facing.getName()
        );

        // Camera.setup interpolates these same values before its vanilla sleeping +0.3 move.
        double interpolatedEyeHeight = Mth.lerp(partialTick, eyeHeightOld, eyeHeight);
        double modelLocalYOffset = 0.0;
        if (facing != null) {
            modelLocalYOffset = CoffinPlayerRenderOffset.forSleepingPlayer(
                    true, true, false, true, true, true, facing.getName()).y();
        }
        var correction = CoffinCameraAlignment.yCorrection(context, interpolatedEyeHeight, modelLocalYOffset);
        if (correction.isEmpty()) {
            return;
        }

        // Camera.setup starts from the interpolated entity eye each frame, so this is
        // a replacement relative to vanilla's current result, never an accumulated offset.
        Vec3 cameraPosition = getPosition();
        setPosition(cameraPosition.add(0.0, correction.getAsDouble(), 0.0));
    }

    @Unique
    private static Direction vampirism$getVerticalCoffinFacing(BlockGetter level, BlockPos sleepingPos) {
        BlockState sleepingState = level.getBlockState(sleepingPos);
        if (!(sleepingState.getBlock() instanceof CoffinBlock coffinBlock)
                || !sleepingState.getValue(CoffinBlock.VERTICAL)) {
            return null;
        }

        BlockPos headPos = sleepingState.getValue(CoffinBlock.PART) == CoffinBlock.CoffinPart.HEAD
                ? sleepingPos
                : sleepingPos.above();
        BlockPos footPos = headPos.below();
        BlockState headState = level.getBlockState(headPos);
        BlockState footState = level.getBlockState(footPos);
        if (headState.getBlock() != coffinBlock || footState.getBlock() != coffinBlock
                || headState.getValue(CoffinBlock.PART) != CoffinBlock.CoffinPart.HEAD
                || footState.getValue(CoffinBlock.PART) != CoffinBlock.CoffinPart.FOOT
                || !headState.getValue(CoffinBlock.VERTICAL)
                || !footState.getValue(CoffinBlock.VERTICAL)) {
            return null;
        }

        Direction facing = headState.getValue(BlockStateProperties.HORIZONTAL_FACING);
        if (footState.getValue(BlockStateProperties.HORIZONTAL_FACING) != facing) {
            return null;
        }
        return facing.getAxis().isHorizontal() ? facing : null;
    }
}
