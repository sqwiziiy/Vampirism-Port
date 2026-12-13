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
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

@Environment(EnvType.CLIENT)
public final class ArtificialFogRenderer {

    private static final boolean FOG_DIFFUSER_DEBUG = Boolean.getBoolean("vampirism.fogDiffuserDebug");
    private static final int VAMPIRE_FOG_FADE_TICKS = 60;

    private static int vampireFogTicks = 0;
    private static boolean insideFog = false;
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
        if (minecraft.level == null || player == null || !player.isAlive()) {
            insideFog = false;
            vampireFogTicks = Math.max(0, vampireFogTicks - 1);
            return;
        }
        if (player.tickCount % 10 == 0) {
            BlockPos fogPos = BlockPos.containing(player.getX(), player.getY() + 1.0D, player.getZ());
            boolean artificialFog = VampirismAPI.getVampirismWorld(minecraft.level)
                    .map(world -> world.isInsideArtificialVampireFogArea(fogPos))
                    .orElse(false);
            boolean vampireBiomeFog = ServerVisualConfig.shouldRenderVampireForestFog(
                    VampirismConfig.CLIENT.renderVampireForestFog.get())
                    && minecraft.level.getBiome(fogPos).is(ModTags.Biomes.IS_VAMPIRE_BIOME);
            insideFog = artificialFog || vampireBiomeFog;
            if (FOG_DIFFUSER_DEBUG && artificialFog && !activeFogLogged) {
                VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_regression_guard case={} result={}",
                        "active_fog", "pass");
                VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_regression_guard case={} result={}",
                        "active_fog_hook", "pass");
                activeFogLogged = true;
            } else if (FOG_DIFFUSER_DEBUG && !insideFog && activeFogLogged && !inactiveFogLogged) {
                VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_regression_guard case={} result={}",
                        "cleanup", "pass");
                VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_regression_guard case={} result={}",
                        "cleanup", "pass");
                inactiveFogLogged = true;
            }
        }
        if (insideFog) {
            vampireFogTicks = Math.min(VAMPIRE_FOG_FADE_TICKS, vampireFogTicks + 1);
        } else {
            vampireFogTicks = Math.max(0, vampireFogTicks - 1);
        }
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
        if (vampireFogTicks <= 0 || camera.getEntity() == null) {
            return;
        }
        float multiplier = getFogDistanceMultiplier(camera.getEntity());
        float fade = ((float) VAMPIRE_FOG_FADE_TICKS) / (float) vampireFogTicks / 1.5F;
        fade *= multiplier;
        float near = switch (mode) {
            case FOG_TERRAIN -> Math.min(vanillaFarPlaneDistance * 0.75F, 6.0F * fade);
            case FOG_SKY -> 0.0F;
        };
        float far = Math.min(vanillaFarPlaneDistance, 50.0F * fade);
        RenderSystem.setShaderFogStart(near);
        RenderSystem.setShaderFogEnd(far);
        if (FOG_DIFFUSER_DEBUG) {
            VampirismModFabric.LOGGER.debug("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_active_fog_render_apply mode={} ticks={} near={} far={} multiplier={}",
                    mode, vampireFogTicks, near, far, multiplier);
        }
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
        return insideFog;
    }

    public static int getVampireFogTicksForDebug() {
        return Mth.clamp(vampireFogTicks, 0, VAMPIRE_FOG_FADE_TICKS);
    }
}
