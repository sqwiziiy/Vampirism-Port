package de.teamlapen.vampirism.network;

import de.teamlapen.vampirism.entity.minion.MinionCommandState;
import de.teamlapen.vampirism.entity.minion.MinionInventoryAccess;
import de.teamlapen.vampirism.entity.minion.management.MinionRecallLocation;
import de.teamlapen.vampirism.entity.minion.management.MinionRecallLocationData;
import de.teamlapen.vampirism.entity.minion.management.MinionRecallService;
import de.teamlapen.vampirism.entity.minion.management.PlayerMinionStorage;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.entity.EntityTypeTest;

import java.util.Comparator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Production callback and recall-path coverage for the authoritative minion source-chunk index. */
public final class MinionRecallIndexGameTest {
    private static final TicketType<UUID> TEST_MINION_SOURCE_TICKET = TicketType.create(
            "vampirism_minion_recall_index_test_source", Comparator.comparing(UUID::toString));
    private static final Map<UUID, UnloadObservation> UNLOAD_OBSERVATIONS = new ConcurrentHashMap<>();

    static {
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, world) -> {
            UnloadObservation observation = UNLOAD_OBSERVATIONS.get(entity.getUUID());
            if (observation != null) {
                observation.seen = true;
                observation.removalReason = entity.getRemovalReason();
            }
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 700)
    public void hiddenChunkExitRefreshesVampireIndexForCallSingle(GameTestHelper helper) {
        verifyHiddenChunkExitRoutesRecall(helper, true);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 700)
    public void hiddenChunkExitRefreshesVampireIndexForCallAll(GameTestHelper helper) {
        verifyHiddenChunkExitRoutesRecall(helper, false);
    }

    private static void verifyHiddenChunkExitRoutesRecall(GameTestHelper helper, boolean singleSelection) {
        MinionRecallGameTest.Fixture fixture = MinionRecallGameTest.createFixture(
                helper, MinionRecallGameTest.FactionKind.VAMPIRE);
        ServerLevel level = fixture.owner().serverLevel();
        Entity minion = fixture.minion();
        double sourceX = singleSelection ? -495.5D : -479.5D;
        int sourceBlockX = (int) Math.floor(sourceX);
        ChunkPos source = new ChunkPos(Math.floorDiv(sourceBlockX, 16), Math.floorDiv(400, 16));
        ChunkPos physical = new ChunkPos(Math.floorDiv(sourceBlockX, 16), Math.floorDiv(399, 16));
        BlockPos stayAnchor = BlockPos.containing(sourceX, 80.0D, 400.5D);

        // Each case uses a separate negative X chunk pair; Z crosses 400 -> 399, i.e. 25 -> 24.
        helper.assertTrue(source.z == 25 && physical.z == 24 && source.x == physical.x,
                "negative chunk arithmetic must match Minecraft floor division across the boundary");
        ChunkPos recallDestination = fixture.owner().chunkPosition();
        helper.assertTrue(level.getChunkSource().hasChunk(recallDestination.x, recallDestination.z),
                "the mock owner's genuine GameTest destination chunk must be loaded before remote recall");
        minion.teleportToWithTicket(sourceX, 80.0D, 400.5D);
        helper.assertTrue(minion.chunkPosition().equals(source), "minion must begin in source chunk " + source);
        fixture.access().setCommandState(MinionCommandState.STAY, "rc2_01r2_source_anchor");
        helper.assertTrue(((Mob) minion).getRestrictCenter().equals(stayAnchor),
                "STAY anchor must be located in the original source chunk");

        MinionRecallLocationData locations = MinionRecallLocationData.get(level);
        MinionRecallLocation initial = locations.find(fixture.owner().getUUID(), fixture.entityUuid()).orElse(null);
        helper.assertTrue(initial != null && initial.chunkX() == source.x && initial.chunkZ() == source.z,
                "the production lifecycle callback must index the actual starting chunk; got=" + initial);

        UUID testTicketId = UUID.randomUUID();
        level.getChunkSource().addRegionTicket(TEST_MINION_SOURCE_TICKET, source, 0, testTicketId);
        awaitHiddenDestination(helper, fixture, source, physical, testTicketId,
                singleSelection, sourceX, stayAnchor, 0);
    }

