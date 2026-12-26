package de.teamlapen.vampirism.config;

import com.mojang.authlib.GameProfile;
import de.teamlapen.vampirism.api.entity.EntityClassType;
import de.teamlapen.vampirism.api.entity.actions.EntityActionTier;
import de.teamlapen.vampirism.api.entity.player.skills.ISkillHandler;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.core.ModRefinements;
import de.teamlapen.vampirism.entity.player.refinements.Refinement;
import de.teamlapen.vampirism.entity.player.vampire.actions.DarkBloodProjectileAction;
import de.teamlapen.vampirism.entity.vampire.action.DarkProjectileEntityAction;
import net.minecraft.SharedConstants;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Exercises the actual WORLD session and production loader against temporary, locked
 * level-storage roots and the two real cooldown consumers. No game loop, EULA, network,
 * GL, player account or Minecraft world is started. Only the server lifecycle fields
 * that the editor uses are initialized on an otherwise unconstructed IntegratedServer.
 */
class ProjectileConfigWorldRejoinTest {
    @TempDir Path temp;

    @BeforeAll
    static void bootstrapVanilla() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @AfterEach
    void restoreRuntimeConfig() {
        VampirismConfig.resetServerSettings();
    }

    @Test
    void npcAndPlayerSettingsPersistAcrossWorldRejoinButRemainIndependent() throws Exception {
        var roots = LevelStorageSource.createDefault(Files.createDirectory(temp.resolve("saves")));
        var mobAction = new DarkProjectileEntityAction<>(EntityActionTier.Medium, EntityClassType.Assassin);
        var playerAction = new DarkBloodProjectileAction();
        var originalSupplier = ModRefinements.DARK_BLOOD_PROJECTILE_AOE;
        ModRefinements.DARK_BLOOD_PROJECTILE_AOE = Refinement::new;
        try {
            IVampirePlayer noRefinements = playerWithoutRefinements();
            ConfigEditSession stale;
            Path file;
            try (var access = roots.createAccess("world-a")) {
                IntegratedServer first = fixture(access);
                startConfig(first);
                stale = ConfigEditSession.open(ConfigEditSession.Scope.WORLD, first);
                file = ConfigEditSession.worldConfigPath(first.getWorldPath(LevelResource.ROOT));
                assertEquals(200, mobAction.getCooldown(1));
                assertEquals(80, playerAction.getCooldown(noRefinements));
                stale.save(Map.of("balance.eaDarkProjectileDamage", "100", "balance.eaDarkProjectileIndirectDamage", "100",
                        "balance.eaDarkProjectileCooldown", "1"));
                var saved = ConfigPropertiesFile.parse(Files.readAllBytes(file));
                assertEquals("100.0", saved.getProperty("balance.eaDarkProjectileDamage"));
                assertEquals("100.0", saved.getProperty("balance.eaDarkProjectileIndirectDamage"));
                assertEquals("1", saved.getProperty("balance.eaDarkProjectileCooldown"));
                assertEquals("6.0", saved.getProperty("balance.vaDarkBloodProjectileDamage"));
                assertEquals(4.0, Double.parseDouble(saved.getProperty("balance.vaDarkBloodProjectileCooldownSeconds")));
                assertEquals(200, mobAction.getCooldown(1), "settings are pending until world rejoin");
                stopConfig(first);
            }
            try (var access = roots.createAccess("world-a")) {
                IntegratedServer second = fixture(access);
                startConfig(second);
                assertThrows(IOException.class, () -> stale.save(Map.of("balance.eaDarkProjectileDamage", "99")));
                assertEquals(100.0, VampirismConfig.BALANCE.eaDarkProjectileDamage.get());
                assertEquals(100.0, VampirismConfig.BALANCE.eaDarkProjectileIndirectDamage.get());
                assertEquals(20, mobAction.getCooldown(1));
                assertEquals(6.0, VampirismConfig.BALANCE.vaDarkBloodProjectileDamage.get());
                assertEquals(4.0, VampirismConfig.BALANCE.vaDarkBloodProjectileCooldown.get());
                assertEquals(80, playerAction.getCooldown(noRefinements), "NPC options must not change player action");
                ConfigEditSession editor = ConfigEditSession.open(ConfigEditSession.Scope.WORLD, second);
                assertEquals("100.0", editor.values().get("balance.eaDarkProjectileDamage"));
                editor.save(Map.of("balance.vaDarkBloodProjectileDamage", "95", "balance.vaDarkBloodProjectileCooldownSeconds", "2"));
                assertEquals(80, playerAction.getCooldown(noRefinements));
                stopConfig(second);
            }
            try (var access = roots.createAccess("world-b")) {
                IntegratedServer other = fixture(access);
                startConfig(other);
                assertEquals(200, mobAction.getCooldown(1));
                assertEquals(80, playerAction.getCooldown(noRefinements));
                assertEquals(5.0, VampirismConfig.BALANCE.eaDarkProjectileDamage.get());
                assertEquals(6.0, VampirismConfig.BALANCE.vaDarkBloodProjectileDamage.get());
                stopConfig(other);
            }
            try (var access = roots.createAccess("world-a")) {
                IntegratedServer reopened = fixture(access);
                startConfig(reopened);
                assertEquals(100.0, VampirismConfig.BALANCE.eaDarkProjectileDamage.get());
                assertEquals(100.0, VampirismConfig.BALANCE.eaDarkProjectileIndirectDamage.get());
                assertEquals(20, mobAction.getCooldown(1));
                assertEquals(95.0, VampirismConfig.BALANCE.vaDarkBloodProjectileDamage.get());
                assertEquals(2.0, VampirismConfig.BALANCE.vaDarkBloodProjectileCooldown.get());
                assertEquals(40, playerAction.getCooldown(noRefinements));
                stopConfig(reopened);
            }
        } finally {
            ModRefinements.DARK_BLOOD_PROJECTILE_AOE = originalSupplier;
        }
    }

