package de.teamlapen.vampirism.world;

import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.api.entity.factions.IFactionPlayerHandler;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.minion.MinionCommandState;
import de.teamlapen.vampirism.entity.minion.MinionInventoryAccess;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public final class VillageFactionRelations {
    private VillageFactionRelations() {
    }

    public enum Relation {
        ALLIED,
        ENEMY,
        NEUTRAL,
        NO_OWNER
    }

    public static @NotNull Optional<IFaction<?>> findVillageOwnerFaction(@NotNull ServerLevel world, @NotNull Vec3 villagePosition) {
        return FactionVillageData.get(world).findVillageContaining(villagePosition)
                .map(FactionVillageData.VillageEntry::getOwner)
                .map(VampirismAPI.factionRegistry()::getFactionByID);
    }

    public static @Nullable IFaction<?> getVillageOwnerAt(@NotNull ServerLevel world, @NotNull Vec3 position) {
        return findVillageOwnerFaction(world, position).orElse(null);
    }

    public static boolean hasVillageOwner(@NotNull ServerLevel world, @NotNull Vec3 villagePosition) {
        return findVillageOwnerFaction(world, villagePosition).isPresent();
    }

    public static @Nullable IFaction<?> getEntityFaction(@Nullable Entity entity) {
        if (entity == null) {
            return null;
        }
        IFaction<?> faction = VampirismAPI.factionRegistry().getFaction(entity);
        if (faction != null) {
            return faction;
        }
        if (entity instanceof Player player) {
            IFactionPlayerHandler handler = VampirismComponentKeys.FACTION_HANDLER.getNullable(player);
            if (handler != null) {
                return handler.getCurrentFaction();
            }
        }
        return null;
    }

    public static boolean isAlliedToVillageOwner(@NotNull ServerLevel world, @NotNull Vec3 villagePosition,
                                                 @Nullable LivingEntity entity) {
        return resolveRelation(world, villagePosition, entity) == Relation.ALLIED;
    }

    public static boolean isEnemyOfVillageOwner(@NotNull ServerLevel world, @NotNull Vec3 villagePosition,
                                                @Nullable LivingEntity entity) {
        return resolveRelation(world, villagePosition, entity) == Relation.ENEMY;
    }

    public static boolean isNeutralToVillageOwner(@NotNull ServerLevel world, @NotNull Vec3 villagePosition,
                                                  @Nullable LivingEntity entity) {
        return resolveRelation(world, villagePosition, entity) == Relation.NEUTRAL;
    }

    public static @NotNull Relation resolveRelation(@NotNull ServerLevel world, @NotNull Vec3 villagePosition,
                                                    @Nullable LivingEntity entity) {
        IFaction<?> ownerFaction = findVillageOwnerFaction(world, villagePosition).orElse(null);
        if (ownerFaction == null) {
            return Relation.NO_OWNER;
        }
        if (entity == null) {
            return Relation.NEUTRAL;
        }
        IFaction<?> targetFaction = getEntityFaction(entity);
        if (targetFaction == null) {
            return Relation.NEUTRAL;
        }
        if (ownerFaction.getID().equals(targetFaction.getID())) {
            return Relation.ALLIED;
        }
        return isExplicitEnemy(ownerFaction, targetFaction) ? Relation.ENEMY : Relation.NEUTRAL;
    }

    public static boolean isVillageProtector(@NotNull ServerLevel world, @Nullable LivingEntity entity) {
        return entity instanceof IronGolem && getVillageOwnerAt(world, entity.position()) != null;
    }

    public static boolean areAlliedInVillage(@NotNull ServerLevel world, @Nullable LivingEntity first, @Nullable LivingEntity second) {
        if (first == null || second == null) {
            return false;
        }
        IFaction<?> owner = getVillageOwnerAt(world, first.position());
        if (owner == null) {
            owner = getVillageOwnerAt(world, second.position());
        }
        if (owner == null) {
            return false;
        }
        IFaction<?> firstFaction = getEntityFaction(first);
        IFaction<?> secondFaction = getEntityFaction(second);
        boolean firstAllied = isVillageProtector(world, first) || (firstFaction != null && owner.getID().equals(firstFaction.getID()));
        boolean secondAllied = isVillageProtector(world, second) || (secondFaction != null && owner.getID().equals(secondFaction.getID()));
        return firstAllied && secondAllied;
    }

    public static boolean shouldPreventFactionVillageCombat(@Nullable LivingEntity attacker, @Nullable LivingEntity target) {
        return shouldPreventFactionVillageCombat(attacker, target, "target_predicate");
    }

    public static boolean shouldPreventFactionVillageCombat(@Nullable LivingEntity attacker, @Nullable LivingEntity target,
                                                            @NotNull String source) {
        if (attacker == null || target == null) {
            return false;
        }
        if (!(attacker.level() instanceof ServerLevel world)) {
            return false;
        }
        if (!(target instanceof IronGolem) && !(attacker instanceof IronGolem)) {
            return false;
        }
        if (!(target instanceof IronGolem golem)) {
            return false;
        }
        if (isProtectLordRetaliationAgainstOwnerAttacker(world, attacker, golem)) {
            return false;
        }
        return resolveRelation(world, golem.position(), attacker) == Relation.ALLIED;
    }

    public static boolean shouldCancelFactionVillageDamage(@Nullable LivingEntity attacker, @Nullable LivingEntity target) {
        return shouldCancelFactionVillageDamage(attacker, target, "damage_event");
    }

    public static boolean shouldCancelFactionVillageDamage(@Nullable LivingEntity attacker, @Nullable LivingEntity target,
                                                           @NotNull String source) {
        if (attacker == null || target == null) {
            return false;
        }
        if (attacker instanceof Player) {
            return false;
        }
        if (!(attacker.level() instanceof ServerLevel world)) {
            return false;
        }
        if (!(target instanceof IronGolem golem)) {
            return false;
        }
        if (isProtectLordRetaliationAgainstOwnerAttacker(world, attacker, golem)) {
            return false;
        }
        return resolveRelation(world, golem.position(), attacker) == Relation.ALLIED;
    }

    public static boolean shouldClearFactionVillageRetaliation(@Nullable LivingEntity attacker, @Nullable LivingEntity target) {
        if (attacker == null || target == null) {
            return false;
        }
        if (!(target instanceof IronGolem)) {
            return false;
        }
        if (target instanceof Player) {
            return false;
        }
        if (!(attacker.level() instanceof ServerLevel world)) {
            return false;
        }
        return resolveRelation(world, target.position(), target) == Relation.ALLIED
                && resolveRelation(world, target.position(), attacker) == Relation.ALLIED
                && target instanceof IronGolem;
    }

    public static boolean isOwnedVillageHostileMob(@NotNull ServerLevel world, @NotNull Vec3 villagePosition,
                                                   @Nullable LivingEntity entity) {
        return resolveRelation(world, villagePosition, entity) == Relation.NEUTRAL
                && entity instanceof net.minecraft.world.entity.monster.Enemy;
    }

    private static boolean isProtectLordRetaliationAgainstOwnerAttacker(@NotNull ServerLevel world,
                                                                        @Nullable LivingEntity attacker,
                                                                        @NotNull IronGolem golem) {
        if (!(attacker instanceof MinionInventoryAccess minion) || minion.getCommandState() != MinionCommandState.PROTECT_LORD) {
            return false;
        }
        if (attacker instanceof Mob mob && mob.getTarget() == golem) {
            return true;
        }
        return minion.getOwnerUUID()
                .map(world::getPlayerByUUID)
                .map(owner -> owner.getLastHurtByMob() == golem || owner.getLastHurtMob() == golem)
                .orElse(false);
    }

    private static boolean isExplicitEnemy(@NotNull IFaction<?> ownerFaction, @NotNull IFaction<?> otherFaction) {
        if (ownerFaction.getID().equals(otherFaction.getID())) {
            return false;
        }
        return (isFaction(ownerFaction, "vampire") && isFaction(otherFaction, "hunter"))
                || (isFaction(ownerFaction, "hunter") && isFaction(otherFaction, "vampire"));
    }

    private static boolean isFaction(@NotNull IFaction<?> faction, @NotNull String keyPart) {
        return faction.getID().toString().contains(keyPart);
    }
}
