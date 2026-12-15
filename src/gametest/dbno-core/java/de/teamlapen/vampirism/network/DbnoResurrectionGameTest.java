package de.teamlapen.vampirism.network;

import com.mojang.authlib.GameProfile;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.core.ModAttributes;
import de.teamlapen.vampirism.core.ModStats;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.level.GameType;

import java.util.UUID;

/** Exercises the registered server input handler with a ticking, registered survival player fixture. */
public final class DbnoResurrectionGameTest {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void serverboundResurrectAppliesOnceAfterActualTimerExpiry(GameTestHelper helper) {
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "dbno-resurrection"));
        helper.getLevel().getServer().getPlayerList().placeNewPlayer(
                new Connection(PacketFlow.SERVERBOUND), player);
        player.setGameMode(GameType.SURVIVAL);
        FactionPlayerHandler faction = FactionPlayerHandler.getOpt(player).orElseThrow();
        helper.assertTrue(faction.setFactionAndLevel(VReference.VAMPIRE_FACTION, 1),
                "the registered production faction transition must succeed");
        VampirePlayer vampire = (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(player);
        AttributeInstance duration = player.getAttribute(ModAttributes.DBNO_DURATION);
        helper.assertTrue(duration != null, "registered player must have the DBNO duration attribute");
        duration.setBaseValue(10.0D);
        CompoundTag bloodFixture = new CompoundTag();
        bloodFixture.putInt("bloodLevel", 8);
        vampire.readFromNbt(bloodFixture);
        player.setHealth(1.0F);
        int initialDeaths = player.getStats().getValue(Stats.CUSTOM.get(Stats.DEATHS));
        int initialResurrections = player.getStats().getValue(Stats.CUSTOM.get(ModStats.resurrected));

        helper.runAfterDelay(61, () -> {
            helper.assertTrue(Integer.parseInt(readSpawnProtection(player)) <= 0,
                    "the registered survival player must naturally finish spawn protection");
            helper.assertTrue(player.hurt(helper.getLevel().damageSources().magic(), 20.0F),
                    "registered ordinary damage must be accepted");
            helper.assertTrue(player.isAlive() && vampire.isDBNO() && vampire.getDbnoTimer() > 0
                            && Math.abs(player.getHealth() - 0.5F) < 0.001F,
                    "the first real hit must enter a positive-timer DBNO episode");

            ServerboundSimpleInputPacket.handle(
                    new ServerboundSimpleInputPacket(ServerboundSimpleInputPacket.Type.RESURRECT), player);
            helper.assertTrue(player.isAlive() && vampire.isDBNO() && vampire.getDbnoTimer() > 0
                            && vampire.getBloodLevel() == 8
                            && player.getStats().getValue(Stats.CUSTOM.get(ModStats.resurrected)) == initialResurrections,
                    "the production handler must reject early resurrection without blood, health, or stat mutation");

            helper.runAfterDelay(12, () -> {
                helper.assertTrue(player.isAlive() && vampire.isDBNO() && vampire.getDbnoTimer() == 0,
                        "normal server ticks must expire the DBNO timer to zero without killing the player");
                ServerboundSimpleInputPacket.handle(
                        new ServerboundSimpleInputPacket(ServerboundSimpleInputPacket.Type.RESURRECT), player);
                helper.assertTrue(player.isAlive() && !vampire.isDBNO() && vampire.getDbnoTimer() == -1
                                && Math.abs(player.getHealth() - 7.0F) < 0.001F
                                && vampire.getBloodLevel() == 1
                                && player.getStats().getValue(Stats.CUSTOM.get(ModStats.resurrected))
                                == initialResurrections + 1
                                && player.getStats().getValue(Stats.CUSTOM.get(Stats.DEATHS)) == initialDeaths,
                        "accepted resurrection must clear DBNO, spend blood, restore health, and award once");

                ServerboundSimpleInputPacket.handle(
                        new ServerboundSimpleInputPacket(ServerboundSimpleInputPacket.Type.RESURRECT), player);
                helper.assertTrue(player.isAlive() && !vampire.isDBNO()
                                && Math.abs(player.getHealth() - 7.0F) < 0.001F
                                && vampire.getBloodLevel() == 1
                                && player.getStats().getValue(Stats.CUSTOM.get(ModStats.resurrected))
                                == initialResurrections + 1
                                && player.getStats().getValue(Stats.CUSTOM.get(Stats.DEATHS)) == initialDeaths,
                        "duplicate handler input after completion must not spend or award again");
                helper.succeed();
            });
        });
    }

    private static String readSpawnProtection(ServerPlayer player) {
        for (Class<?> type = player.getClass(); type != null; type = type.getSuperclass()) {
            try {
                var field = type.getDeclaredField("spawnInvulnerableTime");
                field.setAccessible(true);
                return String.valueOf(field.getInt(player));
            } catch (NoSuchFieldException ignored) {
                // Continue through the mapped player hierarchy.
            } catch (ReflectiveOperationException | RuntimeException error) {
                return "unavailable:" + error.getClass().getSimpleName();
            }
        }
        return "unavailable";
    }
}
