package de.teamlapen.vampirism.client.gui.screens;

import de.teamlapen.lib.lib.client.gui.components.SimpleList;
import de.teamlapen.vampirism.REFERENCE;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.entity.minion.MinionInventoryAccess;
import de.teamlapen.vampirism.entity.minion.management.PlayerMinionStorage;
import de.teamlapen.vampirism.network.ServerboundAppearancePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public class MinionAppearanceScreen extends Screen {
    private static final ResourceLocation BACKGROUND = new ResourceLocation(REFERENCE.MODID, "textures/gui/appearance.png");
    private static final boolean MINION_DEBUG = Boolean.getBoolean("vampirism.minionDebug");

    private final MinionInventoryAccess minion;
    private final Screen backScreen;
    private EditBox name;
    private Button skinButton;
    private Checkbox useLordSkinButton;
    private SimpleList<?> skinList;
    private int skinType;
    private boolean useLordSkin;
    private int maxSkinType = 1;
    private boolean lordSkinSupported;
    private boolean saved;
    private boolean previewOverlayLogged;
    private int guiLeft;
    private int guiTop;

    public MinionAppearanceScreen(@NotNull MinionInventoryAccess minion, @NotNull Screen backScreen) {
        super(Component.translatable("gui.vampirism.minion_appearance"));
        this.minion = minion;
        this.backScreen = backScreen;
        this.skinType = minion.getMinionSkinType();
        this.useLordSkin = minion.shouldRenderLordSkin();
        this.lordSkinSupported = minion.supportsLordSkin();
    }

    @Override
    protected void init() {
        this.guiLeft = (this.width - 256) / 2;
        this.guiTop = (this.height - 177) / 2;
        debug("appearance_screen_open player={} minion={} skin={}",
                Minecraft.getInstance().player == null ? "<missing>" : Minecraft.getInstance().player.getGameProfile().getName(),
                this.minion.asLivingEntity().getUUID(),
                this.skinType);
        this.name = this.addRenderableWidget(new EditBox(this.font, this.guiLeft + 21, this.guiTop + 29, 98, 18, Component.translatable("text.vampirism.name")));
        this.name.setMaxLength(15);
        String storedName = Minecraft.getInstance().player == null ? ""
                : PlayerMinionStorage.getOpt(Minecraft.getInstance().player)
                .flatMap(storage -> storage.getMinionByEntityUuid(this.minion.asLivingEntity().getUUID()))
                .map(entry -> switch (entry.canonicalNameState()) {
                    case ASSIGNED -> entry.canonicalName();
                    case UNNAMED -> "";
                    case UNKNOWN -> this.minion.getMinionName();
                })
                .orElse(this.minion.getMinionName());
        this.name.setValue(storedName);
        this.maxSkinType = getSkinOptionCount();
        this.skinType = clamp(this.skinType, 0, this.maxSkinType - 1);
        debug("minion_skin_options faction={} type={} count={} options={}",
                this.minion.getMinionFaction().getID(),
                this.minion.asLivingEntity().getType(),
                this.maxSkinType,
                java.util.stream.IntStream.range(0, this.maxSkinType).boxed().toList());
        List<Component> skinLabels = java.util.stream.IntStream.range(0, this.maxSkinType)
                .<Component>mapToObj(i -> Component.translatable("gui.vampirism.minion_appearance.skin").append(" " + (i + 1)))
                .toList();
        int skinListY = this.guiTop + 83;
        int skinListHeight = Math.min(60, Math.max(20, this.guiTop + 148 - skinListY));
        this.skinList = this.addRenderableWidget(SimpleList.builder(this.guiLeft + 20, skinListY, 99, skinListHeight)
                .componentsWithClick(skinLabels, this::selectSkin)
                .build());
        this.skinList.isVisible = false;
        this.skinButton = this.addRenderableWidget(Button.builder(skinLabel(), button -> {
                    this.skinList.isVisible = !this.skinList.isVisible;
                    debug("minion_skin_list_open current={} count={}", this.skinType, this.maxSkinType);
                    debug("minion_skin_list_bounds x={} y={} w={} h={}", this.guiLeft + 20, skinListY, 99, skinListHeight);
                })
                .bounds(this.guiLeft + 20, this.guiTop + 62, 99, 20)
                .build());
        this.useLordSkinButton = this.addRenderableWidget(new Checkbox(
                this.guiLeft + 20,
                this.guiTop + 86,
                99,
                20,
                Component.translatable("gui.vampirism.minion_appearance.use_lord_skin"),
                this.useLordSkin));
        this.useLordSkinButton.visible = this.lordSkinSupported;
        debug("minion_use_lord_skin_supported faction={} type={} supported={}",
                this.minion.getMinionFaction().getID(),
                this.minion.asLivingEntity().getType(),
                this.lordSkinSupported);
        this.addRenderableWidget(Button.builder(Component.translatable("gui.back"), button -> saveAndBack())
                .bounds(this.guiLeft + 10, this.guiTop + 152, 80, 20)
                .build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> saveAndClose())
                .bounds(this.guiLeft + 166, this.guiTop + 152, 80, 20)
                .build());
        debug("minion_appearance_open minion={} name={} skin={} useLordSkin={}",
                this.minion.asLivingEntity().getUUID(), this.minion.getMinionName(), this.skinType, this.useLordSkin);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(graphics);
        graphics.blit(BACKGROUND, this.guiLeft, this.guiTop, 0, 0, 0, 256, 177, 300, 256);
        graphics.drawString(this.font, this.title, this.guiLeft + 15, this.guiTop + 5, 0xFFFFFFFF, true);
        graphics.drawString(this.font, Component.translatable("text.vampirism.name"), this.guiLeft + 21, this.guiTop + 18, 0xFFFFFFFF, false);
        graphics.drawString(this.font, Component.translatable("gui.vampirism.minion_appearance.skin"), this.guiLeft + 21, this.guiTop + 50, 0x404040, false);
        if (this.skinList != null && this.useLordSkinButton != null) {
            this.useLordSkinButton.visible = this.lordSkinSupported && !this.skinList.isVisible;
        }
        if (this.useLordSkin && !this.previewOverlayLogged) {
            boolean vampireMinion = this.minion.getMinionFaction().getID().equals(new ResourceLocation("vampirism", "vampire"));
            debug("minion_lord_skin_preview_face_overlay useLordSkin={} eyes={} fangs={}", true, vampireMinion, vampireMinion);
            this.previewOverlayLogged = true;
        } else if (!this.useLordSkin) {
            this.previewOverlayLogged = false;
        }
        InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, this.guiLeft + 200, this.guiTop + 145, 60, (float) (this.guiLeft + 200) - mouseX, (float) (this.guiTop + 45) - mouseY, this.minion.asLivingEntity());
        super.render(graphics, mouseX, mouseY, partialTicks);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.useLordSkinButton != null && this.useLordSkinButton.selected() != this.useLordSkin) {
            boolean old = this.useLordSkin;
            this.useLordSkin = this.useLordSkinButton.selected();
            this.minion.previewUseLordSkin(this.useLordSkin);
            debug("minion_use_lord_skin_toggle old={} new={}", old, this.useLordSkin);
            debug("minion_use_lord_skin_preview_update enabled={}", this.useLordSkin);
            debug("minion_skin_preview_update skin={}", this.skinType);
        }
    }

    @Override
    public void removed() {
        if (!this.saved) {
            saveAppearance(false);
        }
        super.removed();
    }

    public void onMinionSynced() {
        int old = this.skinType;
        this.skinType = this.minion.getMinionSkinType();
        this.useLordSkin = this.minion.shouldRenderLordSkin();
        this.lordSkinSupported = this.minion.supportsLordSkin();
        if (this.skinButton != null) {
            this.skinButton.setMessage(skinLabel());
        }
        if (this.useLordSkinButton != null) {
            this.useLordSkinButton.visible = this.lordSkinSupported;
        }
        debug("appearance_client_refresh minion={} skin={}", this.minion.asLivingEntity().getUUID(), this.skinType);
        if (old != this.skinType) {
            debug("appearance_preview_update old={} new={}", old, this.skinType);
        }
    }

    private void selectSkin(int index) {
        if (index < 0 || index >= this.maxSkinType) {
            return;
        }
        int old = this.skinType;
        this.skinType = index;
        debug("minion_skin_select old={} new={}", old, this.skinType);
        this.minion.previewMinionSkinType(this.skinType);
        debug("minion_skin_preview_update skin={}", this.skinType);
        if (this.skinButton != null) {
            this.skinButton.setMessage(skinLabel());
        }
        if (this.skinList != null) {
            this.skinList.isVisible = false;
        }
    }

    private @NotNull Component skinLabel() {
        return Component.translatable("gui.vampirism.minion_appearance.skin").append(" " + (this.skinType + 1));
    }

    private void saveAndClose() {
        saveAppearance(true);
        Minecraft.getInstance().setScreen(this.backScreen);
    }

    private void saveAndBack() {
        saveAppearance(true);
        Minecraft.getInstance().setScreen(this.backScreen);
    }

    private void saveAppearance(boolean markSaved) {
        int flags = this.lordSkinSupported && this.useLordSkin ? 0b1 : 0;
        debug("minion_use_lord_skin_packet enabled={}", (flags & 0b1) == 1);
        debug("minion_skin_persist_save skin={}", this.skinType);
        VampirismModFabric.dispatcher.sendToServer(new ServerboundAppearancePacket(this.minion.asLivingEntity().getId(), this.name.getValue(), this.skinType, flags, this.minion.getMinionHatType()));
        if (markSaved) {
            this.saved = true;
        }
    }

    private int getSkinOptionCount() {
        return Math.max(1, this.minion.getMaxMinionSkinType() + 1);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static void debug(@NotNull String message, Object... args) {
        if (MINION_DEBUG) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM MINION DEBUG] " + message, args);
        }
    }
}
