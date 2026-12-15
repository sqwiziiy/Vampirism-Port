package de.teamlapen.vampirism.gametest;

import com.mojang.authlib.GameProfile;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModAttributes;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.core.ModStats;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.level.GameType;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.reflect.Field;
import java.util.UUID;
import java.util.stream.Collectors;

/** Diagnostic only: records the first failed condition in the prior damage fixture. */
public final class DbnoCoreGameTest {
    private static final Logger LOGGER = LogManager.getLogger("RC4-02R-DBNO-DIAGNOSTIC");

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void dbnoDamageFixtureDiagnosticCapturesFirstMismatch(GameTestHelper helper) {
        ServerPlayer control = createRegisteredPlayer(helper, "dbno-control");
        helper.assertTrue(control.isAlive() && !control.isCreative() && !control.isSpectator()
                        && control.gameMode.getGameModeForPlayer() == GameType.SURVIVAL,
                "vanilla control must be a registered survival ServerPlayer");
        control.setHealth(1.0F);
        DamageSource controlSource = helper.getLevel().damageSources().magic();

        ServerPlayer player = createRegisteredPlayer(helper, "dbno-vampire");
        helper.assertTrue(player.isAlive() && !player.isCreative() && !player.isSpectator()
                        && player.gameMode.getGameModeForPlayer() == GameType.SURVIVAL,
                "vampire fixture must be a registered survival ServerPlayer");
        FactionPlayerHandler faction = FactionPlayerHandler.getOpt(player).orElseThrow();
        helper.assertTrue(faction.setFactionAndLevel(VReference.VAMPIRE_FACTION, 1),
                "production faction transition must succeed");
        VampirePlayer vampire = (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(player);
        AttributeInstance duration = player.getAttribute(ModAttributes.DBNO_DURATION);
        helper.assertTrue(duration != null, "registered player must have DBNO duration attribute");
        duration.setBaseValue(1.0D);
        player.setHealth(1.0F);
        DamageSource source = helper.getLevel().damageSources().magic();
        helper.assertTrue(helper.getLevel().players().contains(player)
                        && helper.getLevel().getServer().getPlayerList().getPlayer(player.getUUID()) == player
                        && player.connection != null,
                "registered player must be in world/player list with a connection");
        helper.assertTrue(faction.getCurrentFaction() == VReference.VAMPIRE_FACTION
                        && faction.getCurrentLevel() == 1 && vampire.getLevel() == 1,
                "faction and vampire levels must both be one before damage");

        helper.runAfterDelay(61, () -> {
            helper.assertTrue(helper.getLevel().players().contains(control)
                            && helper.getLevel().getServer().getPlayerList().getPlayer(control.getUUID()) == control
                            && helper.getLevel().players().contains(player)
                            && helper.getLevel().getServer().getPlayerList().getPlayer(player.getUUID()) == player,
                    "synthetic players must remain registered while spawn protection expires");
            log("CONTROL_BEFORE", control, null, controlSource, null);
            helper.assertTrue(Integer.parseInt(readField(control, "spawnInvulnerableTime")) <= 0,
                    "vanilla control must naturally finish the 60-tick spawn protection");
            boolean controlAccepted = control.hurt(controlSource, 20.0F);
            log("CONTROL_AFTER", control, null, controlSource, controlAccepted);
            helper.assertTrue(controlAccepted && !control.isAlive(),
                    "vanilla lethal control must accept ordinary magic damage and die");

            log("VAMPIRE_BEFORE", player, vampire, source, null);
            helper.assertTrue(Integer.parseInt(readField(player, "spawnInvulnerableTime")) <= 0,
                    "vampire fixture must naturally finish the 60-tick spawn protection");
            boolean acceptedDamage = player.hurt(source, 20.0F);
            log("VAMPIRE_AFTER", player, vampire, source, acceptedDamage);
            helper.assertTrue(player.isAlive() && vampire.isDBNO()
                            && vampire.getDbnoTimer() == 1 && Math.abs(player.getHealth() - 0.5F) < 0.001F,
                    "registered lethal magic damage must enter exactly one DBNO episode after spawn protection");
            helper.succeed();
        });
    }

    private static ServerPlayer createRegisteredPlayer(GameTestHelper helper, String syntheticName) {
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(),
                new GameProfile(UUID.randomUUID(), syntheticName));
        helper.getLevel().getServer().getPlayerList().placeNewPlayer(
                new Connection(PacketFlow.SERVERBOUND), player);
        player.setGameMode(GameType.SURVIVAL);
        return player;
    }