    @Test
    void fractionalPlayerCooldownPersistsAtHalfSecondAndOneTickFloor() throws Exception {
        var roots = LevelStorageSource.createDefault(Files.createDirectory(temp.resolve("saves")));
        var mobAction = new DarkProjectileEntityAction<>(EntityActionTier.Medium, EntityClassType.Assassin);
        var playerAction = new DarkBloodProjectileAction();
        var originalSupplier = ModRefinements.DARK_BLOOD_PROJECTILE_AOE;
        ModRefinements.DARK_BLOOD_PROJECTILE_AOE = Refinement::new;
        String key = "balance.vaDarkBloodProjectileCooldownSeconds";
        try {
            IVampirePlayer noRefinements = playerWithoutRefinements();
            try (var access = roots.createAccess("world")) {
                IntegratedServer first = fixture(access);
                startConfig(first);
                ConfigEditSession editor = ConfigEditSession.open(ConfigEditSession.Scope.WORLD, first);
                assertEquals(4.0, VampirismConfig.BALANCE.vaDarkBloodProjectileCooldown.get());
                assertEquals(80, playerAction.getCooldown(noRefinements));
                editor.save(Map.of(key, "0.5"));
                assertEquals("0.5", editor.values().get(key));
                assertEquals(4.0, VampirismConfig.BALANCE.vaDarkBloodProjectileCooldown.get());
                assertEquals(80, playerAction.getCooldown(noRefinements));
                stopConfig(first);
            }
            try (var access = roots.createAccess("world")) {
                IntegratedServer second = fixture(access);
                startConfig(second);
                assertEquals(0.5, VampirismConfig.BALANCE.vaDarkBloodProjectileCooldown.get());
                assertEquals(10, playerAction.getCooldown(noRefinements));
                assertEquals(200, mobAction.getCooldown(1));
                assertEquals(5.0, VampirismConfig.BALANCE.eaDarkProjectileDamage.get());
                assertEquals(2.0, VampirismConfig.BALANCE.eaDarkProjectileIndirectDamage.get());
                ConfigEditSession editor = ConfigEditSession.open(ConfigEditSession.Scope.WORLD, second);
                Path file = ConfigEditSession.worldConfigPath(second.getWorldPath(LevelResource.ROOT));
                byte[] before = Files.readAllBytes(file);
                assertThrows(IllegalArgumentException.class, () -> editor.save(Map.of(key, "0.049")));
                assertArrayEquals(before, Files.readAllBytes(file));
                editor.save(Map.of(key, "0.05"));
                assertEquals("0.05", ConfigPropertiesFile.parse(Files.readAllBytes(file)).getProperty(key));
                assertEquals(10, playerAction.getCooldown(noRefinements), "No hot reload before world rejoin");
                stopConfig(second);
            }
            try (var access = roots.createAccess("world")) {
                IntegratedServer third = fixture(access);
                startConfig(third);
                assertEquals(0.05, VampirismConfig.BALANCE.vaDarkBloodProjectileCooldown.get());
                assertEquals(1, playerAction.getCooldown(noRefinements));
                assertEquals(200, mobAction.getCooldown(1), "Fractional player cooldown does not change NPC action");
                assertEquals(6.0, VampirismConfig.BALANCE.vaDarkBloodProjectileDamage.get());
                stopConfig(third);
            }
        } finally {
            ModRefinements.DARK_BLOOD_PROJECTILE_AOE = originalSupplier;
        }
    }

