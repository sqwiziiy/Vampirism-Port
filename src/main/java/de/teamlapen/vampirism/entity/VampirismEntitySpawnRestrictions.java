package de.teamlapen.vampirism.entity;

import de.teamlapen.vampirism.core.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jetbrains.annotations.NotNull;

/**
 * Centralised spawn restriction predicates for Vampirism entities.
 *
 * Vampires and Barons bypass light-level checks inside IS_VAMPIRE_BIOME biomes
 * (e.g. vampire_forest) so they can spawn on the surface during the day.
 *
 * Phase 36C: replaces scattered entity-class predicates with a single location.
 */
public final class VampirismEntitySpawnRestrictions {

    private VampirismEntitySpawnRestrictions() {}

    /**
     * Predicate for {@code vampirism:vampire} and {@code vampirism:advanced_vampire}.
     * <ul>
     *   <li>Not peaceful difficulty.</li>
     *   <li>Standard ground-spawn mob rules (block below is solid, no collision).</li>
     *   <li>Light-level check BYPASSED inside IS_VAMPIRE_BIOME (vampire_forest).</li>
     *   <li>Outside that biome: requires darkness or artificial vampire fog.</li>
     * </ul>
     */
    public static boolean canVampireSpawn(
            @NotNull EntityType<? extends Mob> type,
            @NotNull ServerLevelAccessor world,
            @NotNull MobSpawnType reason,
            @NotNull BlockPos pos,
            @NotNull RandomSource random) {

        if (world.getDifficulty() == Difficulty.PEACEFUL) return false;
        if (!Mob.checkMobSpawnRules(type, world, reason, pos, random)) return false;

        // Vampire forest: protected by the dark fog — ignore light level entirely.
        if (world.getBiome(pos).is(ModTags.Biomes.IS_VAMPIRE_BIOME)) return true;

        // Elsewhere: require darkness or artificial vampire fog area.
        return Monster.isDarkEnoughToSpawn(world, pos, random)
                || VampirismEntity.spawnPredicateVampireFog(world, pos);
    }

    /**
     * Predicate for {@code vampirism:vampire_baron}.
     * Barons only appear inside IS_VAMPIRE_BIOME and are not subject to light checks.
     */
    public static boolean canVampireBaronSpawn(
            @NotNull EntityType<? extends Mob> type,
            @NotNull ServerLevelAccessor world,
            @NotNull MobSpawnType reason,
            @NotNull BlockPos pos,
            @NotNull RandomSource random) {

        if (!world.getBiome(pos).is(ModTags.Biomes.IS_VAMPIRE_BIOME)) return false;
        if (world.getDifficulty() == Difficulty.PEACEFUL) return false;
        return Mob.checkMobSpawnRules(type, world, reason, pos, random);
    }
}
