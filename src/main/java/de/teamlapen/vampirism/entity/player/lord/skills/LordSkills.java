package de.teamlapen.vampirism.entity.player.lord.skills;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.VampirismRegistries;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.api.entity.player.skills.SkillType;
import de.teamlapen.vampirism.entity.player.lord.actions.LordActions;
import de.teamlapen.vampirism.entity.player.skills.ActionSkill;
import net.minecraft.core.Registry;
import org.jetbrains.annotations.ApiStatus;

/**
 * Shared lord skill registrations for both vampire and hunter lord trees.
 */
@ApiStatus.Internal
public final class LordSkills {

    public static ISkill<?> LORD_SPEED;
    public static ISkill<?> MINION_RECOVERY;
    public static ISkill<?> LORD_ATTACK_SPEED;

    private LordSkills() {
    }

    public static void register() {
        Registry<ISkill<?>> registry = VampirismRegistries.SKILLS.get();

        LORD_SPEED = register(registry, "lord_speed",
                lordActionSkill(() -> LordActions.LORD_SPEED));
        debug("lord_speed_skill_audit id=vampirism:lord_speed faction=both forgeValue=0.07 fabricValue=0.07");
        debug("lord_speed_skill_register id=vampirism:lord_speed tree=shared_lord parent=vampirism:lord_3");

        MINION_RECOVERY = register(registry, "minion_recovery",
                new SimpleLordSkill<>(2, true));

        LORD_ATTACK_SPEED = register(registry, "lord_attack_speed",
                lordActionSkill(() -> LordActions.LORD_ATTACK_SPEED));
        debug("lord_attack_speed_skill_audit id=vampirism:lord_attack_speed faction=both forgeValue=0.05 fabricValue=0.05");
        debug("lord_attack_speed_skill_register id=vampirism:lord_attack_speed tree=shared_lord parent=vampirism:lord_3");
    }

    @SuppressWarnings("unchecked")
    private static <T extends ISkill<?>> T register(Registry<ISkill<?>> registry, String name, T skill) {
        return (T) Registry.register(registry, new net.minecraft.resources.ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, name), skill);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static ISkill<?> lordActionSkill(java.util.function.Supplier action) {
        return new ActionSkill(action, SkillType.LORD, 1, true);
    }

    private static void debug(String message, Object... args) {
        if (Boolean.getBoolean("vampirism.skillDebug")) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM SKILL DEBUG] " + message, args);
        }
    }
}
