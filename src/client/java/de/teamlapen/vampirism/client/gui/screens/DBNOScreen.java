package de.teamlapen.vampirism.client.gui.screens;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.network.ServerboundSimpleInputPacket;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/** Client presentation for server-owned DBNO state. Buttons only send validated server requests. */
public final class DBNOScreen extends Screen {
    private Button giveUpButton;
    private Button resurrectButton;
    private int ticksOpen;
    private boolean giveUpRequested;

    public DBNOScreen() {
        super(Component.translatable("gui.vampirism.dbno.title"));
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(DBNOScreen::updateForPlayerState);
    }

    private static void updateForPlayerState(Minecraft client) {
        if (client.player == null) {
            if (client.screen instanceof DBNOScreen) {
                client.setScreen(null);
            }
            return;
        }
        if (!client.player.isAlive()) {
            VampirePlayer.getOpt(client.player).ifPresent(VampirePlayer::clearClientDbnoState);
            if (client.screen instanceof DBNOScreen) {
                client.setScreen(null);
            }
            return;
        }
        java.util.Optional<VampirePlayer> vampire = VampirePlayer.getOpt(client.player);
        vampire.ifPresent(VampirePlayer::onClientDbnoTick);
        boolean downed = vampire.map(VampirePlayer::isDBNO).orElse(false);
        if (downed && !(client.screen instanceof DBNOScreen)) {
            client.setScreen(new DBNOScreen());
        } else if (!downed && client.screen instanceof DBNOScreen) {
            client.setScreen(null);
        }
    }

    @Override
    protected void init() {
        ticksOpen = 0;
        giveUpRequested = false;
        giveUpButton = addRenderableWidget(Button.builder(
                        Component.translatable("gui.vampirism.dbno.die"), button -> {
                            if (!giveUpRequested) {
                                giveUpRequested = true;
                                button.active = false;
                                sendRequest(ServerboundSimpleInputPacket.Type.GIVE_UP);
                            }
                        })
                .bounds(width / 2 - 100, height / 4 + 72, 200, 20)
                .build());
        giveUpButton.active = false;
        resurrectButton = addRenderableWidget(Button.builder(
                        Component.translatable("gui.vampirism.dbno.resurrect"), button -> {
                            VampirePlayer vampire = getVampirePlayer();
                            if (vampire != null && Minecraft.getInstance().getConnection() != null
                                    && vampire.requestDbnoResurrection()) {
                                button.active = false;
                                sendRequest(ServerboundSimpleInputPacket.Type.RESURRECT);
                            }
                        })
                .bounds(width / 2 - 100, height / 4 + 96, 200, 20)
                .build());
        resurrectButton.active = false;
    }

    @Override
    public void tick() {
        super.tick();
        ticksOpen++;
        if (giveUpButton != null) {
            giveUpButton.active = ticksOpen >= 20 && !giveUpRequested;
        }
        if (resurrectButton != null) {
            VampirePlayer vampire = getVampirePlayer();
            resurrectButton.active = vampire != null && vampire.canRequestDbnoResurrection();
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fillGradient(0, 0, width, height, 1615855616, -1602211792);
        graphics.pose().pushPose();
        graphics.pose().scale(2.0F, 2.0F, 2.0F);
        graphics.drawCenteredString(font, title, width / 4, 30, 0xFFFFFF);
        graphics.pose().popPose();

        getDeathMessage().ifPresent(message ->
                graphics.drawCenteredString(font, message, width / 2, 85, 0xFFFFFF));
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 256) {
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private VampirePlayer getVampirePlayer() {
        Player player = Minecraft.getInstance().player;
        return player == null ? null : VampirePlayer.getOpt(player).orElse(null);
    }

    private java.util.Optional<Component> getDeathMessage() {
        Player player = Minecraft.getInstance().player;
        return player == null ? java.util.Optional.empty()
                : VampirePlayer.getOpt(player).map(VampirePlayer::getDbnoMessage);
    }

    private static void sendRequest(ServerboundSimpleInputPacket.Type type) {
        if (Minecraft.getInstance().getConnection() != null) {
            VampirismModFabric.dispatcher.sendToServer(new ServerboundSimpleInputPacket(type));
        }
    }
}
