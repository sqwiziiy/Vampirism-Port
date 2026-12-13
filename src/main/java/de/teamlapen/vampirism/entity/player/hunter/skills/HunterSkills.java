package de.teamlapen.vampirism.entity.player.hunter.skills;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.VampirismRegistries;
import de.teamlapen.vampirism.api.entity.player.hunter.IHunterPlayer;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.api.entity.player.skills.SkillType;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.entity.player.hunter.actions.HunterActions;
import de.teamlapen.vampirism.entity.player.skills.ActionSkill;
import de.teamlapen.vampirism.entity.player.skills.VampirismSkill;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.jetbrains.annotations.ApiStatus;

/**
 * Registers the default hunter skills for Fabric.
 * Mirrors Forge HunterSkills registration.
 */
@ApiStatus.Internal
public class HunterSkills {

    public static ISkill<IHunterPlayer> BASIC_ALCHEMY;
    public static ISkill<IHunterPlayer> DOUBLE_CROSSBOW;
    public static ISkill<IHunterPlayer> ENHANCED_ARMOR;
    public static ISkill<IHunterPlayer> ENHANCED_WEAPONS;
    public static ISkill<IHunterPlayer> GARLIC_DIFFUSER;
    public static ISkill<IHunterPlayer> GARLIC_DIFFUSER_IMPROVED;
    public static ISkill<IHunterPlayer> ENHANCED_BLESSING;
    public static ISkill<IHunterPlayer> HUNTER_ATTACK_SPEED;
    public static ISkill<IHunterPlayer> HUNTER_ATTACK_SPEED_ADVANCED;
    public static ISkill<IHunterPlayer> HUNTER_ATTACK_DAMAGE;
    public static ISkill<IHunterPlayer> HUNTER_AWARENESS;
    public static ISkill<IHunterPlayer> HUNTER_DISGUISE;
    public static ISkill<IHunterPlayer> PURIFIED_GARLIC;
    public static ISkill<IHunterPlayer> STAKE1;
    public static ISkill<IHunterPlayer> STAKE2;
    public static ISkill<IHunterPlayer> TECH_WEAPONS;
    public static ISkill<IHunterPlayer> WEAPON_TABLE;
    public static ISkill<IHunterPlayer> DURABLE_BREWING;
    public static ISkill<IHunterPlayer> CONCENTRATED_BREWING;
    public static ISkill<IHunterPlayer> MULTITASK_BREWING;
    public static ISkill<IHunterPlayer> EFFICIENT_BREWING;
    public static ISkill<IHunterPlayer> MASTER_BREWER;
    public static ISkill<IHunterPlayer> SWIFT_BREWING;
    public static ISkill<IHunterPlayer> CONCENTRATED_DURABLE_BREWING;
    public static ISkill<IHunterPlayer> POTION_RESISTANCE;
    public static ISkill<IHunterPlayer> CRUCIFIX_WIELDER;
    public static ISkill<IHunterPlayer> ULTIMATE_CRUCIFIX;
    public static ISkill<IHunterPlayer> MINION_COLLECT;
    public static ISkill<IHunterPlayer> MINION_STATS_INCREASE;
    public static ISkill<IHunterPlayer> MINION_TECH_CROSSBOWS;

    // Skill type skills
    public static ISkill<IHunterPlayer> HUNTER_LEVEL_SKILL;
    public static ISkill<IHunterPlayer> HUNTER_LORD_SKILL;

