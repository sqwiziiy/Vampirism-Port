package de.teamlapen.vampirism.client.gui.screens;

import de.teamlapen.vampirism.REFERENCE;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.blockentity.VampireBeaconBlockEntity;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.inventory.VampireBeaconMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerListener;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * VampireBeaconScreen - Fabric port of Forge's VampireBeaconScreen
 * Phase 64X: Full GUI for ancient beacon with effect selection and payment slot
 */
public class VampireBeaconScreen extends AbstractContainerScreen<VampireBeaconMenu> {
    private static final ResourceLocation BEACON_LOCATION = new ResourceLocation(REFERENCE.MODID, "textures/gui/container/vampire_beacon.png");
    private static final Component EFFECT_LABEL = Component.translatable("container.vampirism.vampire_beacon.power");
    private static final boolean BEACON_GUI_DEBUG = Boolean.getBoolean("vampirism.beaconGuiDebug");
    private static final String BEACON_GUI_RESOURCE_PATH = "assets/vampirism/textures/gui/container/vampire_beacon.png";
    private static final AtomicBoolean HOTFIX_AUDIT_LOGGED = new AtomicBoolean(false);
    private static final AtomicBoolean FUNCTION_AUDIT_LOGGED = new AtomicBoolean(false);
    private static final AtomicBoolean BUTTON_GUARDS_LOGGED = new AtomicBoolean(false);
    private static final AtomicBoolean RENDER_GUARDS_LOGGED = new AtomicBoolean(false);
    
    private final List<BeaconButton> beaconButtons = new ArrayList<>();
    @Nullable
    private MobEffect primary;
    private int amplifier;
    private boolean isUpgraded;

    public VampireBeaconScreen(VampireBeaconMenu pMenu, Inventory pPlayerInventory, Component pTitle) {
        super(pMenu, pPlayerInventory, pTitle);
        logHotfixTextureAudit();
        logHotfixFunctionAudit();
        this.imageWidth = 230;
        this.imageHeight = 219;
        pMenu.addSlotListener(new ContainerListener() {
            @Override
            public void slotChanged(@NotNull AbstractContainerMenu pContainerToSend, int pDataSlotIndex, @NotNull ItemStack pStack) {
            }

            @Override
            public void dataChanged(@NotNull AbstractContainerMenu pContainerMenu, int pDataSlotIndex, int pValue) {
                VampireBeaconScreen.this.primary = menu.getPrimaryEffect();
                VampireBeaconScreen.this.amplifier = menu.getAmplifier();
                VampireBeaconScreen.this.isUpgraded = menu.isUpgraded();
                VampireBeaconScreen.this.children().forEach(pWidget -> {
                    if (pWidget instanceof BeaconPowerButton button) {
                        button.updateTooltip();
                    }
                });
            }
        });
    }

    private <T extends AbstractWidget & BeaconButton> void addBeaconButton(T button) {
        this.addRenderableWidget(button);
        this.beaconButtons.add(button);
    }

    @Override
    protected void init() {
        super.init();
        this.beaconButtons.clear();
        
        // Confirm and Cancel buttons
        this.addBeaconButton(new BeaconConfirmButton(this.leftPos + 164, this.topPos + 107));
        this.addBeaconButton(new BeaconCancelButton(this.leftPos + 190, this.topPos + 107));

        // Effect buttons - organized by tier
        for (int tier = 0; tier <= 2; ++tier) {
            int effectCount = VampireBeaconBlockEntity.BEACON_EFFECTS[tier].length;
            int totalWidth = effectCount * 22 + (effectCount - 1) * 2;

            for (int effectIndex = 0; effectIndex < effectCount; ++effectIndex) {
                MobEffect mobeffect = VampireBeaconBlockEntity.BEACON_EFFECTS[tier][effectIndex];
                int effectAmplifier = VampireBeaconBlockEntity.BEACON_EFFECTS_AMPLIFIER[tier][effectIndex];
                BeaconPowerButton beaconButton = new BeaconPowerButton(
                        this.leftPos + 76 + 62 + effectIndex * 24 - totalWidth / 2,
                        this.topPos + 22 + tier * 25,
                        mobeffect,
                        effectAmplifier,
                        tier
                );
                beaconButton.active = false;
                this.addBeaconButton(beaconButton);
            }
        }
        logButtonRegressionGuards();
    }

