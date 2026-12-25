package de.teamlapen.vampirism.client.gui.screens.skills;

import com.mojang.blaze3d.systems.RenderSystem;
import de.teamlapen.vampirism.REFERENCE;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.VampirismRegistries;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.api.entity.player.skills.ISkillHandler;
import de.teamlapen.vampirism.api.entity.player.skills.SkillType;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.skills.SkillNode;
import de.teamlapen.vampirism.entity.player.skills.SkillTree;
import de.teamlapen.vampirism.network.ServerboundSimpleInputPacket;
import de.teamlapen.vampirism.network.ServerboundUnlockSkillPacket;
import de.teamlapen.vampirism.util.RegUtil;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.GameNarrator;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.system.NonnullDefault;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Gui screen which displays the skills available to the player and allows them to unlock some.
 * Inspired by Minecraft's new AchievementScreen but vertical
 * <p>
 * relevant classes {@link SkillsScreen} {@link SkillsTabScreen} {@link SkillNodeScreen}
 */
@NonnullDefault
@Environment(EnvType.CLIENT)
public class SkillsScreen extends Screen {
    public static final int SCREEN_WIDTH = 252;
    public static final int SCREEN_HEIGHT = 219;
    private static final ResourceLocation WINDOW_LOCATION = new ResourceLocation(REFERENCE.MODID, "textures/gui/skills/window.png");
    private static final ResourceLocation TABS_LOCATION = new ResourceLocation("textures/gui/advancements/tabs.png");
    private static final Component VERY_SAD_LABEL = Component.translatable("advancements.sad_label");
    private static final Component NO_TABS_LABEL = Component.translatable("gui.vampirism.skill_screen.no_tab");
    private static final Component TITLE = Component.translatable("gui.vampirism.vampirism_menu.skill_screen");
    private static final boolean LORD_DEBUG = Boolean.getBoolean("vampirism.lordDebug");

    @Nullable
    private final IFactionPlayer<?> factionPlayer;
    private final List<SkillsTabScreen> tabs = new ArrayList<>();
    @Nullable
    private final Screen backScreen;
    @Nullable
    private SkillsTabScreen selectedTab;
    @Nullable
    private Button resetSkills;

    private int guiLeft;
    private int guiTop;
    private boolean scrolling;
    @Nullable
    private Vec3 mousePos;
    private boolean clicked;

