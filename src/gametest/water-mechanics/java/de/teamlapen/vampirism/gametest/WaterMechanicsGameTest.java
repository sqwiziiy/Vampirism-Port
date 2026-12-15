package de.teamlapen.vampirism.gametest;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.api.entity.player.skills.ISkillHandler;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.converted.ConvertedCowEntity;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.minion.VampireMinionEntity;
import de.teamlapen.vampirism.entity.player.skills.SkillNode;
import de.teamlapen.vampirism.entity.player.skills.SkillTreeManager;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.entity.player.vampire.skills.VampireSkills;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.GameType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.UUID;

/** Production component and registered-entity checks for the pinned Forge water rules. */
public final class WaterMechanicsGameTest {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void flowingWaterAtFeetUsesVampireLevelAndRefreshesAir(GameTestHelper helper) {
        ServerPlayer low = vampire(helper, 1, new BlockPos(3, 1, 3));
        BlockPos lowWater = helper.absolutePos(new BlockPos(3, 1, 3));
        placeFlowingWater(helper, lowWater, lowWater);
        ServerPlayer max = vampire(helper, VReference.VAMPIRE_FACTION.getHighestReachableLevel(), new BlockPos(9, 1, 3));
        BlockPos maxWater = helper.absolutePos(new BlockPos(9, 1, 3));
        placeFlowingWater(helper, maxWater, maxWater);
        withExplicitFlowingContact(helper, low, lowWater, () -> {
            assertFlowingWater(helper, low, lowWater);
            low.removeEffect(MobEffects.WEAKNESS);
            low.tickCount = 5;
            low.setAirSupply(0);
            VampirePlayer lowComponent = assertFlowingVampireContext(helper, low, lowWater, 5, false, false);
            lowComponent.onServerTick();
            helper.assertTrue(low.getAirSupply() == 300 && !low.hasEffect(MobEffects.WEAKNESS),
                    "air refresh is every tick while water Weakness remains gated to phase 4 modulo 16");
            low.tickCount = 4;
            assertFlowingVampireContext(helper, low, lowWater, 4, false, false);
            lowComponent.onServerTick();
            MobEffectInstance lowWeakness = low.getEffect(MobEffects.WEAKNESS);
            helper.assertTrue(low.getAirSupply() == 300 && lowWeakness != null
                            && lowWeakness.getAmplifier() == 0 && lowWeakness.getDuration() == 80,
                    "level 1 Vampire in verified flowing feet water receives 80 ticks of Weakness I and air refresh");
            BlockPos dryFeet = helper.absolutePos(new BlockPos(3, 1, 8));
            helper.getLevel().setBlock(dryFeet.below(), Blocks.STONE.defaultBlockState(), 3);
            low.setPos(dryFeet.getX() + 0.5D, dryFeet.getY(), dryFeet.getZ() + 0.5D);
            low.tickCount = 7;
            low.doTick();
            helper.assertTrue(!low.isInWater(), "duration-decay control begins with the registered player dry; "
                    + waterSnapshot(helper.getLevel(), low, dryFeet));
            MobEffectInstance dryStart = low.getEffect(MobEffects.WEAKNESS);
            helper.assertTrue(dryStart != null && dryStart.getAmplifier() == 0,
                    "natural duration-decay control starts with the handler's Weakness I effect");
            int dryStartDuration = dryStart.getDuration();
            int dryStartPlayerTick = low.tickCount;
            for (int elapsed = 0; elapsed < 20; elapsed++) {
                low.tickCount++;
                low.doTick();
            }
            int elapsedPlayerTicks = low.tickCount - dryStartPlayerTick;
            MobEffectInstance naturallyDecayed = low.getEffect(MobEffects.WEAKNESS);
            helper.assertTrue(elapsedPlayerTicks == 20,
                    "cadence control executed 20 scheduled ServerPlayer.doTick() entity ticks; elapsed="
                            + elapsedPlayerTicks);
            helper.assertTrue(naturallyDecayed != null && naturallyDecayed.getAmplifier() == 0
                            && naturallyDecayed.getDuration() == dryStartDuration - elapsedPlayerTicks,
                    "vanilla effect duration decays once per actual doTick while dry; start="
                            + dryStartDuration + " elapsed=" + elapsedPlayerTicks + " remaining="
                            + (naturallyDecayed == null ? "absent" : naturallyDecayed.getDuration()));
            helper.assertTrue(!low.isInWater(), "the player remains dry while the water handler is inactive; "
                    + waterSnapshot(helper.getLevel(), low, dryFeet));

            low.setPos(lowWater.getX() + 0.5D, lowWater.getY(), lowWater.getZ() + 0.5D);
            low.tickCount = 11;
            low.doTick();
            assertFlowingWater(helper, low, lowWater);
            MobEffectInstance beforeNonPhase = low.getEffect(MobEffects.WEAKNESS);
            helper.assertTrue(beforeNonPhase != null
                            && beforeNonPhase.getDuration() == naturallyDecayed.getDuration() - 1,
                    "one actual re-entry tick naturally decrements Weakness before the explicit cadence check");
            assertFlowingVampireContext(helper, low, lowWater, 12, false, false);
            int nonPhaseDuration = beforeNonPhase.getDuration();
            lowComponent.onServerTick();
            helper.assertTrue(low.getEffect(MobEffects.WEAKNESS).getDuration() == nonPhaseDuration,
                    "non-phase tick does not refresh the naturally decayed water effect early");

            low.tickCount = 19;
            low.doTick();
            assertFlowingVampireContext(helper, low, lowWater, 4, false, false);
            lowComponent.onServerTick();
            helper.assertTrue(low.getEffect(MobEffects.WEAKNESS).getDuration() == 80,
                    "next phase-4 tick refreshes the water effect to 80 ticks");
            withExplicitFlowingContact(helper, max, maxWater, () -> {
                assertFlowingWater(helper, max, maxWater);
                max.removeEffect(MobEffects.WEAKNESS);
                max.tickCount = 4;
                assertFlowingVampireContext(helper, max, maxWater, 4, false, false);
                vampire(max).onServerTick();
                MobEffectInstance maxWeakness = max.getEffect(MobEffects.WEAKNESS);
                helper.assertTrue(maxWeakness != null && maxWeakness.getAmplifier() == 3
                                && maxWeakness.getDuration() == 80,
                        "maximum-level Vampire receives Forge's level-scaled Weakness IV amplifier 3 for 80 ticks");
                helper.succeed();
            });
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void flowingWaterAboveFeetTriggersWeakness(GameTestHelper helper) {
        BlockPos feet = helper.absolutePos(new BlockPos(4, 1, 4));
        BlockPos upper = feet.above();
        placeFlowingWater(helper, upper, feet);
        ServerPlayer player = vampire(helper, 1, new BlockPos(4, 1, 4));
        withExplicitFlowingContact(helper, player, upper, () -> {
            helper.assertTrue(!helper.getLevel().getFluidState(feet).is(FluidTags.WATER),
                    "upper-cell geometry keeps feet cell dry; " + waterSnapshot(helper.getLevel(), player, feet));
            helper.assertTrue(helper.getLevel().getFluidState(upper).is(FluidTags.WATER),
                    "upper-cell geometry contains tagged WATER; " + waterSnapshot(helper.getLevel(), player, upper));
            helper.assertTrue(helper.getLevel().getFluidState(upper).getFlow(helper.getLevel(), upper).lengthSqr() > 0.0D,
                    "upper-cell geometry has actual nonzero flow; " + waterSnapshot(helper.getLevel(), player, upper));
            helper.assertTrue(player.isInWater(), "upper-cell geometry establishes real entity fluid contact; "
                    + waterSnapshot(helper.getLevel(), player, upper));
            player.removeEffect(MobEffects.WEAKNESS);
            player.tickCount = 4;
            assertFlowingVampireContext(helper, player, upper, 4, false, false);
            vampire(player).onServerTick();
            helper.assertTrue(player.hasEffect(MobEffects.WEAKNESS),
                    "flowing tagged water one block above feet must trigger the same production weakness rule");
            helper.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void stillWaterDryAndRainControls(GameTestHelper helper) {
        BlockPos stillPos = helper.absolutePos(new BlockPos(5, 1, 5));
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            helper.getLevel().setBlock(stillPos.relative(direction), Blocks.STONE.defaultBlockState(), 3);
        }
        helper.getLevel().setBlock(stillPos, Blocks.WATER.defaultBlockState(), 3);
        helper.getLevel().setBlock(stillPos.below(), Blocks.STONE.defaultBlockState(), 3);
        ServerPlayer still = vampire(helper, 1, new BlockPos(5, 1, 5));
        awaitStillContact(helper, still, stillPos, 10, () -> {
            var stillFluid = helper.getLevel().getFluidState(stillPos);
            helper.assertTrue(still.isInWater(), "still-water entity contact is established; "
                    + waterSnapshot(helper.getLevel(), still, stillPos));
            helper.assertTrue(stillFluid.is(FluidTags.WATER), "still-water cell is in WATER tag; "
                    + waterSnapshot(helper.getLevel(), still, stillPos));
            helper.assertTrue(stillFluid.getFlow(helper.getLevel(), stillPos).lengthSqr() == 0.0D,
                    "enclosed still-water flow vector is zero; " + waterSnapshot(helper.getLevel(), still, stillPos));
            still.tickCount = 4;
            vampire(still).onServerTick();
            helper.assertTrue(!still.hasEffect(MobEffects.WEAKNESS),
                    "still water alone does not trigger the flowing-water weakness rule");
            ServerPlayer dry = vampire(helper, 1, new BlockPos(10, 1, 5));
            helper.getLevel().setWeatherParameters(0, 12000, true, false);
            helper.runAfterDelay(1, () -> {
                try {
                    helper.assertTrue(!dry.isInWater(), "rain control player must remain outside fluid");
                    dry.tickCount = 4;
                    vampire(dry).onServerTick();
                    helper.assertTrue(!dry.hasEffect(MobEffects.WEAKNESS),
                            "rain on dry land does not trigger flowing-water weakness");
                } finally {
                    helper.getLevel().setWeatherParameters(12000, 0, false, false);
                }
                helper.succeed();
            });
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void waterResistanceSkillIsRestoredAndSuppressesWeakness(GameTestHelper helper) {
        ServerPlayer player = vampire(helper, VReference.VAMPIRE_FACTION.getHighestReachableLevel(), new BlockPos(4, 1, 4));
        BlockPos water = helper.absolutePos(new BlockPos(4, 1, 4));
        placeFlowingWater(helper, water, water);
        withExplicitFlowingContact(helper, player, water, () -> {
            assertFlowingWater(helper, player, water);
            VampirePlayer component = vampire(player);
            unlockThroughRegisteredTree(helper, component, VampireSkills.WATER_RESISTANCE);
            helper.assertTrue(component.getSpecialAttributes().waterResistance,
                    "registered Water Resistance skill enable callback must set the production immunity flag");

            CompoundTag saved = new CompoundTag();
            component.writeToNbt(saved);
            component.getSkillHandler().disableSkill(VampireSkills.WATER_RESISTANCE);
            helper.assertTrue(!component.getSpecialAttributes().waterResistance,
                    "registered skill disable callback must clear water resistance");
            component.readFromNbt(saved);
            helper.assertTrue(component.getSkillHandler().isSkillEnabled(VampireSkills.WATER_RESISTANCE)
                            && component.getSpecialAttributes().waterResistance,
                    "component NBT load must reapply the saved registered skill toggle");
            player.removeEffect(MobEffects.WEAKNESS);
            player.tickCount = 4;
            assertFlowingVampireContext(helper, player, water, 4, true, false);
            component.onServerTick();
            helper.assertTrue(!player.hasEffect(MobEffects.WEAKNESS),
                    "enabled Water Resistance suppresses the flowing-water effect through the actual component tick");

            component.getSkillHandler().disableSkill(VampireSkills.WATER_RESISTANCE);
            player.removeEffect(MobEffects.WEAKNESS);
            player.tickCount = 4;
            assertFlowingVampireContext(helper, player, water, 4, false, false);
            component.onServerTick();
            helper.assertTrue(!component.getSpecialAttributes().waterResistance
                            && player.hasEffect(MobEffects.WEAKNESS),
                    "revoking the registered skill restores water weakness immediately");
            helper.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void expiredWeaknessIsReappliedByNextQualifyingWaterTick(GameTestHelper helper) {
        ServerPlayer player = vampire(helper, 1, new BlockPos(4, 1, 4));
        BlockPos water = helper.absolutePos(new BlockPos(4, 1, 4));
        placeFlowingWater(helper, water, water);
        withExplicitFlowingContact(helper, player, water, () -> {
            assertFlowingWater(helper, player, water);
            player.removeEffect(MobEffects.WEAKNESS);
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 1, 0));
            player.doTick();
            helper.assertTrue(!player.hasEffect(MobEffects.WEAKNESS),
                    "ordinary ServerPlayer doTick allows the one-tick effect to expire naturally");
            player.tickCount = 20;
            assertFlowingVampireContext(helper, player, water, 4, false, false);
            vampire(player).onServerTick();
            MobEffectInstance restored = player.getEffect(MobEffects.WEAKNESS);
            helper.assertTrue(restored != null && restored.getAmplifier() == 0 && restored.getDuration() == 80,
                    "next qualifying production tick reapplies the Forge-duration Weakness effect");
            helper.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void dryVampireAirRefreshAndHumanControl(GameTestHelper helper) {
        ServerPlayer active = vampire(helper, 1, new BlockPos(4, 1, 4));
        ServerPlayer human = registeredPlayer(helper, "water-dry-human");
        BlockPos dryPos = helper.absolutePos(new BlockPos(4, 1, 4));
        helper.getLevel().setBlock(dryPos.below(), Blocks.STONE.defaultBlockState(), 3);
        active.setAirSupply(0);
        human.setAirSupply(117);
        vampire(active).onServerTick();
        vampire(human).onServerTick();
        helper.assertTrue(!active.isInWater() && active.getAirSupply() == 300
                        && vampire(human).getLevel() == 0 && human.getAirSupply() == 117
                        && !active.hasEffect(MobEffects.WEAKNESS) && !human.hasEffect(MobEffects.WEAKNESS),
                "dry production tick refreshes active Vampire air but leaves human state unchanged");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void dryRainAndHumanControlsDoNotDependOnWaterFixture(GameTestHelper helper) {
        ServerPlayer active = vampire(helper, 1, new BlockPos(4, 1, 4));
        ServerPlayer human = registeredPlayer(helper, "water-rain-human");
        BlockPos feet = helper.absolutePos(new BlockPos(4, 1, 4));
        helper.getLevel().setBlock(feet.below(), Blocks.STONE.defaultBlockState(), 3);
        active.setAirSupply(0);
        human.setAirSupply(117);
        helper.getLevel().setWeatherParameters(0, 12000, true, false);
        try {
            vampire(active).onServerTick();
            vampire(human).onServerTick();
            helper.assertTrue(!active.isInWater() && active.getAirSupply() == 300
                            && !active.hasEffect(MobEffects.WEAKNESS)
                            && vampire(human).getLevel() == 0 && human.getAirSupply() == 117
                            && !human.hasEffect(MobEffects.WEAKNESS),
                    "dry active Vampire air refresh, rain exclusion and human no-op work without water contact");
        } finally {
            helper.getLevel().setWeatherParameters(12000, 0, false, false);
        }
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void waterResistanceSkillPersistenceDoesNotRequireWater(GameTestHelper helper) {
        VampirePlayer component = vampire(vampire(helper, VReference.VAMPIRE_FACTION.getHighestReachableLevel(),
                new BlockPos(4, 1, 4)));
        unlockThroughRegisteredTree(helper, component, VampireSkills.WATER_RESISTANCE);
        CompoundTag saved = new CompoundTag();
        component.writeToNbt(saved);
        component.getSkillHandler().disableSkill(VampireSkills.WATER_RESISTANCE);
        helper.assertTrue(!component.getSpecialAttributes().waterResistance,
                "registered skill disable callback clears water resistance without a water fixture");
        component.readFromNbt(saved);
        helper.assertTrue(component.getSkillHandler().isSkillEnabled(VampireSkills.WATER_RESISTANCE)
                        && component.getSpecialAttributes().waterResistance,
                "component NBT load restores the registered skill toggle without a water fixture");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void creativeHumanAndForeignWeaknessControls(GameTestHelper helper) {
        BlockPos water = helper.absolutePos(new BlockPos(3, 1, 3));
        placeFlowingWater(helper, water, water);
        ServerPlayer creative = vampire(helper, 1, new BlockPos(3, 1, 3));
        creative.getAbilities().instabuild = true;
        withExplicitFlowingContact(helper, creative, water, () -> {
            assertFlowingWater(helper, creative, water);
            creative.tickCount = 4;
            creative.setAirSupply(0);
            assertFlowingVampireContext(helper, creative, water, 4, false, true);
            vampire(creative).onServerTick();
            helper.assertTrue(creative.getAirSupply() == 300 && !creative.hasEffect(MobEffects.WEAKNESS),
                    "creative Vampire keeps Forge air refresh but does not receive water weakness");

            BlockPos humanWater = helper.absolutePos(new BlockPos(6, 1, 3));
            placeFlowingWater(helper, humanWater, humanWater);
            ServerPlayer human = registeredPlayer(helper, "water-human");
            human.setPos(humanWater.getX() + 0.5D, humanWater.getY(), humanWater.getZ() + 0.5D);
            VampirePlayer humanComponent = vampire(human);
            human.doTick();
            human.tickCount = 4;
            human.setAirSupply(117);
            human.removeEffect(MobEffects.WEAKNESS);
            helper.assertTrue(human.isAlive() && !human.isRemoved(), "human control remains alive and present");
            assertFlowingWater(helper, human, humanWater);
            helper.assertTrue(human.blockPosition().equals(humanWater),
                    "human control has real contact with the same explicitly placed flowing water; "
                            + waterSnapshot(helper.getLevel(), human, humanWater));
            helper.assertTrue(human.tickCount % 16 == 4 && humanComponent.getLevel() == 0,
                    "human control is evaluated on phase 4 and has no Vampire faction level");
            humanComponent.onServerTick();
            helper.assertTrue(humanComponent.getLevel() == 0 && human.getAirSupply() == 117
                            && !human.hasEffect(MobEffects.WEAKNESS),
                    "human component returns before Vampire-only water handling");

            ServerPlayer foreign = vampire(helper, 1, new BlockPos(9, 1, 3));
            BlockPos foreignWater = helper.absolutePos(new BlockPos(9, 1, 3));
            placeFlowingWater(helper, foreignWater, foreignWater);
            withExplicitFlowingContact(helper, foreign, foreignWater, () -> {
                assertFlowingWater(helper, foreign, foreignWater);
                foreign.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 4));
                foreign.tickCount = 4;
                assertFlowingVampireContext(helper, foreign, foreignWater, 4, false, false);
                vampire(foreign).onServerTick();
                MobEffectInstance retained = foreign.getEffect(MobEffects.WEAKNESS);
                helper.assertTrue(retained != null && retained.getAmplifier() == 4
                                && retained.getDuration() >= 80,
                        "water Weakness refresh must not replace a stronger unrelated effect with a weaker one");
                helper.succeed();
            });
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void registeredVampireMinionAndConvertedCreatureKeepForgeWaterRules(GameTestHelper helper) {
        BlockPos vampireWater = helper.absolutePos(new BlockPos(3, 1, 3));
        BlockPos minionWater = helper.absolutePos(new BlockPos(7, 1, 3));
        BlockPos convertedWater = helper.absolutePos(new BlockPos(11, 1, 3));
        placeStillWater(helper, vampireWater);
        placeStillWater(helper, minionWater);
        placeStillWater(helper, convertedWater);

        Mob vampire = ModEntities.VAMPIRE.create(helper.getLevel());
        Mob minion = ModEntities.VAMPIRE_MINION.create(helper.getLevel());
        ConvertedCowEntity converted = ModEntities.CONVERTED_COW.create(helper.getLevel());
        helper.assertTrue(vampire != null && minion instanceof VampireMinionEntity && converted != null,
                "registered Vampire, Vampire minion and converted Cow entity types must construct");
        vampire.setNoAi(true);
        minion.setNoAi(true);
        converted.setNoAi(true);
        vampire.setPos(vampireWater.getX() + 0.5D, vampireWater.getY(), vampireWater.getZ() + 0.5D);
        minion.setPos(minionWater.getX() + 0.5D, minionWater.getY(), minionWater.getZ() + 0.5D);
        converted.setPos(convertedWater.getX() + 0.5D, convertedWater.getY(), convertedWater.getZ() + 0.5D);
        vampire.setAirSupply(0);
        minion.setAirSupply(0);
        converted.setAirSupply(0);
        vampire.tickCount = minion.tickCount = converted.tickCount = 0;
        helper.assertTrue(helper.getLevel().addFreshEntity(vampire)
                        && helper.getLevel().addFreshEntity(minion)
                        && helper.getLevel().addFreshEntity(converted),
                "all registered entity fixtures must enter the real test world");
        awaitEntityWaterContact(helper, vampire, vampireWater, 10, () -> {
            awaitEntityWaterContact(helper, minion, minionWater, 10, () -> {
                awaitEntityWaterContact(helper, converted, convertedWater, 10, () -> {
                    for (LivingEntity entity : new LivingEntity[]{vampire, minion, converted}) {
                        BlockPos pos = entity.blockPosition();
                        helper.assertTrue(helper.getLevel().getFluidState(pos).is(FluidTags.WATER),
                                "registered NPC fixture has actual tagged water at its entity cell: "
                                        + waterSnapshot(helper.getLevel(), entity, pos));
                        entity.tickCount = 4;
                        entity.tick();
                        MobEffectInstance weakness = entity.getEffect(MobEffects.WEAKNESS);
                        helper.assertTrue(entity.getAirSupply() == 300 && weakness != null
                                        && weakness.getAmplifier() == 0 && weakness.getDuration() == 80,
                                "NPC/minion/converted creature preserves Forge any-water Weakness I and air refresh: "
                                        + entity.getType());
                    }
                    helper.succeed();
                });
            });
        });
    }

    private static ServerPlayer vampire(GameTestHelper helper, int level, BlockPos relativePos) {
        ServerPlayer player = registeredPlayer(helper, "water-vampire-" + UUID.randomUUID().toString().substring(0, 8));
        BlockPos pos = helper.absolutePos(relativePos);
        player.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        player.getAbilities().instabuild = false;
        helper.assertTrue(FactionPlayerHandler.getOpt(player).orElseThrow()
                        .setFactionAndLevel(VReference.VAMPIRE_FACTION, level),
                "production transition must set the requested Vampire level");
        return player;
    }

    private static ServerPlayer registeredPlayer(GameTestHelper helper, String name) {
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(),
                new GameProfile(UUID.randomUUID(), name));
        helper.getLevel().getServer().getPlayerList().placeNewPlayer(new Connection(PacketFlow.SERVERBOUND), player);
        player.setGameMode(GameType.SURVIVAL);
        return player;
    }

    private static VampirePlayer vampire(ServerPlayer player) {
        return (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(player);
    }

    private static void placeFlowingWater(GameTestHelper helper, BlockPos flowingPos, BlockPos playerFeetPos) {
        BlockPos source = flowingPos.relative(Direction.WEST);
        helper.getLevel().setBlock(playerFeetPos.below(), Blocks.STONE.defaultBlockState(), 3);
        if (!source.below().equals(playerFeetPos)) {
            helper.getLevel().setBlock(source.below(), Blocks.STONE.defaultBlockState(), 3);
        }
        for (BlockPos channel : new BlockPos[]{source, flowingPos}) {
            helper.getLevel().setBlock(channel.relative(Direction.NORTH), Blocks.STONE.defaultBlockState(), 3);
            helper.getLevel().setBlock(channel.relative(Direction.SOUTH), Blocks.STONE.defaultBlockState(), 3);
        }
        helper.getLevel().setBlock(source, Blocks.WATER.defaultBlockState(), 3);
        helper.getLevel().setBlock(flowingPos,
                Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 1), 3);
    }

    private static void placeStillWater(GameTestHelper helper, BlockPos pos) {
        helper.getLevel().setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 3);
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            helper.getLevel().setBlock(pos.relative(direction), Blocks.STONE.defaultBlockState(), 3);
        }
        helper.getLevel().setBlock(pos, Blocks.WATER.defaultBlockState(), 3);
    }

    private static void withExplicitFlowingContact(GameTestHelper helper, ServerPlayer player,
                                                   BlockPos expectedWater, Runnable onReady) {
        player.doTick();
        assertFlowingWater(helper, player, expectedWater);
        onReady.run();
    }

    private static void awaitStillContact(GameTestHelper helper, ServerPlayer player, BlockPos pos,
                                         int remainingTicks, Runnable onReady) {
        helper.runAfterDelay(1, () -> {
            player.doTick();
            var fluid = helper.getLevel().getFluidState(pos);
            boolean ready = !player.isRemoved() && player.isAlive() && player.isInWater()
                    && player.blockPosition().equals(pos) && fluid.is(FluidTags.WATER)
                    && fluid.getFlow(helper.getLevel(), pos).lengthSqr() == 0.0D;
            if (ready) {
                onReady.run();
            } else if (remainingTicks <= 1) {
                helper.fail("bounded wait did not establish still-water contact; remaining=0; "
                        + waterSnapshot(helper.getLevel(), player, pos));
            } else {
                awaitStillContact(helper, player, pos, remainingTicks - 1, onReady);
            }
        });
    }

    private static void awaitEntityWaterContact(GameTestHelper helper, LivingEntity entity, BlockPos pos,
                                                int remainingTicks, Runnable onReady) {
        helper.runAfterDelay(1, () -> {
            entity.tick();
            BlockPos actual = entity.blockPosition();
            boolean ready = !entity.isRemoved() && entity.isAlive() && entity.isInWater()
                    && helper.getLevel().getFluidState(actual).is(FluidTags.WATER);
            if (ready) {
                onReady.run();
            } else if (remainingTicks <= 1) {
                helper.fail("bounded wait did not establish registered entity water contact; remaining=0; "
                        + waterSnapshot(helper.getLevel(), entity, pos));
            } else {
                awaitEntityWaterContact(helper, entity, pos, remainingTicks - 1, onReady);
            }
        });
    }

    private static void assertFlowingWater(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        var fluid = helper.getLevel().getFluidState(pos);
        helper.assertTrue(player.isAlive() && !player.isRemoved(), "player is alive and not removed; "
                + waterSnapshot(helper.getLevel(), player, pos));
        helper.assertTrue(pos.equals(player.blockPosition()) || pos.equals(player.blockPosition().above()),
                "flowing cell is at the player's feet or upper cell; " + waterSnapshot(helper.getLevel(), player, pos));
        helper.assertTrue(player.isInWater(), "player fluid-contact cache is true after ServerPlayer.doTick(); "
                + waterSnapshot(helper.getLevel(), player, pos));
        helper.assertTrue(fluid.is(FluidTags.WATER), "target fluid has WATER tag; "
                + waterSnapshot(helper.getLevel(), player, pos));
        helper.assertTrue(fluid.getFlow(helper.getLevel(), pos).lengthSqr() > 0.0D,
                "target fluid vector has nonzero horizontal flow; " + waterSnapshot(helper.getLevel(), player, pos));
    }

    private static VampirePlayer assertFlowingVampireContext(GameTestHelper helper, ServerPlayer player,
                                                               BlockPos pos, int expectedPhase,
                                                               boolean expectedWaterResistance,
                                                               boolean expectedCreative) {
        assertFlowingWater(helper, player, pos);
        VampirePlayer component = vampire(player);
        helper.assertTrue(component.getLevel() > 0, "water handler requires an active Vampire level");
        helper.assertTrue(player.tickCount % 16 == expectedPhase,
                "handler tick phase is " + expectedPhase + " modulo 16; tickCount=" + player.tickCount);
        helper.assertTrue(component.getSpecialAttributes().waterResistance == expectedWaterResistance,
                "Water Resistance flag matches expected=" + expectedWaterResistance);
        helper.assertTrue(player.getAbilities().instabuild == expectedCreative,
                "creative flag matches expected=" + expectedCreative);
        return component;
    }

    private static String waterSnapshot(ServerLevel level, LivingEntity entity, BlockPos expected) {
        StringBuilder out = new StringBuilder("expected=").append(expected)
                .append(" entityPos=").append(entity.position())
                .append(" entityBlock=").append(entity.blockPosition())
                .append(" box=").append(entity.getBoundingBox())
                .append(" inWater=").append(entity.isInWater())
                .append(" underWater=").append(entity.isUnderWater())
                .append(" onGround=").append(entity.onGround())
                .append(" fallDistance=").append(entity.fallDistance);
        for (Direction direction : Direction.values()) {
            BlockPos pos = expected.relative(direction);
            appendFluidCell(out, level, pos);
        }
        appendFluidCell(out, level, expected);
        return out.toString();
    }

    private static void appendFluidCell(StringBuilder out, ServerLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        var fluid = level.getFluidState(pos);
        out.append(" cell[").append(pos).append("]{loaded=").append(level.hasChunkAt(pos))
                .append(",block=").append(state)
                .append(",fluid=").append(fluid)
                .append(",taggedWater=").append(fluid.is(FluidTags.WATER))
                .append(",height=").append(fluid.getHeight(level, pos))
                .append(",flow=").append(fluid.getFlow(level, pos)).append('}');
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void unlockThroughRegisteredTree(GameTestHelper helper, VampirePlayer component,
                                                    de.teamlapen.vampirism.api.entity.player.skills.ISkill<?> target) {
        ISkillHandler<IVampirePlayer> skills = component.getSkillHandler();
        SkillNode targetNode = SkillTreeManager.getInstance().getSkillTree().getNodeForSkill(target);
        helper.assertTrue(targetNode != null, "registered water-resistance skill must resolve in the production tree");
        ArrayList<SkillNode> path = new ArrayList<>();
        for (SkillNode node = targetNode; node != null; node = node.getParent()) path.add(node);
        Collections.reverse(path);
        skills.addSkillPoints(1000);
        for (SkillNode node : path) {
            ISkill skill = node.containsSkill(target) ? target : node.getElements()[0];
            if (skills.isSkillEnabled(skill)) continue;
            var result = skills.canSkillBeEnabled(skill);
            helper.assertTrue(result == de.teamlapen.vampirism.api.entity.player.skills.ISkillHandler.Result.OK,
                    "production tree must permit parent-first skill acquisition: " + skill + " result=" + result);
            skills.enableSkill(skill);
        }
        helper.assertTrue(skills.isSkillEnabled(target), "Water Resistance must be enabled through SkillHandler");
    }
}