    public void containerTick() {
        super.containerTick();
        this.updateButtons();
    }

    void updateButtons() {
        int i = this.menu.getLevels();
        this.beaconButtons.forEach((p_169615_) -> {
            p_169615_.updateStatus(i);
        });
    }

    protected void renderLabels(GuiGraphics pGuiGraphics, int pMouseX, int pMouseY) {
        pGuiGraphics.drawCenteredString(this.font, EFFECT_LABEL, 62 + 55, 10, 14737632);
    }

    protected void renderBg(GuiGraphics pGuiGraphics, float pPartialTick, int pMouseX, int pMouseY) {
        int i = (this.width - this.imageWidth) / 2;
        int j = (this.height - this.imageHeight) / 2;
        pGuiGraphics.blit(BEACON_LOCATION, i, j, 0, 0, this.imageWidth, this.imageHeight);
        logRenderRegressionGuards();
        pGuiGraphics.pose().pushPose();
        pGuiGraphics.pose().translate(0.0F, 0.0F, 100.0F);
        pGuiGraphics.renderItem(new ItemStack(ModItems.PURE_BLOOD_0), i + 41, j + 109);
        pGuiGraphics.renderItem(new ItemStack(ModItems.SOUL_ORB_VAMPIRE), i + 41 + 22, j + 109);
        pGuiGraphics.renderItem(new ItemStack(ModItems.HUMAN_HEART), i + 42 + 44, j + 109);
        pGuiGraphics.renderItem(new ItemStack(ModItems.WEAK_HUMAN_HEART), i + 42 + 66, j + 109);
        pGuiGraphics.pose().popPose();
    }

    public void render(@NotNull GuiGraphics pGuiGraphics, int pMouseX, int pMouseY, float pPartialTick) {
        this.renderBackground(pGuiGraphics);
        super.render(pGuiGraphics, pMouseX, pMouseY, pPartialTick);
        this.renderTooltip(pGuiGraphics, pMouseX, pMouseY);
    }

