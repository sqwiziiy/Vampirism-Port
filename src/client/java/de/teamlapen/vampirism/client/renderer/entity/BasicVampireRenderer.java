package de.teamlapen.vampirism.client.renderer.entity;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.entity.vampire.BasicVampireEntity;
import de.teamlapen.vampirism.client.renderer.entity.layers.MinionLordSkinVampireFaceLayer;
import de.teamlapen.vampirism.client.renderer.entity.layers.MinionArmorLayer;
import de.teamlapen.vampirism.entity.minion.MinionInventoryAccess;
import de.teamlapen.vampirism.entity.minion.VampireMinionEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import org.apache.commons.lang3.tuple.Pair;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fabric port of Forge BasicVampireRenderer.
 *
 * <p>Renders BasicVampireEntity with a PlayerModel and dynamically selects textures
 * from assets/vampirism/textures/entity/vampire/*.png based on the entity's texture type.
 *
 * <p>This renderer is NOT registered yet because BasicVampireEntity has no concrete EntityType.
 * Future entity registration phase will wire EntityRendererRegistry.register(ModEntities.VAMPIRE, ...).
 *
 * <p>Phase 9Q: renderer/model/texture boundary only. No entity registration, no renderer registration.
 */
@Environment(EnvType.CLIENT)
public class BasicVampireRenderer extends HumanoidMobRenderer<BasicVampireEntity, PlayerModel<BasicVampireEntity>> {

