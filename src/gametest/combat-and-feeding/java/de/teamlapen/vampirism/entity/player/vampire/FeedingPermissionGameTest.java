package de.teamlapen.vampirism.entity.player.vampire;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.core.ModStats;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.network.FeedingPermissionPacketHarness;
import de.teamlapen.vampirism.network.ServerboundStartFeedingPacket;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.loader.api.FabricLoader;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Server-side permission checks through the production feeding packet handler. */
public final class FeedingPermissionGameTest {
    private static final Set<String> CHECKED_PERMISSIONS = ConcurrentHashMap.newKeySet();

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void absentPermissionApiKeepsForgeAllowDefaultForMobFeeding(GameTestHelper helper) {
        helper.assertTrue(!FabricLoader.getInstance().isModLoaded("fabric-permissions-api-v0"),
                "the isolated GameTest runtime must exercise the no-API/no-provider fallback");
        ServerPlayer owner = vampirePlayer(helper);
        Cow target = cowTarget(helper, owner);
        boolean previous = VampirismConfig.SERVER.usePermissions.get();
        try {
            VampirismConfig.SERVER.usePermissions.set(true);
            CHECKED_PERMISSIONS.clear();
            FeedingPermissionPacketHarness.dispatch(new ServerboundStartFeedingPacket(target.getId()), owner);
            helper.assertTrue(vampire(owner).getFeedingTargetId() == target.getId()
                            && CHECKED_PERMISSIONS.isEmpty(),
                    "when optional PAPI is absent, enabled checks use Forge's allow-by-default behavior");
        } finally {
            restore(previous);
        }
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void feedDenyAndProviderErrorPreventMobBiteEffects(GameTestHelper helper) {
        ServerPlayer owner = vampirePlayer(helper);
        Cow target = cowTarget(helper, owner);
        var creature = VampirismComponentKeys.EXTENDED_CREATURE.get(target);
        creature.setPoisonousBlood(true);
        int bloodBefore = creature.getBlood();
        var amountBitten = Stats.CUSTOM.get(ModStats.amount_bitten);
        int statBefore = owner.getStats().getValue(amountBitten);
        boolean previous = VampirismConfig.SERVER.usePermissions.get();
        try {
            VampirismConfig.SERVER.usePermissions.set(true);
            setLookup(Map.of(FeedingPermissions.FEED, false), null);
            FeedingPermissionPacketHarness.dispatch(new ServerboundStartFeedingPacket(target.getId()), owner);
            helper.assertTrue(vampire(owner).getFeedingTargetId() == -1
                            && !owner.hasEffect(ModEffects.POISON.get())
                            && !target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)
                            && creature.getBlood() == bloodBefore
                            && owner.getStats().getValue(amountBitten) == statBefore + 1,
                    "explicit FEED denial blocks feeding effects and blood changes while preserving Forge's request stat");

            owner.removeEffect(ModEffects.POISON.get());
            int afterDenied = owner.getStats().getValue(amountBitten);
            setLookup(Map.of(), FeedingPermissions.FEED);
            FeedingPermissionPacketHarness.dispatch(new ServerboundStartFeedingPacket(target.getId()), owner);
            helper.assertTrue(vampire(owner).getFeedingTargetId() == -1
                            && !owner.hasEffect(ModEffects.POISON.get())
                            && creature.getBlood() == bloodBefore
                            && owner.getStats().getValue(amountBitten) == afterDenied + 1,
                    "provider exceptions fail closed before bite effects but preserve the Forge stat order");
        } finally {
            restore(previous);
        }
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void disabledPermissionChecksIgnoreProviderDeny(GameTestHelper helper) {
        ServerPlayer owner = vampirePlayer(helper);
        Cow target = cowTarget(helper, owner);
        boolean previous = VampirismConfig.SERVER.usePermissions.get();
        try {
            VampirismConfig.SERVER.usePermissions.set(false);
            setLookup(Map.of(FeedingPermissions.FEED, false), null);
            FeedingPermissionPacketHarness.dispatch(new ServerboundStartFeedingPacket(target.getId()), owner);
            helper.assertTrue(vampire(owner).getFeedingTargetId() == target.getId()
                            && CHECKED_PERMISSIONS.isEmpty(),
                    "usePermissions=false bypasses provider lookup and preserves the existing feed path");
        } finally {
            restore(previous);
        }
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void playerRequiresBothPermissionsAndStillHonorsPvp(GameTestHelper helper) {
        ServerPlayer owner = vampirePlayer(helper);
        Player target = eligiblePlayerTarget(helper, owner);
        target.setYHeadRot(-90.0F);
        helper.assertTrue(VampirismComponentKeys.VAMPIRE_PLAYER.get(target)
                        .canBeBitten(VampirismComponentKeys.VAMPIRE_PLAYER.get(owner)),
                "the player target must be eligible before testing permissions");

        boolean previousPermissions = VampirismConfig.SERVER.usePermissions.get();
        boolean previousPvp = owner.getServer().isPvpAllowed();
        try {
            VampirismConfig.SERVER.usePermissions.set(true);
            owner.getServer().setPvpAllowed(true);
            setLookup(Map.of(FeedingPermissions.FEED, false, FeedingPermissions.FEED_PLAYER, true), null);
            dispatch(owner, target);
            helper.assertTrue(vampire(owner).getFeedingTargetId() == -1
                            && CHECKED_PERMISSIONS.equals(Set.of(FeedingPermissions.FEED)),
                    "FEED denial must short-circuit before FEED_PLAYER");

            setLookup(Map.of(FeedingPermissions.FEED, true, FeedingPermissions.FEED_PLAYER, false), null);
            dispatch(owner, target);
            helper.assertTrue(vampire(owner).getFeedingTargetId() == -1
                            && CHECKED_PERMISSIONS.equals(Set.of(FeedingPermissions.FEED, FeedingPermissions.FEED_PLAYER)),
                    "player targets additionally require FEED_PLAYER");

            setLookup(Map.of(FeedingPermissions.FEED, true, FeedingPermissions.FEED_PLAYER, true), null);
            dispatch(owner, target);
            helper.assertTrue(vampire(owner).getFeedingTargetId() == target.getId(),
                    "both grants admit the same eligible player target when vanilla PvP is enabled");

            vampire(owner).endFeeding(false);
            owner.getServer().setPvpAllowed(false);
            setLookup(Map.of(FeedingPermissions.FEED, true, FeedingPermissions.FEED_PLAYER, true), null);
            dispatch(owner, target);
            helper.assertTrue(vampire(owner).getFeedingTargetId() == -1
                            && CHECKED_PERMISSIONS.equals(Set.of(FeedingPermissions.FEED)),
                    "permission grants cannot bypass vanilla PvP=false");
        } finally {
            owner.getServer().setPvpAllowed(previousPvp);
            restore(previousPermissions);
        }
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void permissionGrantDoesNotAdmitOutOfReachTarget(GameTestHelper helper) {
        ServerPlayer owner = vampirePlayer(helper);
        Cow target = cowTarget(helper, owner);
        target.setPos(owner.getX() + 40.0D, owner.getY(), owner.getZ());
        int statBefore = owner.getStats().getValue(Stats.CUSTOM.get(ModStats.amount_bitten));
        boolean previous = VampirismConfig.SERVER.usePermissions.get();
        try {
            VampirismConfig.SERVER.usePermissions.set(true);
            setLookup(Map.of(FeedingPermissions.FEED, true), null);
            FeedingPermissionPacketHarness.dispatch(new ServerboundStartFeedingPacket(target.getId()), owner);
            helper.assertTrue(vampire(owner).getFeedingTargetId() == -1
                            && CHECKED_PERMISSIONS.isEmpty()
                            && owner.getStats().getValue(Stats.CUSTOM.get(ModStats.amount_bitten)) == statBefore,
                    "range rejection happens before permission lookup, feeding state, and request stat changes");
        } finally {
            restore(previous);
        }
        helper.succeed();
    }

    private static ServerPlayer vampirePlayer(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(FactionPlayerHandler.getOpt(player).orElseThrow()
                        .setFactionAndLevel(VReference.VAMPIRE_FACTION, 1),
                "fixture player must be a level-1 vampire");
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        player.setPos(origin.getX() + 2.5D, origin.getY() + 1.0D, origin.getZ() + 2.5D);
        return player;
    }

    private static VampirePlayer vampire(ServerPlayer player) {
        return (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(player);
    }

    private static Player eligiblePlayerTarget(GameTestHelper helper, ServerPlayer owner) {
        Player target = new EligibleTargetPlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "F51RTarget"));
        target.getAbilities().instabuild = false;
        target.setPos(owner.getX() + 1.0D, owner.getY(), owner.getZ());
        helper.assertTrue(helper.getLevel().addFreshEntity(target),
                "synthetic eligible Player target must be registered in the test level");
        return target;
    }

    private static final class EligibleTargetPlayer extends Player {
        private EligibleTargetPlayer(Level level, GameProfile profile) {
            super(level, BlockPos.ZERO, 0.0F, profile);
        }

        @Override
        public boolean isSpectator() {
            return false;
        }

        @Override
        public boolean isCreative() {
            return false;
        }
    }

    private static Cow cowTarget(GameTestHelper helper, ServerPlayer owner) {
        Cow target = EntityType.COW.create(helper.getLevel());
        helper.assertTrue(target != null, "registered Cow must be available");
        target.setNoAi(true);
        target.setPos(owner.getX() + 1.0D, owner.getY(), owner.getZ());
        helper.assertTrue(helper.getLevel().addFreshEntity(target), "Cow must be registered in the test level");
        helper.assertTrue(VampirismComponentKeys.EXTENDED_CREATURE.get(target)
                        .canBeBitten(VampirismComponentKeys.VAMPIRE_PLAYER.get(owner)),
                "the mob must be eligible before testing permission admission");
        return target;
    }

    private static void dispatch(ServerPlayer owner, Player target) {
        FeedingPermissionPacketHarness.dispatch(new ServerboundStartFeedingPacket(target.getId()), owner);
    }

    private static void setLookup(Map<String, Boolean> results, String failurePermission) {
        CHECKED_PERMISSIONS.clear();
        FeedingPermissions.setTestLookup((player, permission) -> {
            CHECKED_PERMISSIONS.add(permission);
            if (permission.equals(failurePermission)) {
                throw new IllegalStateException("synthetic permission-provider failure");
            }
            return results.get(permission);
        });
    }

    private static void restore(boolean previous) {
        VampirismConfig.SERVER.usePermissions.set(previous);
        FeedingPermissions.setTestLookup(null);
        CHECKED_PERMISSIONS.clear();
    }
}
