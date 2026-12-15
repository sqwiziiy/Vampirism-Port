package de.teamlapen.vampirism.gametest;

import com.mojang.authlib.GameProfile;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** Exercises the registered server interaction manager with real registered player fixtures. */
public final class DbnoInteractionGameTest {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 160)
    public void itemUseStartAndSelectedRightClickFollowForgeRules(GameTestHelper helper) {
        ServerPlayer downed = createPlayer(helper, "dbno-item-downed");
        VampirePlayer vampire = makeVampire(downed);
        downed.getFoodData().setFoodLevel(10);
        helper.assertTrue(vampire.onDeadlyHit(helper.getLevel().damageSources().magic()),
                "the server component must establish the downed fixture");

        ServerPlayer alive = createPlayer(helper, "dbno-item-alive");
        makeVampire(alive);
        alive.getFoodData().setFoodLevel(10);

        downed.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.APPLE, 3));
        downed.gameMode.useItem(downed, downed.level(), downed.getItemInHand(InteractionHand.MAIN_HAND), InteractionHand.MAIN_HAND);
        helper.assertTrue(!downed.isUsingItem() && downed.getItemInHand(InteractionHand.MAIN_HAND).getCount() == 3,
                "a downed player must not start eating and the food stack must remain unchanged");

        downed.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.POTION, 2));
        downed.gameMode.useItem(downed, downed.level(), downed.getItemInHand(InteractionHand.MAIN_HAND), InteractionHand.MAIN_HAND);
        helper.assertTrue(!downed.isUsingItem() && downed.getItemInHand(InteractionHand.MAIN_HAND).getCount() == 2,
                "a downed player must not start drinking and the potion stack must remain unchanged");

        downed.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SPLASH_POTION, 2));
        InteractionResult splashResult = downed.gameMode.useItem(
                downed, downed.level(), downed.getItemInHand(InteractionHand.MAIN_HAND), InteractionHand.MAIN_HAND);
        helper.assertTrue(splashResult == InteractionResult.SUCCESS
                        && downed.getItemInHand(InteractionHand.MAIN_HAND).getCount() == 2,
                "the Forge-listed throwable potion action must be handled without consumption");

        downed.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.CROSSBOW));
        InteractionResult crossbowResult = downed.gameMode.useItem(
                downed, downed.level(), downed.getItemInHand(InteractionHand.OFF_HAND), InteractionHand.OFF_HAND);
        helper.assertTrue(crossbowResult == InteractionResult.SUCCESS && !downed.isUsingItem()
                        && downed.getItemInHand(InteractionHand.OFF_HAND).getItem() == Items.CROSSBOW,
                "the Forge-listed crossbow action must be handled without use in the selected offhand");

        downed.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SNOWBALL, 2));
        downed.gameMode.useItem(downed, downed.level(), downed.getItemInHand(InteractionHand.MAIN_HAND), InteractionHand.MAIN_HAND);
        helper.assertTrue(downed.getItemInHand(InteractionHand.MAIN_HAND).getCount() == 1,
                "an unlisted instant throwable must remain usable; Forge does not blanket-lock right-click items");

        alive.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.APPLE, 3));
        alive.gameMode.useItem(alive, alive.level(), alive.getItemInHand(InteractionHand.MAIN_HAND), InteractionHand.MAIN_HAND);
        helper.assertTrue(alive.isUsingItem(), "an alive vampire must be able to start eating");
        alive.stopUsingItem();

        alive.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SPLASH_POTION, 2));
        InteractionResult aliveSplashResult = alive.gameMode.useItem(
                alive, alive.level(), alive.getItemInHand(InteractionHand.MAIN_HAND), InteractionHand.MAIN_HAND);
        helper.assertTrue(aliveSplashResult != InteractionResult.FAIL
                        && alive.getItemInHand(InteractionHand.MAIN_HAND).getCount() == 1,
                "an alive vampire must be able to use the same throwable potion");

        boolean priorBatSetting = VampirismConfig.BALANCE.vaBatAllowInteraction.get();
        try {
            ServerPlayer bat = createPlayer(helper, "dbno-bat-control");
            VampirePlayer batVampire = makeVampire(bat);
            batVampire.getSpecialAttributes().bat = true;
            bat.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SPLASH_POTION, 2));

            VampirismConfig.BALANCE.vaBatAllowInteraction.set(false);
            InteractionResult restrictedBatResult = bat.gameMode.useItem(
                    bat, bat.level(), bat.getItemInHand(InteractionHand.MAIN_HAND), InteractionHand.MAIN_HAND);
            helper.assertTrue(restrictedBatResult == InteractionResult.SUCCESS
                            && bat.getItemInHand(InteractionHand.MAIN_HAND).getCount() == 2,
                    "bat mode with interactions disabled must use the shared Forge restriction");

            VampirismConfig.BALANCE.vaBatAllowInteraction.set(true);
            InteractionResult allowedBatResult = bat.gameMode.useItem(
                    bat, bat.level(), bat.getItemInHand(InteractionHand.MAIN_HAND), InteractionHand.MAIN_HAND);
            helper.assertTrue(allowedBatResult != InteractionResult.FAIL
                            && bat.getItemInHand(InteractionHand.MAIN_HAND).getCount() == 1,
                    "bat mode with interactions enabled must allow the listed item action");

            ServerPlayer ordinary = createPlayer(helper, "dbno-ordinary-control");
            ordinary.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SPLASH_POTION, 2));
            VampirismConfig.BALANCE.vaBatAllowInteraction.set(false);
            InteractionResult ordinaryResult = ordinary.gameMode.useItem(
                    ordinary, ordinary.level(), ordinary.getItemInHand(InteractionHand.MAIN_HAND), InteractionHand.MAIN_HAND);
            helper.assertTrue(ordinaryResult != InteractionResult.FAIL
                            && ordinary.getItemInHand(InteractionHand.MAIN_HAND).getCount() == 1,
                    "an ordinary non-vampire player must not inherit the bat restriction");
        } finally {
            VampirismConfig.BALANCE.vaBatAllowInteraction.set(priorBatSetting);
        }
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void downedBlockUseAndBreakAreDeniedButAliveControlsWork(GameTestHelper helper) {
        ServerPlayer downed = createPlayer(helper, "dbno-block-downed");
        VampirePlayer vampire = makeVampire(downed);
        helper.assertTrue(vampire.onDeadlyHit(helper.getLevel().damageSources().magic()),
                "the server component must establish the downed fixture");
        ServerPlayer alive = createPlayer(helper, "dbno-block-alive");
        makeVampire(alive);

        BlockPos buttonLocal = new BlockPos(2, 1, 2);
        BlockPos buttonPos = helper.absolutePos(buttonLocal);
        helper.setBlock(buttonLocal.below(), Blocks.STONE.defaultBlockState());
        helper.setBlock(buttonLocal, Blocks.STONE_BUTTON.defaultBlockState());
        BlockHitResult buttonHit = new BlockHitResult(Vec3.atCenterOf(buttonPos), Direction.UP, buttonPos, false);
        downed.teleportTo(buttonPos.getX() + 0.5D, buttonPos.getY() + 0.2D, buttonPos.getZ() + 2.0D);
        InteractionResult deniedBlockUse = downed.gameMode.useItemOn(
                downed, downed.level(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, buttonHit);
        helper.assertTrue(deniedBlockUse == InteractionResult.FAIL
                        && !helper.getBlockState(buttonLocal).getValue(net.minecraft.world.level.block.ButtonBlock.POWERED),
                "server block-use handling must reject the activation without changing block state");

        alive.teleportTo(buttonPos.getX() + 0.5D, buttonPos.getY() + 0.2D, buttonPos.getZ() + 2.0D);
        InteractionResult allowedBlockUse = alive.gameMode.useItemOn(
                alive, alive.level(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, buttonHit);
        helper.assertTrue(allowedBlockUse != InteractionResult.FAIL
                        && helper.getBlockState(buttonLocal).getValue(net.minecraft.world.level.block.ButtonBlock.POWERED),
                "an alive vampire must activate the same button through the server interaction manager");

        BlockPos blockedStoneLocal = new BlockPos(5, 1, 2);
        BlockPos blockedStone = helper.absolutePos(blockedStoneLocal);
        helper.setBlock(blockedStoneLocal, Blocks.STONE.defaultBlockState());
        downed.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
        downed.teleportTo(blockedStone.getX() + 0.5D, blockedStone.getY() + 0.2D, blockedStone.getZ() + 2.0D);
        downed.gameMode.handleBlockBreakAction(blockedStone,
                ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK, Direction.UP,
                helper.getLevel().getMaxBuildHeight(), 0);
        helper.assertTrue(helper.getBlockState(blockedStoneLocal).is(Blocks.STONE),
                "the server must reject a downed player's mining start and retain the block");

        BlockPos aliveStoneLocal = new BlockPos(8, 1, 2);
        BlockPos aliveStone = helper.absolutePos(aliveStoneLocal);
        helper.setBlock(aliveStoneLocal, Blocks.STONE.defaultBlockState());
        alive.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
        alive.teleportTo(aliveStone.getX() + 0.5D, aliveStone.getY() + 0.2D, aliveStone.getZ() + 2.0D);
        alive.gameMode.handleBlockBreakAction(aliveStone,
                ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK, Direction.UP,
                helper.getLevel().getMaxBuildHeight(), 0);
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(helper.getBlockState(aliveStoneLocal).is(Blocks.STONE),
                    "survival mining must begin with non-instant progress rather than bypassing break speed");
            helper.runAfterDelay(20, () -> {
                alive.gameMode.handleBlockBreakAction(aliveStone,
                        ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK, Direction.UP,
                        helper.getLevel().getMaxBuildHeight(), 0);
                helper.assertTrue(helper.getBlockState(aliveStoneLocal).isAir()
                                && helper.getBlockState(blockedStoneLocal).is(Blocks.STONE),
                        "an alive survival player with a valid pickaxe must finish mining the same block");
                helper.succeed();
            });
        });
    }

    private static ServerPlayer createPlayer(GameTestHelper helper, String name) {
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(),
                new GameProfile(UUID.randomUUID(), name));
        helper.getLevel().getServer().getPlayerList().placeNewPlayer(new Connection(PacketFlow.SERVERBOUND), player);
        player.setGameMode(GameType.SURVIVAL);
        return player;
    }

    private static VampirePlayer makeVampire(ServerPlayer player) {
        FactionPlayerHandler faction = FactionPlayerHandler.getOpt(player).orElseThrow();
        if (!faction.setFactionAndLevel(VReference.VAMPIRE_FACTION, 1)) {
            throw new IllegalStateException("registered vampire fixture failed faction transition");
        }
        return (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(player);
    }
}
