package de.teamlapen.vampirism.mixin.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.IBiteableEntity;
import de.teamlapen.vampirism.api.entity.IExtendedCreatureVampirism;
import de.teamlapen.vampirism.api.entity.hunter.IHunterMob;
import de.teamlapen.vampirism.api.entity.vampire.IVampireMob;
import de.teamlapen.vampirism.blockentity.BloodContainerBlockEntity;
import de.teamlapen.vampirism.blocks.BloodContainerBlock;
import de.teamlapen.vampirism.client.gui.overlay.BloodBarOverlay;
import de.teamlapen.vampirism.client.gui.overlay.FactionLevelOverlay;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModFluids;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.VampirismComponents;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.items.StakeItem;
import de.teamlapen.vampirism.util.Helper;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import de.teamlapen.vampirism.core.VampirismComponentKeys;

/**
 * Phase 11I/11K: Cancel vanilla food bar rendering for Vampires and render blood bar instead.
 * Phase 13A7b: Hide crosshair while blood sucking.
 * Phase 13A7f: Contextual Fangs - Show blood fangs when looking at IBiteableEntity or BloodContainerBlock.
 *
 * <p>In Mojmap 1.20.1, {@code Gui} has no separate {@code renderFood} method.
 * Food rendering is embedded in the private {@code renderPlayerHealth(GuiGraphics)} method.
 * Profiler sections inside that method: push("armor") → popPush("health") → popPush("food")
 * → popPush("air") → pop().
 *
 * <p>We inject AFTER {@code popPush("food")} (shift=AFTER on the INVOKE_STRING target).
 * This means the profiler is already inside the "food" section when we cancel.
 * We call {@code profiler.pop()} manually before cancelling to keep the profiler stack balanced,
 * which avoids log spam when F3+L profiling is active.
 *
 * <p>Vanilla MC 1.20.1 (without Forge) does not have a {@code rightHeight} stacking field.
 * The food bar is hardcoded to render at {@code screenHeight - 39}, so we use the same
 * offset to position the blood bar in the food-bar slot.
 */
@Environment(EnvType.CLIENT)
@Mixin(Gui.class)
public abstract class GuiMixin {

    private static final ResourceLocation ICONS = new ResourceLocation("vampirism", "textures/gui/icons.png");
    private static final ResourceLocation VANILLA_GUI_ICONS = new ResourceLocation("minecraft", "textures/gui/icons.png");

