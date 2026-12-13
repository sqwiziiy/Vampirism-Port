package de.teamlapen.vampirism.entity.player.lord.actions;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.VampirismRegistries;
import de.teamlapen.vampirism.api.entity.player.actions.IAction;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.ApiStatus;

@ApiStatus.Internal
public final class LordActions {

    public static IAction<?> LORD_SPEED;
    public static IAction<?> LORD_ATTACK_SPEED;

    private LordActions() {
    }

    public static void register() {
        Registry<IAction<?>> registry = VampirismRegistries.ACTIONS.get();

        LORD_SPEED = register(registry, "lord_speed", new SpeedLordAction<>());
        LORD_ATTACK_SPEED = register(registry, "lord_attack_speed", new AttackSpeedLordAction<>());

        VampirismModFabric.LOGGER.info("Registered {} lord actions", 2);
    }

    @SuppressWarnings("unchecked")
    private static <T extends IAction<?>> T register(Registry<IAction<?>> registry, String name, T action) {
        T registered = (T) Registry.register(registry, new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, name), action);
        if (Boolean.getBoolean("vampirism.skillDebug")) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM SKILL DEBUG] lord_action_register id={} class={}",
                    new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, name), action.getClass().getName());
            VampirismModFabric.LOGGER.info("[VAMPIRISM SKILL DEBUG] lord_{}_skill_register id={} tree=shared_lord parent=vampirism:lord",
                    name.equals("lord_speed") ? "speed" : "attack_speed",
                    new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, name));
        }
        return registered;
    }
}
