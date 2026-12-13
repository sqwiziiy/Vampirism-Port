package de.teamlapen.vampirism.client.renderer.entity.layers;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.teamlapen.vampirism.REFERENCE;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.client.renderer.entity.BasicVampireRenderer;
import de.teamlapen.vampirism.entity.minion.MinionInventoryAccess;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.entity.vampire.BasicVampireEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Environment(EnvType.CLIENT)
public class MinionLordSkinVampireFaceLayer extends RenderLayer<BasicVampireEntity, PlayerModel<BasicVampireEntity>> {
    private static final boolean MINION_DEBUG = Boolean.getBoolean("vampirism.minionDebug");
    private static final ResourceLocation[] EYE_OVERLAYS = new ResourceLocation[REFERENCE.EYE_TYPE_COUNT];
    private static final ResourceLocation[] FANG_OVERLAYS = new ResourceLocation[REFERENCE.FANG_TYPE_COUNT];
    private static final Set<UUID> SKIP_LOGGED = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> RENDER_LOGGED = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> GUARD_LOGGED = ConcurrentHashMap.newKeySet();

    static {
        for (int i = 0; i < EYE_OVERLAYS.length; i++) {
            EYE_OVERLAYS[i] = new ResourceLocation(REFERENCE.MODID, "textures/entity/vanilla/eyes" + i + ".png");
        }
        for (int i = 0; i < FANG_OVERLAYS.length; i++) {
            FANG_OVERLAYS[i] = new ResourceLocation(REFERENCE.MODID, "textures/entity/vanilla/fangs" + i + ".png");
        }
    }

    public MinionLordSkinVampireFaceLayer(@NotNull BasicVampireRenderer renderer) {
        super(renderer);
    }

    @Override
    public void render(@NotNull PoseStack poseStack, @NotNull MultiBufferSource buffer, int packedLight,
                       @NotNull BasicVampireEntity entity, float limbSwing, float limbSwingAmount, float partialTicks,
                       float ageInTicks, float netHeadYaw, float headPitch) {
        if (!(entity instanceof MinionInventoryAccess minion)) {
            debugSkip(entity, "not_vampire");
            return;
        }
        if (!minion.shouldRenderLordSkin()) {
            debugSkip(entity, "normal_skin_mode");
            return;
        }
        AbstractClientPlayer owner = getLoadedOwner(minion);
        if (owner == null) {
            debugSkip(entity, "no_owner_skin");
            return;
        }
        if (EYE_OVERLAYS.length == 0 || FANG_OVERLAYS.length == 0) {
            debugSkip(entity, "no_overlay_available");
            return;
        }

        VampirePlayer vampire = VampirePlayer.getOpt(owner).orElse(null);
        int eyeType = vampire == null ? 0 : clamp(vampire.getEyeType(), EYE_OVERLAYS.length);
        int fangType = vampire == null ? 0 : clamp(vampire.getFangType(), FANG_OVERLAYS.length);
        boolean glowingEyes = vampire != null && vampire.getGlowingEyes();

        ModelPart head = this.getParentModel().head;
        int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0.0F);
        ResourceLocation eyeTexture = EYE_OVERLAYS[eyeType];
        ResourceLocation fangTexture = FANG_OVERLAYS[fangType];
        debug("vampire_minion_lord_skin_pass entity={} head={} body={} arms={} sleeves={}",
                entity.getUUID(),
                this.getParentModel().head.visible,
                this.getParentModel().body.visible,
                this.getParentModel().leftArm.visible && this.getParentModel().rightArm.visible,
                this.getParentModel().leftSleeve.visible && this.getParentModel().rightSleeve.visible);
        debug("minion_layer_render entity={} layer=lord_skin_face parts=head,hat,eyes,fangs", entity.getUUID());
        VertexConsumer eyeBuffer = buffer.getBuffer(glowingEyes ? RenderType.eyes(eyeTexture) : RenderType.entityCutoutNoCull(eyeTexture));
        head.render(poseStack, eyeBuffer, glowingEyes ? 15728880 : packedLight, overlay);
        VertexConsumer fangBuffer = buffer.getBuffer(RenderType.entityCutoutNoCull(fangTexture));
        head.render(poseStack, fangBuffer, packedLight, overlay);

        if (GUARD_LOGGED.add(entity.getUUID())) {
            debug("minion_lord_skin_double_head_guard ownerHead=true minionHeadOverlay=false faceOverlayOnly=true");
        }
        if (RENDER_LOGGED.add(entity.getUUID())) {
            debug("minion_lord_skin_face_overlay_render entity={} eyes=true fangs=true overlayTexture={} headOnly=false faceOnly=true",
                    entity.getUUID(), eyeTexture);
        }
    }

    private static @Nullable AbstractClientPlayer getLoadedOwner(@NotNull MinionInventoryAccess minion) {
        return minion.getOwnerUUID()
                .map(ownerId -> Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.getPlayerByUUID(ownerId))
                .filter(AbstractClientPlayer.class::isInstance)
                .map(AbstractClientPlayer.class::cast)
                .orElse(null);
    }

    private static int clamp(int value, int count) {
        return count <= 0 ? 0 : Math.max(0, Math.min(value, count - 1));
    }

    private static void debugSkip(@NotNull BasicVampireEntity entity, @NotNull String reason) {
        if (SKIP_LOGGED.add(entity.getUUID())) {
            debug("minion_lord_skin_face_overlay_skip reason={}", reason);
        }
    }

    private static void debug(@NotNull String message, Object... args) {
        if (MINION_DEBUG) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM MINION DEBUG] " + message, args);
        }
    }
}
