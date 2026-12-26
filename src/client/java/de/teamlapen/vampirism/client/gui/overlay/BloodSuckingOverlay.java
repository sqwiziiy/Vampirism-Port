package de.teamlapen.vampirism.client.gui.overlay;

import java.lang.ref.WeakReference;

import com.mojang.blaze3d.systems.RenderSystem;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.entity.IBiteableEntity;
import de.teamlapen.vampirism.api.entity.IExtendedCreatureVampirism;
import de.teamlapen.vampirism.client.core.ModKeys;
import de.teamlapen.vampirism.client.renderer.ServerVisualConfig;
import de.teamlapen.vampirism.core.VampirismComponents;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.network.ServerboundSimpleInputPacket;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.EntityHitResult;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import de.teamlapen.vampirism.core.VampirismComponentKeys;

@Environment(EnvType.CLIENT)
public final class BloodSuckingOverlay {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final boolean BLOOD_DEBUG = Boolean.getBoolean("vampirism.bloodDebug");

    private static final ResourceLocation ICONS = new ResourceLocation("vampirism", "textures/gui/icons.png");
    private static final int FEED_TIMER = 20;
    private static final int FEED_FINISH_PENDING = Integer.MIN_VALUE;
    private static int feedTicks = 0;
    private static WeakReference<LocalPlayer> progressPlayer = new WeakReference<>(null);
    private static WeakReference<ClientLevel> progressLevel = new WeakReference<>(null);
    private static int progressTargetId = -1;

    private BloodSuckingOverlay() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            LocalPlayer player = client.player;
            ClientLevel level = client.level;
            if (player == null || level == null || !player.isAlive()) {
                feedTicks = 0;
                progressPlayer = new WeakReference<>(null);
                progressLevel = new WeakReference<>(null);
                progressTargetId = -1;
                return;
            }
            VampirePlayer vampire = VampirePlayer.getOpt(player).orElse(null);
            if (vampire == null || !vampire.isSuckingBlood()) {
                feedTicks = 0;
                progressPlayer = new WeakReference<>(player);
                progressLevel = new WeakReference<>(level);
                progressTargetId = -1;
                return;
            }

