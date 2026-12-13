package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.entity.ai.sensing.VampireVillagerHostilesSensor;
import net.minecraft.world.entity.ai.sensing.SensorType;

/** Registrations for server-side entity Brain sensors. */
public final class ModAi {
    public static SensorType<VampireVillagerHostilesSensor> VAMPIRE_VILLAGER_HOSTILES;

    private ModAi() {
    }

    public static void register() {
        VAMPIRE_VILLAGER_HOSTILES = SensorType.register(
                "vampirism:vampire_villager_hostiles", VampireVillagerHostilesSensor::new);
    }
}
