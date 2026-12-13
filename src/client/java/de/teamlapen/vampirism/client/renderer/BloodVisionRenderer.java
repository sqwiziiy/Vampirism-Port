package de.teamlapen.vampirism.client.renderer;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.entity.IExtendedCreatureVampirism;
import de.teamlapen.vampirism.api.entity.hunter.IHunterMob;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.player.hunter.HunterPlayer;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.OutlineBufferSource;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Local-only Blood Vision presentation, adapted from Forge RenderHandler. */
@Environment(EnvType.CLIENT)
public final class BloodVisionRenderer {
    private static final int FADE_TICKS = 80;
    private static final ResourceLocation SHADER_LOCATION = new ResourceLocation("vampirism", "shaders/blank.json");
    private static final ResourceLocation RELOAD_ID = new ResourceLocation("vampirism", "blood_vision_shader");

    private static int bloodVisionTicks;
    private static int lastBloodVisionTicks;
    private static boolean insideBloodVisionRendering;
    @Nullable private static ResourceLocation previousDimension;
    @Nullable private static ClientLevel observedWorld;
    @Nullable private static PostChain blurShader;
    @Nullable private static OutlineBufferSource bloodVisionBuffer;
    @Nullable private static PostPass blitPass;
    @Nullable private static PostPass horizontalBlurPass;
    @Nullable private static PostPass verticalBlurPass;
    private static int shaderWidth = -1;
    private static int shaderHeight = -1;