            int targetId = vampire.getFeedingTargetId();
            if (progressPlayer.get() != player || progressLevel.get() != level
                    || (progressTargetId != FEED_FINISH_PENDING && progressTargetId != targetId)) {
                feedTicks = 0;
                progressPlayer = new WeakReference<>(player);
                progressLevel = new WeakReference<>(level);
                progressTargetId = targetId;
            }
            if (feedTicks >= FEED_TIMER) {
                feedTicks = 0;
            } else {
                feedTicks++;
            }
            if (progressTargetId != FEED_FINISH_PENDING && feedTicks > 0 && feedTicks % 5 == 0
                    && ModKeys.SUCK != null && ModKeys.SUCK.isDown()) {
                if (!(client.hitResult instanceof EntityHitResult hit) || hit.getEntity().getId() != targetId) {
                    VampirismModFabric.dispatcher.sendToServer(
                            new ServerboundSimpleInputPacket(ServerboundSimpleInputPacket.Type.FINISH_SUCK_BLOOD));
                    progressTargetId = FEED_FINISH_PENDING;
                }
            }
        });
        HudRenderCallback.EVENT.register((graphics, tickDelta) -> render(graphics));
    }

    private static void render(@NotNull GuiGraphics graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null || minecraft.options.hideGui) {
            return;
        }
        if (!minecraft.options.getCameraType().isFirstPerson()
                || minecraft.gameMode == null
                || minecraft.gameMode.getPlayerMode() == GameType.SPECTATOR) {
            return;
        }

        VampirePlayer vampire = VampirePlayer.getOpt(player).orElse(null);
        if (vampire == null || !vampire.isSuckingBlood()) {
            return;
        }

        int width = minecraft.getWindow().getGuiScaledWidth();
        int height = minecraft.getWindow().getGuiScaledHeight();
        if (ServerVisualConfig.showFeedingTargetBloodAmount()) {
            BloodTargetInfo targetInfo = getTargetInfo(player, vampire.getFeedingTargetId());
            if (targetInfo != null) renderBloodAmount(graphics, minecraft, width, height, targetInfo);
        }
        renderFeedProgress(graphics, width, height);
    }

    private static void renderBloodFangs(@NotNull GuiGraphics graphics, int width, int height, float percentage, int color) {
        float r = ((color & 0xFF0000) >> 16) / 256F;
        float g = ((color & 0xFF00) >> 8) / 256F;
        float b = (color & 0xFF) / 256F;
        int left = width / 2 - 8;
        int top = height / 2 - 4;

        RenderSystem.enableBlend();
        graphics.setColor(1F, 1F, 1F, 0.7F);
        graphics.blit(ICONS, left, top, 27, 0, 16, 10);
        graphics.setColor(r, g, b, 0.8F);
        int percentageHeight = (int) (10 * percentage);
        graphics.blit(ICONS, left, top + (10 - percentageHeight), 27, 10 - percentageHeight, 16, percentageHeight);
        graphics.setColor(1F, 1F, 1F, 1F);
        RenderSystem.disableBlend();
    }

    private static void renderFeedProgress(@NotNull GuiGraphics graphics, int width, int height) {
        int x = width / 2 - 8;
        int y = height / 2 + 12;
        int progressWidth = (int) ((feedTicks / (float) FEED_TIMER) * 14.0F) + 2;
        graphics.blit(ICONS, x, y, 0, 19, 16, 2);
        graphics.blit(ICONS, x, y, 16, 19, progressWidth, 2);
    }

    private static void renderBloodAmount(@NotNull GuiGraphics graphics, @NotNull Minecraft minecraft,
                                          int width, int height, @NotNull BloodTargetInfo info) {
        int barWidth = 36;
        int x = width / 2 - barWidth / 2;
        int y = height / 2 + 17;
        int filled = Math.round((barWidth - 2) * Mth.clamp(info.relative, 0F, 1F));
        int fillColor = info.color == 0x099022 ? 0xCC229933 : 0xCCAA1111;
        graphics.fill(x, y, x + barWidth, y + 5, 0x99000000);
        graphics.fill(x + 1, y + 1, x + 1 + filled, y + 4, fillColor);
        if (info.current >= 0 && info.max > 0) {
            String text = info.current + "/" + info.max;
            graphics.drawString(minecraft.font, text, width / 2 - minecraft.font.width(text) / 2, y + 7, 0xFFE6E6E6, true);
        }
    }

    private static @Nullable BloodTargetInfo getTargetInfo(@NotNull LocalPlayer player, int targetId) {
        Entity entity = player.level().getEntity(targetId);
        if (entity == null) {
            return null;
        }
        if (entity instanceof Player target) {
            VampirePlayer targetVampire = VampirePlayer.getOpt(target).orElse(null);
            if (targetVampire != null && targetVampire.getLevel() > 0) {
                int blood = targetVampire.getBloodLevel();
                int maxBlood = targetVampire.getBloodStats().getMaxBlood();
                return new BloodTargetInfo(maxBlood <= 0 ? 0F : blood / (float) maxBlood, blood, maxBlood, 0xFF0000);
            }
            int food = target.getFoodData().getFoodLevel();
            return new BloodTargetInfo(food / 20F, food, 20, 0xFF0000);
        }
        if (entity instanceof PathfinderMob mob) {
            IExtendedCreatureVampirism creature = VampirismComponentKeys.EXTENDED_CREATURE.getNullable(mob);
            if (creature != null) {
                int blood = creature.getBlood();
                int maxBlood = creature.getMaxBlood();
                int color = creature.hasPoisonousBlood() ? 0x099022 : 0xFF0000;
                if (BLOOD_DEBUG && feedTicks == 0) {
                    LOGGER.info("[VAMPIRISM BLOOD DEBUG] blood_entity_state side=client entity={} type={} current={} max={} source=overlay",
                            mob.getUUID(),
                            net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()),
                            blood,
                            maxBlood);
                    LOGGER.info("[VAMPIRISM BLOOD DEBUG] blood_regression_guard case=client_display result={}",
                            (maxBlood > 0 && blood >= 0 && blood <= maxBlood) ? "pass" : "fail");
                }
                return new BloodTargetInfo(maxBlood <= 0 ? 0F : blood / (float) maxBlood, blood, maxBlood, color);
            }
        }
        if (entity instanceof IBiteableEntity biteable) {
            return new BloodTargetInfo(biteable.getBloodLevelRelative(), -1, -1, 0xFF0000);
        }
        return null;
    }

    private record BloodTargetInfo(float relative, int current, int max, int color) {
    }
}