    public SkillsScreen(@Nullable IFactionPlayer<?> factionPlayer, @Nullable Screen backScreen) {
        super(GameNarrator.NO_TITLE);
        this.factionPlayer = factionPlayer;
        this.backScreen = backScreen;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        assert this.minecraft != null;
        this.tabs.clear();
        this.guiLeft = (this.width - SCREEN_WIDTH) / 2;
        this.guiTop = (this.height - SCREEN_HEIGHT) / 2;

        SkillTree clientTree = SkillTreeHolder.getClientTree();
        if (this.factionPlayer != null && clientTree != null) {
            SkillNode rootNode = clientTree.getRootNodeForFaction(this.factionPlayer.getFaction().getID());
            this.tabs.add(new SkillsTabScreen(this.minecraft, this, 0, new ItemStack(ModItems.VAMPIRE_BOOK), rootNode, this.factionPlayer.getSkillHandler(), Component.translatable("text.vampirism.skills.level")));

            boolean hasFactionLordSkills = this.factionPlayer.getFaction().hasLordSkills();
            int lordLevel = FactionPlayerHandler.getOpt(this.minecraft.player).map(FactionPlayerHandler::getLordLevel)
                    .or(() -> FactionPlayerHandler.getOpt(this.factionPlayer.getRepresentingPlayer()).map(FactionPlayerHandler::getLordLevel))
                    .orElse(0);
            SkillNode lordRootNode = null;
            if (hasFactionLordSkills && lordLevel > 0) {
                lordRootNode = clientTree.getRootNodeForFaction(this.factionPlayer.getFaction().getID(), SkillType.LORD);
                this.tabs.add(new SkillsTabScreen(this.minecraft, this, 1, new ItemStack(ModItems.VAMPIRE_MINION_BINDING), lordRootNode, this.factionPlayer.getSkillHandler(), Component.translatable("text.vampirism.skills.lord")));
            }

            if (LORD_DEBUG) {
                int totalNodes = clientTree.getNodes().size();
                int rootNodes = clientTree.getRootNodes().size();
                int lordRoots = (int) clientTree.getRootNodes().stream().filter(node -> node.getId().getPath().contains("lord")).count();
                int orphanNodes = clientTree.getLastUnresolvedNodeCount();
                int visibleLordSkillCount = lordRootNode == null ? 0 : countSkills(lordRootNode);
                int skillPoints = this.factionPlayer.getSkillHandler().getLeftSkillPoints();
                int maxSkillPoints = this.factionPlayer.getSkillHandler().getMaxSkillPoints();
                int normalSpent = this.factionPlayer.getSkillHandler() instanceof de.teamlapen.vampirism.entity.player.skills.SkillHandler<?> handler ? handler.getSpentSkillPoints(SkillType.LEVEL) : -1;
                int lordSpent = this.factionPlayer.getSkillHandler() instanceof de.teamlapen.vampirism.entity.player.skills.SkillHandler<?> handler ? handler.getSpentSkillPoints(SkillType.LORD) : -1;
                int normalUnlocked = this.factionPlayer.getSkillHandler() instanceof de.teamlapen.vampirism.entity.player.skills.SkillHandler<?> handler ? handler.getEnabledSkillCount(SkillType.LEVEL) : -1;
                int lordUnlocked = this.factionPlayer.getSkillHandler() instanceof de.teamlapen.vampirism.entity.player.skills.SkillHandler<?> handler ? handler.getEnabledSkillCount(SkillType.LORD) : -1;

                VampirismModFabric.LOGGER.info("[VAMPIRISM LORD DEBUG] skill screen open faction={} level={} lordLevel={} maxSkillPoints={} leftSkillPoints={} normalSpent={} lordSpent={} normalUnlocked={} lordUnlocked={} totalNodes={} rootNodes={} lordRoots={} orphanNodes={} visibleLordSkills={}",
                        this.factionPlayer.getFaction().getID(),
                        this.factionPlayer.getLevel(),
                        lordLevel,
                        maxSkillPoints,
                        skillPoints,
                        normalSpent,
                        lordSpent,
                        normalUnlocked,
                        lordUnlocked,
                        totalNodes,
                        rootNodes,
                        lordRoots,
                        orphanNodes,
                        visibleLordSkillCount);
                if (!hasFactionLordSkills) {
                    VampirismModFabric.LOGGER.info("[VAMPIRISM LORD DEBUG] lord tree hidden reason=faction_has_no_lord_skills faction={}", this.factionPlayer.getFaction().getID());
                } else if (lordLevel <= 0) {
                    VampirismModFabric.LOGGER.info("[VAMPIRISM LORD DEBUG] lord tree hidden reason=lord_level_not_unlocked lordLevel={}", lordLevel);
                } else if (lordRootNode == null) {
                    VampirismModFabric.LOGGER.info("[VAMPIRISM LORD DEBUG] lord tree hidden reason=missing_lord_root faction={}", this.factionPlayer.getFaction().getID());
                } else {
                    VampirismModFabric.LOGGER.info("[VAMPIRISM LORD DEBUG] lord tree visible faction={} root={} children={}",
                            this.factionPlayer.getFaction().getID(), lordRootNode.getId(), lordRootNode.getChildren().size());
                }
            }
        }

        if (this.tabs.size() > 0) {
            this.selectedTab = this.tabs.get(this.selectedTab == null ? 0 : this.selectedTab.getIndex());
            if (LORD_DEBUG) {
                VampirismModFabric.LOGGER.info("[VAMPIRISM LORD DEBUG] skill screen selected root selectedTab={} availableTabs={} availableRootIds={}",
                        this.selectedTab.getTitle().getString(),
                        this.tabs.size(),
                        this.tabs.stream().map(SkillsTabScreen::getRootId).map(ResourceLocation::toString).collect(Collectors.joining(",")));
            }
        }

        Component backLabel = Component.translatable("gui.back");
        Component doneLabel = Component.translatable("gui.done");
        Component resetLabel = Component.translatable("text.vampirism.skill.resetall");
        boolean hasResetButton = FactionPlayerHandler.getOpt(minecraft.player)
                .flatMap(FactionPlayerHandler::getCurrentFactionPlayer).isPresent();
        int backWidth = Math.max(56, this.font.width(backLabel) + 16);
        int doneWidth = Math.max(56, this.font.width(doneLabel) + 16);
        int resetWidth = hasResetButton ? Math.max(80, this.font.width(resetLabel) + 16) : 0;
        int buttonCount = (this.backScreen == null ? 0 : 1) + (hasResetButton ? 1 : 0) + 1;
        int totalButtonWidth = (this.backScreen == null ? 0 : backWidth) + resetWidth + doneWidth + (buttonCount - 1) * 4;
        int buttonX = guiLeft + (SCREEN_WIDTH - totalButtonWidth) / 2;
        int resetButtonX = buttonX + (this.backScreen == null ? 0 : backWidth + 4);
        int doneButtonX = resetButtonX + (hasResetButton ? resetWidth + 4 : 0);

        if (this.backScreen != null) {
            this.addRenderableWidget(Button.builder(backLabel, (context) -> {
                this.minecraft.setScreen(this.backScreen);
            }).bounds(buttonX, guiTop + 194, backWidth, 20).build());
        }
        this.addRenderableWidget(Button.builder(doneLabel, (context) -> {
            this.minecraft.setScreen(null);
        }).bounds(doneButtonX, guiTop + 194, doneWidth, 20).build());
        
        this.resetSkills = null;
        if (hasResetButton) {
            resetSkills = this.addRenderableWidget(Button.builder(resetLabel, context -> {
                VampirismModFabric.dispatcher.sendToServer(
                        new ServerboundSimpleInputPacket(ServerboundSimpleInputPacket.Type.RESET_SKILLS));
                // No optimistic inventory or skill changes: the server owns both.
                context.active = false;
            }).bounds(resetButtonX, guiTop + 194, resetWidth, 20).build());
            updateResetButton();
        }
    }