    private BloodVisionRenderer() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(BloodVisionRenderer::onClientTick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            reset();
            BloodVisionClientSettings.reset();
            ServerVisualConfig.reset();
        });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            reset();
            BloodVisionClientSettings.reset();
            ServerVisualConfig.reset();
        });
        WorldRenderEvents.AFTER_ENTITIES.register(context -> flushOutlineBatch());
        WorldRenderEvents.END.register(context -> applyShader(Minecraft.getInstance()));
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override
            public ResourceLocation getFabricId() {
                return RELOAD_ID;
            }

            @Override
            public void onResourceManagerReload(ResourceManager resourceManager) {
                closeShader();
            }
        });
    }

    private static void onClientTick(@NotNull Minecraft minecraft) {
        lastBloodVisionTicks = bloodVisionTicks;
        if (minecraft.level == null || minecraft.player == null || !minecraft.player.isAlive()) {
            reset();
            return;
        }

        if (observedWorld != minecraft.level) {
            observedWorld = minecraft.level;
            previousDimension = null;
            bloodVisionTicks = 0;
            lastBloodVisionTicks = 0;
        }
        ResourceLocation currentDimension = minecraft.level.dimension().location();
        if (previousDimension != null && !previousDimension.equals(currentDimension)) {
            bloodVisionTicks = 0;
            lastBloodVisionTicks = 0;
            closeShader();
        }
        previousDimension = currentDimension;

        boolean requested = isVisionRequestedForLocalPlayer();
        if (requested) {
            bloodVisionTicks = Math.min(FADE_TICKS, bloodVisionTicks + 1);
        } else {
            bloodVisionTicks = Math.max(0, bloodVisionTicks - 2);
        }
        if (bloodVisionTicks > 0) {
            ensureShader(minecraft);
        } else {
            closeShader();
        }
    }

    private static boolean isVisionRequestedForLocalPlayer() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || !minecraft.player.isAlive()
                || VampirismConfig.CLIENT.disableBloodVisionRendering.get()) {
            return false;
        }
        VampirePlayer vampire = VampirePlayer.getOpt(minecraft.player).orElse(null);
        return vampire != null
                && vampire.getActiveVision() == VReference.vision_bloodVision
                && vampire.getSpecialAttributes().blood_vision
                && !vampire.isGettingSundamage(minecraft.player.level());
    }

    private static void ensureShader(@NotNull Minecraft minecraft) {
        int width = minecraft.getWindow().getWidth();
        int height = minecraft.getWindow().getHeight();
        if (blurShader != null && width == shaderWidth && height == shaderHeight) {
            return;
        }
        closeShader();
        try {
            blurShader = new PostChain(minecraft.getTextureManager(), minecraft.getResourceManager(),
                    minecraft.getMainRenderTarget(), SHADER_LOCATION);
            RenderTarget swap = blurShader.getTempTarget("swap");
            blitPass = blurShader.addPass("blit", swap, minecraft.getMainRenderTarget());
            horizontalBlurPass = blurShader.addPass("blur", minecraft.getMainRenderTarget(), swap);
            horizontalBlurPass.getEffect().safeGetUniform("BlurDir").set(1.0F, 0.0F);
            verticalBlurPass = blurShader.addPass("blur", swap, minecraft.getMainRenderTarget());
            verticalBlurPass.getEffect().safeGetUniform("BlurDir").set(0.0F, 1.0F);
            blurShader.resize(width, height);
            shaderWidth = width;
            shaderHeight = height;
        } catch (Exception exception) {
            closeShader();
        }
    }

    private static void applyShader(@NotNull Minecraft minecraft) {
        if (!shouldRenderBloodVision()) {
            return;
        }
        float progress = getBloodVisionProgress(minecraft.getFrameTime());
        if (blitPass != null) {
            blitPass.getEffect().safeGetUniform("ColorModulate")
                    .set(1.0F - 0.4F * progress, 1.0F - 0.5F * progress, 1.0F - 0.3F * progress, 1.0F);
        }
        float radius = Math.round(15.0F * progress);
        if (horizontalBlurPass != null) horizontalBlurPass.getEffect().safeGetUniform("Radius").set(radius);
        if (verticalBlurPass != null) verticalBlurPass.getEffect().safeGetUniform("Radius").set(radius);
        blurShader.process(minecraft.getFrameTime());
        minecraft.getMainRenderTarget().bindWrite(false);
    }

    /** Called at the tail of the normal living renderer, matching Forge's RenderLivingEvent.Post path. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void renderLivingEntityOutline(
            @NotNull LivingEntityRenderer renderer,
            @NotNull LivingEntity entity,
            float entityYaw,
            float partialTick,
            @NotNull com.mojang.blaze3d.vertex.PoseStack poseStack,
            @NotNull net.minecraft.client.renderer.MultiBufferSource ignoredBuffer,
            int packedLight
    ) {
        if (insideBloodVisionRendering || !shouldRenderBloodVision() || !isEligibleForOutline(entity)) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || !BloodVisionRenderRules.isWithinRange(minecraft.player.distanceToSqr(entity), BloodVisionClientSettings.bloodVisionDistanceSquared())) {
            return;
        }

        boolean hasBlood = false;
        boolean poisonous = false;
        if (entity instanceof PathfinderMob mob && entity.isAlive()) {
            IExtendedCreatureVampirism creature = VampirismComponentKeys.EXTENDED_CREATURE.getNullable(mob);
            if (creature != null) {
                hasBlood = creature.getBlood() > 0;
                poisonous = creature.hasPoisonousBlood();
            }
        }
        boolean hunter = entity instanceof IHunterMob;
        VampirePlayer viewer = VampirePlayer.getOpt(minecraft.player).orElse(null);
        boolean garlicVision = viewer != null && viewer.getSpecialAttributes().blood_vision_garlic;
        int color = BloodVisionRenderRules.entityColor(hasBlood, poisonous, hunter, garlicVision);
        int alpha = BloodVisionRenderRules.outlineAlpha(minecraft.player.distanceToSqr(entity), getBloodVisionProgress(partialTick));

        if (bloodVisionBuffer == null) {
            bloodVisionBuffer = new OutlineBufferSource(minecraft.renderBuffers().bufferSource());
        }
        bloodVisionBuffer.setColor(color >> 16 & 255, color >> 8 & 255, color & 255, alpha);
        boolean wasInvisible = entity.isInvisible();
        boolean wasGuiHidden = minecraft.options.hideGui;
        insideBloodVisionRendering = true;
        try {
            entity.setInvisible(false);
            minecraft.options.hideGui = true;
            renderer.render(entity, entityYaw, partialTick, poseStack, bloodVisionBuffer, packedLight);
        } finally {
            entity.setInvisible(wasInvisible);
            minecraft.options.hideGui = wasGuiHidden;
            insideBloodVisionRendering = false;
        }
    }

    private static boolean isEligibleForOutline(@NotNull LivingEntity entity) {
        if (entity instanceof Player player) {
            HunterPlayer hunter = VampirismComponentKeys.HUNTER_PLAYER.getNullable(player) instanceof HunterPlayer component
                    ? component
                    : null;
            return hunter == null || hunter.getSpecialAttributes().fullHunterCoat == null;
        }
        return true;
    }

    private static void flushOutlineBatch() {
        if (shouldRenderBloodVision()) {
            if (bloodVisionBuffer != null) bloodVisionBuffer.endOutlineBatch();
            Minecraft.getInstance().getMainRenderTarget().bindWrite(false);
        }
    }

    private static boolean shouldRenderBloodVision() {
        Minecraft minecraft = Minecraft.getInstance();
        return bloodVisionTicks > 0 && blurShader != null && minecraft.level != null && minecraft.player != null;
    }

    private static float getBloodVisionProgress(float partialTick) {
        return Math.max(0.0F, Math.min(1.0F,
                (bloodVisionTicks + (bloodVisionTicks - lastBloodVisionTicks) * partialTick) / (float) FADE_TICKS));
    }

    private static void closeShader() {
        if (blurShader != null) blurShader.close();
        blurShader = null;
        blitPass = null;
        horizontalBlurPass = null;
        verticalBlurPass = null;
        shaderWidth = -1;
        shaderHeight = -1;
    }

    private static void reset() {
        bloodVisionTicks = 0;
        lastBloodVisionTicks = 0;
        previousDimension = null;
        observedWorld = null;
        insideBloodVisionRendering = false;
        closeShader();
        bloodVisionBuffer = null;
    }
}