    /**
     * Registers all hunter skills into the Fabric registry.
     * Must be called during mod initialization, after ModRegistries.init().
     */
    public static void register() {
        Registry<ISkill<?>> registry = VampirismRegistries.SKILLS.get();

        BASIC_ALCHEMY = register(registry, "basic_alchemy",
                new VampirismSkill.SimpleHunterSkill(2, true));

        DOUBLE_CROSSBOW = register(registry, "double_crossbow",
                new VampirismSkill.SimpleHunterSkill(1, true));

        ENHANCED_ARMOR = register(registry, "enhanced_armor",
                new VampirismSkill.SimpleHunterSkill(2, true));

        ENHANCED_WEAPONS = register(registry, "enhanced_weapons",
                new VampirismSkill.SimpleHunterSkill(2, true));

        GARLIC_DIFFUSER = register(registry, "garlic_diffuser",
                new VampirismSkill.SimpleHunterSkill(2, true));

        GARLIC_DIFFUSER_IMPROVED = register(registry, "garlic_diffuser_improved",
                new VampirismSkill.SimpleHunterSkill(2, true));

        ENHANCED_BLESSING = register(registry, "enhanced_blessing",
                new VampirismSkill.SimpleHunterSkill(3, true));

        VampirismSkill.SimpleHunterSkill hunterAttackSpeed = new VampirismSkill.SimpleHunterSkill(2, false);
        HUNTER_ATTACK_SPEED = register(registry, "hunter_attack_speed", hunterAttackSpeed);
        hunterAttackSpeed.registerAttributeModifier(Attributes.ATTACK_SPEED,
                "8dd2f8cc-6ae1-4db1-9e14-96b4c74d7bf2",
                () -> VampirismConfig.BALANCE.hsSmallAttackSpeedModifier.get(),
                AttributeModifier.Operation.MULTIPLY_TOTAL);

        VampirismSkill.SimpleHunterSkill hunterAttackSpeedAdvanced = new VampirismSkill.SimpleHunterSkill(2, true);
        HUNTER_ATTACK_SPEED_ADVANCED = register(registry, "hunter_attack_speed_advanced", hunterAttackSpeedAdvanced);
        hunterAttackSpeedAdvanced.registerAttributeModifier(Attributes.ATTACK_SPEED,
                "d9311f44-a4ba-4ef4-83f2-9274ae1a827e",
                () -> VampirismConfig.BALANCE.hsMajorAttackSpeedModifier.get(),
                AttributeModifier.Operation.MULTIPLY_TOTAL);

        VampirismSkill.SimpleHunterSkill hunterAttackDamage = new VampirismSkill.SimpleHunterSkill(2, false);
        HUNTER_ATTACK_DAMAGE = register(registry, "hunter_attack_damage", hunterAttackDamage);
        hunterAttackDamage.registerAttributeModifier(Attributes.ATTACK_DAMAGE,
                "ffafd115-96e2-4d08-9588-d1bc9be0d902",
                () -> VampirismConfig.BALANCE.hsSmallAttackDamageModifier.get(),
                AttributeModifier.Operation.ADDITION);

        HUNTER_AWARENESS = register(registry, "hunter_awareness",
                new ActionSkill<>(() -> HunterActions.AWARENESS_HUNTER, 2, true));

        HUNTER_DISGUISE = register(registry, "hunter_disguise",
                new ActionSkill<>(() -> HunterActions.DISGUISE_HUNTER, 1, true));

        PURIFIED_GARLIC = register(registry, "purified_garlic",
                new VampirismSkill.SimpleHunterSkill(2, true));

        STAKE1 = register(registry, "stake1",
                new VampirismSkill.SimpleHunterSkill(2, false)
                        .setDescription(() -> {
                            MutableComponent desc = Component.translatable("skill.vampirism.stake1.desc",
                                    (int) (VampirismConfig.BALANCE.hsInstantKill1MaxHealth.get() * 100));
                            if (VampirismConfig.BALANCE.hsInstantKill1FromBehind.get()) {
                                desc.append(Component.literal(" "));
                                desc.append(Component.translatable("text.vampirism.from_behind"));
                            }
                            return desc;
                        }));

        STAKE2 = register(registry, "stake2",
                new VampirismSkill.SimpleHunterSkill(2, false)
                        .setDescription(() -> {
                            Component desc;
                            if (VampirismConfig.BALANCE.hsInstantKill2OnlyNPC.get()) {
                                desc = Component.translatable("skill.vampirism.stake2.desc_npc",
                                        VampirismConfig.BALANCE.hsInstantKill2MaxHealth.get());
                            } else {
                                desc = Component.translatable("skill.vampirism.stake2.desc_all",
                                        VampirismConfig.BALANCE.hsInstantKill2MaxHealth.get());
                            }
                            return desc;
                        }));

        TECH_WEAPONS = register(registry, "tech_weapons",
                new VampirismSkill.SimpleHunterSkill(3, true));

        WEAPON_TABLE = register(registry, "weapon_table",
                new VampirismSkill.SimpleHunterSkill(2, true));

        DURABLE_BREWING = register(registry, "durable_brewing",
                new VampirismSkill.SimpleHunterSkill(2, true));

        CONCENTRATED_BREWING = register(registry, "concentrated_brewing",
                new VampirismSkill.SimpleHunterSkill(2, true));

        MULTITASK_BREWING = register(registry, "multitask_brewing",
                new VampirismSkill.SimpleHunterSkill(2, true));

        EFFICIENT_BREWING = register(registry, "efficient_brewing",
                new VampirismSkill.SimpleHunterSkill(2, true));

        MASTER_BREWER = register(registry, "master_brewer",
                new VampirismSkill.SimpleHunterSkill(3, true));

        SWIFT_BREWING = register(registry, "swift_brewing",
                new VampirismSkill.SimpleHunterSkill(2, true));

        CONCENTRATED_DURABLE_BREWING = register(registry, "concentrated_durable_brewing",
                new VampirismSkill.SimpleHunterSkill(2, true));

        POTION_RESISTANCE = register(registry, "potion_resistance",
                new ActionSkill<>(() -> HunterActions.POTION_RESISTANCE_HUNTER, 2, true));

        CRUCIFIX_WIELDER = register(registry, "crucifix_wielder",
                new VampirismSkill.SimpleHunterSkill(1, true));

        ULTIMATE_CRUCIFIX = register(registry, "ultimate_crucifix",
                new VampirismSkill.SimpleHunterSkill(2, true));

        MINION_COLLECT = register(registry, "hunter_minion_collect",
                new VampirismSkill.LordHunterSkill(2, true));

        MINION_STATS_INCREASE = register(registry, "hunter_minion_stats_increase",
                new VampirismSkill.LordHunterSkill(3, true)
                        .setToggleActions(
                                hunter -> hunter.updateMinionAttributes(true),
                                hunter -> hunter.updateMinionAttributes(false)));

        MINION_TECH_CROSSBOWS = register(registry, "minion_tech_crossbows",
                new VampirismSkill.LordHunterSkill(1, true));

        // Register skill type skills
        HUNTER_LEVEL_SKILL = register(registry,
                SkillType.LEVEL.createIdForFaction(VReference.HUNTER_FACTION.getID()).getPath(),
                new VampirismSkill.SimpleHunterSkill(2, false));

        HUNTER_LORD_SKILL = register(registry,
                SkillType.LORD.createIdForFaction(VReference.HUNTER_FACTION.getID()).getPath(),
                new VampirismSkill.SimpleHunterSkill(2, false));
    }

    @SuppressWarnings("unchecked")
    private static <T extends ISkill<IHunterPlayer>> T register(Registry<ISkill<?>> registry, String name, T skill) {
        ResourceLocation id = new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, name);
        return (T) Registry.register(registry, id, skill);
    }
}