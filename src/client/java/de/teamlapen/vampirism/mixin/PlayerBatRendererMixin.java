package de.teamlapen.vampirism.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.entity.player.vampire.actions.BatVampireAction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ambient.Bat;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import de.teamlapen.vampirism.core.VampirismComponentKeys;

/**
 * Phase 8D: Third-person bat visual.
 *
 * When a vampire player is in bat mode, cancels normal player rendering
 * and renders a vanilla Bat entity at the player's position instead.
 * Mirrors Forge's RenderHandler.onRenderPlayerPreHigh() (EventPriority.HIGH).
 */
@Environment(EnvType.CLIENT)
@Mixin(PlayerRenderer.class)
public abstract class PlayerBatRendererMixin {

    /** Lazily-created dummy Bat entity reused across frames for rendering. */
    @Unique
    private static @Nullable Bat vampirism$dummyBat = null;

    @Inject(
        method = "method_4215(Lnet/minecraft/class_742;FFLnet/minecraft/class_4587;Lnet/minecraft/class_4597;I)V",
        at = @At("HEAD"),
        cancellable = true,
        remap = false
    )
    private void vampirism$onRenderPlayer(
            AbstractClientPlayer player,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            CallbackInfo ci) {

        IVampirePlayer iVampire = VampirismComponentKeys.VAMPIRE_PLAYER.getNullable(player);
        if (iVampire == null || !BatVampireAction.isBat(iVampire)) {
            return;
        }

        ci.cancel();

        Minecraft mc = Minecraft.getInstance();

        if (vampirism$dummyBat == null) {
            vampirism$dummyBat = EntityType.BAT.create(player.level());
            if (vampirism$dummyBat == null) return;
            vampirism$dummyBat.setResting(false);
        }

        Bat bat = vampirism$dummyBat;

        // Copy rotation state from player so the bat faces the same direction.
        bat.yBodyRotO = player.yBodyRotO;
        bat.yBodyRot = player.yBodyRot;
        bat.tickCount = player.tickCount;
        bat.setXRot(player.getXRot());
        bat.setYRot(player.getYRot());
        bat.yHeadRot = player.yHeadRot;
        bat.yRotO = player.yRotO;
        bat.xRotO = player.xRotO;
        bat.yHeadRotO = player.yHeadRotO;
        bat.setInvisible(player.isInvisible());

        // The PoseStack is already translated to the player's camera-relative position
        // by the outer EntityRenderDispatcher call.  Render the dummy bat at offset (0,0,0)
        // so it appears at exactly the player's location.
        // Use the player's packed light rather than re-querying the bat's position (which
        // is at world origin) to avoid incorrect lighting.
        double d0 = Mth.lerp(partialTick, bat.xOld, bat.getX());
        double d1 = Mth.lerp(partialTick, bat.yOld, bat.getY());
        double d2 = Mth.lerp(partialTick, bat.zOld, bat.getZ());
        float yRot = Mth.lerp(partialTick, bat.yRotO, bat.getYRot());

        mc.getEntityRenderDispatcher().render(bat, d0, d1, d2, yRot, partialTick, poseStack, bufferSource, packedLight);
    }
}
