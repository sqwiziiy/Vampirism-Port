package de.teamlapen.vampirism.client.gui.screens;

import de.teamlapen.lib.lib.client.gui.screens.radialmenu.IRadialMenuSlot;
import de.teamlapen.lib.lib.client.gui.screens.radialmenu.RadialMenu;
import de.teamlapen.lib.lib.client.gui.screens.radialmenu.RadialMenuSlot;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.api.entity.player.actions.IAction;
import de.teamlapen.vampirism.api.entity.player.actions.IActionHandler;
import de.teamlapen.vampirism.api.entity.player.actions.ILastingAction;
import de.teamlapen.vampirism.client.ClientConfigHelper;
import de.teamlapen.vampirism.client.core.ModKeys;
import de.teamlapen.vampirism.client.gui.screens.radial.DualSwitchingRadialMenu;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.actions.ActionHandler;
import de.teamlapen.vampirism.network.ServerboundToggleActionPacket;
import de.teamlapen.vampirism.util.RegUtil;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Radial menu for selecting and activating vampire/hunter actions during gameplay.
 * This is the gameplay screen (different from EditSelectActionScreen which is for configuration).
 */
@Environment(EnvType.CLIENT)
public class SelectActionRadialScreen<T extends IFactionPlayer<T>> extends DualSwitchingRadialMenu<IAction<?>> {

    private static final Logger LOGGER = LoggerFactory.getLogger(SelectActionRadialScreen.class);
    private static final Map<ResourceLocation, String> LAST_DEBUG_STATES = new HashMap<>();

    private final IActionHandler<?> actionHandler;
    private final T player;

    private SelectActionRadialScreen(T player, List<IAction<?>> actions, KeyMapping keyMapping) {
        super(getRadialMenu(player, actions), keyMapping, SelectMinionTaskRadialScreen::show);
        this.actionHandler = player.getActionHandler();
        this.player = player;
    }

    public static void show() {
        show(ModKeys.ACTION);
    }

