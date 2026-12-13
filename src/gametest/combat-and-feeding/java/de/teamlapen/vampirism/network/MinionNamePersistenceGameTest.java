package de.teamlapen.vampirism.network;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.minion.HunterMinionEntity;
import de.teamlapen.vampirism.entity.minion.MinionInventoryAccess;
import de.teamlapen.vampirism.entity.minion.VampireMinionEntity;
import de.teamlapen.vampirism.entity.minion.management.PlayerMinionStorage;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Production appearance-packet and vanilla entity persistence checks for minion names. */
public final class MinionNamePersistenceGameTest {

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void appearancePacketAndEntityReloadPreserveBothFactionNames(GameTestHelper helper) {
        ServerPlayer vampireOwner = makeOwner(helper, VReference.VAMPIRE_FACTION);
        ServerPlayer hunterOwner = makeOwner(helper, VReference.HUNTER_FACTION);

        VampireMinionEntity vampire = ModEntities.VAMPIRE_MINION.create(helper.getLevel());
        HunterMinionEntity hunter = ModEntities.HUNTER_MINION.create(helper.getLevel());
        helper.assertTrue(vampire != null && hunter != null, "both registered minion entities must be available");
        vampire.setOwnerUUID(vampireOwner.getUUID());
        hunter.setOwnerUUID(hunterOwner.getUUID());
        vampire.setNoAi(true);
        hunter.setNoAi(true);
        vampire.setInvulnerable(true);
        hunter.setInvulnerable(true);
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        vampire.setPos(origin.getX() + 1.5D, origin.getY() + 1.0D, origin.getZ() + 1.5D);
        hunter.setPos(origin.getX() + 4.5D, origin.getY() + 1.0D, origin.getZ() + 1.5D);
        helper.assertTrue(helper.getLevel().addFreshEntity(vampire), "registered Vampire minion must enter the test level");
        helper.assertTrue(helper.getLevel().addFreshEntity(hunter), "registered Hunter minion must enter the test level");
        PlayerMinionStorage vampireStorage = registerMinion(helper, vampireOwner, vampire);
        PlayerMinionStorage hunterStorage = registerMinion(helper, hunterOwner, hunter);

        applyNamePacket(helper, vampire, vampireOwner, "КровьСевера");
        applyNamePacket(helper, hunter, hunterOwner, "НочнаяИскра");
        assertCanonicalName(helper, vampireStorage, vampire, "КровьСевера");
        assertCanonicalName(helper, hunterStorage, hunter, "НочнаяИскра");
        CompoundTag vampireOwnerNbt = new CompoundTag();
        vampireStorage.writeToNbt(vampireOwnerNbt);
        vampireStorage.readFromNbt(vampireOwnerNbt.copy());
        assertCanonicalName(helper, vampireStorage, vampire, "КровьСевера");
        // Controlled fault injection: the owner slot remains assigned while the entity field is lost.
        vampire.setMinionNameFromStorage(null, "f46rn_missing_entity_name_fault");
        helper.assertTrue(vampire.getCustomName() == null,
                "fault injection must clear only the entity projection, leaving owner storage untouched");
        helper.assertTrue(vampireStorage.reconcileMinionName(vampire, "f46rn_missing_entity_name_reconcile"),
                "production reconciliation must accept the matching active incarnation");
        assertCanonicalName(helper, vampireStorage, vampire, "КровьСевера");
        hunter.setMinionNameFromStorage(null, "f46rn_missing_hunter_name_fault");
        helper.assertTrue(hunterStorage.reconcileMinionName(hunter, "f46rn_missing_hunter_name_reconcile"),
                "Hunter reconciliation must restore the canonical name for the matching owner slot");
        assertCanonicalName(helper, hunterStorage, hunter, "НочнаяИскра");
        vampire.getMinionInventory().setItem(6, new ItemStack(Items.DIAMOND, 3));
        hunter.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));

        VampireMinionEntity vampireReloaded = (VampireMinionEntity) reloadEntity(helper, vampire);
        HunterMinionEntity hunterReloaded = (HunterMinionEntity) reloadEntity(helper, hunter);
        assertReloaded(helper, vampire, vampireReloaded, vampireOwner, "КровьСевера");
        assertReloaded(helper, hunter, hunterReloaded, hunterOwner, "НочнаяИскра");
        helper.assertTrue(vampireReloaded.getMinionInventory().getItem(6).is(Items.DIAMOND)
                        && vampireReloaded.getMinionInventory().getItem(6).getCount() == 3,
                "the named Vampire entity round-trip must preserve its exact inventory stack");
        helper.assertTrue(hunterReloaded.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(Items.IRON_HELMET),
                "the named Hunter entity round-trip must preserve equipped items");

        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void foreignAppearancePacketCannotRenameAndOwnerCanExplicitlyClear(GameTestHelper helper) {
        ServerPlayer owner = makeOwner(helper, VReference.VAMPIRE_FACTION);
        ServerPlayer foreignOwner = makeOwner(helper, VReference.VAMPIRE_FACTION);
        VampireMinionEntity minion = ModEntities.VAMPIRE_MINION.create(helper.getLevel());
        helper.assertTrue(minion != null, "registered Vampire minion must be available");
        minion.setOwnerUUID(owner.getUUID());
        minion.setNoAi(true);
        minion.setInvulnerable(true);
        minion.setPos(owner.getX() + 1.0D, owner.getY(), owner.getZ());
        helper.assertTrue(helper.getLevel().addFreshEntity(minion), "Vampire minion must enter the test level");
        PlayerMinionStorage storage = registerMinion(helper, owner, minion);
        applyNamePacket(helper, minion, owner, "СохранённоеИмя");
        CompoundTag staleNamedSnapshot = minion.saveWithoutId(new CompoundTag());
        PlayerMinionStorage.MinionEntry namedEntry = storage.getMinionByEntityUuid(minion.getUUID()).orElseThrow();

        applyNamePacket(helper, minion, foreignOwner, "ЧужоеИмя");
        helper.assertTrue("СохранённоеИмя".equals(minion.getMinionName())
                        && "СохранённоеИмя".equals(namedEntry.canonicalName()),
                "a production appearance packet from a different owner must not overwrite the server name");

        applyNamePacket(helper, minion, owner, "");
        helper.assertTrue(minion.getCustomName() == null && minion.getMinionName().isBlank(),
                "the authorized Forge-equivalent blank-name packet must explicitly clear the custom name");
        PlayerMinionStorage.MinionEntry cleared = storage.getMinionByEntityUuid(minion.getUUID()).orElseThrow();
        helper.assertTrue(cleared.canonicalNameState() == PlayerMinionStorage.MinionNameState.UNNAMED
                        && cleared.canonicalName() == null,
                "authorized clear must persist as an explicit UNNAMED owner-slot state");
        helper.assertTrue(minion.getName().getContents() instanceof TranslatableContents translated
                        && "text.vampirism.minion".equals(translated.getKey()),
                "an explicitly unnamed minion must display the translated fallback, not stale custom text");

        VampireMinionEntity unnamedReloaded = (VampireMinionEntity) reloadEntity(helper, minion);
        helper.assertTrue(unnamedReloaded.getCustomName() == null && unnamedReloaded.getMinionName().isBlank(),
                "an intentionally cleared name must remain cleared after vanilla entity serialization");
        staleNamedSnapshot.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(minion.getType()).toString());
        Entity staleReloaded = EntityType.loadEntityRecursive(staleNamedSnapshot, helper.getLevel(), entity -> entity);
        helper.assertTrue(staleReloaded instanceof VampireMinionEntity,
                "the controlled stale snapshot must reconstruct the same registered minion type");
        helper.assertTrue(storage.reconcileMinionName((MinionInventoryAccess) staleReloaded, "f46rn_explicit_clear_stale_snapshot"),
                "matching stale entity incarnation must reconcile against its canonical owner record");
        helper.assertTrue(((VampireMinionEntity) staleReloaded).getCustomName() == null
                        && storage.getMinionByEntityUuid(minion.getUUID()).orElseThrow().canonicalNameState()
                        == PlayerMinionStorage.MinionNameState.UNNAMED,
                "an old named snapshot must not resurrect an explicitly cleared canonical name");
        CompoundTag clearedStorageNbt = new CompoundTag();
        storage.writeToNbt(clearedStorageNbt);
        storage.readFromNbt(clearedStorageNbt.copy());
        helper.assertTrue(storage.getMinionByEntityUuid(minion.getUUID()).orElseThrow().canonicalNameState()
                        == PlayerMinionStorage.MinionNameState.UNNAMED,
                "explicit clear must survive owner-component serialization");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void legacyOwnerNameMigratesFromMatchingEntityAndRecoverySnapshot(GameTestHelper helper) {
        ServerPlayer owner = makeOwner(helper, VReference.VAMPIRE_FACTION);
        VampireMinionEntity minion = ModEntities.VAMPIRE_MINION.create(helper.getLevel());
        helper.assertTrue(minion != null, "registered Vampire minion must be available");
        minion.setOwnerUUID(owner.getUUID());
        minion.setNoAi(true);
        minion.setInvulnerable(true);
        minion.setPos(owner.getX() + 1.0D, owner.getY(), owner.getZ());
        helper.assertTrue(helper.getLevel().addFreshEntity(minion), "Vampire minion must enter the test level");
        PlayerMinionStorage storage = registerMinion(helper, owner, minion);
        minion.applyMinionAppearance("СтароеИмя", minion.getMinionSkinType(), 0, minion.getMinionHatType(), "legacy_fixture");

        CompoundTag legacyActive = writeStorageEntry(storage);
        CompoundTag activeEntryTag = legacyActive.getList("minions", Tag.TAG_COMPOUND).getCompound(0);
        activeEntryTag.remove("minion_name_schema");
        activeEntryTag.remove("minion_name_state");
        activeEntryTag.remove("canonical_minion_name");
        storage.readFromNbt(legacyActive);
        PlayerMinionStorage.MinionEntry unknownActive = storage.getMinionByEntityUuid(minion.getUUID()).orElseThrow();
        helper.assertTrue(unknownActive.canonicalNameState() == PlayerMinionStorage.MinionNameState.UNKNOWN,
                "legacy ACTIVE entry without new name keys must remain unknown until matching entity migration");
        helper.assertTrue(storage.reconcileMinionName(minion, "f46rn_legacy_active_entity"),
                "matching owner/faction/type/UUID legacy entity must reconcile");
        PlayerMinionStorage.MinionEntry migratedActive = storage.getMinionByEntityUuid(minion.getUUID()).orElseThrow();
        helper.assertTrue(migratedActive.canonicalNameState() == PlayerMinionStorage.MinionNameState.ASSIGNED
                        && "СтароеИмя".equals(migratedActive.canonicalName()),
                "legacy ACTIVE migration must adopt only the matching entity's saved custom name");

        CompoundTag deathSnapshot = minion.saveWithoutId(new CompoundTag());
        helper.assertTrue(storage.markMinionRecoveringByEntityUuid(minion.getUUID(), "СтароеИмя", deathSnapshot, "f46rn_legacy_recovery_fixture"),
                "the production recovery storage transition must retain the canonical slot name");
        CompoundTag legacyRecovery = writeStorageEntry(storage);
        CompoundTag recoveryEntryTag = legacyRecovery.getList("minions", Tag.TAG_COMPOUND).getCompound(0);
        recoveryEntryTag.remove("minion_name_schema");
        recoveryEntryTag.remove("minion_name_state");
        recoveryEntryTag.remove("canonical_minion_name");
        recoveryEntryTag.remove("recovering_name");
        storage.readFromNbt(legacyRecovery);
        PlayerMinionStorage.MinionEntry migratedRecovery = storage.getMinions().get(0);
        helper.assertTrue(migratedRecovery.canonicalNameState() == PlayerMinionStorage.MinionNameState.ASSIGNED
                        && "СтароеИмя".equals(migratedRecovery.canonicalName()),
                "legacy recovery migration must read a valid name from its own trusted snapshot");
        CompoundTag savedAgain = new CompoundTag();
        storage.writeToNbt(savedAgain);
        storage.readFromNbt(savedAgain.copy());
        helper.assertTrue(storage.getMinions().get(0).canonicalNameState() == PlayerMinionStorage.MinionNameState.ASSIGNED
                        && "СтароеИмя".equals(storage.getMinions().get(0).canonicalName()),
                "legacy migration must remain idempotent after the first canonical save");
        CompoundTag malformedLegacyRecovery = legacyRecovery.copy();
        CompoundTag malformedEntry = malformedLegacyRecovery.getList("minions", Tag.TAG_COMPOUND).getCompound(0);
        malformedEntry.getCompound("respawn_snapshot").putString("CustomName", "{not-json");
        storage.readFromNbt(malformedLegacyRecovery);
        PlayerMinionStorage.MinionEntry malformed = storage.getMinions().get(0);
        helper.assertTrue(malformed.canonicalNameState() == PlayerMinionStorage.MinionNameState.UNKNOWN
                        && !malformed.respawnSnapshot().contains("CustomName", Tag.TAG_STRING),
                "malformed legacy snapshot names must remain unknown and be removed by snapshot sanitization");
        helper.succeed();
    }

    private static void applyNamePacket(GameTestHelper helper, MinionInventoryAccess minion, ServerPlayer sender, String name) {
        ServerboundAppearancePacket.handle(new ServerboundAppearancePacket(
                minion.asLivingEntity().getId(), name,
                minion.getMinionSkinType(), minion.shouldRenderLordSkin() ? 1 : 0, minion.getMinionHatType()), sender);
    }

    private static Entity reloadEntity(GameTestHelper helper, Entity original) {
        CompoundTag saved = original.saveWithoutId(new CompoundTag());
        saved.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(original.getType()).toString());
        helper.assertTrue(saved.contains("CustomName", Tag.TAG_STRING) == (original.getCustomName() != null),
                "vanilla entity save must encode CustomName only for explicitly named minions");
        return EntityType.loadEntityRecursive(saved, helper.getLevel(), entity -> entity);
    }

    private static void assertReloaded(GameTestHelper helper, MinionInventoryAccess original,
                                      MinionInventoryAccess reloaded, Player owner, String expectedName) {
        helper.assertTrue(expectedName.equals(original.getMinionName())
                        && expectedName.equals(reloaded.getMinionName()),
                "server appearance update and vanilla entity reload must preserve the exact custom name");
        helper.assertTrue(original.asLivingEntity().getUUID().equals(reloaded.asLivingEntity().getUUID()),
                "entity reload must preserve the same logical entity UUID");
        helper.assertTrue(reloaded.getOwnerUUID().filter(owner.getUUID()::equals).isPresent(),
                "entity reload must preserve the matching owner UUID");
        helper.assertTrue(expectedName.equals(reloaded.asLivingEntity().getName().getString()),
                "the server name component used by nameplates and menu titles must remain the custom name");
        helper.assertTrue(reloaded.getMinionMenuTitle().getString().endsWith(expectedName),
                "the server minion menu title must contain the exact saved custom name");
    }

    private static PlayerMinionStorage registerMinion(GameTestHelper helper, ServerPlayer owner,
                                                      MinionInventoryAccess minion) {
        PlayerMinionStorage storage = PlayerMinionStorage.getOrCreate(owner);
        helper.assertTrue(storage.addMinion(minion.getMinionFaction().getID(),
                        BuiltInRegistries.ENTITY_TYPE.getKey(minion.asLivingEntity().getType()),
                        minion.asLivingEntity().getUUID(), minion.getMinionLevel(), "f46rn_name_fixture"),
                "production owner storage must register the exact minion incarnation");
        return storage;
    }

    private static void assertCanonicalName(GameTestHelper helper, PlayerMinionStorage storage,
                                            MinionInventoryAccess minion, String expectedName) {
        PlayerMinionStorage.MinionEntry entry = storage.getMinionByEntityUuid(minion.asLivingEntity().getUUID()).orElseThrow();
        helper.assertTrue(entry.canonicalNameState() == PlayerMinionStorage.MinionNameState.ASSIGNED
                        && expectedName.equals(entry.canonicalName())
                        && expectedName.equals(minion.getMinionName()),
                "logical owner record and entity projection must agree on the exact custom name");
    }

    private static CompoundTag writeStorageEntry(PlayerMinionStorage storage) {
        CompoundTag nbt = new CompoundTag();
        storage.writeToNbt(nbt);
        return nbt;
    }

    private static ServerPlayer makeOwner(GameTestHelper helper, IPlayableFaction<?> faction) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(FactionPlayerHandler.getOpt(owner).orElseThrow()
                        .setFactionAndLevel(faction, faction.getHighestReachableLevel()),
                "fixture owner must enter the requested faction");
        helper.assertTrue(FactionPlayerHandler.getOpt(owner).orElseThrow().setLordLevel(1),
                "fixture owner must have one lord level to register a minion slot");
        return owner;
    }
}
