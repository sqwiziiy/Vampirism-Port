package de.teamlapen.vampirism.client.audio;

import de.teamlapen.vampirism.core.ModSounds;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.SoundEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Client-only boss-event soundtrack associations, separate from persistent server state. */
public final class MotherBossMusicClient {
    private static final Map<UUID, ResourceLocation> SOUNDS_BY_BOSS_EVENT = new HashMap<>();

    private MotherBossMusicClient() {}

    public static void receive(UUID bossEventId, ResourceLocation soundId) {
        SOUNDS_BY_BOSS_EVENT.put(bossEventId, soundId);
    }

    public static Music selectActiveMusic(Map<UUID, LerpingBossEvent> activeEvents) {
        SOUNDS_BY_BOSS_EVENT.keySet().removeIf(id -> !activeEvents.containsKey(id));
        for (LerpingBossEvent event : activeEvents.values()) {
            ResourceLocation soundId = SOUNDS_BY_BOSS_EVENT.get(event.getId());
            if (soundId != null) {
                return ModSounds.getMusic(ResourceKey.create(Registries.SOUND_EVENT, soundId));
            }
        }
        return null;
    }

    public static void clear() {
        SOUNDS_BY_BOSS_EVENT.clear();
    }
}