    @Test
    void worldSessionCannotWriteFromWrongThreadOrAfterOpeningLan() throws Exception {
        var roots = LevelStorageSource.createDefault(Files.createDirectory(temp.resolve("saves")));
        try (var access = roots.createAccess("private")) {
            IntegratedServer server = fixture(access);
            startConfig(server);
            var editor = ConfigEditSession.open(ConfigEditSession.Scope.WORLD, server);
            Path file = ConfigEditSession.worldConfigPath(server.getWorldPath(LevelResource.ROOT));
            byte[] baseline = Files.readAllBytes(file);
            AtomicReference<Throwable> offThread = new AtomicReference<>();
            Thread foreign = new Thread(() -> {
                try { editor.save(Map.of("balance.vaDarkBloodProjectileDamage", "35")); }
                catch (Throwable rejected) { offThread.set(rejected); }
            });
            foreign.start();
            foreign.join();
            assertInstanceOf(IOException.class, offThread.get());
            assertArrayEquals(baseline, Files.readAllBytes(file));

            // Change only the real IntegratedServer field read by its isPublished() predicate.
            set(IntegratedServer.class, server, "publishedPort", 25565);
            assertTrue(server.isPublished());
            assertFalse(ConfigEditSession.canEditWorld(server));
            assertThrows(IOException.class, () -> ConfigEditSession.open(ConfigEditSession.Scope.WORLD, server));
            assertThrows(IOException.class, () -> editor.save(Map.of("balance.eaDarkProjectileDamage", "100")));
            assertArrayEquals(baseline, Files.readAllBytes(file));
            stopConfig(server);
        }
    }

    private static IVampirePlayer playerWithoutRefinements() {
        ISkillHandler<?> noRefinements = (ISkillHandler<?>) Proxy.newProxyInstance(ISkillHandler.class.getClassLoader(),
                new Class<?>[] {ISkillHandler.class}, (proxy, method, args) -> {
                    if (method.getName().equals("isRefinementEquipped")) return false;
                    throw new AssertionError("Unexpected skill handler call: " + method.getName());
                });
        return (IVampirePlayer) Proxy.newProxyInstance(IVampirePlayer.class.getClassLoader(),
                new Class<?>[] {IVampirePlayer.class}, (proxy, method, args) -> {
                    if (method.getName().equals("getSkillHandler")) return noRefinements;
                    throw new AssertionError("Unexpected player call: " + method.getName());
                });
    }

    private static IntegratedServer fixture(LevelStorageSource.LevelStorageAccess access) throws Exception {
        // Test-only allocation avoids the IntegratedServer constructor registering real
        // engine services. All guard and path calls themselves are the actual MC methods.
        Class<?> unsafe = Class.forName("sun.misc.Unsafe");
        Field singleton = unsafe.getDeclaredField("theUnsafe");
        singleton.setAccessible(true);
        var server = (IntegratedServer) unsafe.getMethod("allocateInstance", Class.class)
                .invoke(singleton.get(null), IntegratedServer.class);
        set(MinecraftServer.class, server, "serverThread", Thread.currentThread());
        set(MinecraftServer.class, server, "storageSource", access);
        set(MinecraftServer.class, server, "running", true);
        set(MinecraftServer.class, server, "isReady", true);
        set(MinecraftServer.class, server, "singleplayerProfile", new GameProfile(UUID.randomUUID(), "Fixture"));
        set(IntegratedServer.class, server, "publishedPort", -1);
        assertTrue(server.isSameThread() && server.isSingleplayer() && server.isRunning()
                && server.isReady() && !server.isStopped() && !server.isPublished());
        return server;
    }

    /** Mirrors the two existing SERVER_STARTING callback statements; no simulated config parser. */
    private static void startConfig(IntegratedServer server) throws Exception {
        VampirismConfig.loadServerSettings(server.getWorldPath(LevelResource.ROOT));
        set(VampirismConfig.class, null, "activeConfigServer", server);
        assertTrue(ConfigEditSession.canEditWorld(server));
    }

    private static void stopConfig(IntegratedServer server) throws Exception {
        set(MinecraftServer.class, server, "running", false);
        VampirismConfig.resetServerSettings();
        assertFalse(ConfigEditSession.canEditWorld(server));
    }

    private static void set(Class<?> owner, Object instance, String name, Object value) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(instance, value);
    }
}