    /**
     * Cancel vanilla food-bar rendering when the local player is a Vampire and
     * render the blood bar at the correct food-bar Y position instead.
     */
    @Inject(
            method = "method_1760",
            at = @At(
                    value = "INVOKE_STRING",
                    target = "Lnet/minecraft/class_3695;method_15405(Ljava/lang/String;)V",
                    args = "ldc=food",
                    shift = At.Shift.AFTER
            ),
            cancellable = true,
            remap = false
    )
    private void vampirism$cancelFoodBarForVampires(GuiGraphics guiGraphics, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && Helper.isVampire(mc.player)) {
            // Vanilla 1.20.1 renders the food bar at height - 39 (same row as health).
            // Forge's rightHeight system is not present in vanilla; use the hardcoded offset.
            int top = mc.getWindow().getGuiScaledHeight() - 39;
            BloodBarOverlay.renderInGui(guiGraphics, top);
            mc.getProfiler().pop(); // close the "food" section to keep profiler stack balanced
            ci.cancel();
        }
    }

    /**
     * Render the faction level indicator at the tail of {@code renderExperienceBar}.
     *
     * <p>Injecting here (instead of using {@code HudRenderCallback}) guarantees the indicator
     * renders within the same call-site as the vanilla XP bar, so it is visible even when
     * the chat screen is open (HudRenderCallback is skipped in that case).
     */
    @Inject(
            method = "method_1754",
            at = @At("TAIL"),
            remap = false
    )
    private void vampirism$renderFactionLevel(GuiGraphics guiGraphics, int x, CallbackInfo ci) {
        FactionLevelOverlay.renderInGui(guiGraphics);
    }

    /**
     * Keep the crosshair driven by the current camera target and apply Forge-shaped contextual checks.
     *
     * <p>Feeding progress and saved-target quantity remain in BloodSuckingOverlay; crosshair
     * visibility and fangs follow Forge's current-ray behavior.
     */
    @Inject(
            method = "method_1736",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private void vampirism$contextualCrosshair(GuiGraphics guiGraphics, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.player.isAlive()) {
            return;
        }
        // Phase 13A7f: Contextual Fangs
        HitResult hitResult = mc.hitResult;
        if (hitResult == null) {
            return;
        }

        // Case 1: Looking at IBiteableEntity
        if (hitResult.getType() == HitResult.Type.ENTITY) {
            Entity entity = ((EntityHitResult) hitResult).getEntity();
            if (!entity.isInvisible() && !mc.player.isSpectator()) {
                VampirePlayer.getOpt(mc.player).ifPresent(vampire -> {
                    if (vampire.getLevel() > 0 && !vampire.getSpecialAttributes().bat) {
                        java.util.Optional<? extends IBiteableEntity> biteableOpt = getBiteableEntity(entity);
                        biteableOpt.filter(biteable -> biteable.canBeBitten(vampire)).ifPresent(biteable -> {
                            int color = entity instanceof IHunterMob || hasPoisonousBlood(entity)
                                    ? 0x099022 : 0xFF0000;
                            float bloodLevel = Mth.clamp(biteable.getBloodLevelRelative(), 0.2F, 1F);
                            renderBloodFangs(guiGraphics, mc.getWindow().getGuiScaledWidth(),
                                           mc.getWindow().getGuiScaledHeight(), bloodLevel, color);
                            ci.cancel();
                        });
                    }
                });

                if (entity instanceof LivingEntity target && entity instanceof IVampireMob
                        && target.isAlive() && target.getHealth() > 0F
                        && mc.options.getCameraType().isFirstPerson()
                        && VampirismAPI.getHunterPlayer(mc.player).map(hunter -> hunter.getLevel() > 0).orElse(false)
                        && mc.player.getMainHandItem().getItem() == ModItems.STAKE
                        && StakeItem.canKillInstant(target, mc.player)) {
                    renderStakeInstantKill(guiGraphics, mc.getWindow().getGuiScaledWidth(),
                            mc.getWindow().getGuiScaledHeight());
                    ci.cancel();
                }
            }
        }
        // Case 2: Looking at BloodContainerBlock
        else if (hitResult.getType() == HitResult.Type.BLOCK) {
            BlockHitResult blockHit = (BlockHitResult) hitResult;
            BlockState blockState = mc.level.getBlockState(blockHit.getBlockPos());
            if (blockState.getBlock() == ModBlocks.BLOOD_CONTAINER) {
                VampirePlayer.getOpt(mc.player).ifPresent(vampire -> {
                    if (vampire.wantsBlood()) {
                        BlockEntity blockEntity = mc.level.getBlockEntity(blockHit.getBlockPos());
                        if (blockEntity instanceof BloodContainerBlockEntity container) {
                            if (container.getBloodAmount() > 0
                                    && ModFluids.isBlood(container.getStoredFluidVariant())) {
                                renderBloodFangs(guiGraphics, mc.getWindow().getGuiScaledWidth(),
                                               mc.getWindow().getGuiScaledHeight(), 1.0F, 0xFF0000);
                                ci.cancel();
                            }
                        }
                    }
                });
            }
        }
    }

    private static void renderStakeInstantKill(@NotNull GuiGraphics graphics, int width, int height) {
        try {
            RenderSystem.blendFuncSeparate(
                    GlStateManager.SourceFactor.ONE_MINUS_DST_COLOR.value,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR.value,
                    GlStateManager.SourceFactor.ONE.value,
                    GlStateManager.DestFactor.ZERO.value);
            graphics.setColor(158F / 256F, 0F, 0F, 1F);
            graphics.blit(VANILLA_GUI_ICONS, (width - 15) / 2, (height - 15) / 2, 0, 0, 15, 15);
            int markerX = width / 2 - 8;
            int markerY = height / 2 - 7 + 16;
            graphics.blit(VANILLA_GUI_ICONS, markerX, markerY, 68, 94, 16, 16);
            graphics.blit(VANILLA_GUI_ICONS, markerX, markerY, 36, 94, 16, 4);
            graphics.blit(VANILLA_GUI_ICONS, markerX, markerY, 52, 94, 17, 4);
        } finally {
            graphics.setColor(1F, 1F, 1F, 1F);
            RenderSystem.defaultBlendFunc();
        }
    }

    /**
     * Get IBiteableEntity from various entity types.
     */
    private static java.util.Optional<? extends IBiteableEntity> getBiteableEntity(@NotNull Entity entity) {
        if (entity instanceof IBiteableEntity) {
            return java.util.Optional.of((IBiteableEntity) entity);
        } else if (entity instanceof Player) {
            return VampirePlayer.getOpt((Player) entity);
        } else if (entity instanceof PathfinderMob mob && entity.isAlive()) {
            return java.util.Optional.ofNullable(VampirismComponentKeys.EXTENDED_CREATURE.getNullable(mob));
        }
        return java.util.Optional.empty();
    }

    private static boolean hasPoisonousBlood(@NotNull Entity entity) {
        if (entity instanceof PathfinderMob mob) {
            IExtendedCreatureVampirism creature = VampirismComponentKeys.EXTENDED_CREATURE.getNullable(mob);
            return creature != null && creature.hasPoisonousBlood();
        }
        return false;
    }

    /**
     * Render blood fangs overlay at crosshair position.
     * Ported from Forge VampirismHUDOverlay.renderBloodFangs (Lines 375-391).
     *
     * @param graphics GuiGraphics context
     * @param width    Screen width
     * @param height   Screen height
     * @param perc     Blood level percentage (0.0-1.0)
     * @param color    RGB color (0xFF0000 = red, 0x099022 = green for poisonous)
     */
    private static void renderBloodFangs(@NotNull GuiGraphics graphics, int width, int height, float perc, int color) {
        float r = ((color & 0xFF0000) >> 16) / 256f;
        float g = ((color & 0xFF00) >> 8) / 256f;
        float b = (color & 0xFF) / 256f;
        int left = width / 2 - 8;
        int top = height / 2 - 4;
        
        RenderSystem.enableBlend();
        graphics.setColor(1f, 1f, 1f, 0.7F);
        graphics.blit(ICONS, left, top, 27, 0, 16, 10);
        RenderSystem.setShaderColor(r, g, b, 0.8F);
        int percHeight = (int) (10 * perc);
        graphics.blit(ICONS, left, top + (10 - percHeight), 27, 10 - percHeight, 16, percHeight);
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
        RenderSystem.disableBlend();
    }
}
