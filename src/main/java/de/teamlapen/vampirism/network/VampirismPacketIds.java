package de.teamlapen.vampirism.network;

import de.teamlapen.vampirism.VampirismModFabric;
import net.minecraft.resources.ResourceLocation;

/**
 * Stable Fabric packet identifiers for Vampirism's former Forge SimpleChannel messages.
 *
 * <p>Forge used one channel ({@code vampirism:main}) plus discriminator order. Fabric
 * requires one channel id per receiver, so these ids preserve the old packet class names
 * as snake_case ids in the original {@code vampirism} namespace.
 */
public final class VampirismPacketIds {

    public static final ResourceLocation SKILL_TREE = id("skill_tree");
    public static final ResourceLocation PRESENTATION_CONFIG = id("presentation_config");
    public static final ResourceLocation VISUAL_CONFIG = id("visual_config");
    public static final ResourceLocation OPEN_VAMPIRE_BOOK = id("open_vampire_book");
    public static final ResourceLocation BLOOD_VALUE = id("blood_value");
    public static final ResourceLocation PLAY_EVENT = id("play_event");
    public static final ResourceLocation SELECT_MINION_TASK = id("select_minion_task");
    public static final ResourceLocation CALL_SINGLE_MINION = id("call_single_minion");
    public static final ResourceLocation REQUEST_MINION_SELECT = id("request_minion_select");
    public static final ResourceLocation OPEN_MINION_TASK_SCREEN = id("open_minion_task_screen");
    public static final ResourceLocation APPEARANCE = id("appearance");
    public static final ResourceLocation TASK_STATUS = id("task_status");
    public static final ResourceLocation TASK_ACTION = id("task_action");
    public static final ResourceLocation UPGRADE_MINION_STAT = id("upgrade_minion_stat");
    public static final ResourceLocation ACTION_BINDING = id("action_binding");
    public static final ResourceLocation TASK = id("task");
    public static final ResourceLocation UPDATE_MULTI_BOSS_EVENT = id("update_multi_boss_event");
    public static final ResourceLocation SIMPLE_INPUT = id("simple_input");
    public static final ResourceLocation START_FEEDING = id("start_feeding");
    public static final ResourceLocation TOGGLE_ACTION = id("toggle_action");
    public static final ResourceLocation SELECT_ACTION = id("select_action");
    public static final ResourceLocation UNLOCK_SKILL = id("unlock_skill");
    public static final ResourceLocation NAME_ITEM = id("name_item");
    public static final ResourceLocation TOGGLE_MINION_TASK_LOCK = id("toggle_minion_task_lock");
    public static final ResourceLocation DELETE_REFINEMENT = id("delete_refinement");
    public static final ResourceLocation SELECT_AMMO_TYPE = id("select_ammo_type");
    public static final ResourceLocation SUNDAMAGE = id("sundamage");
    public static final ResourceLocation BITE_PARTICLE = id("bite_particle");
    public static final ResourceLocation BOSS_EVENT_SOUND = id("boss_event_sound");
    public static final ResourceLocation SET_VAMPIRE_BEACON = id("set_vampire_beacon");

    private VampirismPacketIds() {}

    private static ResourceLocation id(String path) {
        return new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, path);
    }
}