    private static void awaitHiddenDestination(GameTestHelper helper,
                                               MinionRecallGameTest.Fixture fixture,
                                               ChunkPos source, ChunkPos physical, UUID ticketId,
                                               boolean singleSelection, double sourceX,
                                               BlockPos stayAnchor, int waited) {
        helper.runAfterDelay(1, () -> {
            ServerLevel level = fixture.owner().serverLevel();
            boolean sourceLoaded = level.getChunkSource().hasChunk(source.x, source.z);
            boolean destinationLoaded = level.getChunkSource().hasChunk(physical.x, physical.z);
            if (sourceLoaded && !destinationLoaded) {
                Entity minion = fixture.minion();
                UnloadObservation observation = new UnloadObservation();
                UNLOAD_OBSERVATIONS.put(fixture.entityUuid(), observation);
                // This invokes the real entity position/section transition, not a synthetic index writer.
                minion.teleportTo(sourceX, 80.0D, 399.5D);

                boolean crossedBoundary = minion.chunkPosition().equals(physical);
                boolean hiddenTransitionSeen = observation.seen && observation.removalReason == null;
                boolean anchorPreserved = ((Mob) minion).getRestrictCenter().equals(stayAnchor);
                MinionRecallLocation indexedImmediately = MinionRecallLocationData.get(level)
                        .find(fixture.owner().getUUID(), fixture.entityUuid()).orElse(null);
                boolean indexMovedImmediately = indexedImmediately != null
                        && indexedImmediately.chunkX() == physical.x && indexedImmediately.chunkZ() == physical.z;
                PlayerMinionStorage.MinionEntry ownerEntry = fixture.storage()
                        .getMinionById(fixture.minionId()).orElseThrow();
                boolean ownerSummaryMovedImmediately = ownerEntry.lastKnownLocation() != null
                        && ownerEntry.lastKnownLocation().chunkX() == physical.x
                        && ownerEntry.lastKnownLocation().chunkZ() == physical.z;

                // Release fixture force before waiting for a true entity+chunk unload and disk-backed reload.
                level.getChunkSource().removeRegionTicket(TEST_MINION_SOURCE_TICKET, source, 0, ticketId);
                helper.assertTrue(crossedBoundary,
                        "entity movement must cross into the physical destination chunk");
                helper.assertTrue(hiddenTransitionSeen,
                        "ENTITY_UNLOAD must observe the accessible-to-hidden section transition with no removal reason");
                helper.assertTrue(anchorPreserved,
                        "physical location tracking must not rewrite the STAY task anchor");
                helper.assertTrue(indexMovedImmediately,
                        "the authoritative world index must update on the hidden transition before chunk unload; got="
                                + indexedImmediately);
                helper.assertTrue(ownerSummaryMovedImmediately,
                        "the online owner's ACTIVE slot hint must follow the actual physical chunk");
                awaitActualChunkUnload(helper, fixture, source, physical, singleSelection, 0);
                return;
            }
            if (waited >= 160) {
                level.getChunkSource().removeRegionTicket(TEST_MINION_SOURCE_TICKET, source, 0, ticketId);
                UNLOAD_OBSERVATIONS.remove(fixture.entityUuid());
                helper.assertTrue(false, "boundary fixture could not isolate source and physical destination chunks; sourceLoaded="
                        + sourceLoaded + " destinationLoaded=" + destinationLoaded);
                return;
            }
            awaitHiddenDestination(helper, fixture, source, physical, ticketId,
                    singleSelection, sourceX, stayAnchor, waited + 1);
        });
    }

    private static void awaitActualChunkUnload(GameTestHelper helper,
                                               MinionRecallGameTest.Fixture fixture,
                                               ChunkPos staleSource, ChunkPos physical,
                                               boolean singleSelection, int waited) {
        helper.runAfterDelay(1, () -> {
            ServerLevel level = fixture.owner().serverLevel();
            boolean entityLoaded = level.getEntity(fixture.entityUuid()) != null;
            boolean physicalChunkLoaded = level.getChunkSource().hasChunk(physical.x, physical.z);
            if (!entityLoaded && !physicalChunkLoaded) {
                MinionRecallLocation indexed = MinionRecallLocationData.get(level)
                        .find(fixture.owner().getUUID(), fixture.entityUuid()).orElse(null);
                PlayerMinionStorage.MinionEntry beforeCall = fixture.storage()
                        .getMinionById(fixture.minionId()).orElseThrow();
                boolean correctWorldIndex = indexed != null
                        && indexed.chunkX() == physical.x && indexed.chunkZ() == physical.z;
                boolean correctOwnerEntry = beforeCall.lifecycle() == PlayerMinionStorage.MinionLifecycle.ACTIVE
                        && fixture.entityUuid().equals(beforeCall.entityUuid())
                        && beforeCall.commandState() == MinionCommandState.STAY
                        && beforeCall.lastKnownLocation() != null
                        && beforeCall.lastKnownLocation().chunkX() == physical.x
                        && beforeCall.lastKnownLocation().chunkZ() == physical.z;
                boolean unloadCallbackSeen = UNLOAD_OBSERVATIONS.containsKey(fixture.entityUuid());
                var feedback = MinionRecallGameTest.invokeUnloadedRecallAndCaptureFeedback(fixture, singleSelection);
                boolean queued = MinionRecallService.hasPendingForOwner(
                        fixture.owner().getServer(), fixture.owner().getUUID());
                boolean acknowledged = feedback.stream().anyMatch(packet -> MinionRecallGameTest.hasTranslationKey(packet,
                        "text.vampirism.minion.command.recall_queued"));
                UNLOAD_OBSERVATIONS.remove(fixture.entityUuid());

                helper.assertTrue(unloadCallbackSeen,
                        "the real entity unload callback must observe the physical chunk departure");
                helper.assertTrue(correctWorldIndex,
                        "SavedData must point to the unloaded physical chunk selected by recall; got=" + indexed);
                helper.assertTrue(correctOwnerEntry,
                        "the ACTIVE owner record must retain identity, STAY state, and physical location");
                helper.assertTrue(queued,
                        "the actual Call Single/Call All packet handler must queue from the refreshed chunk index");
                helper.assertTrue(acknowledged,
                        "the server must acknowledge the accepted unloaded minion request");
                awaitReturnedEntityAndOldChunkReload(helper, fixture, staleSource, 0);
                return;
            }
            if (waited >= 240) {
                UNLOAD_OBSERVATIONS.remove(fixture.entityUuid());
                helper.assertTrue(false, "the moved entity did not leave its physical chunk; entityLoaded="
                        + entityLoaded + " physicalChunkLoaded=" + physicalChunkLoaded);
                return;
            }
            awaitActualChunkUnload(helper, fixture, staleSource, physical, singleSelection, waited + 1);
        });
    }

