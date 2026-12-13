package de.teamlapen.vampirism.gametest;

import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.entity.minion.HunterMinionEntity;
import de.teamlapen.vampirism.entity.minion.management.PlayerMinionStorage;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Checks the production CCA recipient policy for private owner minion records. */
public final class PlayerMinionStorageSyncGameTest {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "f53_minion_storage_sync", timeoutTicks = 120)
    public void minionStorageSyncsOnlyToItsOwner(GameTestHelper helper) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        ServerPlayer observer = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(!owner.getUUID().equals(observer.getUUID()),
                "the owner and observer fixture must have distinct UUIDs");

        PlayerMinionStorage storage = new PlayerMinionStorage(owner);
        helper.assertTrue(storage.shouldSyncWith(owner),
                "the owner must receive private minion slot synchronization");
        helper.assertTrue(!storage.shouldSyncWith(observer),
                "tracking observers must not receive private minion slot state");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "f53_minion_storage_sync", timeoutTicks = 120)
    public void fullMinionUpdateRoundTripsNonEquipmentInventory(GameTestHelper helper) {
        HunterMinionEntity source = ModEntities.HUNTER_MINION.create(helper.getLevel());
        HunterMinionEntity tracked = ModEntities.HUNTER_MINION.create(helper.getLevel());
        helper.assertTrue(source != null && tracked != null,
                "the registered Hunter entity type must create both production entities");

        ItemStack sentinel = new ItemStack(Items.EMERALD, 7);
        sentinel.getOrCreateTag().putInt("CustomModelData", 24012);
        sentinel.getTag().putString("B2_4_Sentinel", "owner-private-minion-inventory");
        source.getMinionInventory().setItem(6, sentinel);

        CompoundTag payload = new CompoundTag();
        source.writeFullUpdateToNBT(payload);
        tracked.loadUpdateFromNBT(payload);

        ItemStack observed = tracked.getMinionInventory().getItem(6);
        helper.assertTrue(observed.is(Items.EMERALD) && observed.getCount() == 7,
                "full entity sync must preserve the main inventory slot and stack count");
        helper.assertTrue(observed.hasTag() && observed.getTag().getInt("CustomModelData") == 24012
                        && "owner-private-minion-inventory".equals(observed.getTag().getString("B2_4_Sentinel")),
                "full entity sync must preserve the sentinel item NBT");
        helper.succeed();
    }
}
