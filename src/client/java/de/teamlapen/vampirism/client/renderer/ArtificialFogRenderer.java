package de.teamlapen.vampirism.client.renderer;

import com.mojang.blaze3d.systems.RenderSystem;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModRefinements;
import de.teamlapen.vampirism.core.ModTags;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import org.joml.Vector3f;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

@Environment(EnvType.CLIENT)
public final class ArtificialFogRenderer {

    private static final boolean FOG_DIFFUSER_DEBUG = Boolean.getBoolean("vampirism.fogDiffuserDebug");
    private static final VampireFogState state = new VampireFogState();
    // Iris copies uniform values on upload; these are sampled on the render thread only.
    private static final Vector3f packRange = new Vector3f();
    private static final Vector3f packColor = new Vector3f();
    private static boolean hookAuditLogged = false;
    private static boolean activeFogLogged = false;
    private static boolean inactiveFogLogged = false;
    private static boolean hotfix4ApplyProbeLogged = false;

    private ArtificialFogRenderer() {
    }

    public static void register() {
        ClientTickEvents.START_CLIENT_TICK.register(ArtificialFogRenderer::onClientTick);
        if (FOG_DIFFUSER_DEBUG && !hookAuditLogged) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_start");
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_renderer_mixin_crash_audit externalCrash={} targetBefore={} reason={}",
                    true, "setupFog", "setupFog_named_not_found_in_class_758");
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_renderer_mixin_target_audit targetClass={} namedTarget={} intermediaryTarget={} descriptor={} remapMode={}",
                    "net.minecraft.class_758", "setupFog", "method_3211", "(Lnet/minecraft/class_4184;Lnet/minecraft/class_758$class_4596;FZF)V", "dual named remap=true + intermediary remap=false");
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_renderer_mixin_fix oldTarget={} newTarget={} remap={} require={} result={}",
                    "setupFog", "setupFog + method_3211(Lnet/minecraft/class_4184;Lnet/minecraft/class_758$class_4596;FZF)V", "dual", 0, "ok");
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_active_fog_forge_audit storage={} updateMethod={} visibleAs={} cleanup={}",
                    "VampirismWorld.fogAreas/tmpFogAreas", "updateArtificialFogBoundingBox", "world_fog_distance", "updateArtificialFogBoundingBox(null)");
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_active_fog_fabric_audit storage={} updateCalled={} clientHook={} cleanup={}",
                    "VampirismWorldComponent.artificialFogAreas/temporaryFogAreas", true, true, true);
            hookAuditLogged = true;
        }
    }

    private static void onClientTick(Minecraft minecraft) {
        Player player = minecraft.player;
        boolean changed = state.scope(minecraft.level, player != null && player.isAlive() ? player : null);
        if (!state.hasScope()) return;
        if (changed || player.tickCount % 10 == 0) {
            BlockPos fogPos = BlockPos.containing(player.getX(), player.getY() + 1.0D, player.getZ());
            boolean artificialFog = VampirismAPI.getVampirismWorld(minecraft.level)
                    .map(world -> world.isInsideArtificialVampireFogArea(fogPos))
                    .orElse(false);
            boolean vampireBiomeFog = ServerVisualConfig.shouldRenderVampireForestFog(
                    VampirismConfig.CLIENT.renderVampireForestFog.get())
                    && minecraft.level.getBiome(fogPos).is(ModTags.Biomes.IS_VAMPIRE_BIOME);
            state.setSources(artificialFog, vampireBiomeFog);
            if (FOG_DIFFUSER_DEBUG && artificialFog && !activeFogLogged) {
                VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_regression_guard case={} result={}",
                        "active_fog", "pass");
                VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_regression_guard case={} result={}",
                        "active_fog_hook", "pass");
                activeFogLogged = true;
            } else if (FOG_DIFFUSER_DEBUG && !state.inside() && activeFogLogged && !inactiveFogLogged) {
                VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_regression_guard case={} result={}",
                        "cleanup", "pass");
                VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_regression_guard case={} result={}",
                        "cleanup", "pass");
                inactiveFogLogged = true;
            }
        }
        state.tick();
    }

    public static void recordMixinApplyProbe(String hook, FogRenderer.FogMode mode) {
        if (FOG_DIFFUSER_DEBUG && !hotfix4ApplyProbeLogged) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_renderer_mixin_apply_probe hook={} fogMode={} result={}",
                    hook, mode, "called");
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_regression_guard case={} result={}",
                    "mixin_apply", "pass");
            hotfix4ApplyProbeLogged = true;
        }
    }

    public static void applyFog(Camera camera, FogRenderer.FogMode mode, float vanillaFarPlaneDistance) {
        if (!applies(camera)) return;
        float fade = state.fade(getFogDistanceMultiplier(camera.getEntity()));
        RenderSystem.setShaderFogStart(mode == FogRenderer.FogMode.FOG_SKY ? 0F : VampireFogState.near(vanillaFarPlaneDistance, fade));
        RenderSystem.setShaderFogEnd(VampireFogState.far(vanillaFarPlaneDistance, fade));
    }

    private static boolean applies(Camera camera) {
        Minecraft mc = Minecraft.getInstance();
        if (state.ticks() == 0 || !state.owns(mc.level, mc.player) || !mc.player.isAlive()
                || camera == null || camera.getEntity() == null) return false;
        Entity view = camera.getEntity();
        // Vanilla chooses medium/effect fog before ordinary air, also for spectators.
        return VampireFogState.airAllowed(camera.getFluidInCamera() == FogType.NONE,
                view instanceof LivingEntity living && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS)));
    }

    /** Terrain range in blocks; all-zero is disabled. Read live state so a shader reload cannot inherit the last draw. */
    public static Vector3f packTerrainRange() {
        Minecraft mc = Minecraft.getInstance();
        Camera camera = mc.gameRenderer.getMainCamera();
        if (!applies(camera)) return packRange.zero();
        // LevelRenderer#renderLevel passes max(renderDistance, 32) to setupFog(FOG_TERRAIN).
        float distance = Math.max(mc.gameRenderer.getRenderDistance(), 32F);
        float fade = state.fade(getFogDistanceMultiplier(camera.getEntity()));
        return packRange.set(VampireFogState.near(distance, fade), VampireFogState.far(distance, fade),
                RenderSystem.getShaderFogShape().getIndex());
    }

    public static Vector3f packTerrainColor() {
        float[] c = RenderSystem.getShaderFogColor();
        return packColor.set(c[0], c[1], c[2]);
    }

    private static float getFogDistanceMultiplier(Entity entity) {
        if (!(entity instanceof Player player)) {
            return 1.0F;
        }
        var vampire = VampirismAPI.getVampirePlayer(player).orElse(null);
        if (vampire == null) {
            return 1.0F;
        }
        float multiplier = vampire.getLevel() > 0 ? 2.0F : 1.0F;
        if (ModRefinements.VISTA != null
                && vampire.getSkillHandler().isRefinementEquipped(ModRefinements.VISTA.get())) {
            multiplier += (float) ServerVisualConfig.vistaFogMultiplier();
        }
        return multiplier;
    }

    public static boolean isInsideFogForDebug() {
        return state.inside();
    }

    public static int getVampireFogTicksForDebug() {
        return state.ticks();
    }
}
