package de.teamlapen.vampirism.entity;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.entity.player.vampire.actions.VampireCrowdControlHandler;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.scores.PlayerTeam;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Real admitted hits, production registration and owned target lifecycle. */
public final class FactionAllyAssistGameTest {

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 80)
    public void disguisedVampireProvokesOnlyLocalHunterAssist(GameTestHelper helper) {
        try (Fixture f = new Fixture(helper)) {
            var victim = f.mob(ModEntities.HUNTER, 0, 0, 0);
            var witness = f.mob(ModEntities.ADVANCED_HUNTER_IMOB, 0, 0, 3);
            var distant = f.mob(ModEntities.HUNTER_IMOB, 0, 20, 0);
            var attacker = f.player(VReference.VAMPIRE_FACTION, 2, 0, 0);
            VampirePlayer vampire = VampirePlayer.getOpt(attacker).orElseThrow();
            vampire.setDisguiseActive(true);
            var ordinary = VampirismAPI.factionRegistry().getPredicate(
                    VReference.HUNTER_FACTION, true, false, false, false, null);
            helper.assertTrue(!ordinary.test(attacker) && vampire.isDisguised(),
                    "ordinary hunters regard the vampire as disguised, before a hit");
            helper.assertTrue(!f.goal(witness).canUse() && witness.getTarget() == null,
                    "no pending alarm without provocation");
            helper.assertTrue(victim.hurt(f.level.damageSources().playerAttack(attacker), 2F),
                    "actual attack must be admitted");
            helper.assertTrue(!f.goal(distant).canUse(), "out-of-range hunters do not receive the alarm");
            // Run the actual selector, not just the custom goal.
            witness.targetSelector.tick();
            helper.assertTrue(witness.getTarget() == attacker && f.wrapped(witness).isRunning(),
                    "registered higher-than-passive assist starts against a disguised attacker");
            helper.assertTrue(witness.getLastHurtByMob() == null && vampire.isDisguised() && !ordinary.test(attacker),
                    "no forged hurt memory, disguise break or global hostility");
            attacker.setPos(f.x + 2.5, f.y + 40, f.z);
            witness.targetSelector.tick();
            helper.assertTrue(witness.getTarget() == null && !f.wrapped(witness).isRunning(),
                    "leaving normal attack range clears the temporary owned target");
        }
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 80)
    public void lethalNeutralProjectileProvokesVampireWitnesses(GameTestHelper helper) {
        try (Fixture f = new Fixture(helper)) {
            var victim = f.mob(ModEntities.VAMPIRE, 0, 0, 0);
            var witness = f.mob(ModEntities.ADVANCED_VAMPIRE_IMOB, 0, 0, 3);
            var attacker = f.mob(EntityType.SKELETON, 2, 0, 0);
            Arrow arrow = new Arrow(f.level, attacker);
            try {
                victim.setHealth(1F);
                helper.assertTrue(victim.hurt(f.level.damageSources().arrow(arrow, attacker), 30F)
                                && !victim.isAlive(),
                        "fixture delivers actual lethal projectile damage");
                helper.assertTrue(f.goal(witness).canUse(), "lethal hit still alerts nearby vampires");
                f.goal(witness).start();
                helper.assertTrue(witness.getTarget() == attacker && witness.getLastHurtByMob() == null,
                        "the actual projectile owner, not the projectile, is the temporary target");
                VampirismConfig.SERVER.factionAllyAssist.set(false);
                helper.assertTrue(!f.goal(witness).canContinueToUse(), "disable stops the temporary goal");
                f.goal(witness).stop();
                helper.assertTrue(witness.getTarget() == null, "owned target clears");
            } finally {
                arrow.discard();
            }
        }
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 80)
    public void assistingCounterAttackDoesNotRelayAlarm(GameTestHelper helper) {
        try (Fixture f = new Fixture(helper)) {
            var hunter = f.mob(ModEntities.HUNTER, 2, 0, 0);
            var hunterWitness = f.mob(ModEntities.ADVANCED_HUNTER, 3, 0, 3);
            var vampire = f.mob(ModEntities.VAMPIRE, 0, 0, 0);
            var vampireWitness = f.mob(ModEntities.ADVANCED_VAMPIRE, 0, 0, 3);
            helper.assertTrue(vampire.hurt(f.level.damageSources().mobAttack(hunter), 2F),
                    "real opposing mob attacks vampire");
            helper.assertTrue(f.goal(vampireWitness).canUse(), "vampire ally detects hunter aggression");
            f.goal(vampireWitness).start();
            helper.assertTrue(vampireWitness.getTarget() == hunter, "vampire witness retaliates");
            helper.assertTrue(hunter.hurt(f.level.damageSources().mobAttack(vampireWitness), 2F),
                    "actual counterattack is admitted");
            helper.assertTrue(!f.goal(hunterWitness).canUse(),
                    "an assisting ally's counterattack does not recursively recruit a second group");
            helper.assertTrue(hunter.getLastHurtByMob() == vampireWitness,
                    "ordinary direct retaliation remains intact");
        }
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 80)
    public void disabledBlockedFriendlyAndCreativeHitsDoNotAlert(GameTestHelper helper) {
        try (Fixture f = new Fixture(helper)) {
            var neutral = f.player(null, 2, 0, 0);
            var witness = f.mob(ModEntities.HUNTER, 0, 0, 3);
            var disabled = f.mob(ModEntities.ADVANCED_HUNTER, 0, 0, 0);
            VampirismConfig.SERVER.factionAllyAssist.set(false);
            helper.assertTrue(disabled.hurt(f.level.damageSources().playerAttack(neutral), 2F)
                            && !f.goal(witness).canUse(), "false preserves ordinary one-victim behavior");
            VampirismConfig.SERVER.factionAllyAssist.set(true);
            var blocked = f.mob(ModEntities.HUNTER, 0, 0, 0);
            blocked.setInvulnerable(true);
            helper.assertTrue(!blocked.hurt(f.level.damageSources().playerAttack(neutral), 2F)
                            && !f.goal(witness).canUse(), "rejected damage cannot alert");
            var zero = f.mob(ModEntities.HUNTER, 0, 0, 0);
            zero.hurt(f.level.damageSources().playerAttack(neutral), 0F);
            helper.assertTrue(!f.goal(witness).canUse(), "zero loss cannot alert");
            var friendly = f.mob(ModEntities.HUNTER_IMOB, 2, 0, 0);
            var friendlyVictim = f.mob(ModEntities.HUNTER, 0, 0, 0);
            friendlyVictim.hurt(f.level.damageSources().mobAttack(friendly), 2F);
            helper.assertTrue(!f.goal(witness).canUse(), "actual same faction is never a new assist target");
            var creativeVictim = f.mob(ModEntities.HUNTER, 0, 0, 0);
            neutral.setGameMode(GameType.CREATIVE);
            creativeVictim.hurt(f.level.damageSources().playerAttack(neutral), 2F);
            helper.assertTrue(!f.goal(witness).canUse(), "creative attackers do not become assist targets");
        }
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 80)
    public void idleSightFactionAndCurrentTargetProtection(GameTestHelper helper) {
        try (Fixture f = new Fixture(helper)) {
            var victim = f.mob(ModEntities.HUNTER, 0, 0, 0);
            var idle = f.mob(ModEntities.ADVANCED_HUNTER, 0, 0, 3);
            var busy = f.mob(ModEntities.HUNTER_IMOB, 1, 0, 4);
            var occluded = f.mob(ModEntities.HUNTER, 0, 0, -4);
            var shortRange = f.mob(ModEntities.HUNTER, -4, 0, 0);
            var otherFaction = f.mob(ModEntities.VAMPIRE_IMOB, 4, 0, 3);
            var minion = ModEntities.HUNTER_MINION.create(f.level);
            var trainer = ModEntities.HUNTER_TRAINER.create(f.level);
            helper.assertTrue(minion != null && trainer != null
                            && ((VampirismEntity) minion).getFactionAllyAssistGoal() == null
                            && ((VampirismEntity) trainer).getFactionAllyAssistGoal() == null,
                    "owned minions and trainers cannot enroll in group-defense goals");
            var previousTarget = f.mob(EntityType.COW, 4, 0, 4);
            busy.setTarget(previousTarget);
            shortRange.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(1D);
            var neutral = f.player(null, 2, 0, 0);
            for (int dx = -1; dx <= 3; dx++) {
                for (int dy = 0; dy <= 3; dy++) {
                    f.wall(dx, dy, -2);
                }
            }
            helper.assertTrue(!occluded.hasLineOfSight(victim) && !occluded.hasLineOfSight(neutral),
                    "wall genuinely blocks both relevant sight lines");
            helper.assertTrue(victim.hurt(f.level.damageSources().playerAttack(neutral), 2F),
                    "neutral player can provoke actual defensive group reaction");
            helper.assertTrue(f.goal(idle).canUse() && !f.goal(busy).canUse()
                            && !f.goal(occluded).canUse() && !f.goal(shortRange).canUse()
                            && !f.goal(otherFaction).canUse(),
                    "only idle in-range seeing faction ally receives the alarm");
            helper.assertTrue(busy.getTarget() == previousTarget, "busy witness keeps existing target");
            f.goal(idle).start();
            helper.assertTrue(idle.getTarget() == neutral, "neutral player is targeted only after a real attack");
            idle.setTarget(previousTarget);
            helper.assertTrue(!f.goal(idle).canContinueToUse(), "foreign replacement target ends assist");
            f.goal(idle).stop();
            helper.assertTrue(idle.getTarget() == previousTarget, "assist never clears a replacement target");
        }
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 80)
    public void alliedTeamOwnerAndFearStayProtected(GameTestHelper helper) {
        try (Fixture f = new Fixture(helper)) {
            var victim = f.mob(ModEntities.HUNTER, 0, 0, 0);
            var witness = f.mob(ModEntities.ADVANCED_HUNTER, 0, 0, 3);
            var neutral = f.player(null, 2, 0, 0);
            PlayerTeam team = f.level.getScoreboard().addPlayerTeam("a" + UUID.randomUUID().toString().substring(0, 8));
            try {
                f.level.getScoreboard().addPlayerToTeam(victim.getScoreboardName(), team);
                f.level.getScoreboard().addPlayerToTeam(neutral.getScoreboardName(), team);
                victim.hurt(f.level.damageSources().playerAttack(neutral), 2F);
                helper.assertTrue(!f.goal(witness).canUse(), "friendly scoreboard team never raises alarm");
            } finally {
                f.level.getScoreboard().removePlayerTeam(team);
            }
            var owner = f.player(VReference.HUNTER_FACTION, 4, 0, 3);
            var wolf = f.mob(EntityType.WOLF, 2, 0, 0);
            wolf.tame(owner);
            var ownedVictim = f.mob(ModEntities.HUNTER, 0, 0, 0);
            ownedVictim.hurt(f.level.damageSources().mobAttack(wolf), 2F);
            helper.assertTrue(!f.goal(witness).canUse(), "allied owner's tame mob is protected");
            var fearVictim = f.mob(ModEntities.HUNTER, 0, 0, 0);
            VampireCrowdControlHandler.fear(witness, neutral, 100);
            fearVictim.hurt(f.level.damageSources().playerAttack(neutral), 2F);
            helper.assertTrue(!f.goal(witness).canUse(), "active fear cannot reacquire its source through assistance");
        }
        helper.succeed();
    }

    private static final class Fixture implements AutoCloseable {
        private final GameTestHelper helper;
        private final ServerLevel level;
        private final double x, y, z;
        private final List<LivingEntity> entities = new ArrayList<>();
        private final List<BlockPos> walls = new ArrayList<>();
        private final boolean before = VampirismConfig.SERVER.factionAllyAssist.get();

        private Fixture(GameTestHelper helper) {
            this.helper = helper;
            this.level = helper.getLevel();
            BlockPos origin = helper.absolutePos(BlockPos.ZERO);
            // Stay inside one loaded chunk in an isolated air slice of the fixture.
            this.x = (origin.getX() & ~15) + 8.5;
            this.y = origin.getY() + 120.0;
            this.z = (origin.getZ() & ~15) + 8.5;
            VampirismConfig.SERVER.factionAllyAssist.set(true);
        }

        private <T extends Mob> T mob(EntityType<T> type, int dx, int dy, int dz) {
            T mob = type.create(level);
            helper.assertTrue(mob != null, "entity type must be registered: " + type);
            mob.setPos(x + dx, y + dy, z + dz);
            mob.setNoGravity(true);
            mob.setHealth(mob.getMaxHealth());
            helper.assertTrue(level.addFreshEntity(mob), "fixture mob must enter level");
            entities.add(mob);
            return mob;
        }

        private ServerPlayer player(@Nullable IPlayableFaction<?> faction, int dx, int dy, int dz) {
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            player.setGameMode(GameType.SURVIVAL);
            player.setInvulnerable(false);
            player.setPos(x + dx, y + dy, z + dz);
            player.setNoGravity(true);
            if (faction != null) {
                helper.assertTrue(FactionPlayerHandler.getOpt(player).orElseThrow().setFactionAndLevel(faction, 1),
                        "fixture player must join faction");
            }
            entities.add(player);
            return player;
        }

        private WrappedGoal wrapped(VampirismEntity mob) {
            WrappedGoal wrapped = mob.targetSelector.getAvailableGoals().stream()
                    .filter(g -> g.getGoal() instanceof FactionAllyAssistGoal).findFirst().orElseThrow();
            helper.assertTrue(mob.getFactionAllyAssistGoal() == wrapped.getGoal()
                            && mob.targetSelector.getAvailableGoals().stream().anyMatch(g ->
                            g.getGoal() instanceof HurtByTargetGoal && g.getPriority() < wrapped.getPriority()),
                    "assist is the actual registered goal, below ordinary retaliation");
            return wrapped;
        }

        private FactionAllyAssistGoal goal(VampirismEntity mob) {
            return (FactionAllyAssistGoal) wrapped(mob).getGoal();
        }

        private void wall(int dx, int dy, int dz) {
            BlockPos pos = BlockPos.containing(x + dx, y + dy, z + dz);
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            walls.add(pos);
        }

        @Override public void close() {
            VampirismConfig.SERVER.factionAllyAssist.set(before);
            for (BlockPos wall : walls) level.setBlockAndUpdate(wall, Blocks.AIR.defaultBlockState());
            for (LivingEntity entity : entities) {
                if (entity instanceof ServerPlayer player) {
                    player.getServer().getPlayerList().remove(player);
                } else {
                    entity.discard();
                }
            }
        }
    }
}
