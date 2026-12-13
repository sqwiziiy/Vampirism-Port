package de.teamlapen.vampirism.mixin.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Phase 50W: Safety guard against null entity renderers in EntityRenderDispatcher#shouldRender.
 *
 * Normally every EntityType must have a registered EntityRenderer. If one is missing,
 * EntityRenderDispatcher returns null and vanilla's shouldRender hard-crashes with NPE
 * before the entity name can be logged. This mixin:
 *   1. Detects when a renderer is null.
 *   2. Logs the offending entity type to stderr so it can be identified and fixed.
 *   3. Returns false (don't render) to silently skip the entity and avoid the crash.
 *
 * Target: method_3950 = shouldRender(E, Frustum, double, double, double)
 *         in net.minecraft.class_898 (EntityRenderDispatcher)
 */
@Environment(EnvType.CLIENT)
@Mixin(EntityRenderDispatcher.class)
public class EntityRenderDispatcherNPEMixin {

    @Inject(method = "method_3950", at = @At("HEAD"), cancellable = true, remap = false)
    private <E extends Entity> void vampirism$preventNullRendererCrash(
            E entity,
            Frustum frustum,
            double x, double y, double z,
            CallbackInfoReturnable<Boolean> cir) {
        if (((EntityRenderDispatcher) (Object) this).getRenderer(entity) == null) {
            System.err.println("[VAMPIRISM PORT] CRITICAL: Null renderer for entity type: "
                    + entity.getType().toShortString()
                    + " — skipping render to prevent NPE crash.");
            cir.setReturnValue(false);
        }
    }
}