    private static void log(String phase, ServerPlayer player, VampirePlayer vampire,
                            DamageSource source, Boolean acceptedDamage) {
        AttributeInstance duration = player.getAttribute(ModAttributes.DBNO_DURATION);
        FactionPlayerHandler faction = FactionPlayerHandler.getOpt(player).orElse(null);
        int deaths = player.getStats().getValue(Stats.CUSTOM.get(Stats.DEATHS));
        int resurrections = player.getStats().getValue(Stats.CUSTOM.get(ModStats.resurrected));
        String damage = "damageKey=" + player.level().registryAccess()
                .registryOrThrow(Registries.DAMAGE_TYPE).getKey(source.type())
                + ",messageId=" + source.getMsgId()
                + ",bypassesInvulnerability=" + source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                + ",direct=" + (source.getDirectEntity() == null ? "none" : source.getDirectEntity().getType())
                + ",entity=" + (source.getEntity() == null ? "none" : source.getEntity().getType());
        String config = VampirismConfig.SERVER.immortalFromDamageSources.get().stream().collect(Collectors.joining(","));
        String factionState = faction == null ? "missing" : String.valueOf(faction.getCurrentFaction()) + ":" + faction.getCurrentLevel();
        String playerState = "registered=" + (player.getServer().getPlayerList().getPlayer(player.getUUID()) == player)
                + ",inWorld=" + player.level().players().contains(player)
                + ",connectionObject=" + (player.connection != null)
                + ",mode=" + player.gameMode.getGameModeForPlayer()
                + ",creative=" + player.isCreative() + ",spectator=" + player.isSpectator()
                + ",alive=" + player.isAlive() + ",deadOrDying=" + player.isDeadOrDying()
                + ",health=" + player.getHealth() + ",maxHealth=" + player.getMaxHealth()
                + ",absorption=" + player.getAbsorptionAmount() + ",armor=" + player.getArmorValue()
                + ",invulnerable=" + player.isInvulnerable()
                + ",spawnInvulnerableTime=" + readField(player, "spawnInvulnerableTime")
                + ",invulnerableTime=" + readField(player, "invulnerableTime")
                + ",hurtTime=" + readField(player, "hurtTime")
                + ",hurtDuration=" + readField(player, "hurtDuration")
                + ",lastHurt=" + readField(player, "lastHurt")
                + ",effects=" + player.getActiveEffects()
                + ",neonatal=" + player.hasEffect(ModEffects.NEONATAL.get())
                + ",hands=" + player.getMainHandItem() + "/" + player.getOffhandItem()
                + ",armorSlots=" + player.getItemBySlot(EquipmentSlot.HEAD) + "/"
                + player.getItemBySlot(EquipmentSlot.CHEST) + "/" + player.getItemBySlot(EquipmentSlot.LEGS)
                + "/" + player.getItemBySlot(EquipmentSlot.FEET)
                + ",deaths=" + deaths + ",resurrected=" + resurrections + ",deathTime=" + player.deathTime;
        String vampireState = vampire == null ? "none" : "level=" + vampire.getLevel()
                + ",dbno=" + vampire.isDBNO() + ",timer=" + vampire.getDbnoTimer()
                + ",durationBase=" + (duration == null ? "missing" : duration.getBaseValue())
                + ",durationEffective=" + (duration == null ? "missing" : duration.getValue())
                + ",durationApi=" + vampire.getDbnoDuration()
                + ",pose=" + player.getPose()
                + ",faction=" + (faction == null ? "missing" : factionState);
        LOGGER.info("DBNO_DIAG phase={} acceptedDamage={} {} {} {} downableConfig={}",
                phase, acceptedDamage, playerState, vampireState, damage, config);
    }

    private static String readField(Object instance, String name) {
        for (Class<?> type = instance.getClass(); type != null; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                return String.valueOf(field.get(instance));
            } catch (NoSuchFieldException ignored) {
                // Continue through the mapped class hierarchy.
            } catch (ReflectiveOperationException | RuntimeException error) {
                return "unavailable:" + error.getClass().getSimpleName();
            }
        }
        return "unavailable";
    }
}
