package de.teamlapen.vampirism.entity.minion.management;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/** A persisted hint for locating the real ACTIVE entity after its chunk unloads. */
public record MinionRecallLocation(@NotNull ResourceLocation dimension, int chunkX, int chunkZ) {
    private static final String KEY_DIMENSION = "last_location_dimension";
    private static final String KEY_CHUNK_X = "last_location_chunk_x";
    private static final String KEY_CHUNK_Z = "last_location_chunk_z";

    public static @NotNull MinionRecallLocation at(@NotNull ServerLevel level, @NotNull Entity entity) {
        ChunkPos chunk = new ChunkPos(entity.blockPosition());
        return new MinionRecallLocation(level.dimension().location(), chunk.x, chunk.z);
    }

    public static @NotNull Optional<MinionRecallLocation> read(@NotNull CompoundTag tag) {
        if (!tag.contains(KEY_DIMENSION, Tag.TAG_STRING)
                || !tag.contains(KEY_CHUNK_X, Tag.TAG_INT)
                || !tag.contains(KEY_CHUNK_Z, Tag.TAG_INT)) {
            return Optional.empty();
        }
        ResourceLocation dimension = ResourceLocation.tryParse(tag.getString(KEY_DIMENSION));
        if (dimension == null) {
            return Optional.empty();
        }
        return Optional.of(new MinionRecallLocation(dimension, tag.getInt(KEY_CHUNK_X), tag.getInt(KEY_CHUNK_Z)));
    }

    public void write(@NotNull CompoundTag tag) {
        tag.putString(KEY_DIMENSION, dimension.toString());
        tag.putInt(KEY_CHUNK_X, chunkX);
        tag.putInt(KEY_CHUNK_Z, chunkZ);
    }
}
