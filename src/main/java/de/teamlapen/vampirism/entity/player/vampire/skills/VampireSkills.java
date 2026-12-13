package de.teamlapen.vampirism.entity.player.vampire.skills;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.VampirismRegistries;
import de.teamlapen.vampirism.api.entity.player.actions.IAction;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.api.entity.player.skills.SkillType;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModAttributes;
import de.teamlapen.vampirism.entity.player.skills.ActionSkill;
import de.teamlapen.vampirism.entity.player.skills.VampirismSkill;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.entity.player.vampire.actions.VampireActions;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;

/**
 * Registers the default vampire skills for Fabric.
 * Mirrors Forge VampireSkills registration.
 */
@ApiStatus.Internal
public class VampireSkills {

    public static ISkill<IVampirePlayer> ADVANCED_BITER;
    public static ISkill<IVampirePlayer> FLEDGLING;
    public static ISkill<IVampirePlayer> BLOOD_CHARGE;
    public static ISkill<IVampirePlayer> BLOOD_VISION;
    public static ISkill<IVampirePlayer> BLOOD_VISION_GARLIC;
    public static ISkill<IVampirePlayer> DARK_BLOOD_PROJECTILE;
    public static ISkill<IVampirePlayer> FREEZE;
    public static ISkill<IVampirePlayer> HALF_INVULNERABLE;
    public static ISkill<IVampirePlayer> LESS_BLOOD_THIRST;
    public static ISkill<IVampirePlayer> LESS_SUNDAMAGE;
    public static ISkill<IVampirePlayer> NIGHT_VISION;
    public static ISkill<IVampirePlayer> SUNSCREEN;
    public static ISkill<IVampirePlayer> SUMMON_BATS;
    public static ISkill<IVampirePlayer> SWORD_FINISHER;
    public static ISkill<IVampirePlayer> TELEPORT;
    public static ISkill<IVampirePlayer> VAMPIRE_DISGUISE;
    public static ISkill<IVampirePlayer> VAMPIRE_INVISIBILITY;
    public static ISkill<IVampirePlayer> VAMPIRE_JUMP;
    public static ISkill<IVampirePlayer> VAMPIRE_RAGE;
    public static ISkill<IVampirePlayer> VAMPIRE_REGENERATION;
    public static ISkill<IVampirePlayer> VAMPIRE_SPEED;
    public static ISkill<IVampirePlayer> WATER_RESISTANCE;
    public static ISkill<IVampirePlayer> VAMPIRE_ATTACK_SPEED;
    public static ISkill<IVampirePlayer> VAMPIRE_ATTACK_DAMAGE;
    public static ISkill<IVampirePlayer> NEONATAL_DECREASE;
    public static ISkill<IVampirePlayer> DBNO_DURATION;
    public static ISkill<IVampirePlayer> HISSING;
    public static ISkill<IVampirePlayer> MINION_COLLECT;
    public static ISkill<IVampirePlayer> MINION_STATS_INCREASE;

    // Skill type skills
    public static ISkill<IVampirePlayer> VAMPIRE_LEVEL_SKILL;
    public static ISkill<IVampirePlayer> VAMPIRE_LORD_SKILL;

