package de.teamlapen.vampirism.mixin.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.LinkedHashMap;

/**
 * Phase 51C: Mixin-safe fallback for the empty playerRenderers map.
 *
 * Root cause: one of the PlayerRenderer mixins (disabled in Phase 51A) broke
 * EntityRenderDispatcher's constructor, leaving playerRenderers as an empty map
 * instead of {"default": PlayerRenderer, "slim": PlayerRenderer}. Using a real
 * PlayerRenderer here causes IllegalArgumentException: No model for layer
 * minecraft:player#main because EntityModelSet hasn't baked layers yet at <init>
 * RETURN time.
 *
 * Fix: inject NoopRenderer stubs for "default" and "slim" so getRenderer(player)
 * never returns null. The player will be invisible but the game will load. Phase 51B
 * will reconstruct the real PlayerRenderer mixins with correct Intermediary targets.
 *
 * 1.20.1 reality check (from javap): playerRenderers is initialized to ImmutableMap.of()
 * in the constructor and is populated later in onResourceManagerReload (method_14491).
 * Constructor-time checks always see an empty map and are false positives.
 */
@Environment(EnvType.CLIENT)
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherRendererCatchMixin {

    @Shadow
    private Map<String, EntityRenderer<? extends Player>> playerRenderers;

    @Shadow
    private Map<EntityType<?>, EntityRenderer<?>> renderers;

    @Shadow
    private ItemRenderer itemRenderer;

    @Shadow
    private BlockRenderDispatcher blockRenderDispatcher;

    @Shadow
    private ItemInHandRenderer itemInHandRenderer;

    @Shadow
    private Font font;

    @Shadow
    private EntityModelSet entityModels;

    /**
     * Fires at the end of EntityRenderDispatcher#onResourceManagerReload.
     * If playerRenderers is still empty after vanilla reload population, fills it with NoopRenderer
     * stubs to prevent NPE downstream.
     */
    @Inject(method = "method_14491", at = @At("RETURN"), remap = false)
    private void vampirism$forcePopulatePlayerRenderers(
            ResourceManager resourceManager,
            CallbackInfo ci) {

        if (this.playerRenderers == null || this.playerRenderers.isEmpty()) {
            System.err.println("[VAMPIRISM PORT] FATAL: playerRenderers is empty after EntityRenderDispatcher#onResourceManagerReload!");
            System.err.println("[VAMPIRISM PORT] Injecting NoopRenderer stubs for 'default' and 'slim'...");

            EntityRendererProvider.Context context = new EntityRendererProvider.Context(
                    (EntityRenderDispatcher) (Object) this,
                    this.itemRenderer,
                    this.blockRenderDispatcher,
                    this.itemInHandRenderer,
                    resourceManager,
                    this.entityModels,
                    this.font
            );

            Map<String, EntityRenderer<? extends Player>> newMap = new LinkedHashMap<>();
            newMap.put("default", new NoopRenderer<>(context));
            newMap.put("slim",    new NoopRenderer<>(context));

            this.playerRenderers = newMap;
            System.err.println("[VAMPIRISM PORT] playerRenderers repopulated with NoopRenderer stubs [default, slim].");
        }

    }

    /**
     * Diagnostic guard: if getRenderer still returns null after the stub injection,
     * throw an informative exception instead of a silent NPE deep in the render pipeline.
     *
     * Target: method_3953 = getRenderer(T) in class_898 (EntityRenderDispatcher)
     */
    @Inject(method = "method_3953", at = @At("RETURN"), remap = false)
    private <T extends Entity> void vampirism$catchNullRenderer(
            T entity, CallbackInfoReturnable<EntityRenderer<? super T>> cir) {
        if (cir.getReturnValue() == null) {
            String name       = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
            String className  = entity.getClass().getName();
            boolean isPlayer  = entity instanceof AbstractClientPlayer;
            String mapState   = this.playerRenderers != null
                    ? this.playerRenderers.keySet().toString()
                    : "NULL_MAP";

            throw new IllegalStateException(
                    "[VAMPIRISM PORT] DIAGNOSTIC: " + name
                    + " | Class: " + className
                    + " | isPlayer: " + isPlayer
                    + " | playerRenderers Keys: " + mapState);
        }
    }

}
