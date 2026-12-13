package de.teamlapen.vampirism.entity.minion.management;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.VampirismRegistries;
import de.teamlapen.vampirism.api.entity.minion.IMinionTask;
import de.teamlapen.vampirism.entity.player.hunter.skills.HunterSkills;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

public final class MinionTasks {

    public static StayTask STAY;
    public static DefendAreaTask DEFEND_AREA;
    public static SimpleMinionTask FOLLOW_LORD;
    public static NothingTask NOTHING;
    public static SimpleMinionTask PROTECT_LORD;
    public static CollectBloodTask COLLECT_BLOOD;
    public static CollectResourcesTask COLLECT_HUNTER_ITEMS;

    private MinionTasks() {
    }

    public static void register() {
        if (STAY != null) {
            return;
        }

        Registry<IMinionTask<?, ?>> registry = VampirismRegistries.MINION_TASKS.get();
        STAY = register(registry, "stay", new StayTask());
        DEFEND_AREA = register(registry, "defend_area", new DefendAreaTask());
        FOLLOW_LORD = register(registry, "follow_lord", new SimpleMinionTask());
        NOTHING = register(registry, "nothing", new NothingTask());
        PROTECT_LORD = register(registry, "protect_lord", new SimpleMinionTask());
        COLLECT_HUNTER_ITEMS = register(registry, "collect_hunter_items", new CollectResourcesTask(VReference.HUNTER_FACTION, () -> HunterSkills.MINION_COLLECT));
        COLLECT_BLOOD = register(registry, "collect_blood", new CollectBloodTask());

        if (Boolean.getBoolean("vampirism.minionDebug")) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM MINION DEBUG] collect_hunter_items_task_registered id={}", new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "collect_hunter_items"));
        }
        VampirismModFabric.LOGGER.info("Registered minion tasks: {} (ported: stay, defend_area, follow_lord, nothing, protect_lord, collect_hunter_items, collect_blood)", registry.size());
    }

    private static <T extends IMinionTask<?, ?>> T register(@NotNull Registry<IMinionTask<?, ?>> registry, @NotNull String path, @NotNull T task) {
        return Registry.register(registry, new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, path), task);
    }
}