    /**
     * Registers all vampire skills into the Fabric registry.
     * Must be called during mod initialization, after ModRegistries.init().
     */
    public static void register() {
        Registry<ISkill<?>> registry = VampirismRegistries.SKILLS.get();

        ADVANCED_BITER = register(registry, "advanced_biter",
                new VampirismSkill.SimpleVampireSkill(1, false)
                        .setToggleActions(
                                player -> ((VampirePlayer) player).getSpecialAttributes().advanced_biter = true,
                                player -> ((VampirePlayer) player).getSpecialAttributes().advanced_biter = false)
                        .setHasDefaultDescription());

        FLEDGLING = register(registry, "fledgling",
                new VampirismSkill.SimpleVampireSkill(2, true) {
                    @Override
                    protected void getActions(@NotNull Collection<IAction<IVampirePlayer>> list) {
                        // Only add actions that are actually registered (not null)
                        if (VampireActions.BAT != null) {
                            list.add(VampireActions.BAT);
                        }
                        if (VampireActions.INFECT != null) {
                            list.add(VampireActions.INFECT);
                        }
                        // If both are null, skill will have no actions but won't crash
                    }
                });

        BLOOD_CHARGE = register(registry, "blood_charge",
                new VampirismSkill.SimpleVampireSkill(1, true));

        BLOOD_VISION = register(registry, "blood_vision",
                new VampirismSkill.SimpleVampireSkill(2, true)
                        .setToggleActions(
                                player -> player.unlockVision(VReference.vision_bloodVision),
                                player -> player.unUnlockVision(VReference.vision_bloodVision)));

        BLOOD_VISION_GARLIC = register(registry, "blood_vision_garlic",
                new VampirismSkill.SimpleVampireSkill(1, true)
                        .setToggleActions(
                                player -> ((VampirePlayer) player).getSpecialAttributes().blood_vision_garlic = true,
                                player -> ((VampirePlayer) player).getSpecialAttributes().blood_vision_garlic = false));

        DARK_BLOOD_PROJECTILE = register(registry, "dark_blood_projectile",
                new ActionSkill<>(() -> VampireActions.DARK_BLOOD_PROJECTILE, 2, true));

        FREEZE = register(registry, "freeze",
                new ActionSkill<>(() -> VampireActions.FREEZE, 2, true));

        HALF_INVULNERABLE = register(registry, "half_invulnerable",
                new ActionSkill<>(() -> VampireActions.HALF_INVULNERABLE, 2, true));

        VampirismSkill.SimpleVampireSkill lessBloodThirst = new VampirismSkill.SimpleVampireSkill(1, true);
        LESS_BLOOD_THIRST = register(registry, "less_blood_thirst", lessBloodThirst);
        lessBloodThirst.registerAttributeModifier(ModAttributes.BLOOD_EXHAUSTION,
                "980ad86f-fe76-433b-b26a-c4060e0e6751",
                () -> VampirismConfig.BALANCE.vsBloodThirstReduction1.get(),
                AttributeModifier.Operation.MULTIPLY_TOTAL);

        VampirismSkill.SimpleVampireSkill lessSundamage = new VampirismSkill.SimpleVampireSkill(3, true);
        LESS_SUNDAMAGE = register(registry, "less_sundamage", lessSundamage);
        lessSundamage.registerAttributeModifier(ModAttributes.SUNDAMAGE,
                "EB47EDC1-ED4E-4CD8-BDDC-BE40956042A2",
                () -> VampirismConfig.BALANCE.vsSundamageReduction1.get(),
                AttributeModifier.Operation.MULTIPLY_TOTAL);

        NIGHT_VISION = register(registry, "night_vision",
                new VampirismSkill.SimpleVampireSkill(2, false)
                        .setToggleActions(
                                player -> {
                                    player.unlockVision(VReference.vision_nightVision);
                                    player.activateVision(VReference.vision_nightVision);
                                },
                                player -> player.unUnlockVision(VReference.vision_nightVision)));

        SUNSCREEN = register(registry, "sunscreen",
                new ActionSkill<>(() -> VampireActions.SUNSCREEN, 2, true));

        SUMMON_BATS = register(registry, "summon_bats",
                new ActionSkill<>(() -> VampireActions.SUMMON_BAT, 2, true));

        SWORD_FINISHER = register(registry, "sword_finisher",
                new VampirismSkill.SimpleVampireSkill(2, true)
                        .setDescription(VampireSkills::createSwordFinisherDescription));

        TELEPORT = register(registry, "teleport",
                new ActionSkill<>(() -> VampireActions.TELEPORT, 3, true));

        VAMPIRE_DISGUISE = register(registry, "vampire_disguise",
                new ActionSkill<>(() -> VampireActions.DISGUISE_VAMPIRE, 1, true));

        VAMPIRE_INVISIBILITY = register(registry, "vampire_invisibility",
                new ActionSkill<>(() -> VampireActions.VAMPIRE_INVISIBILITY, 3));

        VAMPIRE_JUMP = register(registry, "vampire_jump",
                new ActionSkill<>(() -> VampireActions.JUMP_BOOST, 2, false));

        VAMPIRE_RAGE = register(registry, "vampire_rage",
                new ActionSkill<>(() -> VampireActions.VAMPIRE_RAGE, 2, true));

        VAMPIRE_REGENERATION = register(registry, "vampire_regeneration",
                new ActionSkill<>(() -> VampireActions.REGEN, 2, true));

        VampirismSkill.SimpleVampireSkill vampireSpeed = new VampirismSkill.SimpleVampireSkill(2, false);
        VAMPIRE_SPEED = register(registry, "vampire_speed", vampireSpeed);
        vampireSpeed.registerAttributeModifier(Attributes.MOVEMENT_SPEED,
                "96dc968d-818f-4271-8dbf-6b799d603ad8",
                () -> VampirismConfig.BALANCE.vsSpeedBoost.get(),
                AttributeModifier.Operation.MULTIPLY_TOTAL);

        WATER_RESISTANCE = register(registry, "water_resistance",
                new VampirismSkill.SimpleVampireSkill(2, true)
                        .setToggleActions(
                                player -> ((VampirePlayer) player).getSpecialAttributes().waterResistance = true,
                                player -> ((VampirePlayer) player).getSpecialAttributes().waterResistance = false));

        VampirismSkill.SimpleVampireSkill vampireAttackSpeed = new VampirismSkill.SimpleVampireSkill(2, false);
        VAMPIRE_ATTACK_SPEED = register(registry, "vampire_attack_speed", vampireAttackSpeed);
        vampireAttackSpeed.registerAttributeModifier(Attributes.ATTACK_SPEED,
                "d4aa1d08-5e0e-4946-86dc-95a1e6f5be20",
                () -> VampirismConfig.BALANCE.vsSmallAttackSpeedModifier.get(),
                AttributeModifier.Operation.MULTIPLY_TOTAL);

        VampirismSkill.SimpleVampireSkill vampireAttackDamage = new VampirismSkill.SimpleVampireSkill(2, false);
        VAMPIRE_ATTACK_DAMAGE = register(registry, "vampire_attack_damage", vampireAttackDamage);
        vampireAttackDamage.registerAttributeModifier(Attributes.ATTACK_DAMAGE,
                "f2acc818-dc3a-4696-ba63-c3294290ad86",
                () -> VampirismConfig.BALANCE.vsSmallAttackDamageModifier.get(),
                AttributeModifier.Operation.ADDITION);
        vampireAttackDamage.registerAttributeModifier(Attributes.ATTACK_DAMAGE,
                "4c62083a-eb77-4371-9826-695302822fd9",
                () -> VampirismConfig.BALANCE.vsSmallAttackDamageMultiplier.get(),
                AttributeModifier.Operation.MULTIPLY_TOTAL);

        VampirismSkill.SimpleVampireSkill neonatalDecrease = new VampirismSkill.SimpleVampireSkill(2, true);
        NEONATAL_DECREASE = register(registry, "neonatal_decrease", neonatalDecrease);
        neonatalDecrease.registerAttributeModifier(ModAttributes.NEONATAL_DURATION,
                "74ecad40-5674-4ee0-8224-f871cdd6543d",
                () -> VampirismConfig.BALANCE.vsNeonatalReduction.get() - 1,
                AttributeModifier.Operation.MULTIPLY_TOTAL);

        VampirismSkill.SimpleVampireSkill dbnoDuration = new VampirismSkill.SimpleVampireSkill(2, true);
        DBNO_DURATION = register(registry, "dbno_duration", dbnoDuration);
        dbnoDuration.registerAttributeModifier(ModAttributes.DBNO_DURATION,
                "7e5b2fb1-ba74-4838-83e1-68fd419af787",
                () -> VampirismConfig.BALANCE.vsDbnoReduction.get() - 1,
                AttributeModifier.Operation.MULTIPLY_TOTAL);

        HISSING = register(registry, "hissing",
                new ActionSkill<>(() -> VampireActions.HISSING, 1, true));

        MINION_COLLECT = register(registry, "vampire_minion_collect",
                new VampirismSkill.LordVampireSkill(2, true));

        MINION_STATS_INCREASE = register(registry, "vampire_minion_stats_increase",
                new VampirismSkill.LordVampireSkill(3, true)
                        .setToggleActions(
                                vampire -> vampire.updateMinionAttributes(true),
                                vampire -> vampire.updateMinionAttributes(false)));

        // Register skill type skills
        VAMPIRE_LEVEL_SKILL = register(registry,
                SkillType.LEVEL.createIdForFaction(VReference.VAMPIRE_FACTION.getID()).getPath(),
                new VampirismSkill.SimpleVampireSkill(2, false));

        VAMPIRE_LORD_SKILL = register(registry,
                SkillType.LORD.createIdForFaction(VReference.VAMPIRE_FACTION.getID()).getPath(),
                new VampirismSkill.SimpleVampireSkill(2, false));
    }

    /**
     * Builds the localized description with the effective server threshold when connected.
     * Forge synchronizes the balance config to clients; the Fabric display snapshot carries the
     * already percentage-scaled integer used by the original description.
     */
    public static Component createSwordFinisherDescription() {
        int serverPercent = VampirismConfig.CLIENT.serverSwordFinisherThresholdPercent.get();
        int thresholdPercent = serverPercent >= 0
                ? serverPercent
                : (int) (VampirismConfig.BALANCE.vsSwordFinisherMaxHealth.get() * 100);
        return Component.translatable("skill.vampirism.sword_finisher.desc", thresholdPercent);
    }

    @SuppressWarnings("unchecked")
    private static <T extends ISkill<IVampirePlayer>> T register(Registry<ISkill<?>> registry, String name, T skill) {
        ResourceLocation id = new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, name);
        return (T) Registry.register(registry, id, skill);
    }
}
