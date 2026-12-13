package de.teamlapen.vampirism.gametest;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;

/** Test-only observer. It records production dispatch and never cancels or changes it. */
public final class AudioSoundDispatchProbe {
    private static final ConcurrentLinkedQueue<SoundCall> SOUNDS = new ConcurrentLinkedQueue<>();
    private static final ConcurrentLinkedQueue<EntityStatusCall> ENTITY_STATUS = new ConcurrentLinkedQueue<>();
    private static final ConcurrentLinkedQueue<BossSoundPacketCall> BOSS_SOUND_PACKETS = new ConcurrentLinkedQueue<>();

    private AudioSoundDispatchProbe() {}

    public static void sound(double x, double y, double z, SoundEvent sound, SoundSource source,
                             float volume, float pitch) {
        var id = BuiltInRegistries.SOUND_EVENT.getKey(sound);
        if (id != null && id.getNamespace().equals("vampirism")) {
            SOUNDS.add(new SoundCall(id.toString(), x, y, z, source, volume, pitch));
        }
    }

    public static void entityStatus(Entity entity, byte status) {
        if (entity.getType() == de.teamlapen.vampirism.core.ModEntities.VULNERABLE_REMAINS_DUMMY) {
            ENTITY_STATUS.add(new EntityStatusCall(entity.getUUID(), status));
        }
    }

    public static void bossSoundPacket(ServerPlayer player, UUID bossEventId, ResourceLocation soundId) {
        BOSS_SOUND_PACKETS.add(new BossSoundPacketCall(player.getUUID(), bossEventId, soundId.toString()));
    }

    public static List<SoundCall> sounds() { return List.copyOf(SOUNDS); }
    public static List<EntityStatusCall> entityStatuses() { return List.copyOf(ENTITY_STATUS); }
    public static List<BossSoundPacketCall> bossSoundPackets() { return List.copyOf(BOSS_SOUND_PACKETS); }

    public static void clear() {
        SOUNDS.clear();
        ENTITY_STATUS.clear();
        BOSS_SOUND_PACKETS.clear();
    }

    public record SoundCall(String id, double x, double y, double z, SoundSource source, float volume, float pitch) { }
    public record EntityStatusCall(UUID entityId, byte status) { }
    public record BossSoundPacketCall(UUID playerId, UUID bossEventId, String soundId) { }
}