    @Override
    public void tick() {
        super.tick();
        updateResetButton();
    }

    private void updateResetButton() {
        if (resetSkills == null || minecraft == null || minecraft.player == null) {
            return;
        }
        boolean resetting = minecraft.player.hasEffect(ModEffects.OBLIVION.get());
        boolean hasPotion = minecraft.player.getInventory().countItem(ModItems.OBLIVION_POTION) > 0;
        SkillTree tree = SkillTreeHolder.getClientTree();
        boolean canResetSkills = tree != null && FactionPlayerHandler.getOpt(minecraft.player)
                .flatMap(FactionPlayerHandler::getCurrentFactionPlayer)
                .filter(factionPlayer -> factionPlayer.getLevel() >= 2)
                .map(factionPlayer -> tree.getRootNodes().stream()
                        .filter(root -> root.getFaction().equals(factionPlayer.getFaction()))
                        .flatMap(root -> root.getChildren().stream())
                        .flatMap(node -> Arrays.stream(node.getElements()))
                        .anyMatch(factionPlayer.getSkillHandler()::isSkillEnabled))
                .orElse(false);
        resetSkills.active = !resetting && hasPotion && canResetSkills;
        Component tooltip = resetting ? Component.translatable("text.vampirism.skills.reset_in_progress")
                : !hasPotion ? Component.translatable("text.vampirism.skills.reset_req", ModItems.OBLIVION_POTION.getDescription())
                : !canResetSkills ? Component.translatable("text.vampirism.skills.reset_nothing")
                : Component.translatable("text.vampirism.skills.reset_consume", ModItems.OBLIVION_POTION.getDescription());
        resetSkills.setTooltip(Tooltip.create(tooltip));
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(graphics);

        this.renderInside(graphics, mouseX, mouseY, guiLeft, guiTop);
        this.renderWindow(graphics, mouseX, mouseY, guiLeft, guiTop);
        super.render(graphics, mouseX, mouseY, partialTicks);
        this.renderTooltip(graphics, mouseX, mouseY, guiLeft, guiTop);
    }