    private static void awaitReturnedEntityAndOldChunkReload(GameTestHelper helper,
                                                             MinionRecallGameTest.Fixture fixture,
                                                             ChunkPos staleSource, int waited) {
        helper.runAfterDelay(1, () -> {
            ServerLevel level = fixture.owner().serverLevel();
            Entity recalled = level.getEntity(fixture.entityUuid());
            if (recalled != null && recalled.distanceToSqr(fixture.owner()) < 16.0D) {
                assertConserved(helper, fixture, recalled, "unloaded physical-chunk recall");
                PlayerMinionStorage.MinionEntry entry = fixture.storage()
                        .getMinionById(fixture.minionId()).orElseThrow();
                helper.assertTrue(entry.lifecycle() == PlayerMinionStorage.MinionLifecycle.ACTIVE
                                && fixture.entityUuid().equals(entry.entityUuid())
                                && entry.commandState() == MinionCommandState.STAY,
                        "recall must return the same ACTIVE entity and preserve the existing STAY reset contract");
                helper.assertTrue(countOwnedMinions(level, fixture.owner().getUUID()) == 1,
                        "physical-chunk recall must leave exactly one owned minion");

                level.getChunkSource().getChunk(staleSource.x, staleSource.z, ChunkStatus.FULL, true);
                helper.runAfterDelay(2, () -> {
                    Entity afterOldChunkReload = level.getEntity(fixture.entityUuid());
                    helper.assertTrue(afterOldChunkReload == recalled,
                            "reloading the stale source chunk must not create another entity or move the returned one");
                    helper.assertTrue(countOwnedMinions(level, fixture.owner().getUUID()) == 1,
                            "exactly one owned minion must remain after the stale source chunk reloads");
                    assertConserved(helper, fixture, afterOldChunkReload, "stale source reload");
                    helper.succeed();
                });
                return;
            }
            if (waited >= 120) {
                helper.assertTrue(false, "the authoritative UUID did not complete recall before the service deadline");
                return;
            }
            awaitReturnedEntityAndOldChunkReload(helper, fixture, staleSource, waited + 1);
        });
    }

    private static void assertConserved(GameTestHelper helper, MinionRecallGameTest.Fixture fixture,
                                        Entity entity, String scenario) {
        helper.assertTrue(entity.getUUID().equals(fixture.entityUuid()), scenario + ": entity UUID must be conserved");
        helper.assertTrue(entity instanceof MinionInventoryAccess, scenario + ": entity must retain minion behavior");
        MinionInventoryAccess minion = (MinionInventoryAccess) entity;
        helper.assertTrue(fixture.owner().getUUID().equals(minion.getOwnerUUID().orElse(null)), scenario + ": owner must be conserved");
        helper.assertTrue(fixture.name().equals(minion.getMinionName()), scenario + ": custom name must be conserved");
        helper.assertTrue(minion.asLivingEntity().getItemBySlot(EquipmentSlot.HEAD).is(Items.DIAMOND_HELMET),
                scenario + ": equipped item must be conserved");
        var stack = minion.getMinionInventory().getItem(6);
        helper.assertTrue(stack.is(Items.DIAMOND) && stack.getCount() == 3,
                scenario + ": exact inventory stack must be conserved");
        helper.assertTrue(Math.abs(minion.asLivingEntity().getHealth() - fixture.health()) < 0.01F,
                scenario + ": current health must be conserved");
    }

    private static int countOwnedMinions(ServerLevel level, UUID ownerUuid) {
        return level.getEntities(EntityTypeTest.forClass(Entity.class),
                        entity -> entity instanceof MinionInventoryAccess minion
                                && minion.getOwnerUUID().filter(ownerUuid::equals).isPresent())
                .size();
    }

    private static final class UnloadObservation {
        private boolean seen;
        private Entity.RemovalReason removalReason;
    }
}
