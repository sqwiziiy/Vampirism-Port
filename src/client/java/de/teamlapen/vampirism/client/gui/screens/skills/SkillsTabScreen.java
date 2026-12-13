package de.teamlapen.vampirism.client.gui.screens.skills;

import com.mojang.blaze3d.vertex.PoseStack;
import de.teamlapen.vampirism.REFERENCE;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.api.entity.player.skills.ISkillHandler;
import de.teamlapen.vampirism.api.entity.player.skills.ISkillType;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.entity.player.skills.SkillHandler;
import de.teamlapen.vampirism.entity.player.skills.SkillNode;
import de.teamlapen.vampirism.entity.player.skills.SkillTree;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

@Environment(EnvType.CLIENT)
public class SkillsTabScreen {

    public static final int SCREEN_WIDTH = SkillsScreen.SCREEN_WIDTH - 18;
    public static final int SCREEN_HEIGHT = SkillsScreen.SCREEN_HEIGHT - 47;
    private static final int LEFT_TAB_TEXTURE_X = 0;
    private static final int LEFT_TAB_TEXTURE_Y = 64;
    private static final int LEFT_TAB_WIDTH = 32;
    private static final int LEFT_TAB_HEIGHT = 28;
    private static final int LEFT_TAB_MAX = 5;
    private final Minecraft minecraft;
    private final SkillsScreen screen;
    private final ISkillHandler<?> skillHandler;
    private final ItemStack icon;
    private final Component title;
    private final Map<SkillNode, SkillNodeScreen> nodes = new HashMap<>();
    private final SkillNodeScreen root;
    private final int treeWidth;
    private final int treeHeight;
    private final ResourceLocation background;
    private double scrollX;
    private double scrollY;
    private int minX = Integer.MIN_VALUE;
    private int minY = Integer.MIN_VALUE;
    private int maxX = Integer.MAX_VALUE;
    private int maxY = Integer.MAX_VALUE;
    private float zoom = 1;
    private final int index;
    private float fade;


    public SkillsTabScreen(@NotNull Minecraft minecraft, @NotNull SkillsScreen screen, int index, @NotNull ItemStack icon, @NotNull SkillNode rootNode, @NotNull ISkillHandler<?> skillHandler, @NotNull Component title) {
        this.minecraft = minecraft;
        this.screen = screen;
        this.skillHandler = skillHandler;
        this.index = index;
        this.icon = icon;
        this.title = title;
        this.root = new SkillNodeScreen(minecraft, screen, this, rootNode, ((SkillHandler<?>) skillHandler));
        this.treeWidth = SkillTree.getTreeWidth(rootNode);
        this.treeHeight = SkillTree.getTreeHeight(rootNode);
        this.background = new ResourceLocation(REFERENCE.MODID, "textures/gui/skills/backgrounds/level.png");
        addNode(this.root);

        recalculateBorders();
        this.scrollX = 0;
        this.scrollY = 20;
    }

    private void recalculateBorders() {
        this.minY = (int) -((this.treeHeight) * this.zoom);
        this.maxY = (int) (20 * this.zoom);

        this.minX = (int) ((-this.treeWidth/2) * this.zoom);
        this.maxX = (int) ((this.treeWidth/2) * this.zoom);

        this.center();
    }

    private void addNode(@NotNull SkillNodeScreen screen) {
        this.nodes.put(screen.getSkillNode(), screen);
        for (SkillNodeScreen child : screen.getChildren()) {
            addNode(child);
        }
    }

    public int getIndex() {
        return index;
    }

    public void drawTab(@NotNull GuiGraphics graphics, int x, int y, boolean selected) {
        int textureX = LEFT_TAB_TEXTURE_X;
        if (this.index > 0) {
            textureX += LEFT_TAB_WIDTH;
        }
        if (this.index == LEFT_TAB_MAX - 1) {
            textureX += LEFT_TAB_WIDTH;
        }
        int textureY = selected ? LEFT_TAB_TEXTURE_Y + LEFT_TAB_HEIGHT : LEFT_TAB_TEXTURE_Y;
        graphics.blit(AdvancementsScreen.TABS_LOCATION, x + getTabX(), y + getTabY(), textureX, textureY, LEFT_TAB_WIDTH, LEFT_TAB_HEIGHT);
    }

    public void drawIcon(GuiGraphics graphics, int x, int y) {
        graphics.renderFakeItem(this.icon, x + getTabX() + 10, y + getTabY() + 5);
    }

    public boolean isMouseOver(int guiLeft, int guiTop, double mouseX, double mouseY) {
        int x = guiLeft + getTabX();
        int y = guiTop + getTabY();
        return mouseX > x && mouseX < x + LEFT_TAB_WIDTH && mouseY > y && mouseY < y + LEFT_TAB_HEIGHT;
    }