    public void renderInside(@NotNull GuiGraphics graphics, int mouseX, int mouseY, int x, int y) {
        if (this.selectedTab != null) {
            this.selectedTab.drawContents(graphics, x + 9, y + 18);
        } else {
            graphics.pose().pushPose();
            graphics.pose().translate(x + 9, y + 18, 0);
            graphics.fill(0, 0, SCREEN_WIDTH - 18, SCREEN_HEIGHT - 27, -16777216);
            int i = 117;
            graphics.drawCenteredString(this.font, NO_TABS_LABEL, i, 56 - 9 / 2, -1);
            graphics.drawCenteredString(this.font, VERY_SAD_LABEL, i, 113 - 9, -1);
            graphics.pose().popPose();
        }
    }

    public void renderWindow(@NotNull GuiGraphics graphics, int mouseX, int mouseY, int x, int y) {
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        graphics.blit(WINDOW_LOCATION, x, y, 0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);
        if (this.tabs.size() > 1) {

            for (SkillsTabScreen skillTab : this.tabs) {
                skillTab.drawTab(graphics, x, y, skillTab == this.selectedTab);
            }

            for (SkillsTabScreen skillTab : this.tabs) {
                skillTab.drawIcon(graphics, x, y);
            }
        }
        if (this.selectedTab != null) {
            int remaining = this.selectedTab.getRemainingPoints();
            String value = remaining == Integer.MAX_VALUE ? "∞" : String.valueOf(remaining);
            Component fullPoints = Component.translatable("text.vampirism.skills.points_left", value);
            Component compactPoints = Component.translatable("text.vampirism.skills.points_left_short", value);
            int pointRight = x + SCREEN_WIDTH - 12;
            int titleLeft = x + 8;
            int availableHeaderWidth = pointRight - titleLeft;
            int valueWidth = this.font.width(Component.literal(value));
            SkillTreeRenderLayout.HeaderPlan headerPlan = SkillTreeRenderLayout.headerPlan(
                    this.font.width(TITLE), this.font.width(fullPoints), this.font.width(compactPoints),
                    valueWidth, availableHeaderWidth, 8);
            Component pointsToDraw = switch (headerPlan.pointsPresentation()) {
                case FULL -> fullPoints;
                case COMPACT -> compactPoints;
                case VALUE_ONLY -> Component.literal(value);
            };
            var visibleTitle = Language.getInstance().getVisualOrder(this.font.substrByWidth(TITLE, headerPlan.titleMaxWidth()));
            graphics.drawString(this.font, visibleTitle, titleLeft, y + 6, 4210752, false);
            graphics.drawString(this.font, pointsToDraw, pointRight - this.font.width(pointsToDraw), y + 6, 4210752, false);
            if (LORD_DEBUG && this.minecraft.level != null && this.minecraft.level.getGameTime() % 40L == 0L) {
                VampirismModFabric.LOGGER.info("[VAMPIRISM LORD DEBUG] skill screen render selected root={} selected type={} top label='{}' leftPoints={}",
                        this.selectedTab.getRootId(), this.selectedTab.getRootType().getRegistryName(), pointsToDraw.getString(), remaining);
            }
        }
        if (this.selectedTab == null) {
            graphics.drawString(this.font, TITLE, x + 8, y + 6, 4210752, false);
        }
    }