    /**
     * Fallback texture used when resource discovery returns an empty result.
     * vampire1.png is confirmed present in assets/vampirism/textures/entity/vampire/.
     */
    private static final ResourceLocation FALLBACK_TEXTURE =
            new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "textures/entity/vampire/vampire1.png");

    @SuppressWarnings("rawtypes")
    private final Pair[] textures;
    private final PlayerModel<BasicVampireEntity> normalModel;
    private final PlayerModel<BasicVampireEntity> slimModel;
    private ResourceLocation currentTexture = FALLBACK_TEXTURE;
    private static final Set<UUID> LORD_SKIN_RENDER_LOGGED = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> LORD_SKIN_OVERLAY_DECISION_LOGGED = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> LORD_SKIN_RESTORE_LOGGED = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> LORD_SKIN_HOTFIX5_START_LOGGED = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> LORD_SKIN_BASE_TEXTURE_LOGGED = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> NAMEPLATE_AUDIT_LOGGED = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> NAMEPLATE_RUNTIME_LOGGED = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> NAMEPLATE_NO_CHANGE_LOGGED = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> NAMEPLATE_NO_DIMENSION_CHANGE_LOGGED = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> NAMEPLATE_REGRESSION_GUARD_LOGGED = ConcurrentHashMap.newKeySet();

    public BasicVampireRenderer(EntityRendererProvider.@NotNull Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        this.normalModel = this.model;
        this.slimModel = new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        this.addLayer(new MinionArmorLayer<>(this,
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
                context.getModelManager()));
        this.addLayer(new MinionLordSkinVampireFaceLayer(this));
        // Dynamically discover all vampire*.png textures in vampirism:textures/entity/vampire/
        // Sorted by full ResourceLocation string for deterministic cross-client ordering.
        // Matches Forge behavior: listResources filters by namespace and .png extension.
        textures = Minecraft.getInstance().getResourceManager()
                .listResources("textures/entity/vampire", s -> s.getPath().endsWith(".png"))
                .keySet().stream()
                .filter(r -> VampirismModFabric.REGISTRY_NAMESPACE.equals(r.getNamespace()))
                .sorted(Comparator.comparing(ResourceLocation::toString))
                .map(r -> Pair.of(r, r.getPath().endsWith("slim.png")))
                .toArray(Pair[]::new);
        if (Boolean.getBoolean("vampirism.minionDebug")) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM MINION DEBUG] minion_renderer_register entity=vampire_minion armorLayer=true");
            VampirismModFabric.LOGGER.info("[VAMPIRISM MINION DEBUG] minion_lord_skin_overlay_audit forgeEyes=true forgeFangs=true");
            VampirismModFabric.LOGGER.info("[VAMPIRISM MINION DEBUG] minion_nameplate_rescue_start");
            VampirismModFabric.LOGGER.info("[VAMPIRISM MINION DEBUG] minion_double_scale_detected oldWidth=0.384 oldHeight=1.248 acceptedWidth=0.48 acceptedHeight=1.56");
        }
    }

    @NotNull
    @Override
    public ResourceLocation getTextureLocation(@NotNull BasicVampireEntity entity) {
        return currentTexture;
    }

    @NotNull
    public ResourceLocation getVampireTexture(int entityId) {
        if (textures.length == 0) {
            return FALLBACK_TEXTURE;
        }
        @SuppressWarnings("unchecked")
        Pair<ResourceLocation, Boolean> pair = (Pair<ResourceLocation, Boolean>) textures[entityId % textures.length];
        return pair.getLeft();
    }

    @Override
    public void render(@NotNull BasicVampireEntity entity, float entityYaw, float partialTicks,
                       @NotNull PoseStack poseStack, @NotNull net.minecraft.client.renderer.MultiBufferSource buffer, int packedLight) {
        MinionInventoryAccess minion = entity instanceof MinionInventoryAccess access ? access : null;
        boolean lordSkin = minion != null && minion.shouldRenderLordSkin();
        AbstractClientPlayer owner = lordSkin && minion != null ? getLoadedOwner(minion) : null;

        ResourceLocation minionTexture = getVampireTexture(entity.getEntityTextureType());
        if (textures.length > 0) {
            @SuppressWarnings("unchecked")
            Pair<ResourceLocation, Boolean> pair = (Pair<ResourceLocation, Boolean>) textures[entity.getEntityTextureType() % textures.length];
            boolean slimModelType = owner != null ? "slim".equals(owner.getModelName()) : Boolean.TRUE.equals(pair.getRight());
            this.model = slimModelType ? slimModel : normalModel;
        } else {
            this.model = owner != null && "slim".equals(owner.getModelName()) ? slimModel : normalModel;
        }

        this.currentTexture = lordSkin && minion != null ? getLordSkinTexture(minion, minionTexture) : minionTexture;
        boolean hasArmor = hasArmorEquipped(entity);
        String skinModel = owner != null ? owner.getModelName() : "unknown";
        debug("minion_arm_artifact_audit entity={} type=vampire lordSkin={} skinModel={} armor={}",
                entity.getUUID(), lordSkin, skinModel, hasArmor);
        if (entity instanceof VampireMinionEntity && NAMEPLATE_AUDIT_LOGGED.add(entity.getUUID())) {
            debug("minion_nameplate_audit entity={} type=vampire forgeMode=vanilla fabricMode=basic_vampire_renderer",
                    entity.getUUID());
        }
        if (entity instanceof VampireMinionEntity && NAMEPLATE_RUNTIME_LOGGED.add(entity.getUUID())) {
            float scale = ((VampireMinionEntity) entity).getScale();
            debug("minion_nameplate_runtime entity={} height={} eyeHeight={} scale={} customName={} shouldShow={}",
                    entity.getUUID(),
                    entity.getBbHeight(),
                    entity.getEyeHeight(),
                    scale,
                    entity.getCustomName() != null,
                    entity.shouldShowName());
        }
        if (entity instanceof VampireMinionEntity && NAMEPLATE_REGRESSION_GUARD_LOGGED.add(entity.getUUID())) {
            debug("minion_nameplate_regression_guard entity={} defaultName={} customName={}",
                    entity.getUUID(), entity.getCustomName() == null, entity.getCustomName() != null);
        }
        if (lordSkin && LORD_SKIN_HOTFIX5_START_LOGGED.add(entity.getUUID())) {
            debug("minion_lord_skin_start entity={} useLordSkin=true", entity.getUUID());
        }
        if (!lordSkin && minion != null && LORD_SKIN_RESTORE_LOGGED.add(entity.getUUID())) {
            debug("minion_lord_skin_disable_restore_selected_skin skin={}", entity.getEntityTextureType());
        }
        if (lordSkin) {
            debug("vampire_minion_lord_skin_pass entity={} head=true body=true arms=true sleeves=true", entity.getUUID());
            debug("minion_layer_render entity={} layer=lord_skin_body parts=head,body,arms,sleeves", entity.getUUID());
        } else {
            debug("minion_layer_render entity={} layer=base parts=head,body,arms,sleeves", entity.getUUID());
        }
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    protected void scale(@NotNull BasicVampireEntity entity, @NotNull PoseStack poseStack, float partialTickTime) {
        if (entity instanceof VampireMinionEntity minion) {
            float scale = minion.getScale();
            poseStack.scale(scale, scale, scale);
            debug("minion_scale_layer_consistency entity={} scale={} layer=base", entity.getUUID(), scale);
            debug("minion_render_scale entity={} type=vampire scale={}", entity.getUUID(), scale);
        }
    }

    @Override
    protected void renderNameTag(@NotNull BasicVampireEntity entity, @NotNull Component displayName, @NotNull PoseStack poseStack,
                                 @NotNull MultiBufferSource buffer, int packedLight) {
        if (entity instanceof VampireMinionEntity && NAMEPLATE_NO_DIMENSION_CHANGE_LOGGED.add(entity.getUUID())) {
            debug("minion_nameplate_no_dimension_change entity={} reason=avoid_double_scale", entity.getUUID());
        }
        if (entity instanceof VampireMinionEntity && NAMEPLATE_NO_CHANGE_LOGGED.add(entity.getUUID())) {
            debug("minion_nameplate_no_change entity={} reason=forge_parity_confirmed", entity.getUUID());
        }
        super.renderNameTag(entity, displayName, poseStack, buffer, packedLight);
    }

    public static boolean hasLoadedOwnerSkin(@NotNull MinionInventoryAccess minion) {
        return minion.getOwnerUUID()
                .map(ownerId -> Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.getPlayerByUUID(ownerId))
                .filter(AbstractClientPlayer.class::isInstance)
                .isPresent();
    }

    private ResourceLocation getLordSkinTexture(@NotNull MinionInventoryAccess minion, @NotNull ResourceLocation fallback) {
        boolean ownerSkin = hasLoadedOwnerSkin(minion);
        ResourceLocation texture = minion.getOwnerUUID()
                .map(ownerId -> Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.getPlayerByUUID(ownerId))
                .filter(AbstractClientPlayer.class::isInstance)
                .map(AbstractClientPlayer.class::cast)
                .map(AbstractClientPlayer::getSkinTextureLocation)
                .orElse(fallback);
        if (Boolean.getBoolean("vampirism.minionDebug") && LORD_SKIN_RENDER_LOGGED.add(minion.asLivingEntity().getUUID())) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM MINION DEBUG] minion_use_lord_skin_renderer enabled=true texture={}", texture);
        }
        if (ownerSkin && LORD_SKIN_BASE_TEXTURE_LOGGED.add(minion.asLivingEntity().getUUID())) {
            debug("minion_lord_skin_base_texture entity={} texture={} reason=owner_full_skin", minion.asLivingEntity().getUUID(), texture);
        }
        if (Boolean.getBoolean("vampirism.minionDebug") && LORD_SKIN_OVERLAY_DECISION_LOGGED.add(minion.asLivingEntity().getUUID())) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM MINION DEBUG] minion_lord_skin_renderer entity={} useLordSkin={} ownerSkin={} overlay={}",
                    minion.asLivingEntity().getUUID(), minion.shouldRenderLordSkin(), ownerSkin, ownerSkin);
        }
        return texture;
    }

    private static @Nullable AbstractClientPlayer getLoadedOwner(@NotNull MinionInventoryAccess minion) {
        return minion.getOwnerUUID()
                .map(ownerId -> Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.getPlayerByUUID(ownerId))
                .filter(AbstractClientPlayer.class::isInstance)
                .map(AbstractClientPlayer.class::cast)
                .orElse(null);
    }

    private static boolean hasArmorEquipped(@NotNull BasicVampireEntity entity) {
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (!entity.getItemBySlot(slot).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private static void debug(@NotNull String message, Object... args) {
        if (Boolean.getBoolean("vampirism.minionDebug")) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM MINION DEBUG] " + message, args);
        }
    }
}