    public void drawContents(@NotNull GuiGraphics graphics, int x, int y) {
        PoseStack pose = graphics.pose();

        graphics.enableScissor(x, y, x + SCREEN_WIDTH, y + SCREEN_HEIGHT);
        pose.pushPose();
        pose.translate(x, y, 0);


        int i = getX();
        int j = getY();
        int k = i % 16;
        int l = j % 16;
        pose.scale(this.zoom, this.zoom, 1);

        for (int i1 = -1; i1 <= 15 / this.zoom; ++i1) {
            for (int j1 = -1; j1 <= 12 / this.zoom; ++j1) {
                graphics.blit(this.background, k + 16 * i1, l + 16 * j1, 0.0F, 0.0F, 16, 16, 16, 16);
            }
        }

        this.root.drawConnectivity(graphics, i, j, true);
        this.root.drawConnectivity(graphics, i, j, false);
        this.root.draw(graphics, i, j);
        pose.popPose();

        if (this.minecraft.player.getEffect(ModEffects.OBLIVION.get()) != null) {
            pose.pushPose();
            pose.translate(0.0F, 0.0F, 200.0F);
            graphics.fill(x, y, x + SCREEN_WIDTH, y + SCREEN_HEIGHT, Mth.floor(0.5 * 255.0F) << 24);
            pose.translate(0, 0, 200);
            this.drawDisableText(graphics, x, y);
            pose.popPose();
        }

        graphics.disableScissor();
    }

    public void drawTooltips(@NotNull GuiGraphics graphics, int mouseX, int mouseY) {
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(0.0F, 0.0F, -200.0F);
        graphics.fill(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT, Mth.floor(this.fade * 255.0F) << 24);
        boolean flag = false;
        int scrollX = getX();
        int scrollY = getY();
        if (mouseX >= 0 && mouseX < 235 && mouseY >= 0 && mouseY < 173) {
            for (SkillNodeScreen nodeScreen : this.nodes.values()) {
                if (nodeScreen.isMouseOver(mouseX / this.zoom, mouseY / this.zoom, scrollX, scrollY)) {
                    flag = true;
                    pose.pushPose();
                    pose.scale(this.zoom, this.zoom, 1);
                    nodeScreen.drawHover(graphics, mouseX / this.zoom, mouseY / this.zoom, this.fade, scrollX, scrollY);
                    pose.popPose();
                    break;
                }
            }
        }

        pose.popPose();
        if (flag) {
            this.fade = Mth.clamp(this.fade + 0.02F, 0.0F, 0.3F);
        } else {
            this.fade = Mth.clamp(this.fade - 0.04F, 0.0F, 1.0F);
        }
    }

    public void mouseDragged(double mouseX, double mouseY, int mouseButton, double xDragged, double yDragged) {
        this.scrollX += xDragged;
        this.scrollY += yDragged;
        center();
    }

    private void center() {
        this.scrollX = Mth.clamp(this.scrollX, this.minX, this.maxX);
        this.scrollY = Mth.clamp(this.scrollY, this.minY, this.maxY);
    }

    public Component getTitle() {
        return this.title;
    }

    public ResourceLocation getRootId() {
        return this.root.getSkillNode().getId();
    }

    public ISkillType getRootType() {
        return this.root.getSkillNode().getType();
    }

    private int getX(){
        int centerX = (SCREEN_WIDTH / 2);
        centerX += scrollX;
        centerX /= this.zoom;
        return centerX;
    }

    private int getY() {
        int centerY = 20;
        centerY += scrollY;
        centerY /= this.zoom;
        return centerY;
    }

    private int getTabX() {
        return -LEFT_TAB_WIDTH + 4;
    }

    private int getTabY() {
        return LEFT_TAB_HEIGHT * this.index;
    }

    @Nullable
    public ISkill<?> getSelected(int mouseX, int mouseY) {
        int i = getX();
        int j = getY();
        for (SkillNodeScreen screen : this.nodes.values()) {
            ISkill<?> selected = screen.getSelectedSkill(mouseX / this.zoom, mouseY / this.zoom, i, j);
            if (selected != null) {
                return selected;
            }
        }
        return null;
    }

    public int getRemainingPoints() {
        return this.skillHandler.getLeftSkillPoints();
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        double scrollXP = this.scrollX * this.zoom;
        double scrollYP = this.scrollY * this.zoom;
        this.zoom = (float) (this.zoom + (amount / 25));
        float heightZoom = this.zoom;
        float widthZoom = this.zoom;
        if (this.zoom * (this.treeHeight) < (SCREEN_HEIGHT)) {
            heightZoom = Math.max(this.zoom, (float) (SCREEN_HEIGHT) / (this.treeHeight));
        }
        if (this.zoom * this.treeWidth < (SCREEN_WIDTH - 20)) {
            widthZoom = Math.max(this.zoom, (float) (SCREEN_WIDTH - 20) / (Math.max(60, this.treeWidth)));
        }

        this.zoom = Math.min(heightZoom, widthZoom);
        this.zoom = Math.min(1, this.zoom);

        this.scrollX = scrollXP / this.zoom;
        this.scrollY = scrollYP / this.zoom;

        recalculateBorders();
        return true;
    }

    public void drawDisableText(@NotNull GuiGraphics graphics, int x, int y) {
        Component f = Component.translatable("text.vampirism.skill.unlock_unavailable").withStyle(ChatFormatting.WHITE);

        int tooltipTextWidth = 219;
        int tooltipX = 7 + x;
        int tooltipY = 17 + y;
        int tooltipHeight = this.minecraft.font.lineHeight * 2;
        int backgroundColor = 0xF09b0404;

        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 400);
        graphics.fill(tooltipX, tooltipY, tooltipX + tooltipTextWidth, tooltipY + tooltipHeight, backgroundColor);
        graphics.drawCenteredString(this.minecraft.font, f, tooltipX + tooltipTextWidth/2, tooltipY + tooltipHeight/2 - this.minecraft.font.lineHeight/2, 15728880);
        graphics.pose().popPose();
    }
}