    public void renderTooltip(@NotNull GuiGraphics graphics, int mouseX, int mouseY, int guiLeft, int guiTop) {
        if (this.minecraft.player.getEffect(ModEffects.OBLIVION.get()) != null) return;
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        if (this.selectedTab != null) {
            graphics.pose().pushPose();
            graphics.pose().translate((float) (guiLeft + 9), (float) (guiTop + 18), 400.0F);
            this.selectedTab.drawTooltips(graphics, mouseX - guiLeft - 9, mouseY - guiTop - 18);
            graphics.pose().popPose();
        }

        if (this.tabs.size() > 1) {
            for (SkillsTabScreen tabScreen : this.tabs) {
                if (tabScreen.isMouseOver(guiLeft, guiTop, mouseX, mouseY)) {
                    graphics.renderTooltip(this.minecraft.font, tabScreen.getTitle(), mouseX, mouseY);
                }
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (scrolling) {
            scrolling = false;
        }
        if (button == 0) {
            this.clicked = true;
            this.mousePos = new Vec3(mouseX, mouseY, 0);
            for (SkillsTabScreen tab : this.tabs) {
                if (tab != this.selectedTab && tab.isMouseOver(this.guiLeft, this.guiTop, mouseX, mouseY)) {
                    this.selectedTab = tab;
                    break;
                }
            }
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        if (this.selectedTab != null && this.minecraft.player.getEffect(ModEffects.OBLIVION.get()) == null) {
            return this.selectedTab.mouseScrolled(mouseX, mouseY, amount);
        }
        return super.mouseScrolled(mouseX, mouseY, amount);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) {
            if (this.clicked) {
                if (!this.scrolling || (this.mousePos != null && this.mousePos.distanceTo(new Vec3(mouseX, mouseY, 0)) < 5)) {
                    unlockSkill(mouseX, mouseY);
                }
            }
            this.clicked = false;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int mouseButton, double xDragged, double yDragged) {
        this.scrolling = true;
        if (this.selectedTab != null && this.minecraft.player.getEffect(ModEffects.OBLIVION.get()) == null) {
            this.selectedTab.mouseDragged(mouseX, mouseY, mouseButton, xDragged, yDragged);
        }
        return super.mouseDragged(mouseX, mouseY, mouseButton, xDragged, yDragged);
    }

    private void unlockSkill(double mouseX, double mouseY) {
        ISkill<?> selected = selectedTab != null ? selectedTab.getSelected((int) (mouseX - guiLeft - 9), (int) (mouseY - guiTop - 18)) : null;
        
        // Phase 22E: Debug logging for skill purchase
        if (this.factionPlayer != null) {
            int currentPoints = this.factionPlayer.getSkillHandler().getLeftSkillPoints();
            if (LORD_DEBUG) {
                VampirismModFabric.LOGGER.info("[VAMPIRISM LORD DEBUG] skill purchase client attempt selectedRoot={} selectedRootType={} leftPoints={} selectedSkill={} selectedSkillType={} canBuy={}",
                        selectedTab != null ? selectedTab.getRootId() : "none",
                        selectedTab != null ? selectedTab.getRootType().getRegistryName() : "none",
                        currentPoints,
                        selected != null ? RegUtil.id(selected) : "NULL",
                        selected != null ? selected.getType().getRegistryName() : "NULL",
                        selected != null && canUnlockSkill(selected));
            }
        }
        
        if (selected != null) {
            if (canUnlockSkill(selected)) {
                // Phase 22E FIX: Use VampirismModFabric.dispatcher instead of direct Fabric API
                VampirismModFabric.dispatcher.sendToServer(new ServerboundUnlockSkillPacket(RegUtil.id(selected)));
                playSoundEffect(SoundEvents.PLAYER_LEVELUP, 0.7F);
            } else {
                playSoundEffect(SoundEvents.NOTE_BLOCK_BASS.value(), 0.5F);
            }
        }
    }

    private boolean canUnlockSkill(@NotNull ISkill skill) {
        if (this.factionPlayer == null) return false;
        return this.factionPlayer.getSkillHandler().canSkillBeEnabled(skill) == ISkillHandler.Result.OK;
    }

    private void playSoundEffect(@NotNull SoundEvent event, float pitch) {
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(event, 1.0F));
    }

    private static int countSkills(@NotNull SkillNode node) {
        int count = node.getElements().length;
        for (SkillNode child : node.getChildren()) {
            count += countSkills(child);
        }
        return count;
    }
}
