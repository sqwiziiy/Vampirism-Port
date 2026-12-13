package de.teamlapen.vampirism.gametest;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.api.entity.factions.IFactionPlayerHandler;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.minion.MinionCommandState;
import de.teamlapen.vampirism.entity.minion.VampireMinionEntity;
import de.teamlapen.vampirism.entity.minion.management.MinionRecallLocationData;
import de.teamlapen.vampirism.entity.minion.management.MinionRecallService;
import de.teamlapen.vampirism.entity.minion.management.PlayerMinionStorage;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;

import java.util.UUID;

/** Exercises the registered administrative removal command and its stale-entity tombstone path. */
public final class MinionAdminRemovalGameTest {
    private static final int REMOTE_BLOCK_X = 1024;

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 700)
    public void adminRemovalRequiresConfirmationAndRetiresOnlyOwnersStaleSlot(GameTestHelper helper) {
        Fixture target = createFixture(helper, "AdminRemoveTarget", 0.0D);
        Fixture foreign = createFixture(helper, "AdminRemoveForeign", 8.0D);
        ServerPlayer owner = target.owner();
        ServerLevel level = owner.serverLevel();
        PlayerMinionStorage storage = target.storage();

        helper.assertTrue(FactionPlayerHandler.getOpt(owner).orElseThrow().setLordLevel(2)
                        && storage.getMaxMinions() >= 2,
                "the owner must have a second slot so removal can preserve an unrelated minion");
        helper.assertTrue(storage.addMinion(VReference.VAMPIRE_FACTION.getID(),
                        BuiltInRegistries.ENTITY_TYPE.getKey(target.minion().getType()), null, 0,
                        MinionCommandState.STAY, "admin_remove_preserved_slot"),
                "a second slot must remain while the named ACTIVE slot is removed");
        UUID preservedMinionId = storage.getMinions().stream()
                .filter(entry -> !entry.minionId().equals(target.minionId()))
                .findFirst().orElseThrow().minionId();

        target.minion().teleportToWithTicket(REMOTE_BLOCK_X + 0.5D, owner.getY(),
                helper.absolutePos(BlockPos.ZERO).getZ() + 0.5D);
        ChunkPos oldChunk = target.minion().chunkPosition();
        CompoundTag staleSnapshot = target.minion().saveWithoutId(new CompoundTag());
        staleSnapshot.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(target.minion().getType()).toString());
        level.getChunkSource().removeRegionTicket(net.minecraft.server.level.TicketType.POST_TELEPORT,
                oldChunk, 0, target.minion().getId());
        waitUntilStaleActiveIsUnloaded(helper, target, foreign, preservedMinionId, oldChunk, staleSnapshot, 0);
    }

    private static Fixture createFixture(GameTestHelper helper, String name, double offsetX) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        BlockPos home = helper.absolutePos(BlockPos.ZERO);
        owner.setPos(home.getX() + 0.5D + offsetX, home.getY() + 1.0D, home.getZ() + 0.5D);
        IFactionPlayerHandler faction = VampirismComponentKeys.FACTION_HANDLER.get(owner);
        helper.assertTrue(faction.setFactionAndLevel(VReference.VAMPIRE_FACTION,
                        VReference.VAMPIRE_FACTION.getHighestReachableLevel()),
                "the synthetic owner must use the registered Vampire faction");
        helper.assertTrue(faction.setLordLevel(1), "the synthetic owner must have minion capacity");

        VampireMinionEntity minion = ModEntities.VAMPIRE_MINION.create(owner.serverLevel());
        helper.assertTrue(minion != null, "the registered Vampire minion type must create an entity");
        minion.setOwnerUUID(owner.getUUID());
        minion.setNoAi(true);
        minion.setInvulnerable(true);
        minion.applyMinionAppearance(name, -1, 0, -1, "rc1_minion_admin_remove_test");
        minion.setCommandState(MinionCommandState.STAY, "rc1_minion_admin_remove_test", false);
        minion.moveTo(owner.getX(), owner.getY(), owner.getZ(), owner.getYRot(), owner.getXRot());
        helper.assertTrue(owner.serverLevel().addFreshEntity(minion), "the registered minion must be present before the stale-slot fixture");

        PlayerMinionStorage storage = PlayerMinionStorage.getOpt(owner).orElseThrow();
        ResourceLocation type = BuiltInRegistries.ENTITY_TYPE.getKey(minion.getType());
        helper.assertTrue(storage.addMinion(VReference.VAMPIRE_FACTION.getID(), type, minion.getUUID(), 0,
                        MinionCommandState.STAY, "rc1_minion_admin_remove_test"),
                "the real entity UUID must be inserted into the current owner's production storage");
        PlayerMinionStorage.MinionEntry entry = storage.getMinionByEntityUuid(minion.getUUID()).orElseThrow();
        return new Fixture(owner, minion, storage, entry.minionId(), minion.getUUID());
    }

    private static void waitUntilStaleActiveIsUnloaded(GameTestHelper helper, Fixture target, Fixture foreign,
                                                       UUID preservedMinionId, ChunkPos oldChunk,
                                                       CompoundTag staleSnapshot, int waited) {
        helper.runAfterDelay(1, () -> {
            ServerPlayer owner = target.owner();
            ServerLevel level = owner.serverLevel();
            if (!level.getChunkSource().hasChunk(oldChunk.x, oldChunk.z)
                    && level.getEntity(target.entityUuid()) == null) {
                PlayerMinionStorage.MinionEntry entry = target.storage().getMinionByEntityUuid(target.entityUuid()).orElse(null);
                helper.assertTrue(entry != null && entry.lifecycle() == PlayerMinionStorage.MinionLifecycle.ACTIVE,
                        "removal must begin from the actual owner's stale ACTIVE record");

                CommandDispatcher<CommandSourceStack> dispatcher = owner.getServer().getCommands().getDispatcher();
                String request = "vampirism minion remove " + target.entityUuid();
                boolean denied = false;
                try {
                    dispatcher.execute(request, owner.createCommandSourceStack().withPermission(2));
                } catch (CommandSyntaxException expected) {
                    denied = true;
                }
                helper.assertTrue(denied && target.storage().getMinionByEntityUuid(target.entityUuid()).isPresent(),
                        "permission level 2 must not access the administrative remove action");

                try {
                    int foreignResult = dispatcher.execute("vampirism minion remove " + foreign.entityUuid(),
                            owner.createCommandSourceStack().withPermission(3));
                    helper.assertTrue(foreignResult == 0
                                    && foreign.storage().getMinionByEntityUuid(foreign.entityUuid()).isPresent(),
                            "the command sender cannot remove a UUID stored by another owner");

                    CommandSourceStack admin = owner.createCommandSourceStack().withPermission(3);
                    MinionRecallLocationData locations = MinionRecallLocationData.get(level);
                    int requested = dispatcher.execute(request, admin);
                    helper.assertTrue(requested == 1 && target.storage().getMinionByEntityUuid(target.entityUuid()).isPresent()
                                    && !locations.isRetired(owner.getUUID(), target.entityUuid()),
                            "the first step requests confirmation and performs no removal");

                    int removed = dispatcher.execute(request + " confirm", admin);
                    helper.assertTrue(removed == 1 && target.storage().getMinionByEntityUuid(target.entityUuid()).isEmpty(),
                            "confirmation removes exactly the requested owner UUID from storage");
                    helper.assertTrue(target.storage().getMinionById(preservedMinionId).isPresent()
                                    && target.storage().getMinions().size() == 1,
                            "the owner's other minion slot remains intact");
                    helper.assertTrue(locations.isRetired(owner.getUUID(), target.entityUuid())
                                    && locations.find(owner.getUUID(), target.entityUuid()).isEmpty(),
                            "an unloaded entity receives a persistent retirement marker and loses its location hint");

                    // Reconstruct the registered entity from its old saved payload and send it through
                    // the real server entity-join/ENTITY_LOAD callbacks that a chunk load uses.
                    Entity reloaded = EntityType.loadEntityRecursive(staleSnapshot.copy(), level, entity -> entity);
                    helper.assertTrue(reloaded instanceof VampireMinionEntity
                                    && reloaded.getUUID().equals(target.entityUuid()),
                            "the stale entity payload must reconstruct the same registered minion identity");
                    helper.assertTrue(level.addFreshEntity(reloaded),
                            "the stale registered entity must re-enter the server world before callback validation");
                    // Fabric emits ENTITY_LOAD when a chunk begins tracking its entities. The synthetic
                    // stale entity is intentionally outside a player's view, so dispatch the registered
                    // production event explicitly instead of pretending this fixture performed chunk IO.
                    ServerEntityEvents.ENTITY_LOAD.invoker().onLoad(reloaded, level);
                    helper.assertTrue(reloaded.isRemoved() && level.getEntity(target.entityUuid()) == null,
                            "the production entity-load callback must discard the retired incarnation");
                    helper.assertTrue(!locations.isRetired(owner.getUUID(), target.entityUuid())
                                    && target.storage().getMinionByEntityUuid(target.entityUuid()).isEmpty()
                                    && target.storage().getMinionById(preservedMinionId).isPresent()
                                    && target.storage().getMinions().size() == 1,
                            "the tombstone is consumed without restoring the removed slot or changing another slot");
                    helper.assertTrue(foreign.storage().getMinionByEntityUuid(foreign.entityUuid()).isPresent(),
                            "the foreign owner's minion slot remains untouched");
                    helper.succeed();
                } catch (CommandSyntaxException exception) {
                    helper.assertTrue(false, "the registered command rejected a valid UUID or confirmation: " + exception.getMessage());
                }
                return;
            }
            if (waited >= 120) {
                helper.assertTrue(false, "the minion's source chunk did not unload before the admin removal request");
                return;
            }
            waitUntilStaleActiveIsUnloaded(helper, target, foreign, preservedMinionId, oldChunk, staleSnapshot, waited + 1);
        });
    }

    private record Fixture(ServerPlayer owner, VampireMinionEntity minion, PlayerMinionStorage storage,
                           UUID minionId, UUID entityUuid) {
    }
}
