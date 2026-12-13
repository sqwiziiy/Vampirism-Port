package de.teamlapen.vampirism.network;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.minion.HunterMinionEntity;
import de.teamlapen.vampirism.entity.minion.MinionCommandState;
import de.teamlapen.vampirism.entity.minion.MinionInventoryAccess;
import de.teamlapen.vampirism.entity.minion.VampireMinionEntity;
import de.teamlapen.vampirism.entity.minion.management.MinionRecallLocation;
import de.teamlapen.vampirism.entity.minion.management.MinionRecallLocationData;
import de.teamlapen.vampirism.entity.minion.management.MinionRecallService;
import de.teamlapen.vampirism.entity.minion.management.PlayerMinionStorage;
import de.teamlapen.vampirism.entity.minion.management.MinionInventory;
import de.teamlapen.vampirism.entity.player.hunter.skills.HunterSkills;
import de.teamlapen.vampirism.entity.player.vampire.skills.VampireSkills;
import de.teamlapen.vampirism.entity.player.hunter.HunterPlayer;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.LiteralContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.TicketType;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.entity.EntityTypeTest;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Fixture-assisted server tests that enter the actual C2S recall handlers. */
public final class MinionRecallGameTest {
    private static final int FAR_BLOCK_X = 512;

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 300)
    public void loadedVampireRecallPreservesEntityAndInventory(GameTestHelper helper) {
        Fixture fixture = createFixture(helper, FactionKind.VAMPIRE);
        ServerboundSelectMinionTaskPacket.handle(new ServerboundSelectMinionTaskPacket(-1, ServerboundSelectMinionTaskPacket.RECALL), fixture.owner());

        assertRecalled(helper, fixture, "loaded vampire recall");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 300)
    public void loadedHunterRecallPreservesEntityAndInventory(GameTestHelper helper) {
        Fixture fixture = createFixture(helper, FactionKind.HUNTER);
        ServerboundSelectMinionTaskPacket.handle(new ServerboundSelectMinionTaskPacket(-1, ServerboundSelectMinionTaskPacket.RECALL), fixture.owner());

        assertRecalled(helper, fixture, "loaded hunter recall");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void vampireDeathRecoveryRespawnIsSingleAndConservesSlotData(GameTestHelper helper) {
        verifyDeathRecoveryRespawn(helper, FactionKind.VAMPIRE);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void hunterDeathRecoveryRespawnIsSingleAndConservesSlotData(GameTestHelper helper) {
        verifyDeathRecoveryRespawn(helper, FactionKind.HUNTER);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void namedRecoveringMinionRespawnRequestShowsSavedName(GameTestHelper helper) {
        Fixture fixture = createFixture(helper, FactionKind.VAMPIRE, "F37LN_Custom");
        ClientboundSystemChatPacket message = requestRespawnWhileRecovering(helper, fixture);
        Component name = assertRecoveringMessage(helper, fixture, message);
        helper.assertTrue(name.getContents() instanceof LiteralContents literal
                        && "F37LN_Custom".equals(literal.text()),
                "the actual respawn request must send the saved custom minion name");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void unnamedRecoveringMinionRespawnRequestUsesEntityName(GameTestHelper helper) {
        Fixture fixture = createFixture(helper, FactionKind.HUNTER, "");
        ClientboundSystemChatPacket message = requestRespawnWhileRecovering(helper, fixture);
        Component name = assertRecoveringMessage(helper, fixture, message);
        String expectedTypeKey = fixture.minion().getType().getDescriptionId();
        helper.assertTrue(name.getContents() instanceof TranslatableContents translated
                        && expectedTypeKey.equals(translated.getKey()),
                "an unnamed minion must use its localized entity name, never its storage UUID");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void legacyRecoveringRecordUsesSavedSnapshotName(GameTestHelper helper) {
        Fixture fixture = createFixture(helper, FactionKind.HUNTER, "F37LN_Old");
        killIntoRecovery(helper, fixture);

        CompoundTag legacy = new CompoundTag();
        fixture.storage().writeToNbt(legacy);
        ListTag entries = legacy.getList("minions", Tag.TAG_COMPOUND);
        helper.assertTrue(entries.size() == 1, "legacy fixture must contain the recovering slot");
        entries.getCompound(0).remove("recovering_name");
        fixture.storage().readFromNbt(legacy);
        PlayerMinionStorage.MinionEntry restored = fixture.storage().getMinionById(fixture.minionId()).orElseThrow();
        helper.assertTrue(restored.recoveringName() == null && restored.respawnSnapshot() != null
                        && restored.respawnSnapshot().contains("CustomName", Tag.TAG_STRING),
                "legacy fixture must omit the new name field while retaining the saved entity snapshot");

        ClientboundSystemChatPacket message = invokeRespawnRequestAndCapture(helper, fixture);
        Component name = assertRecoveringMessage(helper, fixture, message);
        helper.assertTrue(name.getContents() instanceof LiteralContents literal
                        && "F37LN_Old".equals(literal.text()),
                "legacy recovery must prefer its saved custom name from the respawn snapshot");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 300)
    public void lordCapacityReductionRemovesNewestLoadedSlotAndLocation(GameTestHelper helper) {
        Fixture fixture = createFixture(helper, FactionKind.VAMPIRE);
        FactionPlayerHandler handler = FactionPlayerHandler.getOpt(fixture.owner()).orElseThrow();
        helper.assertTrue(handler.setLordLevel(2), "fixture lord must be able to add one temporary minion slot");

        VampireMinionEntity newest = ModEntities.VAMPIRE_MINION.create(fixture.owner().serverLevel());
        helper.assertTrue(newest != null, "second vampire minion must be registered");
        newest.setOwnerUUID(fixture.owner().getUUID());
        newest.applyMinionAppearance("F37_Overflow", -1, 0, -1, "f37l_capacity_fixture");
        newest.setCommandState(MinionCommandState.STAY, "f37l_capacity_fixture", false);
        newest.moveTo(fixture.owner().getX() + 2.0D, fixture.owner().getY(), fixture.owner().getZ(), 0, 0);
        helper.assertTrue(fixture.owner().serverLevel().addFreshEntity(newest), "second minion must enter the test world");
        PlayerMinionStorage storage = fixture.storage();
        helper.assertTrue(storage.addMinion(VReference.VAMPIRE_FACTION.getID(),
                        net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(newest.getType()), newest.getUUID(), 0,
                        MinionCommandState.STAY, "f37l_capacity_fixture"),
                "second logical minion slot must be registered at lord level 2");
        UUID newestUuid = newest.getUUID();
        MinionRecallLocationData locations = MinionRecallLocationData.get(fixture.owner().serverLevel());
        locations.record(fixture.owner().getUUID(), newestUuid, MinionRecallLocation.at(fixture.owner().serverLevel(), newest));

        helper.assertTrue(handler.setLordLevel(1), "lord level must reduce back to 1");
        helper.assertTrue(storage.getMinions().size() == 1, "Forge tail-slot truncation must remove the newest logical slot");
        helper.assertTrue(storage.getMinionById(fixture.minionId()).isPresent(), "the older slot must remain authoritative");
        helper.assertTrue(storage.getMinionByEntityUuid(newestUuid).isEmpty(), "the removed slot UUID must leave owner storage");
        helper.assertTrue(newest.isRemoved(), "a loaded entity from a truncated slot must be discarded");
        helper.assertTrue(locations.find(fixture.owner().getUUID(), newestUuid).isEmpty(), "the retired incarnation must leave the world location index");
        helper.assertTrue(!locations.isRetired(fixture.owner().getUUID(), newestUuid), "loaded retirement must consume its marker immediately");
        helper.assertTrue(countOwnedMinions(fixture.owner().serverLevel(), fixture.owner().getUUID()) == 1,
                "exactly the remaining slot entity must stay loaded");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 700)
    public void capacityRemovalRetiresUnloadedMinionWhenOldChunkLoads(GameTestHelper helper) {
        Fixture fixture = createFixture(helper, FactionKind.VAMPIRE);
        Entity minion = fixture.minion();
        ServerLevel level = fixture.owner().serverLevel();
        minion.teleportToWithTicket(FAR_BLOCK_X + 0.5D, fixture.owner().getY(),
                helper.absolutePos(BlockPos.ZERO).getZ() + 0.5D);
        ChunkPos source = minion.chunkPosition();
        level.getChunkSource().removeRegionTicket(TicketType.POST_TELEPORT, source, 0, minion.getId());
        waitForCapacityRetirement(helper, fixture, source, 0);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 300)
    public void vampireRegisteredCommandTasksUpdateAndPersistEntityState(GameTestHelper helper) {
        verifyCommandTaskState(helper, FactionKind.VAMPIRE);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 300)
    public void hunterRegisteredCommandTasksUpdateAndPersistEntityState(GameTestHelper helper) {
        verifyCommandTaskState(helper, FactionKind.HUNTER);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void vampireCollectTaskProducesOneResultAndCanBeRecalled(GameTestHelper helper) {
        verifyCollectTask(helper, FactionKind.VAMPIRE);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void hunterCollectTaskProducesOneResultAndCanBeRecalled(GameTestHelper helper) {
        verifyCollectTask(helper, FactionKind.HUNTER);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void vampireBatchRecallPreservesTwoDistinctCollectingMinionNames(GameTestHelper helper) {
        Fixture first = createFixture(helper, FactionKind.VAMPIRE, "СеверныйВетер");
        ServerPlayer owner = first.owner();
        PlayerMinionStorage storage = first.storage();
        helper.assertTrue(FactionPlayerHandler.getOpt(owner).orElseThrow().setLordLevel(2)
                        && storage.getMaxMinions() >= 2,
                "pair fixture must unlock a real second slot through the owner's lord capacity");

        VampireMinionEntity second = ModEntities.VAMPIRE_MINION.create(owner.serverLevel());
        helper.assertTrue(second != null, "second registered Vampire minion must be available");
        second.setOwnerUUID(owner.getUUID());
        second.setNoAi(true);
        second.setInvulnerable(true);
        second.applyMinionAppearance("ЗвёзднаяТень", -1, 0, -1, "f46rn_two_name_fixture");
        second.setCommandState(MinionCommandState.STAY, "f46rn_two_name_fixture");
        second.moveTo(owner.getX() + 3.0D, owner.getY(), owner.getZ(), owner.getYRot(), owner.getXRot());
        second.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        helper.assertTrue(owner.serverLevel().addFreshEntity(second), "second minion must be registered in the test level");
        second.getMinionInventory().setItem(6, new ItemStack(Items.DIAMOND, 2));
        helper.assertTrue(storage.addMinion(VReference.VAMPIRE_FACTION.getID(),
                        BuiltInRegistries.ENTITY_TYPE.getKey(second.getType()), second.getUUID(), 0,
                        MinionCommandState.STAY, "f46rn_two_name_fixture"),
                "second distinct minion must receive its own logical owner slot");
        UUID secondMinionId = storage.getMinionByEntityUuid(second.getUUID()).orElseThrow().minionId();

        VampirePlayer vampirePlayer = (VampirePlayer) FactionPlayerHandler.getOpt(owner).orElseThrow()
                .getCurrentFactionPlayer().orElseThrow();
        vampirePlayer.getSkillHandler().enableSkill(VampireSkills.MINION_COLLECT);
        int oldCooldown = VampirismConfig.BALANCE.miResourceCooldown.get();
        VampirismConfig.BALANCE.miResourceCooldown.set(1);
        ServerboundSelectMinionTaskPacket.handle(new ServerboundSelectMinionTaskPacket(first.minion().getId(),
                ServerboundSelectMinionTaskPacket.COLLECT_BLOOD), owner);
        ServerboundSelectMinionTaskPacket.handle(new ServerboundSelectMinionTaskPacket(second.getId(),
                ServerboundSelectMinionTaskPacket.COLLECT_BLOOD), owner);
        VampirismConfig.BALANCE.miResourceCooldown.set(oldCooldown);

        PlayerMinionStorage.MinionEntry firstCollecting = storage.getMinionById(first.minionId()).orElseThrow();
        PlayerMinionStorage.MinionEntry secondCollecting = storage.getMinionById(secondMinionId).orElseThrow();
        helper.assertTrue(firstCollecting.lifecycle() == PlayerMinionStorage.MinionLifecycle.COLLECTING
                        && secondCollecting.lifecycle() == PlayerMinionStorage.MinionLifecycle.COLLECTING,
                "both real task requests must move their separate slots into COLLECTING");
        helper.assertTrue("СеверныйВетер".equals(firstCollecting.canonicalName())
                        && "ЗвёзднаяТень".equals(secondCollecting.canonicalName())
                        && "СеверныйВетер".equals(customNameFromSnapshot(firstCollecting.respawnSnapshot()))
                        && "ЗвёзднаяТень".equals(customNameFromSnapshot(secondCollecting.respawnSnapshot())),
                "each collecting slot and its own snapshot must retain its distinct canonical name");

        helper.runAfterDelay(3, () -> {
            PlayerMinionStorage.MinionEntry firstWithOutput = storage.getMinionById(first.minionId()).orElseThrow();
            PlayerMinionStorage.MinionEntry secondWithOutput = storage.getMinionById(secondMinionId).orElseThrow();
            MinionInventory firstInventory = inventoryFromSnapshot(firstWithOutput.respawnSnapshot());
            MinionInventory secondInventory = inventoryFromSnapshot(secondWithOutput.respawnSnapshot());
            helper.assertTrue(countNonDiamondItems(firstInventory) > 0 && countNonDiamondItems(secondInventory) > 0,
                    "both production background collection ticks must save a result into the correct slot snapshot");
            List<String> firstCollected = inventorySignature(firstInventory);
            List<String> secondCollected = inventorySignature(secondInventory);

            ServerboundSelectMinionTaskPacket.handle(new ServerboundSelectMinionTaskPacket(-1,
                    ServerboundSelectMinionTaskPacket.RECALL), owner);
            PlayerMinionStorage.MinionEntry firstActive = storage.getMinionById(first.minionId()).orElseThrow();
            PlayerMinionStorage.MinionEntry secondActive = storage.getMinionById(secondMinionId).orElseThrow();
            Entity firstReturnedEntity = findLoadedEntity(owner.getServer(), firstActive.entityUuid());
            Entity secondReturnedEntity = findLoadedEntity(owner.getServer(), secondActive.entityUuid());
            helper.assertTrue(firstActive.lifecycle() == PlayerMinionStorage.MinionLifecycle.ACTIVE
                            && secondActive.lifecycle() == PlayerMinionStorage.MinionLifecycle.ACTIVE,
                    "production all-recall request must return both collecting logical slots");
            helper.assertTrue(firstReturnedEntity instanceof MinionInventoryAccess firstReturned
                            && secondReturnedEntity instanceof MinionInventoryAccess secondReturned
                            && "СеверныйВетер".equals(firstReturned.getMinionName())
                            && "ЗвёзднаяТень".equals(secondReturned.getMinionName()),
                    "batch return must restore each distinct minion name without cross-slot substitution");
            helper.assertTrue(firstReturnedEntity != secondReturnedEntity
                            && firstReturnedEntity.getUUID().equals(firstActive.entityUuid())
                            && secondReturnedEntity.getUUID().equals(secondActive.entityUuid())
                            && inventorySignature(((MinionInventoryAccess) firstReturnedEntity).getMinionInventory()).equals(firstCollected)
                            && inventorySignature(((MinionInventoryAccess) secondReturnedEntity).getMinionInventory()).equals(secondCollected),
                    "batch return must preserve both returned entities and their exact collected inventories");
            UUID firstReturnedUuid = firstActive.entityUuid();
            UUID secondReturnedUuid = secondActive.entityUuid();
            ServerboundSelectMinionTaskPacket.handle(new ServerboundSelectMinionTaskPacket(-1,
                    ServerboundSelectMinionTaskPacket.RECALL), owner);
            helper.assertTrue(firstReturnedUuid.equals(storage.getMinionById(first.minionId()).orElseThrow().entityUuid())
                            && secondReturnedUuid.equals(storage.getMinionById(secondMinionId).orElseThrow().entityUuid())
                            && countOwnedMinions(owner.getServer(), owner.getUUID()) == 2,
                    "repeated all-recall must not duplicate either minion or replace its active incarnation");
            helper.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 300)
    public void activeLocationUsesWorldIndexAndLegacySummaryRemainsReadable(GameTestHelper helper) {
        Fixture fixture = createFixture(helper, FactionKind.VAMPIRE);
        MinionRecallLocation location = MinionRecallLocation.at(fixture.owner().serverLevel(), fixture.minion());
        helper.assertTrue(fixture.storage().updateLastKnownLocation(fixture.entityUuid(), location, "f37_gametest_serialization"),
                "active owner record must accept its actual loaded location");

        CompoundTag saved = new CompoundTag();
        fixture.storage().writeToNbt(saved);
        CompoundTag roundTrip = saved.copy();
        fixture.storage().readFromNbt(roundTrip);
        PlayerMinionStorage.MinionEntry restored = fixture.storage().getMinionById(fixture.minionId()).orElseThrow();
        helper.assertTrue(restored.lastKnownLocation() == null,
                "new player-component writes must not keep a second serialized location copy");
        helper.assertTrue(location.equals(MinionRecallLocationData.get(fixture.owner().serverLevel())
                        .find(fixture.owner().getUUID(), fixture.entityUuid()).orElse(null)),
                "world SavedData must preserve exact owner/entity dimension and chunk");
        helper.assertTrue(fixture.entityUuid().equals(restored.entityUuid()), "storage NBT round-trip must preserve entity UUID");
        helper.assertTrue(restored.lifecycle() == PlayerMinionStorage.MinionLifecycle.ACTIVE,
                "storage NBT round-trip must preserve ACTIVE lifecycle");

        ListTag entries = roundTrip.getList("minions", net.minecraft.nbt.Tag.TAG_COMPOUND);
        CompoundTag legacy = roundTrip.copy();
        CompoundTag legacyEntry = entries.getCompound(0).copy();
        legacyEntry.remove("last_location_dimension");
        legacyEntry.remove("last_location_chunk_x");
        legacyEntry.remove("last_location_chunk_z");
        ListTag legacyEntries = new ListTag();
        legacyEntries.add(legacyEntry);
        legacy.put("minions", legacyEntries);
        fixture.storage().readFromNbt(legacy);
        PlayerMinionStorage.MinionEntry old = fixture.storage().getMinionById(fixture.minionId()).orElseThrow();
        helper.assertTrue(old.lifecycle() == PlayerMinionStorage.MinionLifecycle.ACTIVE,
                "legacy summary-only entry must remain present and ACTIVE");
        helper.assertTrue(fixture.entityUuid().equals(old.entityUuid()), "legacy summary-only entry UUID must not be reassigned");
        helper.assertTrue(old.lastKnownLocation() == null, "legacy summary must not invent a component location");
        ServerboundCallSingleMinionPacket.handle(new ServerboundCallSingleMinionPacket(fixture.minionId()), fixture.owner());
        assertRecalled(helper, fixture, "loaded legacy active recall");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 700)
    public void unloadedVampireRecallReloadsTheRealEntityAndLeavesNoOldCopy(GameTestHelper helper) {
        verifyUnloadRecall(helper, FactionKind.VAMPIRE, false, MinionCommandState.STAY);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 700)
    public void unloadedVampireSingleSelectionUsesTheSameBoundedRecall(GameTestHelper helper) {
        verifyUnloadRecall(helper, FactionKind.VAMPIRE, true, MinionCommandState.STAY);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 700)
    public void unloadedVampireDefendAreaCallSingleRecallsSameEntity(GameTestHelper helper) {
        verifyUnloadRecall(helper, FactionKind.VAMPIRE, true, MinionCommandState.DEFEND_AREA);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 700)
    public void unloadedVampireDefendAreaCallAllRecallsSameEntity(GameTestHelper helper) {
        verifyUnloadRecall(helper, FactionKind.VAMPIRE, false, MinionCommandState.DEFEND_AREA);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 700)
    public void unloadedHunterRecallReloadsTheRealEntityAndLeavesNoOldCopy(GameTestHelper helper) {
        verifyUnloadRecall(helper, FactionKind.HUNTER, false);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 700)
    public void unloadedHunterSingleSelectionUsesTheSameBoundedRecall(GameTestHelper helper) {
        verifyUnloadRecall(helper, FactionKind.HUNTER, true);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 300)
    public void unloadedLegacyActiveWithoutLocationRefusesWithoutCreatingReplacement(GameTestHelper helper) {
        Fixture fixture = createFixture(helper, FactionKind.VAMPIRE);
        Entity minion = fixture.minion();
        ServerLevel level = fixture.owner().serverLevel();
        double farX = FAR_BLOCK_X + 0.5D;
        double farZ = helper.absolutePos(BlockPos.ZERO).getZ() + 0.5D;
        minion.teleportToWithTicket(farX, fixture.owner().getY(), farZ);
        ChunkPos source = minion.chunkPosition();
        level.getChunkSource().removeRegionTicket(TicketType.POST_TELEPORT, source, 0, minion.getId());
        waitForLegacySourceUnload(helper, fixture, source, 0);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 700)
    public void pendingRecallIsCancelledWhenLordEligibilityIsLost(GameTestHelper helper) {
        verifyPendingRecallEligibilityLoss(helper, false);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 700)
    public void pendingRecallIsCancelledWhenOwnerChangesFaction(GameTestHelper helper) {
        verifyPendingRecallEligibilityLoss(helper, true);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 300)
    public void callAllSkipsLockedMinionButSingleRecallMatchesForgeDirectRecall(GameTestHelper helper) {
        Fixture fixture = createFixture(helper, FactionKind.HUNTER);
        Entity minion = fixture.minion();
        minion.teleportTo(fixture.owner().getX() + 12.0D, fixture.owner().getY(), fixture.owner().getZ());
        ((MinionInventoryAccess) minion).setTaskLocked(true, "f37_gametest_fixture");
        PlayerMinionStorage.MinionEntry locked = fixture.storage().getMinionById(fixture.minionId()).orElseThrow();
        helper.assertTrue(locked.taskLocked(), "entity task lock must be mirrored in the owner record");
        double xBeforeCallAll = minion.getX();

        CapturingPacketListener capture = new CapturingPacketListener(fixture.owner());
        ServerGamePacketListenerImpl previous = fixture.owner().connection;
        fixture.owner().connection = capture;
        try {
            ServerboundSelectMinionTaskPacket.handle(new ServerboundSelectMinionTaskPacket(-1,
                    ServerboundSelectMinionTaskPacket.RECALL), fixture.owner());
        } finally {
            fixture.owner().connection = previous;
        }
        helper.assertTrue(Math.abs(minion.getX() - xBeforeCallAll) < 0.01D,
                "Forge call-all must leave a task-locked minion in place");
        List<ClientboundSystemChatPacket> callAllMessages = capture.sentPackets.stream()
                .filter(ClientboundSystemChatPacket.class::isInstance)
                .map(ClientboundSystemChatPacket.class::cast)
                .toList();
        helper.assertTrue(callAllMessages.stream().anyMatch(packet -> hasTranslationKey(packet,
                        "text.vampirism.minion.command.task_locked")),
                "call-all must explain that the active minion is task-locked rather than claim none is loaded");
        helper.assertTrue(callAllMessages.stream().noneMatch(packet -> hasTranslationKey(packet,
                        "text.vampirism.minion.command.no_loaded_minion")),
                "call-all must not report no loaded minions when the owned task-locked minion is present");

        ServerboundCallSingleMinionPacket.handle(new ServerboundCallSingleMinionPacket(fixture.minionId()), fixture.owner());
        Entity recalled = fixture.owner().serverLevel().getEntity(fixture.entityUuid());
        helper.assertTrue(recalled != null && recalled.distanceToSqr(fixture.owner()) < 16.0D,
                "Forge direct single recall must return the selected minion despite its task lock");
        helper.assertTrue(((MinionInventoryAccess) recalled).isTaskLocked(),
                "single recall must preserve the task-lock state");
        assertEntityConserved(helper, fixture, recalled, "task-locked single recall");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 300)
    public void globalCollectBloodAssignsUnlockedVampireAndReturnsSuccessFeedback(GameTestHelper helper) {
        Fixture fixture = createFixture(helper, FactionKind.VAMPIRE);
        enableBloodCollection(fixture);
        List<ClientboundSystemChatPacket> feedback = invokeCollectBloodAndCapture(fixture, -1);

        PlayerMinionStorage.MinionEntry entry = fixture.storage().getMinionById(fixture.minionId()).orElseThrow();
        helper.assertTrue(entry.lifecycle() == PlayerMinionStorage.MinionLifecycle.COLLECTING
                        && ServerboundSelectMinionTaskPacket.COLLECT_BLOOD.equals(entry.activeTaskId())
                        && entry.respawnSnapshot() != null,
                "the real global task handler must release an eligible unlocked vampire into collection");
        helper.assertTrue(fixture.minion().isRemoved(),
                "successful collection must retain the existing entity-to-slot transition");
        helper.assertTrue(feedback.stream().anyMatch(packet -> hasTranslationKey(packet,
                        "text.vampirism.minion.command.changed"))
                        && feedback.stream().anyMatch(packet -> hasTranslationKey(packet,
                        "minion_task.vampirism.collect_blood.start")),
                "successful global collection must return the normal success and task-start messages");
        helper.assertTrue(feedback.stream().noneMatch(packet -> hasTranslationKey(packet,
                        "text.vampirism.minion.command.all_task_locked")
                        || hasTranslationKey(packet, "text.vampirism.minion.command.no_loaded_minion")),
                "successful collection must not report a lock or no-minion failure");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 300)
    public void globalCollectBloodExplainsWhenAllEligibleMinionsAreLocked(GameTestHelper helper) {
        Fixture fixture = createFixture(helper, FactionKind.VAMPIRE);
        enableBloodCollection(fixture);
        fixture.access().setTaskLocked(true, "rc2_01_final_global_collect_locked");
        List<ClientboundSystemChatPacket> feedback = invokeCollectBloodAndCapture(fixture, -1);

        PlayerMinionStorage.MinionEntry entry = fixture.storage().getMinionById(fixture.minionId()).orElseThrow();
        helper.assertTrue(entry.lifecycle() == PlayerMinionStorage.MinionLifecycle.ACTIVE
                        && fixture.entityUuid().equals(entry.entityUuid()) && entry.taskLocked()
                        && fixture.minion().isAlive(),
                "a global Collect Blood request must leave every locked minion and owner slot unchanged");
        helper.assertTrue(feedback.stream().anyMatch(packet -> hasTranslationKey(packet,
                        "text.vampirism.minion.command.all_task_locked")),
                "the actual global handler must explain that all eligible minions ignore global commands");
        helper.assertTrue(feedback.stream().noneMatch(packet -> hasTranslationKey(packet,
                        "text.vampirism.minion.command.no_loaded_minion")
                        || hasTranslationKey(packet, "text.vampirism.minion.command.changed")),
                "an all-locked result must not claim there are no loaded minions or report success");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 300)
    public void globalCollectBloodKeepsMixedLockedAndUnlockedResultsAccurate(GameTestHelper helper) {
        Fixture fixture = createFixture(helper, FactionKind.VAMPIRE);
        enableBloodCollection(fixture);
        fixture.access().setTaskLocked(true, "rc2_01_final_mixed_collect_locked");
        helper.assertTrue(FactionPlayerHandler.getOpt(fixture.owner()).orElseThrow().setLordLevel(2),
                "the owner must have a second production minion slot for the mixed-result control");

        VampireMinionEntity unlocked = ModEntities.VAMPIRE_MINION.create(fixture.owner().serverLevel());
        helper.assertTrue(unlocked != null, "second registered vampire minion must be available");
        unlocked.setOwnerUUID(fixture.owner().getUUID());
        unlocked.setNoAi(true);
        unlocked.setInvulnerable(true);
        unlocked.applyMinionAppearance("RC2_Unlocked", -1, 0, -1, "rc2_01_final_mixed_collect");
        unlocked.setCommandState(MinionCommandState.STAY, "rc2_01_final_mixed_collect", false);
        unlocked.moveTo(fixture.owner().getX() + 2.0D, fixture.owner().getY(), fixture.owner().getZ(), 0, 0);
        helper.assertTrue(fixture.owner().serverLevel().addFreshEntity(unlocked),
                "the unlocked control vampire must be registered in the level");
        helper.assertTrue(fixture.storage().addMinion(VReference.VAMPIRE_FACTION.getID(),
                        BuiltInRegistries.ENTITY_TYPE.getKey(unlocked.getType()), unlocked.getUUID(), 0,
                        MinionCommandState.STAY, "rc2_01_final_mixed_collect"),
                "the unlocked control must receive a separate authoritative owner slot");
        UUID unlockedSlot = fixture.storage().getMinionByEntityUuid(unlocked.getUUID()).orElseThrow().minionId();

        List<ClientboundSystemChatPacket> feedback = invokeCollectBloodAndCapture(fixture, -1);
        PlayerMinionStorage.MinionEntry lockedEntry = fixture.storage().getMinionById(fixture.minionId()).orElseThrow();
        PlayerMinionStorage.MinionEntry unlockedEntry = fixture.storage().getMinionById(unlockedSlot).orElseThrow();
        helper.assertTrue(lockedEntry.lifecycle() == PlayerMinionStorage.MinionLifecycle.ACTIVE
                        && lockedEntry.taskLocked() && fixture.minion().isAlive(),
                "global collection must continue skipping the locked vampire");
        helper.assertTrue(unlockedEntry.lifecycle() == PlayerMinionStorage.MinionLifecycle.COLLECTING
                        && ServerboundSelectMinionTaskPacket.COLLECT_BLOOD.equals(unlockedEntry.activeTaskId())
                        && unlocked.isRemoved(),
                "global collection must assign the unlocked vampire while preserving the mixed result");
        helper.assertTrue(feedback.stream().anyMatch(packet -> hasTranslationKey(packet,
                        "text.vampirism.minion.command.changed"))
                        && feedback.stream().noneMatch(packet -> hasTranslationKey(packet,
                        "text.vampirism.minion.command.all_task_locked")
                        || hasTranslationKey(packet, "text.vampirism.minion.command.no_loaded_minion")),
                "mixed processing must report success without claiming all minions are locked or absent");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 300)
    public void directCollectBloodMatchesForgeAndCanSelectTaskLockedMinion(GameTestHelper helper) {
        Fixture fixture = createFixture(helper, FactionKind.VAMPIRE);
        enableBloodCollection(fixture);
        fixture.access().setTaskLocked(true, "rc2_01_final_direct_collect_locked");
        List<ClientboundSystemChatPacket> feedback = invokeCollectBloodAndCapture(fixture, fixture.minion().getId());

        PlayerMinionStorage.MinionEntry entry = fixture.storage().getMinionById(fixture.minionId()).orElseThrow();
        helper.assertTrue(entry.lifecycle() == PlayerMinionStorage.MinionLifecycle.COLLECTING
                        && ServerboundSelectMinionTaskPacket.COLLECT_BLOOD.equals(entry.activeTaskId())
                        && entry.taskLocked() && entry.respawnSnapshot() != null,
                "direct task selection must match Forge and collect the specifically selected locked minion");
        helper.assertTrue(fixture.minion().isRemoved(),
                "the direct selected minion must enter the existing collection lifecycle exactly once");
        helper.assertTrue(feedback.stream().anyMatch(packet -> hasTranslationKey(packet,
                        "text.vampirism.minion.command.changed"))
                        && feedback.stream().noneMatch(packet -> hasTranslationKey(packet,
                        "text.vampirism.minion.command.no_loaded_minion")
                        || hasTranslationKey(packet, "text.vampirism.minion.command.all_task_locked")),
                "direct selection must report its actual success, not the global lock result");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 300)
    public void globalCollectBloodKeepsNoLoadedMinionFeedbackForUnloadedSlots(GameTestHelper helper) {
        Fixture fixture = createFixture(helper, FactionKind.VAMPIRE);
        enableBloodCollection(fixture);
        fixture.minion().remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        PlayerMinionStorage.MinionEntry before = fixture.storage().getMinionById(fixture.minionId()).orElseThrow();
        helper.assertTrue(fixture.owner().serverLevel().getEntity(fixture.entityUuid()) == null
                        && before.lifecycle() == PlayerMinionStorage.MinionLifecycle.ACTIVE
                        && fixture.entityUuid().equals(before.entityUuid()),
                "the fixture must represent a valid ACTIVE owner slot whose entity is actually unloaded");

        List<ClientboundSystemChatPacket> feedback = invokeCollectBloodAndCapture(fixture, -1);
        PlayerMinionStorage.MinionEntry after = fixture.storage().getMinionById(fixture.minionId()).orElseThrow();
        helper.assertTrue(after.lifecycle() == PlayerMinionStorage.MinionLifecycle.ACTIVE
                        && fixture.entityUuid().equals(after.entityUuid()),
                "an unloaded entity must remain an ACTIVE slot and must not enter collection");
        helper.assertTrue(feedback.stream().anyMatch(packet -> hasTranslationKey(packet,
                        "text.vampirism.minion.command.no_loaded_minion"))
                        && feedback.stream().noneMatch(packet -> hasTranslationKey(packet,
                        "text.vampirism.minion.command.all_task_locked")),
                "a genuinely unloaded eligible slot must retain no-loaded feedback, distinct from task locks");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 300)
    public void directCollectBloodRejectsForeignOwnersMinion(GameTestHelper helper) {
        Fixture target = createFixture(helper, FactionKind.VAMPIRE);
        Fixture requester = createFixture(helper, FactionKind.VAMPIRE);
        enableBloodCollection(requester);
        List<ClientboundSystemChatPacket> feedback = invokeCollectBloodAndCapture(requester, target.minion().getId());

        PlayerMinionStorage.MinionEntry targetEntry = target.storage().getMinionById(target.minionId()).orElseThrow();
        helper.assertTrue(targetEntry.lifecycle() == PlayerMinionStorage.MinionLifecycle.ACTIVE
                        && target.entityUuid().equals(targetEntry.entityUuid())
                        && target.minion().isAlive()
                        && target.access().getOwnerUUID().filter(target.owner().getUUID()::equals).isPresent(),
                "an unauthorized direct packet must not mutate another player's minion or slot");
        helper.assertTrue(feedback.stream().anyMatch(packet -> hasTranslationKey(packet,
                        "text.vampirism.minion.command.no_loaded_minion"))
                        && feedback.stream().noneMatch(packet -> hasTranslationKey(packet,
                        "text.vampirism.minion.command.changed")),
                "a foreign minion selection must receive denial feedback, not a success message");
        helper.succeed();
    }

    private static void enableBloodCollection(Fixture fixture) {
        VampirePlayer vampirePlayer = (VampirePlayer) FactionPlayerHandler.getOpt(fixture.owner()).orElseThrow()
                .getCurrentFactionPlayer().orElseThrow();
        vampirePlayer.getSkillHandler().enableSkill(VampireSkills.MINION_COLLECT);
    }

    private static List<ClientboundSystemChatPacket> invokeCollectBloodAndCapture(Fixture fixture, int minionId) {
        CapturingPacketListener capture = new CapturingPacketListener(fixture.owner());
        ServerGamePacketListenerImpl previous = fixture.owner().connection;
        fixture.owner().connection = capture;
        try {
            ServerboundSelectMinionTaskPacket.handle(new ServerboundSelectMinionTaskPacket(minionId,
                    ServerboundSelectMinionTaskPacket.COLLECT_BLOOD), fixture.owner());
        } finally {
            fixture.owner().connection = previous;
        }
        return capture.sentPackets.stream()
                .filter(ClientboundSystemChatPacket.class::isInstance)
                .map(ClientboundSystemChatPacket.class::cast)
                .toList();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 300)
    public void duplicateOwnerSlotUuidIsRejectedBeforeRelocation(GameTestHelper helper) {
        Fixture fixture = createFixture(helper, FactionKind.VAMPIRE);
        fixture.access().setCommandState(MinionCommandState.DEFEND_AREA, "f40mr_duplicate_slot_fixture");
        double sourceX = fixture.minion().getX();
        double sourceY = fixture.minion().getY();
        double sourceZ = fixture.minion().getZ();

        CompoundTag saved = new CompoundTag();
        fixture.storage().writeToNbt(saved);
        ListTag entries = saved.getList("minions", net.minecraft.nbt.Tag.TAG_COMPOUND);
        CompoundTag duplicate = entries.getCompound(0).copy();
        duplicate.putUUID("minion_id", UUID.randomUUID());
        entries.add(duplicate);
        fixture.storage().readFromNbt(saved);

        ServerboundCallSingleMinionPacket.handle(new ServerboundCallSingleMinionPacket(fixture.minionId()), fixture.owner());

        Entity current = findLoadedEntity(fixture.owner().getServer(), fixture.entityUuid());
        helper.assertTrue(current == fixture.minion(), "invalid duplicate slot claim must not transfer or replace the real entity");
        helper.assertTrue(Math.abs(current.getX() - sourceX) < 0.01D
                        && Math.abs(current.getY() - sourceY) < 0.01D
                        && Math.abs(current.getZ() - sourceZ) < 0.01D,
                "storage claim validation must reject before moving the minion");
        helper.assertTrue(countOwnedMinions(fixture.owner().getServer(), fixture.owner().getUUID()) == 1,
                "failed owner-slot claim must not create a second entity");
        helper.assertTrue(fixture.access().getCommandState() == MinionCommandState.DEFEND_AREA,
                "failed claim must not reset the minion task anchor");
        helper.succeed();
    }

    private static void verifyUnloadRecall(GameTestHelper helper, FactionKind faction, boolean singleSelection) {
        verifyUnloadRecall(helper, faction, singleSelection, null);
    }

    private static void verifyUnloadRecall(GameTestHelper helper, FactionKind faction, boolean singleSelection,
                                           @org.jetbrains.annotations.Nullable MinionCommandState taskState) {
        Fixture fixture = createFixture(helper, faction);
        Entity minion = fixture.minion();
        ServerLevel level = fixture.owner().serverLevel();
        double farX = FAR_BLOCK_X + 0.5D;
        double farZ = helper.absolutePos(BlockPos.ZERO).getZ() + 0.5D;
        minion.teleportToWithTicket(farX, fixture.owner().getY(), farZ);
        ChunkPos source = minion.chunkPosition();
        if (taskState != null) {
            // Use the production entity task setter while the minion is already at its remote anchor.
            fixture.access().setCommandState(taskState, "rc2_01r_task_fixture");
            PlayerMinionStorage.MinionEntry taskEntry = fixture.storage().getMinionById(fixture.minionId()).orElseThrow();
            helper.assertTrue(fixture.access().getCommandState() == taskState
                            && taskEntry.commandState() == taskState,
                    "the production task setter must set and persist " + taskState + " before recall");
            helper.assertTrue(!fixture.access().isTaskLocked() && !taskEntry.taskLocked(),
                    "the Defend Area recall reproduction must use an unlocked minion");
        }
        level.getChunkSource().removeRegionTicket(TicketType.POST_TELEPORT, source, 0, minion.getId());

        waitForRealUnload(helper, fixture, source, singleSelection, 0);
    }

    private static void verifyPendingRecallEligibilityLoss(GameTestHelper helper, boolean changeFaction) {
        Fixture fixture = createFixture(helper, FactionKind.VAMPIRE);
        Entity minion = fixture.minion();
        ServerLevel level = fixture.owner().serverLevel();
        double farX = FAR_BLOCK_X + 0.5D;
        double farZ = helper.absolutePos(BlockPos.ZERO).getZ() + 0.5D;
        minion.teleportToWithTicket(farX, fixture.owner().getY(), farZ);
        ChunkPos source = minion.chunkPosition();
        level.getChunkSource().removeRegionTicket(TicketType.POST_TELEPORT, source, 0, minion.getId());
        waitForEligibilityTestSourceUnload(helper, fixture, source, changeFaction, 0);
    }

    private static void waitForLegacySourceUnload(GameTestHelper helper, Fixture fixture, ChunkPos source, int waited) {
        helper.runAfterDelay(1, () -> {
            ServerLevel level = fixture.owner().serverLevel();
            if (!level.getChunkSource().hasChunk(source.x, source.z)
                    && level.getEntity(fixture.entityUuid()) == null) {
                CompoundTag saved = new CompoundTag();
                fixture.storage().writeToNbt(saved);
                ListTag entries = saved.getList("minions", net.minecraft.nbt.Tag.TAG_COMPOUND);
                CompoundTag legacyEntry = entries.getCompound(0).copy();
                legacyEntry.remove("last_location_dimension");
                legacyEntry.remove("last_location_chunk_x");
                legacyEntry.remove("last_location_chunk_z");
                ListTag legacyEntries = new ListTag();
                legacyEntries.add(legacyEntry);
                saved.put("minions", legacyEntries);
                fixture.storage().readFromNbt(saved);
                MinionRecallLocationData.get(level).remove(fixture.owner().getUUID(), fixture.entityUuid());

                ServerboundCallSingleMinionPacket.handle(
                        new ServerboundCallSingleMinionPacket(fixture.minionId()), fixture.owner());
                PlayerMinionStorage.MinionEntry old = fixture.storage().getMinionById(fixture.minionId()).orElseThrow();
                helper.assertTrue(old.lifecycle() == PlayerMinionStorage.MinionLifecycle.ACTIVE
                                && fixture.entityUuid().equals(old.entityUuid()) && old.lastKnownLocation() == null,
                        "legacy refusal must retain the ACTIVE record, UUID and unknown location");
                helper.assertTrue(findLoadedEntity(fixture.owner().getServer(), fixture.entityUuid()) == null,
                        "unlocated legacy recall must not create a replacement entity");
                helper.assertTrue(countOwnedMinions(fixture.owner().getServer(), fixture.owner().getUUID()) == 0,
                        "unlocated legacy recall must not duplicate or materialize an entity");
                helper.succeed();
                return;
            }
            if (waited >= 120) {
                helper.assertTrue(false, "legacy recall fixture did not reach an actually unloaded source chunk");
                return;
            }
            waitForLegacySourceUnload(helper, fixture, source, waited + 1);
        });
    }

    private static void waitForCapacityRetirement(GameTestHelper helper, Fixture fixture,
                                                  ChunkPos source, int waited) {
        helper.runAfterDelay(1, () -> {
            ServerLevel level = fixture.owner().serverLevel();
            if (!level.getChunkSource().hasChunk(source.x, source.z)
                    && level.getEntity(fixture.entityUuid()) == null) {
                MinionRecallLocationData locations = MinionRecallLocationData.get(level);
                helper.assertTrue(fixture.storage().reconcileCapacity(null, 0,
                                "f37l_unloaded_capacity_fixture") == 1,
                        "leaving the faction must remove its owner slot after the entity chunk unloads");
                helper.assertTrue(fixture.storage().getMinionByEntityUuid(fixture.entityUuid()).isEmpty(),
                        "retired unloaded UUID must leave owner storage");
                helper.assertTrue(locations.isRetired(fixture.owner().getUUID(), fixture.entityUuid()),
                        "unloaded entity must receive a persistent retirement marker");

                level.getChunk(source.x, source.z);
                fixture.owner().teleportTo(source.x * 16.0D + 8.5D, fixture.owner().getY(), source.z * 16.0D + 8.5D);
                waitForRetiredEntityLoad(helper, fixture, locations, 0);
                return;
            }
            if (waited >= 100) {
                helper.assertTrue(false, "retirement fixture did not reach a genuinely unloaded source chunk");
                return;
            }
            waitForCapacityRetirement(helper, fixture, source, waited + 1);
        });
    }

    private static void waitForRetiredEntityLoad(GameTestHelper helper, Fixture fixture,
                                                 MinionRecallLocationData locations, int waited) {
        helper.runAfterDelay(1, () -> {
            Entity oldIncarnation = fixture.owner().serverLevel().getEntity(fixture.entityUuid());
            if (!locations.isRetired(fixture.owner().getUUID(), fixture.entityUuid())) {
                helper.assertTrue(oldIncarnation == null,
                        "loading the old chunk must discard the retired minion instead of reviving an orphan");
                helper.assertTrue(countOwnedMinions(fixture.owner().serverLevel(), fixture.owner().getUUID()) == 0,
                        "faction removal must leave no loaded owned minion");
                helper.succeed();
                return;
            }
            if (waited >= 100) {
                helper.assertTrue(false, "old entity chunk did not consume its retirement marker after reload");
                return;
            }
            waitForRetiredEntityLoad(helper, fixture, locations, waited + 1);
        });
    }

    private static void waitForEligibilityTestSourceUnload(GameTestHelper helper, Fixture fixture,
                                                            ChunkPos source, boolean changeFaction, int waited) {
        helper.runAfterDelay(1, () -> {
            ServerLevel level = fixture.owner().serverLevel();
            if (!level.getChunkSource().hasChunk(source.x, source.z)
                    && level.getEntity(fixture.entityUuid()) == null) {
                PlayerMinionStorage.MinionEntry entry = fixture.storage().getMinionById(fixture.minionId()).orElseThrow();
                MinionRecallLocation originalLocation = entry.lastKnownLocation();
                helper.assertTrue(originalLocation != null
                                && originalLocation.chunkX() == source.x && originalLocation.chunkZ() == source.z,
                        "eligibility test must begin from the real unloaded source chunk");
                helper.assertTrue(MinionRecallService.request(fixture.owner(), entry, false,
                                "f37_pending_eligibility_loss") == MinionRecallService.RequestResult.QUEUED,
                        "eligible owner should queue one bounded recall");

                helper.assertTrue(setRecallOwnerEligibility(fixture, changeFaction, false),
                        "test owner must lose the selected recall eligibility after queueing");
                helper.runAfterDelay(3, () -> {
                    assertRecallStayedAtSource(helper, fixture, originalLocation,
                            "loss of lord/faction eligibility must cancel before movement");
                    waitForCancelledTicketUnload(helper, fixture, source, originalLocation, changeFaction, 0);
                });
                return;
            }
            if (waited >= 120) {
                helper.assertTrue(false, "eligibility case did not reach an actually unloaded source chunk");
                return;
            }
            waitForEligibilityTestSourceUnload(helper, fixture, source, changeFaction, waited + 1);
        });
    }

    private static void waitForCancelledTicketUnload(GameTestHelper helper, Fixture fixture, ChunkPos source,
                                                      MinionRecallLocation originalLocation,
                                                      boolean changeFaction, int waited) {
        helper.runAfterDelay(1, () -> {
            ServerLevel level = fixture.owner().serverLevel();
            if (!level.getChunkSource().hasChunk(source.x, source.z)
                    && level.getEntity(fixture.entityUuid()) == null) {
                helper.assertTrue(setRecallOwnerEligibility(fixture, changeFaction, true),
                        "test owner must regain recall eligibility for a cleanup retry");
                PlayerMinionStorage.MinionEntry entry = fixture.storage().getMinionById(fixture.minionId()).orElseThrow();
                helper.assertTrue(MinionRecallService.request(fixture.owner(), entry, false,
                                "f37_pending_cleanup_retry") == MinionRecallService.RequestResult.QUEUED,
                        "a new request after cancellation must not be blocked by a stale pending entry");
                helper.assertTrue(setRecallOwnerEligibility(fixture, changeFaction, false),
                        "test owner must lose recall eligibility again before the retry tick");
                helper.runAfterDelay(3, () -> {
                    assertRecallStayedAtSource(helper, fixture, originalLocation,
                            "requeued request must also cancel after eligibility is removed");
                    helper.succeed();
                });
                return;
            }
            if (waited >= 180) {
                helper.assertTrue(false, "recall source chunk stayed loaded after cancellation; ticket release not observed");
                return;
            }
            waitForCancelledTicketUnload(helper, fixture, source, originalLocation, changeFaction, waited + 1);
        });
    }

    private static boolean setRecallOwnerEligibility(Fixture fixture, boolean changeFaction, boolean eligible) {
        FactionPlayerHandler handler = FactionPlayerHandler.getOpt(fixture.owner()).orElseThrow();
        if (changeFaction) {
            IPlayableFaction<?> target = eligible ? VReference.VAMPIRE_FACTION : VReference.HUNTER_FACTION;
            return handler.setFactionAndLevel(target, target.getHighestReachableLevel()) && handler.setLordLevel(1);
        }
        return handler.setLordLevel(eligible ? 1 : 0);
    }

    private static void assertRecallStayedAtSource(GameTestHelper helper, Fixture fixture,
                                                   MinionRecallLocation originalLocation, String scenario) {
        Entity entity = findLoadedEntity(fixture.owner().getServer(), fixture.entityUuid());
        helper.assertTrue(entity == null || entity.distanceToSqr(fixture.owner()) >= 16.0D,
                scenario + ": minion must not move to owner");
        helper.assertTrue(countOwnedMinions(fixture.owner().getServer(), fixture.owner().getUUID()) <= 1,
                scenario + ": no duplicate owned minion may be loaded");
        PlayerMinionStorage.MinionEntry after = fixture.storage().getMinionById(fixture.minionId()).orElseThrow();
        helper.assertTrue(after.lifecycle() == PlayerMinionStorage.MinionLifecycle.ACTIVE,
                scenario + ": refusal must preserve ACTIVE storage");
        helper.assertTrue(fixture.entityUuid().equals(after.entityUuid()),
                scenario + ": refusal must preserve the authoritative entity UUID");
        helper.assertTrue(originalLocation.equals(after.lastKnownLocation()),
                scenario + ": refusal must preserve the source location hint");
    }

    private static Entity findLoadedEntity(MinecraftServer server, UUID uuid) {
        for (ServerLevel level : server.getAllLevels()) {
            Entity entity = level.getEntity(uuid);
            if (entity != null) {
                return entity;
            }
        }
        return null;
    }

    private static void waitForRealUnload(GameTestHelper helper, Fixture fixture, ChunkPos source,
                                          boolean singleSelection, int waited) {
        helper.runAfterDelay(1, () -> {
            ServerLevel level = fixture.owner().serverLevel();
            boolean sourceChunkLoaded = level.getChunkSource().hasChunk(source.x, source.z);
            Entity entityBeforeRecall = level.getEntity(fixture.entityUuid());
            if (!sourceChunkLoaded && entityBeforeRecall == null) {
                PlayerMinionStorage.MinionEntry before = fixture.storage().getMinionById(fixture.minionId()).orElseThrow();
                helper.assertTrue(before.lifecycle() == PlayerMinionStorage.MinionLifecycle.ACTIVE,
                        "unloaded entity must remain ACTIVE in owner storage");
                helper.assertTrue(fixture.entityUuid().equals(before.entityUuid()),
                        "unload must not change the authoritative entity UUID");
                MinionRecallLocation lastLocation = before.lastKnownLocation();
                helper.assertTrue(lastLocation != null && lastLocation.chunkX() == source.x && lastLocation.chunkZ() == source.z,
                        "entity-unload callback must persist the real source chunk; got=" + lastLocation);

                List<ClientboundSystemChatPacket> feedback = invokeUnloadedRecallAndCaptureFeedback(fixture, singleSelection);
                helper.assertTrue(MinionRecallService.hasPendingForOwner(fixture.owner().getServer(), fixture.owner().getUUID()),
                        "the actual single/all server handler must route this unloaded ACTIVE slot to the bounded Recall Service");
                helper.assertTrue(feedback.stream().anyMatch(packet -> hasTranslationKey(packet, "text.vampirism.minion.command.recall_queued")),
                        "an accepted unloaded recall must acknowledge the queued request, not report no loaded minions");
                waitForRecallAndOldChunkReload(helper, fixture, source, singleSelection, 0);
                return;
            }
            if (waited >= 100) {
                helper.assertTrue(false, "GameTest source chunk did not genuinely unload; loaded=" + sourceChunkLoaded
                        + ", entityPresent=" + (entityBeforeRecall != null));
                return;
            }
            waitForRealUnload(helper, fixture, source, singleSelection, waited + 1);
        });
    }

    private static void waitForRecallAndOldChunkReload(GameTestHelper helper, Fixture fixture, ChunkPos oldSource,
                                                       boolean singleSelection, int waited) {
        helper.runAfterDelay(1, () -> {
            Entity entity = fixture.owner().serverLevel().getEntity(fixture.entityUuid());
            if (entity != null && entity.distanceToSqr(fixture.owner()) < 16.0D) {
                assertEntityConserved(helper, fixture, entity, "unloaded recall");
                PlayerMinionStorage.MinionEntry after = fixture.storage().getMinionById(fixture.minionId()).orElseThrow();
                helper.assertTrue(after.lifecycle() == PlayerMinionStorage.MinionLifecycle.ACTIVE,
                        "recall must keep the logical minion ACTIVE");
                helper.assertTrue(fixture.entityUuid().equals(after.entityUuid()),
                        "same-dimension recall must keep the original UUID");
                MinionRecallLocation currentLocation = after.lastKnownLocation();
                helper.assertTrue(currentLocation != null
                                && currentLocation.chunkX() == fixture.owner().chunkPosition().x
                                && currentLocation.chunkZ() == fixture.owner().chunkPosition().z,
                        "recall must save the destination chunk; got=" + currentLocation);

                int copiesBefore = countOwnedMinions(fixture.owner().serverLevel(), fixture.owner().getUUID());
                helper.assertTrue(copiesBefore == 1, "exactly one owned minion must be loaded after recall; got=" + copiesBefore);
                fixture.owner().serverLevel().getChunk(oldSource.x, oldSource.z);
                helper.runAfterDelay(2, () -> {
                    Entity stillSame = fixture.owner().serverLevel().getEntity(fixture.entityUuid());
                    helper.assertTrue(stillSame != null && stillSame.distanceToSqr(fixture.owner()) < 16.0D,
                            "loading the old source chunk must not restore a stale second entity");
                    helper.assertTrue(countOwnedMinions(fixture.owner().serverLevel(), fixture.owner().getUUID()) == 1,
                            "exactly one owned minion must remain after old source chunk reload");
                    assertEntityConserved(helper, fixture, stillSame, "old chunk reload");
                    invokeRecall(fixture, singleSelection);
                    Entity repeated = fixture.owner().serverLevel().getEntity(fixture.entityUuid());
                    helper.assertTrue(repeated != null && countOwnedMinions(fixture.owner().serverLevel(), fixture.owner().getUUID()) == 1,
                            "rapid repeated recall must keep one authoritative entity");
                    assertEntityConserved(helper, fixture, repeated, "repeated recall after old chunk reload");
                    helper.succeed();
                });
                return;
            }
            if (waited >= 120) {
                helper.assertTrue(false, "actual recall handler did not return the exact entity before its bounded deadline");
                return;
            }
            waitForRecallAndOldChunkReload(helper, fixture, oldSource, singleSelection, waited + 1);
        });
    }

    private static void invokeRecall(Fixture fixture, boolean singleSelection) {
        if (singleSelection) {
            ServerboundCallSingleMinionPacket.handle(new ServerboundCallSingleMinionPacket(fixture.minionId()), fixture.owner());
        } else {
            ServerboundSelectMinionTaskPacket.handle(new ServerboundSelectMinionTaskPacket(-1,
                    ServerboundSelectMinionTaskPacket.RECALL), fixture.owner());
        }
    }

    static List<ClientboundSystemChatPacket> invokeUnloadedRecallAndCaptureFeedback(Fixture fixture,
                                                                                    boolean singleSelection) {
        CapturingPacketListener capture = new CapturingPacketListener(fixture.owner());
        ServerGamePacketListenerImpl previous = fixture.owner().connection;
        fixture.owner().connection = capture;
        try {
            invokeRecall(fixture, singleSelection);
        } finally {
            fixture.owner().connection = previous;
        }
        return capture.sentPackets.stream()
                .filter(ClientboundSystemChatPacket.class::isInstance)
                .map(ClientboundSystemChatPacket.class::cast)
                .toList();
    }

    static boolean hasTranslationKey(ClientboundSystemChatPacket packet, String expectedKey) {
        return packet.content().getContents() instanceof TranslatableContents translated
                && expectedKey.equals(translated.getKey());
    }

    private static void verifyDeathRecoveryRespawn(GameTestHelper helper, FactionKind kind) {
        Fixture fixture = createFixture(helper, kind);
        int originalRecoverySeconds = VampirismConfig.BALANCE.miDeathRecoveryTime.get();
        VampirismConfig.BALANCE.miDeathRecoveryTime.set(1);
        MinionRecallLocationData locations = MinionRecallLocationData.get(fixture.owner().serverLevel());
        locations.record(fixture.owner().getUUID(), fixture.entityUuid(),
                MinionRecallLocation.at(fixture.owner().serverLevel(), fixture.minion()));

        helper.assertTrue(fixture.access().asLivingEntity().hurt(fixture.owner().serverLevel().damageSources().generic(), 1000.0F),
                kind + ": a real server damage path must kill the minion");
        helper.assertTrue(!fixture.access().asLivingEntity().isAlive(), kind + ": damage must enter the death lifecycle");
        PlayerMinionStorage.MinionEntry recovering = fixture.storage().getMinionById(fixture.minionId()).orElseThrow();
        helper.assertTrue(recovering.lifecycle() == PlayerMinionStorage.MinionLifecycle.RECOVERING,
                kind + ": production death hook must move ACTIVE to RECOVERING");
        helper.assertTrue(recovering.entityUuid() == null, kind + ": recovering slot must release the dead incarnation UUID");
        helper.assertTrue(fixture.name().equals(recovering.recoveringName()), kind + ": death must preserve display name");
        helper.assertTrue(recovering.respawnSnapshot() != null, kind + ": death must persist a respawn snapshot");
        helper.assertTrue(locations.find(fixture.owner().getUUID(), fixture.entityUuid()).isEmpty(),
                kind + ": terminal death must remove the old world location record");
        CompoundTag firstDeathSnapshot = recovering.respawnSnapshot().copy();

        fixture.access().asLivingEntity().die(fixture.owner().serverLevel().damageSources().generic());
        PlayerMinionStorage.MinionEntry afterRepeatedDeath = fixture.storage().getMinionById(fixture.minionId()).orElseThrow();
        helper.assertTrue(afterRepeatedDeath.recoveryTicks() == recovering.recoveryTicks()
                        && firstDeathSnapshot.equals(afterRepeatedDeath.respawnSnapshot()),
                kind + ": repeated die callback must not reset recovery or replace saved state");

        helper.runAfterDelay(25, () -> {
            VampirismConfig.BALANCE.miDeathRecoveryTime.set(originalRecoverySeconds);
            PlayerMinionStorage.MinionEntry ready = fixture.storage().getMinionById(fixture.minionId()).orElseThrow();
            helper.assertTrue(ready.lifecycle() == PlayerMinionStorage.MinionLifecycle.DEAD_READY && ready.recoveryTicks() == 0,
                    kind + ": server ticks must finish the configured recovery countdown");
            helper.assertTrue(fixture.owner().serverLevel().getEntity(fixture.entityUuid()) == null,
                    kind + ": dead incarnation must be absent before respawn");

            ServerboundSelectMinionTaskPacket.handle(new ServerboundSelectMinionTaskPacket(-1,
                    ServerboundSelectMinionTaskPacket.RESPAWN), fixture.owner());
            PlayerMinionStorage.MinionEntry active = fixture.storage().getMinionById(fixture.minionId()).orElseThrow();
            helper.assertTrue(active.lifecycle() == PlayerMinionStorage.MinionLifecycle.ACTIVE,
                    kind + ": production respawn packet must promote the same logical slot");
            helper.assertTrue(active.entityUuid() != null && !fixture.entityUuid().equals(active.entityUuid()),
                    kind + ": respawn must install one new entity incarnation");
            Entity respawned = findLoadedEntity(fixture.owner().getServer(), active.entityUuid());
            helper.assertTrue(respawned != null && respawned.getType() == fixture.minion().getType(),
                    kind + ": respawned registered entity type must match the original faction");
            MinionInventoryAccess restored = (MinionInventoryAccess) respawned;
            helper.assertTrue(restored.getOwnerUUID().filter(fixture.owner().getUUID()::equals).isPresent(),
                    kind + ": owner UUID must survive recovery");
            helper.assertTrue(fixture.name().equals(restored.getMinionName()), kind + ": custom name must survive recovery");
            helper.assertTrue(restored.getCommandState() == MinionCommandState.STAY, kind + ": task state must survive recovery");
            helper.assertTrue(restored.asLivingEntity().getItemBySlot(EquipmentSlot.HEAD).is(Items.DIAMOND_HELMET),
                    kind + ": equipped item must survive recovery");
            ItemStack recoveredDiamonds = restored.getMinionInventory().getItem(6);
            helper.assertTrue(recoveredDiamonds.is(Items.DIAMOND) && recoveredDiamonds.getCount() == 3,
                    kind + ": exact minion inventory stack must survive recovery");
            helper.assertTrue(Math.abs(restored.asLivingEntity().getHealth() - restored.asLivingEntity().getMaxHealth()) < 0.01F,
                    kind + ": recovery must restore the Forge full-health ready state");
            helper.assertTrue(locations.find(fixture.owner().getUUID(), fixture.entityUuid()).isEmpty(),
                    kind + ": old incarnation location must stay removed");

            UUID respawnUuid = active.entityUuid();
            ServerboundSelectMinionTaskPacket.handle(new ServerboundSelectMinionTaskPacket(-1,
                    ServerboundSelectMinionTaskPacket.RESPAWN), fixture.owner());
            PlayerMinionStorage.MinionEntry afterReplay = fixture.storage().getMinionById(fixture.minionId()).orElseThrow();
            helper.assertTrue(respawnUuid.equals(afterReplay.entityUuid()), kind + ": replayed respawn packet must not replace the active UUID");
            helper.assertTrue(countOwnedMinions(fixture.owner().getServer(), fixture.owner().getUUID()) == 1,
                    kind + ": respawn packet replay must not create a duplicate entity");
            helper.succeed();
        });
    }

    private static void verifyCommandTaskState(GameTestHelper helper, FactionKind kind) {
        Fixture fixture = createFixture(helper, kind);
        Entity minion = fixture.minion();
        BlockPos defendAnchor = minion.blockPosition();
        ServerboundSelectMinionTaskPacket.handle(new ServerboundSelectMinionTaskPacket(-1,
                new ResourceLocation("vampirism", "defend_area")), fixture.owner());
        helper.assertTrue(fixture.access().getCommandState() == MinionCommandState.DEFEND_AREA,
                kind + ": real task packet must select DEFEND_AREA");
        helper.assertTrue(((Mob) minion).getRestrictCenter().equals(defendAnchor),
                kind + ": DEFEND_AREA must anchor at the minion's current block position");
        helper.assertTrue(fixture.storage().getMinionById(fixture.minionId()).orElseThrow().commandState() == MinionCommandState.DEFEND_AREA,
                kind + ": owner storage must receive the selected task state");

        for (MinionCommandState state : new MinionCommandState[]{MinionCommandState.FOLLOW_LORD,
                MinionCommandState.PROTECT_LORD, MinionCommandState.STAY}) {
            ServerboundSelectMinionTaskPacket.handle(new ServerboundSelectMinionTaskPacket(-1, state.taskId()), fixture.owner());
            helper.assertTrue(fixture.access().getCommandState() == state,
                    kind + ": packet must apply registered task " + state);
            helper.assertTrue(fixture.storage().getMinionById(fixture.minionId()).orElseThrow().commandState() == state,
                    kind + ": selected task must sync into the owner component " + state);
        }
        CompoundTag saved = new CompoundTag();
        fixture.storage().writeToNbt(saved);
        fixture.storage().readFromNbt(saved.copy());
        helper.assertTrue(fixture.storage().getMinionById(fixture.minionId()).orElseThrow().commandState() == MinionCommandState.STAY,
                kind + ": STAY task must survive the production component NBT serializer");
        helper.succeed();
    }

    private static void verifyCollectTask(GameTestHelper helper, FactionKind kind) {
        Fixture fixture = createFixture(helper, kind);
        String expectedName = fixture.name();
        PlayerMinionStorage.MinionEntry beforeCollection = fixture.storage().getMinionById(fixture.minionId()).orElseThrow();
        helper.assertTrue(beforeCollection.canonicalNameState() == PlayerMinionStorage.MinionNameState.ASSIGNED
                        && expectedName.equals(beforeCollection.canonicalName()),
                kind + ": the logical owner slot must own the minion name before collection starts");
        ResourceLocation taskId;
        if (kind == FactionKind.VAMPIRE) {
            VampirePlayer factionPlayer = (VampirePlayer) FactionPlayerHandler.getOpt(fixture.owner()).orElseThrow()
                    .getCurrentFactionPlayer().orElseThrow();
            factionPlayer.getSkillHandler().enableSkill(VampireSkills.MINION_COLLECT);
            taskId = ServerboundSelectMinionTaskPacket.COLLECT_BLOOD;
        } else {
            HunterPlayer factionPlayer = (HunterPlayer) FactionPlayerHandler.getOpt(fixture.owner()).orElseThrow()
                    .getCurrentFactionPlayer().orElseThrow();
            factionPlayer.getSkillHandler().enableSkill(HunterSkills.MINION_COLLECT);
            taskId = ServerboundSelectMinionTaskPacket.COLLECT_HUNTER_ITEMS;
        }

        int originalCooldown = VampirismConfig.BALANCE.miResourceCooldown.get();
        VampirismConfig.BALANCE.miResourceCooldown.set(1);
        ServerboundSelectMinionTaskPacket.handle(new ServerboundSelectMinionTaskPacket(fixture.minion().getId(), taskId), fixture.owner());
        VampirismConfig.BALANCE.miResourceCooldown.set(originalCooldown);
        PlayerMinionStorage.MinionEntry collecting = fixture.storage().getMinionById(fixture.minionId()).orElseThrow();
        helper.assertTrue(collecting.lifecycle() == PlayerMinionStorage.MinionLifecycle.COLLECTING,
                kind + ": actual task selection must move the stored slot into COLLECTING");
        helper.assertTrue(taskId.equals(collecting.activeTaskId()), kind + ": task registry id must be persisted on the slot");
        helper.assertTrue(collecting.respawnSnapshot() != null, kind + ": collection must carry the entity inventory snapshot");
        helper.assertTrue(collecting.canonicalNameState() == PlayerMinionStorage.MinionNameState.ASSIGNED
                        && expectedName.equals(collecting.canonicalName()),
                kind + ": ACTIVE to COLLECTING must preserve the owner slot's canonical name");
        helper.assertTrue(expectedName.equals(customNameFromSnapshot(collecting.respawnSnapshot())),
                kind + ": the collection snapshot must agree with the durable owner name");

        helper.runAfterDelay(3, () -> {
            PlayerMinionStorage.MinionEntry withOutput = fixture.storage().getMinionById(fixture.minionId()).orElseThrow();
            MinionInventory collected = inventoryFromSnapshot(withOutput.respawnSnapshot());
            helper.assertTrue(countNonDiamondItems(collected) > 0,
                    kind + ": production collection tick must add one registered loot result");
            java.util.List<String> beforeReplay = inventorySignature(collected);
            ServerboundCallSingleMinionPacket.handle(new ServerboundCallSingleMinionPacket(fixture.minionId()), fixture.owner());
            PlayerMinionStorage.MinionEntry active = fixture.storage().getMinionById(fixture.minionId()).orElseThrow();
            helper.assertTrue(active.lifecycle() == PlayerMinionStorage.MinionLifecycle.ACTIVE,
                    kind + ": actual single-call packet must restore the collected slot");
            Entity restoredEntity = findLoadedEntity(fixture.owner().getServer(), active.entityUuid());
            helper.assertTrue(restoredEntity instanceof MinionInventoryAccess,
                    kind + ": collection result must return as a real registered minion entity");
            MinionInventoryAccess restored = (MinionInventoryAccess) restoredEntity;
            helper.assertTrue(expectedName.equals(active.canonicalName())
                            && active.canonicalNameState() == PlayerMinionStorage.MinionNameState.ASSIGNED
                            && expectedName.equals(restored.getMinionName()),
                    kind + ": collection return must restore the same canonical name to storage and entity");
            helper.assertTrue(inventorySignature(restored.getMinionInventory()).equals(beforeReplay),
                    kind + ": exact result inventory must be conserved at the restore boundary");
            UUID restoredUuid = active.entityUuid();

            ServerboundCallSingleMinionPacket.handle(new ServerboundCallSingleMinionPacket(fixture.minionId()), fixture.owner());
            PlayerMinionStorage.MinionEntry afterReplay = fixture.storage().getMinionById(fixture.minionId()).orElseThrow();
            Entity afterReplayEntity = findLoadedEntity(fixture.owner().getServer(), restoredUuid);
            helper.assertTrue(afterReplay.lifecycle() == PlayerMinionStorage.MinionLifecycle.ACTIVE
                            && restoredUuid.equals(afterReplay.entityUuid()),
                    kind + ": repeat call must preserve the current active incarnation");
            helper.assertTrue(afterReplayEntity instanceof MinionInventoryAccess
                            && inventorySignature(((MinionInventoryAccess) afterReplayEntity).getMinionInventory()).equals(beforeReplay),
                    kind + ": repeated call must not duplicate collected items");
            helper.assertTrue(countOwnedMinions(fixture.owner().getServer(), fixture.owner().getUUID()) == 1,
                    kind + ": collection recall and replay must leave one live owned entity");
            helper.succeed();
        });
    }

    private static MinionInventory inventoryFromSnapshot(CompoundTag snapshot) {
        MinionInventory inventory = new MinionInventory();
        inventory.setAvailableSize(Math.max(0, snapshot.getInt("minion_inventory_size")));
        inventory.read(snapshot.getList("vampirism_minion_inventory", 10));
        return inventory;
    }

    private static String customNameFromSnapshot(CompoundTag snapshot) {
        if (snapshot == null || !snapshot.contains("CustomName", Tag.TAG_STRING)) {
            return "";
        }
        net.minecraft.network.chat.Component name = net.minecraft.network.chat.Component.Serializer.fromJson(snapshot.getString("CustomName"));
        return name == null ? "" : name.getString();
    }

    private static int countNonDiamondItems(MinionInventory inventory) {
        int count = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && !stack.is(Items.DIAMOND)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private static java.util.List<String> inventorySignature(MinionInventory inventory) {
        java.util.List<String> signature = new java.util.ArrayList<>();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty()) {
                signature.add(slot + ":" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem())
                        + "x" + stack.getCount() + ":" + stack.getTag());
            }
        }
        return signature;
    }

    private static ClientboundSystemChatPacket requestRespawnWhileRecovering(GameTestHelper helper, Fixture fixture) {
        killIntoRecovery(helper, fixture);
        return invokeRespawnRequestAndCapture(helper, fixture);
    }

    private static void killIntoRecovery(GameTestHelper helper, Fixture fixture) {
        helper.assertTrue(fixture.access().asLivingEntity().hurt(fixture.owner().serverLevel().damageSources().generic(), 1000.0F),
                "the production death callback must put the minion into recovery");
        PlayerMinionStorage.MinionEntry recovering = fixture.storage().getMinionById(fixture.minionId()).orElseThrow();
        helper.assertTrue(recovering.lifecycle() == PlayerMinionStorage.MinionLifecycle.RECOVERING,
                "the respawn request test must begin from a real RECOVERING slot");
    }

    private static ClientboundSystemChatPacket invokeRespawnRequestAndCapture(GameTestHelper helper, Fixture fixture) {
        CapturingPacketListener capture = new CapturingPacketListener(fixture.owner());
        ServerGamePacketListenerImpl previous = fixture.owner().connection;
        fixture.owner().connection = capture;
        try {
            ServerboundSelectMinionTaskPacket.handle(new ServerboundSelectMinionTaskPacket(-1,
                    ServerboundSelectMinionTaskPacket.RESPAWN), fixture.owner());
        } finally {
            fixture.owner().connection = previous;
        }
        return capture.sentPackets.stream()
                .filter(ClientboundSystemChatPacket.class::isInstance)
                .map(ClientboundSystemChatPacket.class::cast)
                .findFirst()
                .orElse(null);
    }

    private static Component assertRecoveringMessage(GameTestHelper helper, Fixture fixture,
                                                       ClientboundSystemChatPacket packet) {
        helper.assertTrue(packet != null, "the actual respawn request must send recovery feedback to the player");
        Component message = packet.content();
        helper.assertTrue(message.getContents() instanceof TranslatableContents translated
                        && "text.vampirism.minion_is_still_recovering".equals(translated.getKey()),
                "the captured server message must use the recovering-minion translation");
        TranslatableContents translated = (TranslatableContents) message.getContents();
        Object[] args = translated.getArgs();
        helper.assertTrue(args.length == 1 && args[0] instanceof Component,
                "the recovery translation must receive a display component, not a UUID");
        Component name = (Component) args[0];
        helper.assertTrue(!name.getString().contains(fixture.minionId().toString())
                        && !name.getString().contains(fixture.entityUuid().toString()),
                "ordinary recovery feedback must not expose logical or entity UUIDs");
        helper.assertTrue(packet.overlay(), "recovering feedback must retain the action-bar presentation");
        return name;
    }

    static Fixture createFixture(GameTestHelper helper, FactionKind kind) {
        return createFixture(helper, kind, kind == FactionKind.VAMPIRE ? "F37_Vampire" : "F37_Hunter");
    }

    private static Fixture createFixture(GameTestHelper helper, FactionKind kind, String name) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        BlockPos home = helper.absolutePos(BlockPos.ZERO);
        owner.setPos(home.getX() + 0.5D, home.getY() + 1.0D, home.getZ() + 0.5D);
        IPlayableFaction<?> faction = kind == FactionKind.VAMPIRE ? VReference.VAMPIRE_FACTION : VReference.HUNTER_FACTION;
        var handler = VampirismComponentKeys.FACTION_HANDLER.get(owner);
        helper.assertTrue(handler.setFactionAndLevel(faction, faction.getHighestReachableLevel()),
                "fixture owner must enter the requested faction at its highest level");
        helper.assertTrue(handler.setLordLevel(1), "fixture owner must have minimum lord level for minion capacity");

        MinionInventoryAccess access;
        Entity entity;
        if (kind == FactionKind.VAMPIRE) {
            VampireMinionEntity vampire = ModEntities.VAMPIRE_MINION.create(owner.serverLevel());
            helper.assertTrue(vampire != null, "vampire minion type must be registered");
            entity = vampire;
            access = vampire;
            vampire.setOwnerUUID(owner.getUUID());
            vampire.applyMinionAppearance(name, -1, 0, -1, "f37_gametest_fixture");
            vampire.setCommandState(MinionCommandState.STAY, "f37_gametest_fixture", false);
        } else {
            HunterMinionEntity hunter = ModEntities.HUNTER_MINION.create(owner.serverLevel());
            helper.assertTrue(hunter != null, "hunter minion type must be registered");
            entity = hunter;
            access = hunter;
            hunter.setOwnerUUID(owner.getUUID());
            hunter.applyMinionAppearance(name, -1, 0, 0, "f37_gametest_fixture");
            hunter.setCommandState(MinionCommandState.STAY, "f37_gametest_fixture", false);
        }

        entity.moveTo(owner.getX(), owner.getY(), owner.getZ(), owner.getYRot(), owner.getXRot());
        access.asLivingEntity().setHealth(Math.max(1.0F, access.asLivingEntity().getMaxHealth() - 3.0F));
        access.asLivingEntity().setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        helper.assertTrue(owner.serverLevel().addFreshEntity(entity), "real test minion must be added to the world");
        access.getMinionInventory().setItem(6, new ItemStack(Items.DIAMOND, 3));
        helper.assertTrue(access.getMinionInventory().getItem(6).is(Items.DIAMOND)
                        && access.getMinionInventory().getItem(6).getCount() == 3,
                "fixture must place exactly three diamonds in the minion's main inventory");

        PlayerMinionStorage storage = PlayerMinionStorage.getOpt(owner).orElseThrow();
        helper.assertTrue(storage.addMinion(faction.getID(), net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()),
                        entity.getUUID(), 0, MinionCommandState.STAY, "f37_gametest_fixture"),
                "production storage must register the test minion");
        PlayerMinionStorage.MinionEntry entry = storage.getMinionByEntityUuid(entity.getUUID()).orElseThrow();
        return new Fixture(owner, entity, storage, entry.minionId(), entity.getUUID(), access, access.asLivingEntity().getHealth(), name);
    }

    private static final class CapturingPacketListener extends ServerGamePacketListenerImpl {
        private final List<Packet<?>> sentPackets = new ArrayList<>();

        private CapturingPacketListener(ServerPlayer player) {
            super(player.server, new Connection(PacketFlow.SERVERBOUND), player);
        }

        @Override
        public void send(Packet<?> packet, PacketSendListener sendListener) {
            sentPackets.add(packet);
        }

        @Override
        public void send(Packet<?> packet) {
            sentPackets.add(packet);
        }
    }

    private static void assertRecalled(GameTestHelper helper, Fixture fixture, String scenario) {
        Entity current = fixture.owner().serverLevel().getEntity(fixture.entityUuid());
        helper.assertTrue(current != null, scenario + ": exact minion UUID must remain loaded");
        helper.assertTrue(current.distanceToSqr(fixture.owner()) < 16.0D, scenario + ": minion must return to owner");
        assertEntityConserved(helper, fixture, current, scenario);
        PlayerMinionStorage.MinionEntry entry = fixture.storage().getMinionById(fixture.minionId()).orElseThrow();
        helper.assertTrue(entry.lifecycle() == PlayerMinionStorage.MinionLifecycle.ACTIVE,
                scenario + ": logical state must remain ACTIVE");
        helper.assertTrue(fixture.entityUuid().equals(entry.entityUuid()), scenario + ": authoritative entity UUID must remain unchanged");
        helper.assertTrue(entry.commandState() == MinionCommandState.STAY, scenario + ": recall must leave the minion in STAY");
    }

    private static void assertEntityConserved(GameTestHelper helper, Fixture fixture, Entity entity, String scenario) {
        helper.assertTrue(entity instanceof MinionInventoryAccess, scenario + ": entity must retain minion type");
        MinionInventoryAccess minion = (MinionInventoryAccess) entity;
        helper.assertTrue(fixture.owner().getUUID().equals(minion.getOwnerUUID().orElse(null)), scenario + ": owner UUID must be preserved");
        helper.assertTrue(fixture.name().equals(minion.getMinionName()), scenario + ": custom name must be preserved");
        helper.assertTrue(minion.asLivingEntity().getItemBySlot(EquipmentSlot.HEAD).is(Items.DIAMOND_HELMET),
                scenario + ": equipped helmet must be preserved");
        ItemStack inventoryStack = minion.getMinionInventory().getItem(6);
        helper.assertTrue(inventoryStack.is(Items.DIAMOND) && inventoryStack.getCount() == 3,
                scenario + ": exact three-diamond inventory must be preserved; actual=" + inventoryStack);
        helper.assertTrue(Math.abs(minion.asLivingEntity().getHealth() - fixture.health()) < 0.01F,
                scenario + ": non-full health must be preserved");
    }

    private static int countOwnedMinions(ServerLevel level, UUID ownerUuid) {
        return level.getEntities(EntityTypeTest.forClass(Entity.class), entity -> entity instanceof MinionInventoryAccess minion
                        && minion.getOwnerUUID().filter(ownerUuid::equals).isPresent())
                .size();
    }

    private static int countOwnedMinions(MinecraftServer server, UUID ownerUuid) {
        int count = 0;
        for (ServerLevel level : server.getAllLevels()) {
            count += countOwnedMinions(level, ownerUuid);
        }
        return count;
    }

    enum FactionKind {
        VAMPIRE,
        HUNTER
    }

    record Fixture(ServerPlayer owner, Entity minion, PlayerMinionStorage storage, UUID minionId,
                   UUID entityUuid, MinionInventoryAccess access, float health, String name) {
    }
}
