package de.teamlapen.vampirism.entity.hunter;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.api.entity.factions.IFactionEntity;
import de.teamlapen.vampirism.api.entity.factions.IFactionVillage;
import de.teamlapen.vampirism.api.world.ICaptureAttributes;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.entity.ai.goals.AttackVillageGoal;
import de.teamlapen.vampirism.entity.ai.goals.DefendVillageGoal;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.entity.vampire.BasicVampireEntity;
import de.teamlapen.vampirism.entity.vampire.AdvancedVampireEntity;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Production goal-path and predicate checks for RC2-FINAL-A2. */
public final class FactionTargetingParityGameTest {
    private static final int TARGET_FIXTURE_Y = 200;
    // The test server shares one world between empty-structure cells. Keep this
    // large production query AABB away from the adjacent AttackVillage fixture.
    private static final int DEFEND_FIXTURE_Y = TARGET_FIXTURE_Y + 48;

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 80)
    public void attackVillageGoalUsesVillageAreaInOrdinaryAndForcedModes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        BasicHunterEntity attacker = ModEntities.HUNTER.create(level);
        helper.assertTrue(attacker != null, "registered Basic Hunter must be available");
        attacker.setEntityLevel(0);
        attacker.setNoAi(true);
        attacker.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(8.0D);
        attacker.setPos(origin.getX() + 2.5D, origin.getY() + TARGET_FIXTURE_Y, origin.getZ() + 2.5D);

        double ordinaryLimit = attacker.getAttributeValue(Attributes.FOLLOW_RANGE) * 4.0D;
        double farX = Math.max(ordinaryLimit + 40.0D, 72.0D);
        AABB area = new AABB(origin.getX() + farX - 8.0D, origin.getY() + TARGET_FIXTURE_Y - 4.0D, origin.getZ(),
                origin.getX() + farX + 24.0D, origin.getY() + TARGET_FIXTURE_Y + 8.0D, origin.getZ() + 8.0D);
        MutableCaptureAttributes capture = new MutableCaptureAttributes(area,
                VReference.HUNTER_FACTION, VReference.VAMPIRE_FACTION);
        attacker.attackVillage(capture);

        BasicVampireEntity closestInside = createVampire(level, origin.getX() + farX, origin.getY() + TARGET_FIXTURE_Y, origin.getZ() + 2.5D);
        BasicVampireEntity fartherInside = createVampire(level, origin.getX() + farX + 8.0D, origin.getY() + TARGET_FIXTURE_Y, origin.getZ() + 2.5D);
        BasicVampireEntity closerOutside = createVampire(level, origin.getX() + 3.0D, origin.getY() + TARGET_FIXTURE_Y, origin.getZ() - 2.0D);
        BasicHunterEntity sameFaction = ModEntities.HUNTER.create(level);
        helper.assertTrue(sameFaction != null, "same-faction Hunter control must be available");
        sameFaction.setEntityLevel(0);
        sameFaction.setNoAi(true);
        sameFaction.setPos(origin.getX() + 30.0D, origin.getY() + TARGET_FIXTURE_Y, origin.getZ() + 2.5D);

        List<long[]> forcedChunks = forceAreaChunks(level, area);
        clearHorizontalSight(level, attacker, closestInside);
        clearHorizontalSight(level, attacker, fartherInside);
        helper.assertTrue(level.addFreshEntity(attacker)
                        && level.addFreshEntity(closestInside)
                        && level.addFreshEntity(fartherInside)
                        && level.addFreshEntity(closerOutside)
                        && level.addFreshEntity(sameFaction),
                "participants and candidates must be alive in loaded chunks");
        AttackVillageGoal<?> goal = findGoal(attacker, AttackVillageGoal.class);
        helper.assertTrue(goal != null && attacker.isAttackingVillage() && area.equals(attacker.getTargetVillageArea()),
                "registered attacker goal must have a valid assigned capture role and area");
        helper.assertTrue(attacker.distanceTo(closestInside) > ordinaryLimit && attacker.distanceTo(closestInside) < 128.0D,
                "candidate must exceed the old ordinary follow-distance limit while remaining inside vanilla LOS range: distance="
                        + attacker.distanceTo(closestInside) + " ordinaryLimit=" + ordinaryLimit);
        helper.assertTrue(closerOutside.distanceTo(attacker) < attacker.distanceTo(closestInside)
                        && !area.intersects(closerOutside.getBoundingBox()),
                "nearer opposing control must be outside the assigned village AABB");
        boolean attackCandidateListed = level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, area).contains(closestInside);
        boolean attackFactionEligible = VampirismAPI.factionRegistry().getPredicate(VReference.HUNTER_FACTION, false).test(closestInside);
        boolean attackVisible = attacker.hasLineOfSight(closestInside);
        List<LivingEntity> attackEligibleCandidates = level.getEntitiesOfClass(LivingEntity.class, area,
                VampirismAPI.factionRegistry().getPredicate(VReference.HUNTER_FACTION, false));
        helper.assertTrue(closestInside.isAlive() && area.intersects(closestInside.getBoundingBox())
                        && attackCandidateListed && attackFactionEligible && attackVisible
                        && attackEligibleCandidates.contains(closestInside) && attackEligibleCandidates.contains(fartherInside)
                        && attackEligibleCandidates.size() == 2,
                "attack candidate preconditions: alive=" + closestInside.isAlive() + " inAabb=" + area.intersects(closestInside.getBoundingBox())
                        + " listed=" + attackCandidateListed + " faction=" + attackFactionEligible + " visible=" + attackVisible
                        + " eligibleCandidates=" + attackEligibleCandidates.stream().map(FactionTargetingParityGameTest::describe).toList());

        for (boolean forced : new boolean[]{false, true, false}) {
            capture.forceTargets = forced;
            helper.assertTrue(goal.canUse(), "registered attack goal should acquire in-area target; force=" + forced);
            goal.start();
            helper.assertTrue(attacker.getTarget() == closestInside,
                    "attack goal must choose nearest eligible entity within its AABB; force=" + forced
                            + " selected=" + describe(attacker.getTarget())
                            + " outsideCloser=" + describe(closerOutside)
                            + " fartherInside=" + describe(fartherInside));
            goal.stop();
            attacker.setTarget(null);
        }
        assertBlockedAttackSightControl(helper, level, origin);
        attacker.stopVillageAttackDefense();
        helper.assertTrue(!attacker.isAttackingVillage() && attacker.getCaptureInfo() == null,
                "capture cleanup must clear attack role after the goal-path fixture");
        releaseChunks(level, forcedChunks);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 80)
    public void defendVillageGoalUsesVillageAreaInOrdinaryAndForcedModes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        AdvancedHunterEntity defender = ModEntities.ADVANCED_HUNTER.create(level);
        helper.assertTrue(defender != null, "registered Advanced Hunter must be available");
        defender.setEntityLevel(0);
        defender.setNoAi(true);
        defender.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(8.0D);
        defender.setPos(origin.getX() + 2.5D, origin.getY() + DEFEND_FIXTURE_Y, origin.getZ() + 2.5D);

        double ordinaryLimit = defender.getAttributeValue(Attributes.FOLLOW_RANGE) * 4.0D;
        double targetX = Math.max(ordinaryLimit + 40.0D, 72.0D);
        AABB area = new AABB(origin.getX() + targetX - 8.0D, origin.getY() + DEFEND_FIXTURE_Y - 4.0D, origin.getZ(),
                origin.getX() + targetX + 20.0D, origin.getY() + DEFEND_FIXTURE_Y + 8.0D, origin.getZ() + 8.0D);
        MutableCaptureAttributes capture = new MutableCaptureAttributes(area,
                VReference.VAMPIRE_FACTION, VReference.HUNTER_FACTION);
        defender.defendVillage(capture);
        BasicVampireEntity target = createVampire(level, origin.getX() + targetX, origin.getY() + DEFEND_FIXTURE_Y, origin.getZ() + 2.5D);
        BasicVampireEntity fartherTarget = createVampire(level, origin.getX() + targetX + 8.0D,
                origin.getY() + DEFEND_FIXTURE_Y, origin.getZ() + 2.5D);
        List<long[]> forcedChunks = forceAreaChunks(level, area);
        clearHorizontalSight(level, defender, target);
        helper.assertTrue(level.addFreshEntity(defender) && level.addFreshEntity(target) && level.addFreshEntity(fartherTarget),
                "defender and opposing Vampire must be alive in loaded chunks");
        DefendVillageGoal<?> goal = findGoal(defender, DefendVillageGoal.class);
        helper.assertTrue(goal != null && defender.isDefendingVillage() && area.equals(defender.getTargetVillageArea()),
                "registered defender goal must have a valid assigned capture role and area");
        helper.assertTrue(defender.distanceTo(target) > ordinaryLimit && defender.distanceTo(target) < 128.0D,
                "candidate must exceed the old ordinary follow-distance limit while remaining inside vanilla LOS range: distance="
                        + defender.distanceTo(target) + " ordinaryLimit=" + ordinaryLimit);
        boolean defendCandidateListed = level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, area).contains(target);
        boolean defendFactionEligible = VampirismAPI.factionRegistry().getPredicate(VReference.HUNTER_FACTION, false).test(target);
        boolean defendVisible = defender.hasLineOfSight(target);
        List<LivingEntity> defendEligibleCandidates = level.getEntitiesOfClass(LivingEntity.class, area,
                VampirismAPI.factionRegistry().getPredicate(VReference.HUNTER_FACTION, false));
        helper.assertTrue(target.isAlive() && area.intersects(target.getBoundingBox())
                        && defendCandidateListed && defendFactionEligible && defendVisible
                        && defendEligibleCandidates.contains(target) && defendEligibleCandidates.contains(fartherTarget)
                        && defendEligibleCandidates.size() == 2,
                "defend candidate preconditions: alive=" + target.isAlive() + " inAabb=" + area.intersects(target.getBoundingBox())
                        + " listed=" + defendCandidateListed + " faction=" + defendFactionEligible + " visible=" + defendVisible
                        + " eligibleCandidates=" + defendEligibleCandidates.stream().map(FactionTargetingParityGameTest::describe).toList());

        for (boolean forced : new boolean[]{false, true, false}) {
            capture.forceTargets = forced;
            helper.assertTrue(goal.canUse(), "registered defend goal should acquire in-area target; force=" + forced);
            goal.start();
            helper.assertTrue(defender.getTarget() == target,
                    "defend goal must select opposing in-area target; force=" + forced
                            + " expected=" + describe(target) + " selected=" + describe(defender.getTarget()));
            goal.stop();
            defender.setTarget(null);
        }
        assertBlockedDefendSightControl(helper, level, origin);
        defender.stopVillageAttackDefense();
        helper.assertTrue(!defender.isDefendingVillage() && defender.getCaptureInfo() == null,
                "capture cleanup must clear defend role after the goal-path fixture");
        releaseChunks(level, forcedChunks);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 80)
    public void hunterBasicAndAdvancedAcceptAnyOpposingMobFactionWithoutPriorityChanges(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BasicHunterEntity basic = ModEntities.HUNTER.create(level);
        AdvancedHunterEntity advanced = ModEntities.ADVANCED_HUNTER.create(level);
        BasicVampireEntity vampire = ModEntities.VAMPIRE.create(level);
        AdvancedVampireEntity advancedVampire = ModEntities.ADVANCED_VAMPIRE.create(level);
        helper.assertTrue(basic != null && advanced != null && vampire != null && advancedVampire != null,
                "registered standard Hunter/Vampire types must be constructible");

        TestFactionZombie thirdFactionMob = new TestFactionZombie(level);
        var vampirePlayer = helper.makeMockServerPlayerInLevel();
        var hunterPlayer = helper.makeMockServerPlayerInLevel();
        var neutralPlayer = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(FactionPlayerHandler.getOpt(vampirePlayer).orElseThrow()
                        .setFactionAndLevel(VReference.VAMPIRE_FACTION, 1)
                        && FactionPlayerHandler.getOpt(hunterPlayer).orElseThrow()
                        .setFactionAndLevel(VReference.HUNTER_FACTION, 1),
                "player controls must use production faction components");

        for (HunterBaseEntity hunter : List.of(basic, advanced)) {
            helper.assertTrue(hunter.vampireFactionTarget(false, true).test(vampire)
                            && hunter.vampireFactionTarget(false, true).test(advancedVampire),
                    "Hunter mob target keeps both standard Vampire positives");
            helper.assertTrue(!hunter.vampireFactionTarget(false, true).test(hunter)
                            && !hunter.vampireFactionTarget(false, true).test(new Zombie(EntityType.ZOMBIE, level)),
                    "same-faction and vanilla non-faction mobs remain excluded");
            helper.assertTrue(hunter.vampireFactionTarget(false, true).test(thirdFactionMob),
                    "Hunter mob targeting accepts a distinct opposing faction per Forge");
            var playerPredicate = hunter.vampireFactionTarget(true, false);
            helper.assertTrue(playerPredicate.test(vampirePlayer) && !playerPredicate.test(hunterPlayer)
                            && !playerPredicate.test(neutralPlayer),
                    "Hunter player targeting keeps enemy positive and ally/neutral negative controls");
        }

        VampirePlayer vampireAppearance = VampirePlayer.getOpt(vampirePlayer).orElseThrow();
        vampireAppearance.getSpecialAttributes().disguised = true;
        vampireAppearance.getSpecialAttributes().disguisedAs = VReference.HUNTER_FACTION;
        helper.assertTrue(!basic.vampireFactionTarget(true, false).test(vampirePlayer),
                "a Vampire disguised as Hunter must be treated as an ally");
        vampireAppearance.getSpecialAttributes().disguisedAs = VReference.VAMPIRE_FACTION;
        helper.assertTrue(basic.vampireFactionTarget(true, false).test(vampirePlayer),
                "a Vampire disguise that remains hostile must still be targeted");
        vampireAppearance.getSpecialAttributes().disguised = false;

        helper.assertTrue(VampirismAPI.factionRegistry().getPredicate(
                        VReference.VAMPIRE_FACTION, true, false, true, false, null).test(hunterPlayer)
                        && VampirismAPI.factionRegistry().getPredicate(
                        VReference.VAMPIRE_FACTION, false, true, false, false, null).test(basic),
                "standard Vampire player/mob targeting remains positive");
        assertTargetPriorities(helper, basic, 3, 5, "Basic Hunter");
        assertTargetPriorities(helper, advanced, 3, 5, "Advanced Hunter");
        assertTargetPriorities(helper, vampire, 5, 6, "Basic Vampire");
        assertTargetPriorities(helper, advancedVampire, 4, 5, "Advanced Vampire");
        helper.succeed();
    }

    private static BasicVampireEntity createVampire(ServerLevel level, double x, double y, double z) {
        BasicVampireEntity vampire = ModEntities.VAMPIRE.create(level);
        if (vampire != null) {
            vampire.setEntityLevel(0);
            vampire.setNoAi(true);
            vampire.setPos(x, y, z);
        }
        return vampire;
    }

    private static List<long[]> forceAreaChunks(ServerLevel level, AABB area) {
        List<long[]> chunks = new ArrayList<>();
        int minX = ((int) Math.floor(area.minX)) >> 4;
        int maxX = ((int) Math.floor(area.maxX)) >> 4;
        int minZ = ((int) Math.floor(area.minZ)) >> 4;
        int maxZ = ((int) Math.floor(area.maxZ)) >> 4;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                level.setChunkForced(x, z, true);
                level.getChunk(x, z);
                chunks.add(new long[]{x, z});
            }
        }
        return chunks;
    }

    private static void clearHorizontalSight(ServerLevel level, LivingEntity source, LivingEntity target) {
        int minY = BlockPos.containing(source.getX(), Math.min(source.getEyeY(), target.getEyeY()), source.getZ()).getY() - 1;
        int maxY = BlockPos.containing(target.getX(), Math.max(source.getEyeY(), target.getEyeY()), target.getZ()).getY() + 1;
        int centerZ = BlockPos.containing((source.getX() + target.getX()) / 2.0D,
                (source.getEyeY() + target.getEyeY()) / 2.0D, (source.getZ() + target.getZ()) / 2.0D).getZ();
        int minX = (int) Math.floor(Math.min(source.getX(), target.getX())) - 1;
        int maxX = (int) Math.ceil(Math.max(source.getX(), target.getX())) + 1;
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = centerZ - 2; z <= centerZ + 2; z++) {
                    level.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                }
            }
        }
    }

    private static void assertBlockedAttackSightControl(GameTestHelper helper, ServerLevel level, BlockPos origin) {
        BasicHunterEntity blockedAttacker = ModEntities.HUNTER.create(level);
        helper.assertTrue(blockedAttacker != null, "blocked-sight Hunter control must be available");
        blockedAttacker.setEntityLevel(0);
        blockedAttacker.setNoAi(true);
        blockedAttacker.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(8.0D);
        blockedAttacker.setPos(origin.getX() + 2.5D, origin.getY() + TARGET_FIXTURE_Y, origin.getZ() + 6.5D);
        double targetX = Math.max(blockedAttacker.getAttributeValue(Attributes.FOLLOW_RANGE) * 4.0D + 40.0D, 72.0D);
        BasicVampireEntity blockedTarget = createVampire(level, origin.getX() + targetX, origin.getY() + TARGET_FIXTURE_Y, origin.getZ() + 6.5D);
        AABB area = new AABB(origin.getX() + targetX - 4.0D, origin.getY() + TARGET_FIXTURE_Y - 4.0D, origin.getZ() + 5.5D,
                origin.getX() + targetX + 4.0D, origin.getY() + TARGET_FIXTURE_Y + 8.0D, origin.getZ() + 7.5D);
        blockedAttacker.attackVillage(new MutableCaptureAttributes(area, VReference.HUNTER_FACTION, VReference.VAMPIRE_FACTION));
        helper.assertTrue(level.addFreshEntity(blockedAttacker) && level.addFreshEntity(blockedTarget),
                "blocked-sight participants must be live in the loaded test world");
        int blockX = (int) Math.floor((blockedAttacker.getX() + blockedTarget.getX()) / 2.0D);
        for (int y = origin.getY() + TARGET_FIXTURE_Y - 1; y <= origin.getY() + TARGET_FIXTURE_Y + 3; y++) {
            for (int z = origin.getZ() + 5; z <= origin.getZ() + 8; z++) {
                level.setBlockAndUpdate(new BlockPos(blockX, y, z), Blocks.STONE.defaultBlockState());
            }
        }
        helper.assertTrue(!blockedAttacker.hasLineOfSight(blockedTarget), "opaque wall must block the direct ray control");
        AttackVillageGoal<?> goal = findGoal(blockedAttacker, AttackVillageGoal.class);
        helper.assertTrue(goal != null && !goal.canUse(), "capture goal must reject a target hidden behind a solid wall");
        blockedAttacker.stopVillageAttackDefense();
    }

    private static void assertBlockedDefendSightControl(GameTestHelper helper, ServerLevel level, BlockPos origin) {
        AdvancedHunterEntity blockedDefender = ModEntities.ADVANCED_HUNTER.create(level);
        helper.assertTrue(blockedDefender != null, "blocked-sight Advanced Hunter control must be available");
        blockedDefender.setEntityLevel(0);
        blockedDefender.setNoAi(true);
        blockedDefender.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(8.0D);
        blockedDefender.setPos(origin.getX() + 2.5D, origin.getY() + DEFEND_FIXTURE_Y, origin.getZ() + 6.5D);
        double targetX = Math.max(blockedDefender.getAttributeValue(Attributes.FOLLOW_RANGE) * 4.0D + 40.0D, 72.0D);
        BasicVampireEntity blockedTarget = createVampire(level, origin.getX() + targetX, origin.getY() + DEFEND_FIXTURE_Y, origin.getZ() + 6.5D);
        AABB area = new AABB(origin.getX() + targetX - 4.0D, origin.getY() + DEFEND_FIXTURE_Y - 4.0D, origin.getZ() + 5.5D,
                origin.getX() + targetX + 4.0D, origin.getY() + DEFEND_FIXTURE_Y + 8.0D, origin.getZ() + 7.5D);
        blockedDefender.defendVillage(new MutableCaptureAttributes(area, VReference.VAMPIRE_FACTION, VReference.HUNTER_FACTION));
        helper.assertTrue(level.addFreshEntity(blockedDefender) && level.addFreshEntity(blockedTarget),
                "blocked-sight participants must be live in the loaded test world");
        int blockX = (int) Math.floor((blockedDefender.getX() + blockedTarget.getX()) / 2.0D);
        for (int y = origin.getY() + DEFEND_FIXTURE_Y - 1; y <= origin.getY() + DEFEND_FIXTURE_Y + 3; y++) {
            for (int z = origin.getZ() + 5; z <= origin.getZ() + 8; z++) {
                level.setBlockAndUpdate(new BlockPos(blockX, y, z), Blocks.STONE.defaultBlockState());
            }
        }
        helper.assertTrue(!blockedDefender.hasLineOfSight(blockedTarget), "opaque wall must block the direct ray control");
        DefendVillageGoal<?> goal = findGoal(blockedDefender, DefendVillageGoal.class);
        helper.assertTrue(goal != null && !goal.canUse(), "defend goal must reject a target hidden behind a solid wall");
        blockedDefender.stopVillageAttackDefense();
    }

    private static void releaseChunks(ServerLevel level, List<long[]> chunks) {
        for (long[] chunk : chunks) level.setChunkForced((int) chunk[0], (int) chunk[1], false);
    }

    private static <T> T findGoal(Mob mob, Class<T> goalType) {
        return mob.targetSelector.getAvailableGoals().stream().map(WrappedGoal::getGoal)
                .filter(goalType::isInstance).map(goalType::cast).findFirst().orElse(null);
    }

    private static void assertTargetPriorities(GameTestHelper helper, Mob mob,
                                               int playerPriority, int mobPriority, String label) {
        long playerGoals = mob.targetSelector.getAvailableGoals().stream()
                .filter(wrapped -> wrapped.getPriority() == playerPriority
                        && wrapped.getGoal() instanceof NearestAttackableTargetGoal<?>).count();
        long mobGoals = mob.targetSelector.getAvailableGoals().stream()
                .filter(wrapped -> wrapped.getPriority() == mobPriority
                        && wrapped.getGoal() instanceof NearestAttackableTargetGoal<?>).count();
        helper.assertTrue(playerGoals == 1 && mobGoals == 1,
                label + " target goal priorities changed: player=" + playerGoals + "@" + playerPriority
                        + " mob=" + mobGoals + "@" + mobPriority);
    }

    private static String describe(net.minecraft.world.entity.LivingEntity entity) {
        return entity == null ? "null" : entity.getType() + "/" + entity.getUUID() + "@" + entity.position();
    }

    private static final class MutableCaptureAttributes implements ICaptureAttributes {
        private final AABB area;
        private final IFaction<?> attacking;
        private final IFaction<?> defending;
        private boolean forceTargets;
        private MutableCaptureAttributes(AABB area, IFaction<?> attacking, IFaction<?> defending) {
            this.area = area; this.attacking = attacking; this.defending = defending;
        }
        @Override public IFaction<?> getAttackingFaction() { return attacking; }
        @Override public IFaction<?> getDefendingFaction() { return defending; }
        @Override public BlockPos getPosition() { return BlockPos.containing(area.minX, area.minY, area.minZ); }
        @Override public AABB getVillageArea() { return area; }
        @Override public boolean shouldForceTargets() { return forceTargets; }
    }

    private static final IFaction<IFactionEntity> THIRD_PARTY_FACTION = new IFaction<>() {
        private final ResourceLocation id = new ResourceLocation("test", "hostile_faction");
        @Override public TextColor getChatColor() { return TextColor.fromRgb(0x55AAFF); }
        @Override public int getColor() { return 0x55AAFF; }
        @Override public Class<IFactionEntity> getFactionEntityInterface() { return IFactionEntity.class; }
        @Override public ResourceLocation getID() { return id; }
        @Override public Component getName() { return Component.literal("Test Hostile"); }
        @Override public Component getNamePlural() { return Component.literal("Test Hostiles"); }
        @Override public IFactionVillage getVillageData() { return VReference.HUNTER_FACTION.getVillageData(); }
        @Override public boolean isEntityOfFaction(net.minecraft.world.entity.PathfinderMob entity) {
            return entity instanceof IFactionEntity factionEntity && factionEntity.getFaction() == this;
        }
        @Override public boolean isHostileTowardsNeutral() { return false; }
        @Override public <Z> Optional<TagKey<Z>> getTag(ResourceKey<? extends Registry<Z>> registryKey) {
            return Optional.empty();
        }
    };

    private static final class TestFactionZombie extends Zombie implements IFactionEntity {
        private TestFactionZombie(ServerLevel level) { super(EntityType.ZOMBIE, level); }
        @Override public IFaction<?> getFaction() { return THIRD_PARTY_FACTION; }
        @Override public net.minecraft.world.entity.LivingEntity getRepresentingEntity() { return this; }
    }
}
