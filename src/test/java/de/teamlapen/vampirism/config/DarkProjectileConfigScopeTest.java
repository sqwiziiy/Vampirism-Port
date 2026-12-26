package de.teamlapen.vampirism.config;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.teamlapen.vampirism.api.entity.EntityClassType;
import de.teamlapen.vampirism.api.entity.actions.EntityActionTier;
import de.teamlapen.vampirism.api.entity.player.skills.ISkillHandler;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.core.ModRefinements;
import de.teamlapen.vampirism.entity.player.refinements.Refinement;
import de.teamlapen.vampirism.entity.player.vampire.actions.DarkBloodProjectileAction;
import de.teamlapen.vampirism.entity.vampire.BasicVampireEntity;
import de.teamlapen.vampirism.entity.vampire.action.DarkProjectileEntityAction;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DarkProjectileConfigScopeTest {
    @TempDir Path temp;

    @Test
    void npcAndPlayerCooldownsUseIndependentRealConfigHolders() throws Exception {
        // The interface proxy resolves Minecraft method signatures including ItemStack.
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        var oldAoe = ModRefinements.DARK_BLOOD_PROJECTILE_AOE;
        try {
            // The real cooldown getter only consults the refinement flag. Stand in for that
            // interface; do not mock the loader, either action, or timer conversion.
            Refinement aoe = new Refinement();
            ModRefinements.DARK_BLOOD_PROJECTILE_AOE = () -> aoe;
            IVampirePlayer plain = playerWithAoe(false, aoe);
            IVampirePlayer refined = playerWithAoe(true, aoe);
            var npc = new DarkProjectileEntityAction<BasicVampireEntity>(
                    EntityActionTier.Medium, EntityClassType.Assassin, EntityClassType.Fighter);
            var player = new DarkBloodProjectileAction();
            Path file = temp.resolve("serverconfig/vampirism-server.properties");
            Files.createDirectories(file.getParent());

            // Exactly the observed owner values, which are the three faction NPC options.
            Files.writeString(file, "balance.eaDarkProjectileCooldown=1\n"
                    + "balance.eaDarkProjectileDamage=100\n"
                    + "balance.eaDarkProjectileIndirectDamage=100\n");
            VampirismConfig.loadServerSettings(temp);
            assertEquals(20, npc.getCooldown(1));
            assertEquals(100.0, VampirismConfig.BALANCE.eaDarkProjectileDamage.get());
            assertEquals(100.0, VampirismConfig.BALANCE.eaDarkProjectileIndirectDamage.get());
            assertEquals(80, player.getCooldown(plain), "NPC cooldown does not change player cooldown");
            assertEquals(160, player.getCooldown(refined), "player AOE uses its separate multiplier");
            assertEquals(6.0, VampirismConfig.BALANCE.vaDarkBloodProjectileDamage.get(),
                    "changing both NPC damage values does not change player damage");

            Files.writeString(file, "balance.eaDarkProjectileCooldown=7\n"
                    + "balance.eaDarkProjectileDamage=9\n"
                    + "balance.eaDarkProjectileIndirectDamage=4\n"
                    + "balance.vaDarkBloodProjectileCooldownSeconds=1\n"
                    + "balance.vaDarkBloodProjectileDamage=100\n"
                    + "balance.vrDarkBloodProjectileAOECooldownMod=3\n");
            VampirismConfig.loadServerSettings(temp);
            assertEquals(140, npc.getCooldown(1), "same NPC consumer reads updated NPC cooldown");
            assertEquals(20, player.getCooldown(plain), "same player consumer reads updated player cooldown");
            assertEquals(60, player.getCooldown(refined), "configured refinement multiplier applies");
            assertEquals(100.0, VampirismConfig.BALANCE.vaDarkBloodProjectileDamage.get());
            assertEquals(9.0, VampirismConfig.BALANCE.eaDarkProjectileDamage.get());
            assertEquals(4.0, VampirismConfig.BALANCE.eaDarkProjectileIndirectDamage.get());

            // Legacy whole seconds, exact fractional tick boundaries, and just-over-boundary
            // values through the actual editor parser + production action cooldown consumer.
            ConfigSetting<?> setting = ConfigEditorSchema.server().stream()
                    .filter(s -> s.key().equals("balance.vaDarkBloodProjectileCooldownSeconds")).findFirst().orElseThrow();
            assertEquals(ConfigSetting.Kind.DECIMAL, setting.kind());
            assertEquals(0.05, setting.min());
            assertEquals(1000.0, setting.max());
            assertEquals("4", setting.formatDefault());
            assertEquals("4", setting.normalize("4.0"));
            assertEquals("2", setting.normalize("2"));
            assertEquals("0.05", setting.normalize("0.0500"));
            assertThrows(IllegalArgumentException.class, () -> setting.normalize("0.049"));
            assertThrows(IllegalArgumentException.class, () -> setting.normalize("1000.01"));
            assertThrows(IllegalArgumentException.class, () -> setting.normalize("NaN"));
            String[] raw = {"4", "2", "0.5", "0.05", "0.051", "0.15", "0.35", "1.15", "1000"};
            int[] ticks = {80, 40, 10, 1, 2, 3, 7, 23, 20000};
            for (int i = 0; i < raw.length; i++) {
                Files.writeString(file, "balance.vaDarkBloodProjectileCooldownSeconds=" + raw[i]
                        + "\nbalance.vrDarkBloodProjectileAOECooldownMod=1.5\n");
                VampirismConfig.loadServerSettings(temp);
                assertEquals(ticks[i], player.getCooldown(plain), raw[i]);
                assertEquals((int) (ticks[i] * 1.5), player.getCooldown(refined),
                        "existing refinement multiplication and narrowing for " + raw[i]);
                assertEquals(200, npc.getCooldown(1), "NPC untouched by player cooldown " + raw[i]);
            }
            Files.writeString(file, "balance.vaDarkBloodProjectileCooldownSeconds=0.049\n");
            VampirismConfig.loadServerSettings(temp);
            assertEquals(80, player.getCooldown(plain), "below-minimum input falls back to default");
        } finally {
            ModRefinements.DARK_BLOOD_PROJECTILE_AOE = oldAoe;
            VampirismConfig.resetServerSettings();
        }
    }

    private static IVampirePlayer playerWithAoe(boolean equipped, Refinement expected) {
        ISkillHandler<?> skills = (ISkillHandler<?>) Proxy.newProxyInstance(
                ISkillHandler.class.getClassLoader(), new Class<?>[]{ISkillHandler.class},
                (proxy, method, args) -> {
                    assertEquals("isRefinementEquipped", method.getName());
                    assertSame(expected, args[0]);
                    return equipped;
                });
        return (IVampirePlayer) Proxy.newProxyInstance(
                IVampirePlayer.class.getClassLoader(), new Class<?>[]{IVampirePlayer.class},
                (proxy, method, args) -> {
                    assertEquals("getSkillHandler", method.getName());
                    return skills;
                });
    }

    @Test
    void compiledActivationConsumersDoNotReadTheOtherScopesDamageHolders() throws Exception {
        // Structural assertion on the actual compiled activation methods. Separate GameTests
        // exercise projectile creation, NBT values and damage refinements in a loaded game.
        Set<String> player = balanceReads(DarkBloodProjectileAction.class, "activate");
        Set<String> npc = balanceReads(DarkProjectileEntityAction.class, "activate");

        assertTrue(player.contains("vaDarkBloodProjectileDamage"));
        assertTrue(player.contains("vrDarkBloodProjectileDamageMod"));
        assertFalse(player.contains("eaDarkProjectileDamage"));
        assertFalse(player.contains("eaDarkProjectileIndirectDamage"));
        assertTrue(npc.contains("eaDarkProjectileDamage"));
        assertTrue(npc.contains("eaDarkProjectileIndirectDamage"));
        assertFalse(npc.contains("vaDarkBloodProjectileDamage"));
        assertFalse(npc.contains("vrDarkBloodProjectileDamageMod"));
    }

    private static Set<String> balanceReads(Class<?> consumer, String methodName) throws Exception {
        Set<String> reads = new HashSet<>();
        try (var input = consumer.getResourceAsStream(consumer.getSimpleName() + ".class")) {
            assertNotNull(input);
            new ClassReader(input).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                    if (!name.equals(methodName)) return null;
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public void visitFieldInsn(int opcode, String owner, String name, String descriptor) {
                            if (opcode == Opcodes.GETFIELD && owner.equals("de/teamlapen/vampirism/config/VampirismConfig$Balance"))
                                reads.add(name);
                        }
                    };
                }
            }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
        assertFalse(reads.isEmpty(), "activation must have actual balance-holder reads");
        return reads;
    }

    @Test
    void configEditorDistinguishesNpcAndPlayerSettingsInBothLanguages() throws Exception {
        Map<String, ConfigSetting<?>> byKey = new java.util.HashMap<>();
        ConfigEditorSchema.server().forEach(s -> byKey.put(s.key(), s));
        for (String key : List.of("balance.eaDarkProjectileCooldown", "balance.eaDarkProjectileDamage",
                "balance.eaDarkProjectileIndirectDamage")) {
            assertEquals("entityActions", byKey.get(key).group());
        }
        assertEquals(100.0, byKey.get("balance.eaDarkProjectileDamage").max());
        assertEquals("vampireActions", byKey.get("balance.vaDarkBloodProjectileDamage").group());
        assertEquals(10000.0, byKey.get("balance.vaDarkBloodProjectileDamage").max());
        assertEquals("vampireActions", byKey.get("balance.vaDarkBloodProjectileCooldownSeconds").group());

        for (String locale : List.of("en_us", "ru_ru")) {
            JsonObject strings = JsonParser.parseString(Files.readString(Path.of(
                    "src/main/resources/assets/vampirism/lang", locale + ".json"))).getAsJsonObject();
            String npcCategory = strings.get("gui.vampirism.config.category.entityActions").getAsString();
            String playerCategory = strings.get("gui.vampirism.config.category.vampireActions").getAsString();
            assertTrue(npcCategory.contains("NPC"), locale + " entity category");
            assertTrue(playerCategory.toLowerCase(java.util.Locale.ROOT).contains(locale.equals("en_us") ? "player" : "игрока"));
            for (String key : List.of("balance.eaDarkProjectileCooldown", "balance.eaDarkProjectileDamage",
                    "balance.eaDarkProjectileIndirectDamage")) {
                String prefix = "gui.vampirism.config.setting." + key;
                assertTrue(strings.get(prefix + ".name").getAsString().contains("NPC"));
            }
            String prefix = "gui.vampirism.config.setting.balance.vaDarkBloodProjectile";
            String damageName = strings.get(prefix + "Damage.name").getAsString();
            String damageDescription = strings.get(prefix + "Damage.description").getAsString();
            String cooldownName = strings.get(prefix + "CooldownSeconds.name").getAsString();
            String playerWord = locale.equals("en_us") ? "player" : "игрока";
            assertTrue(damageName.toLowerCase(java.util.Locale.ROOT).contains(playerWord));
            assertTrue(cooldownName.toLowerCase(java.util.Locale.ROOT).contains(playerWord));
            assertTrue(damageDescription.contains(locale.equals("en_us") ? "half" : "половине"));
        }
    }
}