    public static void show(KeyMapping keyMapping) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            LOGGER.warn("Cannot open action menu - player is null");
            return;
        }

        FactionPlayerHandler.getOpt(mc.player)
                .flatMap(FactionPlayerHandler::getCurrentFactionPlayer)
                .ifPresentOrElse(factionPlayer -> {
                    IPlayableFaction<?> faction = factionPlayer.getFaction();
                    
                    // Phase 23D: Safe access to ClientConfigHelper with fallback
                    List<IAction<?>> allActions;
                    try {
                        allActions = ClientConfigHelper.getActionOrder(faction);
                    } catch (Exception e) {
                        LOGGER.error("Failed to load action order from ClientConfigHelper - using default", e);
                        allActions = ClientConfigHelper.getDefaultActionOrder(faction);
                    }
                    
                    List<IAction<?>> actions = allActions.stream()
                            .filter(f -> {
                                boolean unlocked = ((IActionHandler) factionPlayer.getActionHandler()).isActionUnlocked(f);
                                ResourceLocation actionId = RegUtil.id(f);
                                if (Boolean.getBoolean("vampirism.skillDebug")) {
                                    boolean lord = FactionPlayerHandler.getOpt(mc.player).map(FactionPlayerHandler::getLordLevel).orElse(0) > 0;
                                    LOGGER.info("[VAMPIRISM SKILL DEBUG] lord_action_available player={} action={} unlocked={} lord={} result={}",
                                            mc.player.getGameProfile().getName(), actionId, unlocked, lord, unlocked);
                                    if (actionId.toString().endsWith("lord_speed") || actionId.toString().endsWith("lord_attack_speed")) {
                                        LOGGER.info("[VAMPIRISM SKILL DEBUG] lord_action_radial_visible action={} visible={} reason={}",
                                                actionId, unlocked, unlocked ? "unlocked_in_action_order" : "locked_or_missing");
                                    }
                                }
                                return unlocked;
                            })
                            .collect(Collectors.toList());
                    
                    if (!actions.isEmpty()) {
                        //noinspection rawtypes
                        mc.setScreen(new SelectActionRadialScreen(factionPlayer, actions, keyMapping));
                    } else {
                        mc.player.displayClientMessage(Component.translatable("text.vampirism.no_actions"), true);
                        mc.setScreen(null);
                    }
                }, () -> {});
    }

    private static <T extends IFactionPlayer<T>> RadialMenu<IAction<?>> getRadialMenu(T player, List<IAction<?>> actions) {
        List<IRadialMenuSlot<IAction<?>>> parts = actions.stream()
                .map(a -> (IRadialMenuSlot<IAction<?>>)new RadialMenuSlot<IAction<?>>(a.getName(), a, Collections.emptyList()))
                .toList();
        return new RadialMenu<>((i) -> {
            if (i < 0 || i >= parts.size()) {
                return;
            }
            selectAction(player, parts.get(i).primarySlotIcon());
        }, parts, SelectActionRadialScreen::drawActionPart, 0);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static <T extends IFactionPlayer<T>> void selectAction(T player, IAction<?> action) {
        IActionHandler actionHandler = (IActionHandler) player.getActionHandler();
        float actionPercentage = actionHandler.getPercentageForAction((IAction) action);
        boolean isActive = action instanceof ILastingAction<?> lasting
                && actionHandler.isActionActive((ILastingAction) lasting);
        IAction.PERM perm = ((IAction<T>) action).canUse(player);
        if (!isActive && actionPercentage <= 0 && perm != IAction.PERM.ALLOWED) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                mc.player.playSound(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 0.7F, 0.8F);
            }
            return;
        }
        actionHandler.setSelectedAction((IAction) action);
        Minecraft mc = Minecraft.getInstance();
        VampirismModFabric.dispatcher.sendToServer(ServerboundToggleActionPacket.createFromRaytrace(RegUtil.id(action), mc.hitResult));
    }

    private static void drawActionPart(IAction<?> action, GuiGraphics graphics, int posX, int posY, int size, boolean transparent) {
        ResourceLocation id = RegUtil.id(action);
        ResourceLocation texture = new ResourceLocation(id.getNamespace(), "textures/actions/" + id.getPath() + ".png");
        graphics.setColor(1, 1, 1, 1);
        graphics.blit(texture, posX, posY, 0, 0, 0, 16, 16, 16, 16);
    }

    @Override
    public void drawSlice(IRadialMenuSlot<IAction<?>> slot, boolean highlighted, GuiGraphics buffer, float x, float y, float z, float radiusIn, float radiusOut, float startAngle, float endAngle, int r, int g, int b, int a) {
        IAction<?> action = slot.primarySlotIcon();
        float actionPercentage = actionHandler.getPercentageForAction((IAction) action);
        float originalPercentage = actionPercentage;
        boolean isActive = action instanceof ILastingAction<?> lasting
                && ((IActionHandler<T>) actionHandler).isActionActive((ILastingAction<T>) lasting);
        IAction.PERM canUse = ((IAction<T>) action).canUse(this.player);
        boolean percentageOverwritten = false;
        if (!isActive && actionPercentage <= 0 && canUse != IAction.PERM.ALLOWED) {
            actionPercentage = -1;
            percentageOverwritten = originalPercentage != actionPercentage;
        }
        String finalState = actionPercentage > 0 ? "YELLOW_ACTIVE"
                : originalPercentage < 0 ? "RED_COOLDOWN"
                : actionPercentage < 0 ? "RED_DISALLOWED"
                : "IDLE";
        ResourceLocation actionId = RegUtil.id(action);
        String debugState = finalState + ":" + originalPercentage + ":" + isActive + ":" + canUse + ":" + percentageOverwritten;
        boolean stateChanged = !debugState.equals(LAST_DEBUG_STATES.put(actionId, debugState));
        boolean selected = action.equals(this.actionHandler.getSelectedAction());
        if (ActionHandler.isActionDebugEnabled() && (highlighted || selected || originalPercentage != 0F || stateChanged)) {
            LOGGER.info(
                    "{} side=CLIENT_RADIAL action_id={} percentage={} final_percentage={} isActionActive={} canUse={} final_color_state={} percentage_overwritten={} highlighted={} selected={} state_changed={}",
                    ActionHandler.debugPrefix(),
                    actionId,
                    originalPercentage,
                    actionPercentage,
                    isActive,
                    canUse,
                    finalState,
                    percentageOverwritten,
                    highlighted,
                    selected,
                    stateChanged
            );
        }
        if (actionPercentage == 0) {
            if (action.equals(this.actionHandler.getSelectedAction())) {
                super.drawSlice(slot, true, buffer, x, y, z, radiusIn, radiusOut, startAngle, endAngle, 63, 161, 191, 100);
            } else {
                super.drawSlice(slot, highlighted, buffer, x, y, z, radiusIn, radiusOut, startAngle, endAngle, r, g, b, 100);
            }
        } else if(actionPercentage > 0) {
            int color = highlighted ? 200 : 160;
            super.drawSlice(slot, true, buffer, x, y, z, radiusIn, radiusOut, startAngle, endAngle, color, color, 60, 100);
            super.drawSlice(slot, true, buffer, x, y, z, radiusIn, radiusIn + ((radiusOut - radiusIn) * actionPercentage), startAngle, endAngle, color, color, 60, 100);
        } else {
            int color = highlighted ? 200 : 160;
            super.drawSlice(slot, true, buffer, x, y, z, radiusIn, radiusOut, startAngle, endAngle, color, 60, 60, 100);
            super.drawSlice(slot, true, buffer, x, y, z, radiusIn, radiusIn + ((radiusOut - radiusIn) * -actionPercentage), startAngle, endAngle, color, 60, 60, 100);
        }
    }
}