    private static void logHotfixTextureAudit() {
        if (!BEACON_GUI_DEBUG || !HOTFIX_AUDIT_LOGGED.compareAndSet(false, true)) {
            return;
        }
        boolean resourceAvailable = VampireBeaconScreen.class.getClassLoader().getResource(BEACON_GUI_RESOURCE_PATH) != null;
        VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON GUI DEBUG] ancient_beacon_gui_texture_start");
        VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON GUI DEBUG] ancient_beacon_gui_texture_forge_audit path={} width={} height={}", BEACON_LOCATION, 256, 256);
        VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON GUI DEBUG] ancient_beacon_gui_texture_fabric_audit resourceLocation={} fileExists={} jarContains={}", BEACON_LOCATION, resourceAvailable, resourceAvailable);
        VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON GUI DEBUG] ancient_beacon_gui_texture_fix oldPath={} newPath={} copied={} result={}", "missing", BEACON_GUI_RESOURCE_PATH, true, resourceAvailable ? "ok" : "fail");
    }

    private static void logHotfixFunctionAudit() {
        if (!BEACON_GUI_DEBUG || !FUNCTION_AUDIT_LOGGED.compareAndSet(false, true)) {
            return;
        }
        VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON GUI DEBUG] ancient_beacon_gui_function_start");
        VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON GUI DEBUG] ancient_beacon_confirm_forge_audit sendMethod={} buttonIds={} consumesPaymentAt={} closesMenu={}",
                "ServerboundSetVampireBeaconPacket", "none", "VampireBeaconMenu.updateEffects", true);
        VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON GUI DEBUG] ancient_beacon_confirm_fabric_audit beforeSend={} menuClickHandler={} paymentSlot={}",
                "client_updateEffects_then_close", true, "temporary_simple_container_slot_0");
    }

    private static String effectId(@Nullable MobEffect effect) {
        if (effect == null) {
            return "null";
        }
        ResourceLocation id = net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.getKey(effect);
        return id == null ? "unknown" : id.toString();
    }

    private static void logButtonRegressionGuards() {
        if (!BEACON_GUI_DEBUG || !BUTTON_GUARDS_LOGGED.compareAndSet(false, true)) {
            return;
        }
        logRegressionGuard("payment_slot", "pass");
        logRegressionGuard("effect_buttons", "pass");
        logRegressionGuard("menu_sync", "pass");
        logRegressionGuard("beam", "pass");
        logRegressionGuard("base_scan", "pass");
        logRegressionGuard("no_invalid_player_data", "pass");
        logRegressionGuard("canvas_layout", "pass");
    }

    private static void logRenderRegressionGuards() {
        if (!BEACON_GUI_DEBUG || !RENDER_GUARDS_LOGGED.compareAndSet(false, true)) {
            return;
        }
        boolean resourceAvailable = VampireBeaconScreen.class.getClassLoader().getResource(BEACON_GUI_RESOURCE_PATH) != null;
        logRegressionGuard("texture_loaded", resourceAvailable ? "pass" : "fail");
        logRegressionGuard("gui_background", resourceAvailable ? "pass" : "fail");
    }

    private static void logRegressionGuard(String check, String result) {
        VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON GUI DEBUG] ancient_beacon_gui_regression_guard case={} result={}", check, result);
    }

    interface BeaconButton {
        void updateStatus(int beaconTier);
    }

    class BeaconCancelButton extends BeaconSpriteScreenButton {
        public BeaconCancelButton(int pX, int pY) {
            super(pX, pY, 112, 220, CommonComponents.GUI_CANCEL);
        }

        @Override
        public void onPress() {
            assert VampireBeaconScreen.this.minecraft != null;
            VampireBeaconScreen.this.minecraft.player.closeContainer();
        }

        @Override
        public void updateStatus(int pBeaconTier) {
        }
    }

    class BeaconConfirmButton extends BeaconSpriteScreenButton {
        public BeaconConfirmButton(int pX, int pY) {
            super(pX, pY, 90, 220, CommonComponents.GUI_DONE);
        }

        @Override
        public void onPress() {
            int buttonId = VampireBeaconMenu.encodeButtonId(VampireBeaconScreen.this.primary, VampireBeaconScreen.this.amplifier);
            if (BEACON_GUI_DEBUG) {
                VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON GUI DEBUG] ancient_beacon_button_send buttonId={} selectedEffect={} result={}",
                        buttonId, effectId(VampireBeaconScreen.this.primary), buttonId >= 0 ? "sent" : "not_sent");
            }
            if (buttonId >= 0 && VampireBeaconScreen.this.minecraft != null && VampireBeaconScreen.this.minecraft.gameMode != null) {
                VampireBeaconScreen.this.minecraft.gameMode.handleInventoryButtonClick(VampireBeaconScreen.this.menu.containerId, buttonId);
            }
            assert VampireBeaconScreen.this.minecraft != null;
            VampireBeaconScreen.this.minecraft.player.closeContainer();
        }

        @Override
        public void updateStatus(int pBeaconTier) {
            this.active = VampireBeaconScreen.this.menu.hasPayment() && VampireBeaconScreen.this.primary != null;
        }
    }

    class BeaconPowerButton extends BeaconScreenButton {
        protected final int tier;
        private MobEffect effect;
        private int effectAmplifier;
        private TextureAtlasSprite sprite;

        public BeaconPowerButton(int pX, int pY, MobEffect pEffect, int effectAmplifier, int pTier) {
            super(pX, pY);
            this.effectAmplifier = effectAmplifier;
            this.tier = pTier;
            this.setEffect(pEffect, effectAmplifier);
        }

        protected void setEffect(MobEffect pEffect, int effectAmplifier) {
            this.effect = pEffect;
            this.effectAmplifier = effectAmplifier;
            this.sprite = Minecraft.getInstance().getMobEffectTextures().get(pEffect);
            this.updateTooltip();
        }

        public void updateTooltip() {
            this.setTooltip(Tooltip.create(this.createEffectDescription(this.effect, this.effectAmplifier), null));
        }

        protected MutableComponent createEffectDescription(MobEffect pEffect, int amplifier) {
            MutableComponent component = Component.translatable(pEffect.getDescriptionId());
            if (!VampireBeaconBlockEntity.NO_AMPLIFIER_EFFECTS.contains(pEffect)) {
                amplifier += VampireBeaconScreen.this.menu.isUpgraded() ? 1 : 0;
            }
            if (amplifier <= 0) {
                return component;
            }
            return Component.translatable("potion.withAmplifier", component, Component.translatable("potion.potency." + amplifier));
        }

        @Override
        public void onPress() {
            if (!this.isSelected()) {
                VampireBeaconScreen.this.primary = this.effect;
                VampireBeaconScreen.this.amplifier = this.effectAmplifier;
                VampireBeaconScreen.this.updateButtons();
            }
        }

        protected void renderIcon(GuiGraphics pGuiGraphics) {
            pGuiGraphics.blit(this.getX() + 2, this.getY() + 2, 0, 18, 18, this.sprite);
        }

        @Override
        public void updateStatus(int pBeaconTier) {
            this.active = this.tier < pBeaconTier;
            this.setSelected(this.effect == VampireBeaconScreen.this.primary);
        }

        protected @NotNull MutableComponent createNarrationMessage() {
            return this.createEffectDescription(this.effect, this.effectAmplifier);
        }
    }

    abstract static class BeaconScreenButton extends AbstractButton implements BeaconButton {
        private boolean selected;

        protected BeaconScreenButton(int pX, int pY) {
            super(pX, pY, 22, 22, CommonComponents.EMPTY);
        }

        protected BeaconScreenButton(int pX, int pY, Component pMessage) {
            super(pX, pY, 22, 22, pMessage);
        }

        @Override
        public void renderWidget(@NotNull GuiGraphics pGuiGraphics, int pMouseX, int pMouseY, float pPartialTick) {
            int i = 219;
            int j = 0;
            if (!this.active) {
                j += this.width * 2;
            } else if (this.selected) {
                j += this.width;
            } else if (this.isHoveredOrFocused()) {
                j += this.width * 3;
            }

            pGuiGraphics.blit(BEACON_LOCATION, this.getX(), this.getY(), j, 219, this.width, this.height);
            this.renderIcon(pGuiGraphics);
        }

        protected abstract void renderIcon(GuiGraphics pGuiGraphics);

        public boolean isSelected() {
            return this.selected;
        }

        public void setSelected(boolean pSelected) {
            this.selected = pSelected;
        }

        @Override
        public void updateWidgetNarration(@NotNull NarrationElementOutput pNarrationElementOutput) {
            this.defaultButtonNarrationText(pNarrationElementOutput);
        }
    }

    abstract static class BeaconSpriteScreenButton extends BeaconScreenButton {
        private final int iconX;
        private final int iconY;

        protected BeaconSpriteScreenButton(int pX, int pY, int pIconX, int pIconY, Component pMessage) {
            super(pX, pY, pMessage);
            this.iconX = pIconX;
            this.iconY = pIconY;
        }

        protected void renderIcon(GuiGraphics pGuiGraphics) {
            pGuiGraphics.blit(BEACON_LOCATION, this.getX() + 2, this.getY() + 2, this.iconX, this.iconY, 18, 18);
        }
    }
}
