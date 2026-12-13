package de.teamlapen.vampirism.util;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.EnumStrength;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.api.entity.vampire.IVampire;
import de.teamlapen.vampirism.config.VampirismConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Small Fabric-safe subset of Forge {@code Helper} for shared entity support.
 */
public final class Helper {

    private Helper() {
    }

    public static boolean isVampire(@Nullable Entity entity) {
        return entity != null && VReference.VAMPIRE_FACTION.equals(VampirismAPI.factionRegistry().getFaction(entity));
    }

    public static boolean isHunter(@Nullable Entity entity) {
        return entity != null && VReference.HUNTER_FACTION.equals(VampirismAPI.factionRegistry().getFaction(entity));
    }

    public static boolean isVampire(@Nullable Player player) {
        return isVampire((Entity) player);
    }

    public static boolean isHunter(@Nullable Player player) {
        return isHunter((Entity) player);
    }

    public static boolean canBecomeVampire(@NotNull Player player) {
        return VampirismAPI.getFactionPlayerHandler(player)
                .map(handler -> handler.canJoin(VReference.VAMPIRE_FACTION))
                .orElse(false);
    }

    public static boolean canMobBiteInfectPlayer(@NotNull IVampire biter, @NotNull Player target) {
        return !(biter instanceof IVampirePlayer)
                && !target.isCreative()
                && !target.isSpectator()
                && !VampirismConfig.SERVER.disableMobBiteInfection.get();
    }

    public static boolean isDay(@NotNull LevelAccessor level) {
        float angle = level.getTimeOfDay(1.0F);
        return angle > 0.78F || angle < 0.24F;
    }

    public static @NotNull EnumStrength getGarlicStrength(@NotNull Entity entity, @NotNull LevelAccessor world) {
        return getGarlicStrengthAt(world, entity.blockPosition());
    }

    public static @NotNull EnumStrength getGarlicStrengthAt(@NotNull LevelAccessor world, @NotNull BlockPos pos) {
        return world instanceof Level level
                ? VampirismAPI.getVampirismWorld(level)
                        .map(vw -> vw.getStrengthAtChunk(new ChunkPos(pos)))
                        .orElse(EnumStrength.NONE)
                : EnumStrength.NONE;
    }

    public static boolean gettingSundamge(@NotNull LivingEntity entity, @NotNull LevelAccessor world,
                                          @Nullable ProfilerFiller profiler) {
        return VampirismAPI.sundamageRegistry().isGettingSundamage(entity, world);
    }

    public static <T extends Entity> @NotNull Optional<T> createEntity(@NotNull EntityType<T> type, @NotNull Level world) {
        T entity = type.create(world);
        if (entity == null) {
            VampirismModFabric.LOGGER.warn("Failed to create entity of type {}", BuiltInRegistries.ENTITY_TYPE.getKey(type));
            return Optional.empty();
        }
        return Optional.of(entity);
    }
}
