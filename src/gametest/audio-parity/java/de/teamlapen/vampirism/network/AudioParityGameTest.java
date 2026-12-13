package de.teamlapen.vampirism.network;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.blockentity.BloodContainerBlockEntity;
import de.teamlapen.vampirism.blockentity.BloodGrinderBlockEntity;
import de.teamlapen.vampirism.blockentity.MotherBlockEntity;
import de.teamlapen.vampirism.blockentity.VulnerableRemainsBlockEntity;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.ModSounds;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.VulnerableRemainsDummyEntity;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.hunter.BasicHunterEntity;
import de.teamlapen.vampirism.entity.player.hunter.skills.HunterSkills;
import de.teamlapen.vampirism.entity.player.vampire.skills.VampireSkills;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.entity.vampire.BasicVampireEntity;
import de.teamlapen.vampirism.api.general.BloodConversionRegistry;
import de.teamlapen.vampirism.gametest.AudioSoundDispatchProbe;
import de.teamlapen.vampirism.items.StakeItem;
import de.teamlapen.vampirism.network.ServerboundToggleActionPacket;
import de.teamlapen.vampirism.network.VampirismPacketIds;
import de.teamlapen.vampirism.util.RegUtil;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/** Focused production dispatch tests; the observer records without canceling sound/status calls. */
public final class AudioParityGameTest {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void successfulStakeKillUsesForgeFxEventAndRejectedTargetDoesNot(GameTestHelper helper) {
        AudioSoundDispatchProbe.clear();
        ServerPlayer hunter = makeHunter(helper);
        BasicVampireEntity vampire = makeVampire(helper, 100.0F, 100.0F, 5, false);
        helper.assertTrue(StakeItem.canKillInstant(vampire, hunter), "registered Vampire must satisfy the production Stake2 rear predicate");
        double expectedY = vampire.getY() + 0.5D * vampire.getEyeHeight();
        ModItems.STAKE.hurtEnemy(new ItemStack(ModItems.STAKE), vampire, hunter);
        List<AudioSoundDispatchProbe.SoundCall> stake = bySound("vampirism:fx.stake");
        helper.assertTrue(!vampire.isAlive() || vampire.isRemoved() || vampire.getHealth() <= 0.0F,
                "the existing eligible instant-kill result must remain unchanged");
        helper.assertTrue(stake.size() == 1, "one eligible instant kill must dispatch exactly one Forge fx.stake event; calls=" + stake);
        AudioSoundDispatchProbe.SoundCall call = stake.get(0);
        helper.assertTrue(call.source() == SoundSource.PLAYERS && call.volume() == 1.5F && call.pitch() == 0.7F
                        && Math.abs(call.x() - vampire.getX()) < 0.001 && Math.abs(call.y() - expectedY) < 0.001
                        && Math.abs(call.z() - vampire.getZ()) < 0.001,
                "Stake sound must retain Forge recipient/category/location/volume/pitch; call=" + call);

