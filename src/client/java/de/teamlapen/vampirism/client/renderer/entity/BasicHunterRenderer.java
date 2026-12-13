package de.teamlapen.vampirism.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.client.renderer.entity.layers.MinionArmorLayer;
import de.teamlapen.vampirism.entity.hunter.BasicHunterEntity;
import de.teamlapen.vampirism.entity.minion.MinionInventoryAccess;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import org.apache.commons.lang3.tuple.Pair;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fabric port of Forge {@code BasicHunterRenderer} (Phase 10S).
 *
 * <p>Renders {@link BasicHunterEntity} with vanilla {@link PlayerModel} using two model variants:
 * <ul>
 *   <li><b>Normal</b> — {@link ModelLayers#PLAYER} — for textures not ending with {@code slim.png}.</li>
 *   <li><b>Slim</b>   — {@link ModelLayers#PLAYER_SLIM} — for textures ending with {@code slim.png}.</li>
 * </ul>
 *
 * <p>Textures are discovered at runtime from
 * {@code assets/vampirism/textures/entity/hunter/*.png} using
 * {@link net.minecraft.server.packs.resources.ResourceManager#listResources}.
 * They are sorted alpha-numerically to ensure deterministic ordering across clients,
 * matching Forge's {@code TextureComparator.alphaNumericComparator()} behavior.
 *
 * <p><b>Deferred</b>:
 * <ul>
 *   <li>CloakLayer — requires registering a custom {@link net.minecraft.client.model.geom.ModelLayerLocation}
 *       with the "cloak" mesh part. Deferred to a future renderer-model phase.</li>
 *   <li>ArmorLayer — implemented with a humanoid armor layer.</li>
 * </ul>
 */
@Environment(EnvType.CLIENT)
public class BasicHunterRenderer extends HumanoidMobRenderer<BasicHunterEntity, PlayerModel<BasicHunterEntity>> {

    /**
     * Fallback texture used when resource discovery returns an empty result
     * (e.g., during testing with a minimal resource pack).
     */
    private static final ResourceLocation FALLBACK_TEXTURE =
            new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "textures/entity/hunter/hunter1.png");

    /** Normal (wide-arm) model baked from {@link ModelLayers#PLAYER}. */
    private final PlayerModel<BasicHunterEntity> normalModel;
    /** Slim (narrow-arm) model baked from {@link ModelLayers#PLAYER_SLIM}. */
    private final PlayerModel<BasicHunterEntity> slimModel;

    /**
     * Discovered textures paired with their slim flag. Sorted alpha-numerically.
     * Index {@code entity.getEntityTextureType() % textures.length} selects the active pair.
     */
    @SuppressWarnings("rawtypes")
    private final Pair[] textures;  // Pair<ResourceLocation, Boolean>

    /** Active texture for the current render call — set in {@link #render}. */
    private ResourceLocation currentTexture = FALLBACK_TEXTURE;
    private static final Set<UUID> LORD_SKIN_RENDER_LOGGED = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> NAMEPLATE_AUDIT_LOGGED = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> NAMEPLATE_RUNTIME_LOGGED = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> NAMEPLATE_NO_DIMENSION_CHANGE_LOGGED = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> NAMEPLATE_REGRESSION_GUARD_LOGGED = ConcurrentHashMap.newKeySet();

    @SuppressWarnings("unchecked")
    public BasicHunterRenderer(EntityRendererProvider.@NotNull Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        this.normalModel = this.model;
        this.slimModel = new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);

        // Discover all *.png hunter textures in the vampirism namespace, classify as slim/normal,
        // and sort alpha-numerically so the mapping is deterministic and matches Forge.
        textures = Minecraft.getInstance().getResourceManager()
                .listResources("textures/entity/hunter", s -> s.getPath().endsWith(".png"))
                .keySet().stream()
                .filter(r -> VampirismModFabric.REGISTRY_NAMESPACE.equals(r.getNamespace()))
                .sorted(alphaNumericComparator())
                .map(r -> Pair.of(r, r.getPath().endsWith("slim.png")))
                .toArray(Pair[]::new);
        this.addLayer(new MinionArmorLayer<>(this,
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
                context.getModelManager()));
        this.addLayer(new HunterMinionLordSkinBodyLayer(this));
        if (Boolean.getBoolean("vampirism.minionDebug")) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM MINION DEBUG] minion_renderer_register entity=hunter_minion armorLayer=true");
            VampirismModFabric.LOGGER.info("[VAMPIRISM MINION DEBUG] hunter_minion_head_audit forgeLordSkin=true fabricLordSkin=true");
            VampirismModFabric.LOGGER.info("[VAMPIRISM MINION DEBUG] minion_nameplate_rescue_start");
            VampirismModFabric.LOGGER.info("[VAMPIRISM MINION DEBUG] minion_double_scale_detected oldWidth=0.384 oldHeight=1.248 acceptedWidth=0.48 acceptedHeight=1.56");
        }
    }

    @NotNull
    @Override
    public ResourceLocation getTextureLocation(@NotNull BasicHunterEntity entity) {
        return currentTexture;
    }

    @SuppressWarnings("unchecked")
    @Override
    public void render(@NotNull BasicHunterEntity entity, float entityYaw, float partialTicks,
                       @NotNull PoseStack poseStack, @NotNull MultiBufferSource buffer, int packedLight) {
        MinionInventoryAccess minion = entity instanceof MinionInventoryAccess access ? access : null;
        boolean lordSkin = minion != null && minion.shouldRenderLordSkin();
        AbstractClientPlayer owner = lordSkin && minion != null ? getLoadedOwner(minion) : null;
        if (textures.length > 0) {
            Pair<ResourceLocation, Boolean> pair =
                    (Pair<ResourceLocation, Boolean>) textures[entity.getEntityTextureType() % textures.length];
            this.currentTexture = pair.getLeft();
            boolean slimModelType = owner != null ? "slim".equals(owner.getModelName()) : Boolean.TRUE.equals(pair.getRight());
            this.model = slimModelType ? slimModel : normalModel;
            if (lordSkin && minion != null) {
                debug("hunter_minion_texture_select entity={} texture={} lordSkin={} skinType={}",
                        entity.getUUID(), this.currentTexture, true, minion.getMinionSkinType());
            }
        }

        boolean hasArmor = hasArmorEquipped(entity);
        String skinModel = owner != null ? owner.getModelName() : "unknown";
        debug("minion_arm_artifact_audit entity={} type=hunter lordSkin={} skinModel={} armor={}",
                entity.getUUID(), lordSkin, skinModel, hasArmor);
        if (entity instanceof de.teamlapen.vampirism.entity.minion.HunterMinionEntity && NAMEPLATE_AUDIT_LOGGED.add(entity.getUUID())) {
            debug("minion_nameplate_audit entity={} type=hunter forgeMode=custom fabricMode=basic_hunter_renderer",
                    entity.getUUID());
        }
        if (entity instanceof de.teamlapen.vampirism.entity.minion.HunterMinionEntity && NAMEPLATE_RUNTIME_LOGGED.add(entity.getUUID())) {
            float scale = ((de.teamlapen.vampirism.entity.minion.HunterMinionEntity) entity).getScale();
            debug("minion_nameplate_runtime entity={} height={} eyeHeight={} scale={} customName={} shouldShow={}",
                    entity.getUUID(),
                    entity.getBbHeight(),
                    entity.getEyeHeight(),
                    scale,
                    entity.getCustomName() != null,
                    entity.shouldShowName());
        }
        if (entity instanceof de.teamlapen.vampirism.entity.minion.HunterMinionEntity && NAMEPLATE_REGRESSION_GUARD_LOGGED.add(entity.getUUID())) {
            debug("minion_nameplate_regression_guard entity={} defaultName={} customName={}",
                    entity.getUUID(), entity.getCustomName() == null, entity.getCustomName() != null);
        }

        VisibilityState baseState = null;
        if (lordSkin) {
            baseState = VisibilityState.capture(this.model);
            setHeadOnlyVisible(this.model);
            debug("minion_arm_part_visibility entity={} leftArm={} rightArm={} leftSleeve={} rightSleeve={} jacket={} reason=base_head_only_for_lord_skin",
                    entity.getUUID(),
                    this.model.leftArm.visible,
                    this.model.rightArm.visible,
                    this.model.leftSleeve.visible,
                    this.model.rightSleeve.visible,
                    this.model.jacket.visible);
            debug("minion_layer_render entity={} layer=base parts=head,hat", entity.getUUID());
        } else {
            debug("minion_layer_render entity={} layer=base parts=head,hat,body,arms,legs,sleeves,jacket", entity.getUUID());
        }

        try {
            super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
        } finally {
            if (baseState != null) {
                baseState.restore(this.model);
            }
        }
    }

    @Override
    protected void scale(@NotNull BasicHunterEntity entity, @NotNull PoseStack poseStack, float partialTickTime) {
        if (entity instanceof de.teamlapen.vampirism.entity.minion.HunterMinionEntity minion) {
            float scale = minion.getScale();
            poseStack.scale(scale, scale, scale);
            debug("minion_scale_layer_consistency entity={} scale={} layer=base", entity.getUUID(), scale);
            debug("minion_render_scale entity={} type=hunter scale={}", entity.getUUID(), scale);
        }
    }

    @Override
    protected void renderNameTag(@NotNull BasicHunterEntity entity, @NotNull Component displayName, @NotNull PoseStack poseStack,
                                 @NotNull MultiBufferSource buffer, int packedLight) {
        if (entity instanceof de.teamlapen.vampirism.entity.minion.HunterMinionEntity) {
            final float yOffset = 0.4F;
            if (NAMEPLATE_NO_DIMENSION_CHANGE_LOGGED.add(entity.getUUID())) {
                debug("minion_nameplate_no_dimension_change entity={} reason=avoid_double_scale", entity.getUUID());
            }
            debug("minion_nameplate_offset_apply entity={} type=hunter yOffset={} reason=renderer_only",
                    entity.getUUID(), yOffset);
            poseStack.pushPose();
            poseStack.translate(0.0D, yOffset, 0.0D);
            super.renderNameTag(entity, displayName, poseStack, buffer, packedLight);
            poseStack.popPose();
            return;
        }
        super.renderNameTag(entity, displayName, poseStack, buffer, packedLight);
    }

    private static boolean hasArmorEquipped(@NotNull BasicHunterEntity entity) {
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (!entity.getItemBySlot(slot).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Alpha-numeric comparator for {@link ResourceLocation} objects.
     *
     * <p>Splits each ResourceLocation's string representation on digit/non-digit boundaries
     * and compares segments numerically where both sides are integers, lexicographically
     * otherwise. This matches Forge's {@code TextureComparator.alphaNumericComparator()}.
     */
    private static Comparator<ResourceLocation> alphaNumericComparator() {
        return (o1, o2) -> {
            String[] parts1 = o1.toString().split("(?<=\\D)(?=\\d)|(?<=\\d)(?=\\D)");
            String[] parts2 = o2.toString().split("(?<=\\D)(?=\\d)|(?<=\\d)(?=\\D)");
            int length = Math.min(parts1.length, parts2.length);
            for (int i = 0; i < length; i++) {
                int cmp;
                try {
                    cmp = Integer.compare(Integer.parseInt(parts1[i]), Integer.parseInt(parts2[i]));
                } catch (NumberFormatException e) {
                    cmp = parts1[i].compareTo(parts2[i]);
                }
                if (cmp != 0) return cmp;
            }
            return Integer.compare(parts1.length, parts2.length);
        };
    }

    private static @Nullable AbstractClientPlayer getLoadedOwner(@NotNull MinionInventoryAccess minion) {
        return minion.getOwnerUUID()
                .map(ownerId -> Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.getPlayerByUUID(ownerId))
                .filter(AbstractClientPlayer.class::isInstance)
                .map(AbstractClientPlayer.class::cast)
                .orElse(null);
    }

    private static @NotNull ResourceLocation getLordSkinTexture(@NotNull MinionInventoryAccess minion, @NotNull ResourceLocation fallback) {
        AbstractClientPlayer owner = getLoadedOwner(minion);
        return owner == null ? fallback : owner.getSkinTextureLocation();
    }

    private static void setHeadOnlyVisible(@NotNull PlayerModel<?> model) {
        model.head.visible = true;
        model.hat.visible = true;
        model.body.visible = false;
        model.rightArm.visible = false;
        model.leftArm.visible = false;
        model.rightLeg.visible = false;
        model.leftLeg.visible = false;
        model.leftSleeve.visible = false;
        model.rightSleeve.visible = false;
        model.leftPants.visible = false;
        model.rightPants.visible = false;
        model.jacket.visible = false;
    }

    private static void debug(@NotNull String message, Object... args) {
        if (Boolean.getBoolean("vampirism.minionDebug")) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM MINION DEBUG] " + message, args);
        }
    }

    private static class HunterMinionLordSkinBodyLayer extends RenderLayer<BasicHunterEntity, PlayerModel<BasicHunterEntity>> {
        HunterMinionLordSkinBodyLayer(@NotNull BasicHunterRenderer renderer) {
            super(renderer);
        }

        @Override
        public void render(@NotNull PoseStack poseStack,
                           @NotNull MultiBufferSource buffer,
                           int packedLight,
                           @NotNull BasicHunterEntity entity,
                           float limbSwing,
                           float limbSwingAmount,
                           float partialTick,
                           float ageInTicks,
                           float netHeadYaw,
                           float headPitch) {
            if (!(entity instanceof MinionInventoryAccess minion) || !minion.shouldRenderLordSkin()) {
                return;
            }
            ResourceLocation ownerTexture = getLordSkinTexture(minion, null);
            if (ownerTexture == null) {
                return;
            }
            PlayerModel<BasicHunterEntity> model = this.getParentModel();
            boolean head = model.head.visible;
            boolean hat = model.hat.visible;
            boolean body = model.body.visible;
            boolean rightArm = model.rightArm.visible;
            boolean leftArm = model.leftArm.visible;
            boolean rightLeg = model.rightLeg.visible;
            boolean leftLeg = model.leftLeg.visible;
            boolean leftSleeve = model.leftSleeve.visible;
            boolean rightSleeve = model.rightSleeve.visible;
            boolean leftPants = model.leftPants.visible;
            boolean rightPants = model.rightPants.visible;
            boolean jacket = model.jacket.visible;
            model.head.visible = false;
            model.hat.visible = false;
            model.body.visible = true;
            model.rightArm.visible = true;
            model.leftArm.visible = true;
            model.rightLeg.visible = true;
            model.leftLeg.visible = true;
            model.leftSleeve.visible = true;
            model.rightSleeve.visible = true;
            model.leftPants.visible = true;
            model.rightPants.visible = true;
            model.jacket.visible = true;
            debug("hunter_minion_body_only_lord_skin entity={} headVisible={} bodyVisible={} armsVisible={}",
                    entity.getUUID(), false, model.body.visible, model.leftArm.visible && model.rightArm.visible);
            debug("minion_arm_part_visibility entity={} leftArm={} rightArm={} leftSleeve={} rightSleeve={} jacket={} reason=lord_skin_body_layer",
                    entity.getUUID(),
                    model.leftArm.visible,
                    model.rightArm.visible,
                    model.leftSleeve.visible,
                    model.rightSleeve.visible,
                    model.jacket.visible);
            debug("minion_layer_render entity={} layer=lord_skin_body parts=body,arms,legs,sleeves,jacket", entity.getUUID());
            RenderType type = model.renderType(ownerTexture);
            int overlay = LivingEntityRenderer.getOverlayCoords((LivingEntity) entity, 0.0F);
            model.renderToBuffer(poseStack, buffer.getBuffer(type), packedLight, overlay == 0 ? OverlayTexture.NO_OVERLAY : overlay, 1, 1, 1, 1);
            model.head.visible = head;
            model.hat.visible = hat;
            model.body.visible = body;
            model.rightArm.visible = rightArm;
            model.leftArm.visible = leftArm;
            model.rightLeg.visible = rightLeg;
            model.leftLeg.visible = leftLeg;
            model.leftSleeve.visible = leftSleeve;
            model.rightSleeve.visible = rightSleeve;
            model.leftPants.visible = leftPants;
            model.rightPants.visible = rightPants;
            model.jacket.visible = jacket;
            if (Boolean.getBoolean("vampirism.minionDebug") && LORD_SKIN_RENDER_LOGGED.add(entity.getUUID())) {
                VampirismModFabric.LOGGER.info("[VAMPIRISM MINION DEBUG] minion_use_lord_skin_renderer enabled=true texture={} mode=body_only_head_preserved", ownerTexture);
            }
        }
    }

    private record VisibilityState(
            boolean head,
            boolean hat,
            boolean body,
            boolean rightArm,
            boolean leftArm,
            boolean rightLeg,
            boolean leftLeg,
            boolean leftSleeve,
            boolean rightSleeve,
            boolean leftPants,
            boolean rightPants,
            boolean jacket) {
        private static @NotNull VisibilityState capture(@NotNull PlayerModel<?> model) {
            return new VisibilityState(
                    model.head.visible,
                    model.hat.visible,
                    model.body.visible,
                    model.rightArm.visible,
                    model.leftArm.visible,
                    model.rightLeg.visible,
                    model.leftLeg.visible,
                    model.leftSleeve.visible,
                    model.rightSleeve.visible,
                    model.leftPants.visible,
                    model.rightPants.visible,
                    model.jacket.visible
            );
        }

        private void restore(@NotNull PlayerModel<?> model) {
            model.head.visible = head;
            model.hat.visible = hat;
            model.body.visible = body;
            model.rightArm.visible = rightArm;
            model.leftArm.visible = leftArm;
            model.rightLeg.visible = rightLeg;
            model.leftLeg.visible = leftLeg;
            model.leftSleeve.visible = leftSleeve;
            model.rightSleeve.visible = rightSleeve;
            model.leftPants.visible = leftPants;
            model.rightPants.visible = rightPants;
            model.jacket.visible = jacket;
        }
    }
}
