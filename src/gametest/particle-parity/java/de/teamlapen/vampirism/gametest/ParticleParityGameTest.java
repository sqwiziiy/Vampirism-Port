package de.teamlapen.vampirism.gametest;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.blockentity.TotemBlockEntity;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.ModParticles;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.DarkBloodProjectileEntity;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.vampire.VampireBaronEntity;
import de.teamlapen.vampirism.entity.player.vampire.skills.VampireSkills;
import de.teamlapen.vampirism.items.VampirismVampireSwordItem;
import de.teamlapen.vampirism.particle.GenericParticleOptions;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** Production particle-dispatch checks; the totem case observes its client-tick method in a server fixture. */
@Environment(EnvType.SERVER)
public final class ParticleParityGameTest {

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_particle_parity", timeoutTicks = 120)
    public void registeredTypeAndDarkBloodExpiryDispatchForgeParticleOptions(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(new ResourceLocation("vampirism", "generic")
                        .equals(BuiltInRegistries.PARTICLE_TYPE.getKey(ModParticles.GENERIC)),
                "the generic particle must be registered under the pinned Forge ID");

        DarkBloodProjectileEntity projectile = ModEntities.DARK_BLOOD_PROJECTILE.create(level);
        helper.assertTrue(projectile != null, "the registered Dark Blood Projectile type must create its entity");
        BlockPos origin = helper.absolutePos(new BlockPos(3, 1, 3));
        projectile.moveTo(origin.getX() + 0.5D, origin.getY(), origin.getZ() + 0.5D, 0.0F, 0.0F);
        projectile.setMaxTicks(0);
        helper.assertTrue(level.addFreshEntity(projectile), "the registered projectile must enter the actual level");

        helper.runAfterDelay(3, () -> {
            List<ParticleDispatchProbe.ServerCall> calls = ParticleDispatchProbe.serverCalls().stream()
                    .filter(call -> Math.abs(call.x() - (origin.getX() + 0.5D)) < 0.01D
                            && Math.abs(call.y() - origin.getY()) < 0.01D
                            && Math.abs(call.z() - (origin.getZ() + 0.5D)) < 0.01D)
                    .toList();
            helper.assertTrue(projectile.isRemoved(), "the production projectile lifetime path must run and remove it");
            helper.assertTrue(calls.size() == 2, "projectile expiry must dispatch exactly two generic particle batches: " + calls);
            if (calls.size() == 2) {
                assertServerCall(helper, calls.get(0), "minecraft:spell_1", 7, 0xA01010, 0.2F,
                        40, 1.0D, 1.0D, 1.0D, 0.0D);
                assertServerCall(helper, calls.get(1), "minecraft:spell_6", 10, 0x700505, 1.0F,
                        15, 1.0D, 1.0D, 1.0D, 0.0D);
            }
            helper.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_particle_parity", timeoutTicks = 120)
    public void swordFinisherUsesGenericRedParticleOnlyForAnEligibleTarget(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer noSkillOwner = helper.makeMockServerPlayerInLevel();
        FactionPlayerHandler.getOpt(noSkillOwner).orElseThrow()
                .setFactionAndLevel(VReference.VAMPIRE_FACTION, 1);
        LivingEntity noSkillTarget = addZombie(helper, noSkillOwner, 3.0D, 5.0F);
        VampirismVampireSwordItem sword = (VampirismVampireSwordItem) de.teamlapen.vampirism.core.ModItems.HEART_SEEKER_NORMAL;

        sword.hurtEnemy(new net.minecraft.world.item.ItemStack(sword), noSkillTarget, noSkillOwner);
        helper.assertTrue(callsForTarget(noSkillTarget).isEmpty(),
                "a vampire without Sword Finisher must not emit the finisher effect");

        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(FactionPlayerHandler.getOpt(owner).orElseThrow()
                        .setFactionAndLevel(VReference.VAMPIRE_FACTION, 1),
                "the test owner must join the registered Vampire faction");
        VampirismComponentKeys.VAMPIRE_PLAYER.get(owner).getSkillHandler().enableSkill(VampireSkills.SWORD_FINISHER);
        LivingEntity aboveThreshold = addZombie(helper, owner, 4.0D, 6.0F);
        sword.hurtEnemy(new net.minecraft.world.item.ItemStack(sword), aboveThreshold, owner);
        helper.assertTrue(callsForTarget(aboveThreshold).isEmpty(),
                "a target above the Forge finisher threshold must not emit particles");

        LivingEntity eligible = addZombie(helper, owner, 5.0D, 5.0F);
        sword.hurtEnemy(new net.minecraft.world.item.ItemStack(sword), eligible, owner);
        List<ParticleDispatchProbe.ServerCall> calls = callsForTarget(eligible);
        helper.assertTrue(calls.size() == 1, "an eligible finisher must emit one generic batch: " + calls);
        if (calls.size() == 1) {
            assertServerCall(helper, calls.get(0), "minecraft:effect_4", 12, 0xE02020, 1.0F,
                    15, 0.5D, 0.5D, 0.5D, 0.0D);
        }
        helper.assertTrue(!eligible.isAlive() || eligible.getHealth() <= 0.0F,
                "the original finisher outcome remains lethal at the configured 25% boundary");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_particle_parity", timeoutTicks = 120)
    public void baronSunlightAiStepUsesGenericParticleAndNightControlDoesNot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.setDayTime(6000L);
        // Empty GameTest templates start below sea level; +130 maps this fixture
        // to world Y=70, within the Baron spawn restriction's valid height.
        BlockPos dayPos = helper.absolutePos(new BlockPos(3, 130, 3));
        level.setBlock(dayPos.below(), Blocks.STONE.defaultBlockState(), 3);
        VampireBaronEntity dayBaron = ModEntities.VAMPIRE_BARON.create(level);
        helper.assertTrue(dayBaron != null, "the registered Vampire Baron type must create its entity");
        // A GameTest has no nearby player, so the production ENTITY_LOAD level
        // assignment can reject the unset (-1) level. The particle test is not a
        // difficulty-assignment test; use a valid preassigned level as a real spawn egg does.
        dayBaron.setEntityLevel(0);
        dayBaron.moveTo(dayPos.getX() + 0.5D, dayPos.getY(), dayPos.getZ() + 0.5D, 0.0F, 0.0F);
        helper.assertTrue(dayBaron.isGettingSundamage(level, true),
                "the positive fixture must have valid daytime and unobstructed sun exposure");
        helper.assertTrue(level.addFreshEntity(dayBaron), "the registered Baron must enter the actual level");
        helper.assertTrue(dayBaron.isGettingSundamage(level, true),
                "the inserted Baron must retain its daylight predicate before its production tick");
        dayBaron.aiStep();
        List<ParticleDispatchProbe.ServerCall> dayCalls = callsAt(dayBaron.getX(), dayBaron.getY(), dayBaron.getZ());
        helper.assertTrue(dayBaron.isRemoved(), "the production daylight aiStep callback must remove the Baron");
        helper.assertTrue(dayCalls.size() == 1,
                "daylight aiStep must dispatch one Forge generic particle batch: calls=" + dayCalls
                        + " all=" + ParticleDispatchProbe.serverCalls() + " baronPos=" + dayBaron.position());
        if (dayCalls.size() == 1) {
            assertServerCall(helper, dayCalls.get(0), "minecraft:effect_6", 10, 0x0A0A0A, 0.6F,
                    20, 1.0D, 1.0D, 1.0D, 0.0D);
        }

        level.setDayTime(18000L);
        BlockPos nightPos = helper.absolutePos(new BlockPos(8, 130, 8));
        level.setBlock(nightPos.below(), Blocks.STONE.defaultBlockState(), 3);
        VampireBaronEntity nightBaron = ModEntities.VAMPIRE_BARON.create(level);
        helper.assertTrue(nightBaron != null, "the registered Vampire Baron type must create the night control");
        nightBaron.setEntityLevel(0);
        nightBaron.moveTo(nightPos.getX() + 0.5D, nightPos.getY(), nightPos.getZ() + 0.5D, 0.0F, 0.0F);
        helper.assertTrue(!nightBaron.isGettingSundamage(level, true),
                "the negative fixture must not have sunlight exposure at night");
        helper.assertTrue(level.addFreshEntity(nightBaron), "the night control Baron must enter the actual level");
        helper.assertTrue(!nightBaron.isGettingSundamage(level, true),
                "the inserted night control must retain its no-sun predicate before callback");
        helper.assertTrue(!nightBaron.isRemoved() && level.getEntity(nightBaron.getUUID()) == nightBaron,
                "the registered level-0 Baron must survive production entity-load initialization");
        boolean cachedNightSunBefore = nightBaron.isGettingSundamage(level, false);
        long nightWorldTimeBefore = level.getDayTime();
        float nightAngleBefore = level.getTimeOfDay(1.0F);
        boolean nightSkyVisibleBefore = level.canSeeSky(nightBaron.blockPosition().above());
        boolean nightPresentImmediatelyBeforeAiStep = !nightBaron.isRemoved()
                && level.getEntity(nightBaron.getUUID()) == nightBaron;
        helper.assertTrue(nightPresentImmediatelyBeforeAiStep,
                "the registered night control must still be in the level before aiStep; uuid=" + nightBaron.getUUID()
                        + " y=" + nightBaron.getY() + " removalReason=" + nightBaron.getRemovalReason()
                        + " time=" + level.getDayTime());
        nightBaron.aiStep();
        boolean cachedNightSunAfter = nightBaron.isGettingSundamage(level, false);
        boolean freshNightSunAfter = nightBaron.isGettingSundamage(level, true);
        helper.assertTrue(!nightBaron.isRemoved(), "nighttime aiStep must leave the Baron present; uuid="
                + nightBaron.getUUID() + " registeredType=" + net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(nightBaron.getType())
                + " levelLookup=" + (level.getEntity(nightBaron.getUUID()) == nightBaron)
                + " alive=" + nightBaron.isAlive() + " health=" + nightBaron.getHealth()
                + " removalReason=" + nightBaron.getRemovalReason() + " pos=" + nightBaron.position()
                + " difficulty=" + level.getDifficulty() + " timeBefore=" + nightWorldTimeBefore
                + " angleBefore=" + nightAngleBefore + " skyBefore=" + nightSkyVisibleBefore
                + " presentBeforeAiStep=" + nightPresentImmediatelyBeforeAiStep
                + " cachedSunBefore=" + cachedNightSunBefore + " cachedSunAfter=" + cachedNightSunAfter
                + " freshSunAfter=" + freshNightSunAfter + " timeAfter=" + level.getDayTime()
                + " particleCalls=" + callsAt(nightBaron.getX(), nightBaron.getY(), nightBaron.getZ()));
        helper.assertTrue(callsAt(nightBaron.getX(), nightBaron.getY(), nightBaron.getZ()).isEmpty(),
                "nighttime aiStep must not dispatch the daylight generic particle batch");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_particle_parity", timeoutTicks = 120)
    public void totemClientTickRequestsThreeFactionParticlesOnForgeInterval(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        level.setBlock(pos.below(), ModBlocks.TOTEM_BASE.defaultBlockState(), 3);
        BlockState state = ModBlocks.TOTEM_TOP_VAMPIRISM_VAMPIRE.defaultBlockState();
        level.setBlock(pos, state, 3);
        helper.assertTrue(level.getBlockEntity(pos) instanceof TotemBlockEntity,
                "the registered faction totem must create its production block entity");
        TotemBlockEntity totem = (TotemBlockEntity) level.getBlockEntity(pos);
        CompoundTag ownedState = new CompoundTag();
        ownedState.putString("controllingFaction", VReference.VAMPIRE_FACTION.getID().toString());
        totem.load(ownedState);

        runAtTotemParticlePhase(helper, level, () -> {
            int beforeOwnedTick = ParticleDispatchProbe.localCallCount();
            TotemBlockEntity.clientTick(level, pos, state, totem);
            int expectedColor = VReference.VAMPIRE_FACTION.getColor();
            List<ParticleDispatchProbe.LocalCall> calls = totemCalls(expectedColor, beforeOwnedTick);
            helper.assertTrue(calls.size() == 3, "owned totem tick must request exactly three local particles: " + calls);
            for (ParticleDispatchProbe.LocalCall call : calls) {
                GenericParticleOptions options = call.options();
                helper.assertTrue(options.texture().equals(new ResourceLocation("minecraft", "generic_4"))
                                && options.maxAge() == 20 && options.color() == expectedColor
                                && options.speed() == 0.2F,
                        "totem particle must preserve Forge sprite, lifetime, faction color and speed: " + options);
                helper.assertTrue(Math.abs(call.x() - pos.getX()) <= 30.0D
                                && Math.abs(call.y() - pos.getY()) <= 30.0D
                                && Math.abs(call.z() - pos.getZ()) <= 30.0D,
                        "totem particle position must remain inside Forge's 30-block random cube");
            }

            helper.runAfterDelay(1, () -> {
                helper.assertTrue(level.getGameTime() % 10 != 7,
                        "the immediate negative check must be outside the Forge emission tick");
                int beforeWrongInterval = ParticleDispatchProbe.localCallCount();
                TotemBlockEntity.clientTick(level, pos, state, totem);
                helper.assertTrue(totemCalls(expectedColor, beforeWrongInterval).isEmpty(),
                        "owned totem must not emit on non-matching ticks");

                totem.load(new CompoundTag());
                int beforeNeutralTick = ParticleDispatchProbe.localCallCount();
                TotemBlockEntity.clientTick(level, pos, state, totem);
                helper.assertTrue(totemCalls(expectedColor, beforeNeutralTick).isEmpty(),
                        "neutral totem must not emit the faction orbit");
                helper.succeed();
            });
        });
    }

    private static LivingEntity addZombie(GameTestHelper helper, ServerPlayer owner, double xOffset, float health) {
        LivingEntity zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "registered Zombie type must create the target");
        zombie.moveTo(owner.getX() + xOffset, owner.getY(), owner.getZ(), 0.0F, 0.0F);
        helper.assertTrue(helper.getLevel().addFreshEntity(zombie), "test target must enter the actual GameTest level");
        zombie.setHealth(health);
        return zombie;
    }

    private static List<ParticleDispatchProbe.ServerCall> callsAt(BlockPos origin) {
        return callsAt(origin.getX() + 0.5D, origin.getY(), origin.getZ() + 0.5D);
    }

    private static List<ParticleDispatchProbe.ServerCall> callsAt(double x, double y, double z) {
        return ParticleDispatchProbe.serverCalls().stream()
                .filter(call -> Math.abs(call.x() - x) < 0.01D
                        && Math.abs(call.y() - y) < 0.01D
                        && Math.abs(call.z() - z) < 0.01D)
                .toList();
    }

    private static List<ParticleDispatchProbe.ServerCall> callsForTarget(LivingEntity target) {
        BlockPos pos = target.blockPosition();
        return callsAt(pos.getX(), pos.getY() + target.getBbHeight() / 2.0D, pos.getZ());
    }

    private static List<ParticleDispatchProbe.LocalCall> totemCalls(int color, int since) {
        return ParticleDispatchProbe.localCallsSince(since).stream()
                .filter(call -> call.options().texture().equals(new ResourceLocation("minecraft", "generic_4"))
                        && call.options().maxAge() == 20 && call.options().color() == color)
                .toList();
    }

    private static void runAtTotemParticlePhase(GameTestHelper helper, ServerLevel level, Runnable action) {
        helper.runAfterDelay(1, () -> {
            if (level.getGameTime() % 10 == 7) {
                action.run();
            } else {
                runAtTotemParticlePhase(helper, level, action);
            }
        });
    }

    private static void assertServerCall(GameTestHelper helper, ParticleDispatchProbe.ServerCall call,
                                        String texture, int age, int color, float optionSpeed,
                                        int count, double xOffset, double yOffset, double zOffset, double speed) {
        GenericParticleOptions options = call.options();
        helper.assertTrue(options.texture().equals(new ResourceLocation(texture))
                        && options.maxAge() == age && options.color() == color && options.speed() == optionSpeed,
                "server particle options differ from Forge: " + options);
        helper.assertTrue(call.count() == count && call.xOffset() == xOffset
                        && call.yOffset() == yOffset && call.zOffset() == zOffset && call.speed() == speed,
                "server particle dispatch parameters differ from Forge: " + call);
    }
}