        AudioSoundDispatchProbe.clear();
        var cow = EntityType.COW.create(helper.getLevel());
        helper.assertTrue(cow != null, "vanilla negative control must be constructible");
        cow.setNoAi(true);
        cow.setPos(vampire.getX() + 2.0D, vampire.getY(), vampire.getZ());
        helper.assertTrue(helper.getLevel().addFreshEntity(cow), "vanilla negative control must enter the test level");
        ModItems.STAKE.hurtEnemy(new ItemStack(ModItems.STAKE), cow, hunter);
        helper.assertTrue(bySound("vampirism:fx.stake").isEmpty(), "non-vampire hit must not dispatch the Stake instant-kill sound");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void freezeDispatchesOncePerSelectedTargetIncludingImmuneTargets(GameTestHelper helper) {
        AudioSoundDispatchProbe.clear();
        ServerPlayer owner = makeVampireOwner(helper);
        Zombie normal = zombie(helper, owner.getX(), owner.getY(), owner.getZ() + 4.0D);
        Zombie immune = zombie(helper, owner.getX(), owner.getY(), owner.getZ() + 5.0D);
        immune.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
        helper.assertTrue(!immune.canFreeze(), "vanilla leather-boot immunity must be established before activation");
        Zombie outside = zombie(helper, owner.getX(), owner.getY(), owner.getZ() + 12.0D);

        ServerboundToggleActionPacket.handle(new ServerboundToggleActionPacket(
                new net.minecraft.resources.ResourceLocation("vampirism", "freeze")), owner);
        List<AudioSoundDispatchProbe.SoundCall> freeze = bySound("vampirism:fx.freeze");
        helper.assertTrue(freeze.size() == 2, "Forge emits one sound for each selected non-caster target before canFreeze; calls=" + freeze);
        helper.assertTrue(hasAt(freeze, normal.getX(), normal.getY(), normal.getZ())
                        && hasAt(freeze, immune.getX(), immune.getY(), immune.getZ())
                        && !hasAt(freeze, outside.getX(), outside.getY(), outside.getZ()),
                "Freeze event positions must include normal and immune selected targets, but exclude the caster and out-of-area control");
        helper.assertTrue(freeze.stream().allMatch(call -> call.source() == SoundSource.PLAYERS
                        && call.volume() == 1.0F && call.pitch() == 1.0F),
                "each Freeze event must retain Forge PLAYERS/1.0/1.0 parameters");
        helper.assertTrue(normal.hasEffect(de.teamlapen.vampirism.core.ModEffects.FREEZE.get())
                        && !immune.hasEffect(de.teamlapen.vampirism.core.ModEffects.FREEZE.get())
                        && !outside.hasEffect(de.teamlapen.vampirism.core.ModEffects.FREEZE.get()),
                "sound restoration must preserve existing target-freezing eligibility and area behavior");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void grinderDispatchesCustomSoundOnlyAfterSuccessfulBloodTransfer(GameTestHelper helper) {
        AudioSoundDispatchProbe.clear();
        BlockPos grinderPos = helper.absolutePos(new BlockPos(2, 1, 2));
        BlockPos containerPos = grinderPos.below();
        helper.getLevel().setBlock(containerPos, ModBlocks.BLOOD_CONTAINER.defaultBlockState(), 3);
        helper.getLevel().setBlock(grinderPos, ModBlocks.BLOOD_GRINDER.defaultBlockState(), 3);
        var grinderEntity = helper.getLevel().getBlockEntity(grinderPos);
        var containerEntity = helper.getLevel().getBlockEntity(containerPos);
        helper.assertTrue(grinderEntity instanceof BloodGrinderBlockEntity && containerEntity instanceof BloodContainerBlockEntity,
                "registered grinder and blood container block entities must be present");
        helper.assertTrue(BloodConversionRegistry.getImpureBloodValue(Items.BEEF) > 0,
                "registered beef conversion must provide a valid production input");
        BloodGrinderBlockEntity grinder = (BloodGrinderBlockEntity) grinderEntity;
        BloodContainerBlockEntity container = (BloodContainerBlockEntity) containerEntity;
        grinder.setItem(0, new ItemStack(Items.BEEF));

        BloodGrinderBlockEntity.serverTick(helper.getLevel(), grinderPos,
                helper.getLevel().getBlockState(grinderPos), grinder);
        List<AudioSoundDispatchProbe.SoundCall> grinderCalls = bySound("vampirism:block.grinder");
        helper.assertTrue(grinder.getItem(0).isEmpty() && container.fluidStorage.getAmount() > 0,
                "successful production processing must retain its existing one-item/one-transfer behavior");
        helper.assertTrue(grinderCalls.size() == 1, "successful blood transfer must dispatch exactly one custom grinder event; calls=" + grinderCalls);
        AudioSoundDispatchProbe.SoundCall call = grinderCalls.get(0);
        helper.assertTrue(call.source() == SoundSource.BLOCKS && call.volume() == 0.5F && call.pitch() == 0.7F,
                "Grinder must use Forge BLOCKS/0.5/0.7 parameters; call=" + call);
        AudioSoundDispatchProbe.clear();
        BloodGrinderBlockEntity.serverTick(helper.getLevel(), grinderPos,
                helper.getLevel().getBlockState(grinderPos), grinder);
        helper.assertTrue(bySound("vampirism:block.grinder").isEmpty(), "idle cooldown ticks must not replay the processing sound");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void vulnerableRemainsUsesVanillaEntitySoundEventsForNonlethalAndLethalHits(GameTestHelper helper) {
        AudioSoundDispatchProbe.clear();
        BlockPos remainsPos = helper.absolutePos(BlockPos.ZERO);
        helper.getLevel().setBlock(remainsPos, ModBlocks.ACTIVE_VULNERABLE_REMAINS.defaultBlockState(), 3);
        helper.assertTrue(helper.getLevel().getBlockEntity(remainsPos) instanceof VulnerableRemainsBlockEntity,
                "registered active remains block entity must own dummy health");
        ServerLevel level = helper.getLevel();
        VulnerableRemainsBlockEntity remains = (VulnerableRemainsBlockEntity) level.getBlockEntity(remainsPos);
        VulnerableRemainsBlockEntity.serverTick(level, remainsPos, level.getBlockState(remainsPos), remains);
        List<VulnerableRemainsDummyEntity> dummies = level.getEntitiesOfClass(VulnerableRemainsDummyEntity.class,
                new net.minecraft.world.phys.AABB(remainsPos).inflate(3.0D));
        helper.assertTrue(dummies.size() == 1, "production remains tick must create one registered damage proxy");
        VulnerableRemainsDummyEntity dummy = dummies.get(0);

        helper.assertTrue(dummy.hurt(level.damageSources().generic(), 1.0F), "nonlethal production hurt callback must be accepted");
        helper.assertTrue(remains.getHealth() == VulnerableRemainsBlockEntity.MAX_HEALTH - 1,
                "nonlethal hit must keep the existing block-health debit");
        helper.assertTrue(dummy.hurt(level.damageSources().generic(), 200.0F), "lethal block-health production callback must be accepted");
        List<AudioSoundDispatchProbe.EntityStatusCall> statuses = AudioSoundDispatchProbe.entityStatuses().stream()
                .filter(call -> call.entityId().equals(dummy.getUUID())).toList();
        helper.assertTrue(statuses.size() == 2 && statuses.get(0).status() == 2 && statuses.get(1).status() == 3,
                "proxy hurt must dispatch vanilla hurt then death status events so clients use Forge sound hooks; actual=" + statuses);
        helper.assertTrue(ModSounds.REMAINS_HURT != null && ModSounds.REMAINS_DEATH != null,
                "both Forge entity sound hooks must have registered production events");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void motherBossBarObserverReceivesTargetedAmbientSoundPacket(GameTestHelper helper) {
        AudioSoundDispatchProbe.clear();
        BlockPos motherPos = helper.absolutePos(new BlockPos(2, 1, 2));
        helper.getLevel().setBlock(motherPos, ModBlocks.MOTHER.defaultBlockState(), 3);
        helper.assertTrue(helper.getLevel().getBlockEntity(motherPos) instanceof MotherBlockEntity,
                "the registered Mother block must own its production encounter entity");
        MotherBlockEntity mother = (MotherBlockEntity) helper.getLevel().getBlockEntity(motherPos);

        ServerPlayer bossBarObserver = helper.makeMockServerPlayerInLevel();
        bossBarObserver.setPos(motherPos.getX() + 0.5D, motherPos.getY() + 12.0D, motherPos.getZ() + 0.5D);
        ServerPlayer outsideBossArea = helper.makeMockServerPlayerInLevel();
        outsideBossArea.setPos(motherPos.getX() + 0.5D, motherPos.getY() + 30.0D, motherPos.getZ() + 0.5D);

        try {
            var bossEventField = MotherBlockEntity.class.getDeclaredField("bossEvent");
            bossEventField.setAccessible(true);
            net.minecraft.server.level.ServerBossEvent bossEvent =
                    (net.minecraft.server.level.ServerBossEvent) bossEventField.get(mother);
            helper.assertTrue(bossEvent.shouldPlayBossMusic(),
                    "Mother boss event must advertise Forge's playBossMusic flag to clients");

            var updatePlayers = MotherBlockEntity.class.getDeclaredMethod("updatePlayers", ServerLevel.class);
            updatePlayers.setAccessible(true);
            updatePlayers.invoke(mother, helper.getLevel());
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("the production Mother participant update path must be invocable in this fixture", e);
        }

        List<AudioSoundDispatchProbe.BossSoundPacketCall> packets = AudioSoundDispatchProbe.bossSoundPackets();
        helper.assertTrue(packets.size() == 1 && packets.get(0).playerId().equals(bossBarObserver.getUUID())
                        && packets.get(0).soundId().equals("vampirism:ambient.mother")
                        && !packets.get(0).playerId().equals(outsideBossArea.getUUID()),
                "Mother must send its Forge ambient cue to the boss-bar-only observer and exclude players outside its boss area; packets=" + packets);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void motherFinalizationDispatchesRemainsAndMotherDeathOnce(GameTestHelper helper) {
        AudioSoundDispatchProbe.clear();
        BlockPos motherPos = helper.absolutePos(new BlockPos(2, 1, 2));
        BlockPos remainsPos = motherPos.east();
        helper.getLevel().setBlock(motherPos, ModBlocks.MOTHER.defaultBlockState(), 3);
        helper.getLevel().setBlock(remainsPos, ModBlocks.REMAINS.defaultBlockState(), 3);
        helper.assertTrue(helper.getLevel().getBlockEntity(motherPos) instanceof MotherBlockEntity
                        && ModBlocks.REMAINS.defaultBlockState().getBlock() instanceof de.teamlapen.vampirism.blocks.mother.IRemainsBlock,
                "the registered Mother and connected remains blocks must form a production encounter fixture");
        MotherBlockEntity mother = (MotherBlockEntity) helper.getLevel().getBlockEntity(motherPos);

        for (int i = 0; i < 10; i++) {
            MotherBlockEntity.serverTick(helper.getLevel(), motherPos,
                    helper.getLevel().getBlockState(motherPos), mother);
        }

        List<AudioSoundDispatchProbe.SoundCall> remainsCalls = bySound("vampirism:entity.remains.death");
        List<AudioSoundDispatchProbe.SoundCall> motherCalls = bySound("vampirism:fx.mother_death");
        helper.assertTrue(remainsCalls.size() == 1 && motherCalls.size() == 1
                        && remainsCalls.get(0).source() == SoundSource.BLOCKS
                        && remainsCalls.get(0).volume() == 0.2F && remainsCalls.get(0).pitch() == 1.0F
                        && motherCalls.get(0).source() == SoundSource.BLOCKS
                        && motherCalls.get(0).volume() == 2.0F && motherCalls.get(0).pitch() == 0.8F,
                "production finalization must play one Forge remains cue then one Mother cue with exact parameters; remains="
                        + remainsCalls + " mother=" + motherCalls);
        helper.assertTrue(helper.getLevel().getBlockState(remainsPos).isAir()
                        && mother.isCanBeBroken(),
                "audio dispatch must preserve the existing one-layer remains removal and terminal encounter state");
        helper.succeed();
    }

    private static ServerPlayer makeHunter(GameTestHelper helper) {
        ServerPlayer hunter = helper.makeMockServerPlayerInLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        hunter.setPos(origin.getX() + 1.5D, origin.getY() + 2.0D, origin.getZ() + 1.5D);
        helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(hunter)
                        .setFactionAndLevel(VReference.HUNTER_FACTION, 1), "Stake owner must join the registered Hunter faction");
        VampirismComponentKeys.HUNTER_PLAYER.get(hunter).getSkillHandler().enableSkill(HunterSkills.STAKE2);
        return hunter;
    }

    private static BasicVampireEntity makeVampire(GameTestHelper helper, float maxHealth, float health,
                                                   int zOffset, boolean facesAttacker) {
        BasicVampireEntity vampire = ModEntities.VAMPIRE.create(helper.getLevel());
        helper.assertTrue(vampire != null, "registered Basic Vampire must be constructible");
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        vampire.setNoAi(true);
        vampire.setEntityLevel(0);
        vampire.setPos(origin.getX() + 1.5D, origin.getY() + 2.0D, origin.getZ() + zOffset + 0.5D);
        float yaw = facesAttacker ? 180.0F : 0.0F;
        vampire.setYRot(yaw);
        vampire.setYHeadRot(yaw);
        vampire.setYBodyRot(yaw);
        helper.assertTrue(helper.getLevel().addFreshEntity(vampire), "registered Vampire must enter the test world");
        setMaxHealth(vampire, maxHealth);
        vampire.setHealth(health);
        return vampire;
    }

    private static void setMaxHealth(LivingEntity entity, float maxHealth) {
        var attribute = entity.getAttribute(Attributes.MAX_HEALTH);
        helperAttributePresent(entity, attribute != null);
        new ArrayList<>(attribute.getModifiers()).forEach(attribute::removeModifier);
        attribute.setBaseValue(maxHealth);
    }

    private static void helperAttributePresent(LivingEntity entity, boolean present) {
        if (!present) throw new IllegalStateException("Entity lacks max-health attribute: " + entity.getType());
    }

    private static ServerPlayer makeVampireOwner(GameTestHelper helper) {
        helper.getLevel().setDayTime(13_000L);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(FactionPlayerHandler.getOpt(owner).orElseThrow()
                        .setFactionAndLevel(VReference.VAMPIRE_FACTION, 1), "Freeze owner must join the registered Vampire faction");
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        owner.setPos(origin.getX() + 2.5D, origin.getY() + 2.0D, origin.getZ() + 2.5D);
        VampirePlayer vampire = (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(owner);
        vampire.getSkillHandler().enableSkill(VampireSkills.FREEZE);
        return owner;
    }

    private static Zombie zombie(GameTestHelper helper, double x, double y, double z) {
        Zombie zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "registered vanilla Zombie must be constructible");
        zombie.setNoAi(true);
        zombie.setPos(x, y, z);
        helper.assertTrue(helper.getLevel().addFreshEntity(zombie), "Zombie must enter the live GameTest world");
        return zombie;
    }

    private static List<AudioSoundDispatchProbe.SoundCall> bySound(String id) {
        return AudioSoundDispatchProbe.sounds().stream().filter(call -> id.equals(call.id())).toList();
    }

    private static boolean hasAt(List<AudioSoundDispatchProbe.SoundCall> calls, double x, double y, double z) {
        return calls.stream().anyMatch(call -> Math.abs(call.x() - x) < 0.001
                && Math.abs(call.y() - y) < 0.001 && Math.abs(call.z() - z) < 0.001);
    }
}
