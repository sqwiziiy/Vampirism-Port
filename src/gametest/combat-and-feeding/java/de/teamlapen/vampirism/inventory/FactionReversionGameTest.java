package de.teamlapen.vampirism.inventory;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.blocks.MedChairBlock;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.util.FactionReversionPolicy;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class FactionReversionGameTest {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 80)
    public void chairDefersSanguinareConsumptionUntilConfirmation(GameTestHelper helper) {
        BlockPos bottom = placeChair(helper);
        ServerPlayer player = player(helper, VReference.HUNTER_FACTION);
        player.setPos(bottom.getX() + 0.5D, bottom.getY() + 1.0D, bottom.getZ() + 0.5D);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.INJECTION_SANGUINARE, 2));
        ((MedChairBlock) ModBlocks.MED_CHAIR).use(helper.getLevel().getBlockState(bottom), helper.getLevel(), bottom,
                player, InteractionHand.MAIN_HAND, hit(bottom));
        helper.assertTrue(player.getMainHandItem().is(ModItems.INJECTION_SANGUINARE)
                        && player.getMainHandItem().getCount() == 2,
                "the production chair interaction must defer cost until a validated confirmation");
        helper.assertTrue(FactionPlayerHandler.getOpt(player).orElseThrow().getCurrentFaction() == VReference.HUNTER_FACTION,
                "opening the chair confirmation must not change faction state");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 80)
    public void safeRitualTransitionClearsFactionWithoutDeath(GameTestHelper helper) {
        ServerPlayer player = player(helper, VReference.VAMPIRE_FACTION);
        boolean previous = VampirismConfig.SERVER.allowFactionResetWithoutDeath.get();
        try {
            VampirismConfig.SERVER.allowFactionResetWithoutDeath.set(true);
            boolean shouldDie = FactionReversionPolicy.shouldDie(helper.getLevel().getLevelData().isHardcore(),
                    VampirismConfig.SERVER.allowFactionResetWithoutDeath.get());
            boolean[] callback = {false};
            helper.assertTrue(!shouldDie, "the server setting produces a safe ritual decision");
            helper.assertTrue(FactionPlayerHandler.getOpt(player).orElseThrow()
                            .leaveFactionFromRitual(shouldDie, () -> callback[0] = true),
                    "the production faction lifecycle accepts reversion");
            helper.assertTrue(callback[0], "post-transition ritual effects run only after successful faction reset");
            helper.assertTrue(FactionPlayerHandler.getOpt(player).orElseThrow().getCurrentFaction() == null && player.isAlive(),
                    "safe ritual clears faction progression without death");
        } finally {
            VampirismConfig.SERVER.allowFactionResetWithoutDeath.set(previous);
        }
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 80)
    public void lethalVampireRitualBypassesTotemAndKeepsDistinctSource(GameTestHelper helper) {
        boolean oldKeepInventory = helper.getLevel().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY);
        helper.getLevel().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY)
                .set(true, helper.getLevel().getServer());
        try {
            ServerPlayer player = player(helper, VReference.VAMPIRE_FACTION);
            player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
            boolean completed = FactionPlayerHandler.getOpt(player).orElseThrow().leaveFactionFromRitual(true, () -> { });
            DamageSource source = player.getLastDamageSource();
            helper.assertTrue(completed && !player.isAlive(), "the lethal vampire ritual kills rather than triggering totem rescue");
            helper.assertTrue(player.getMainHandItem().is(Items.TOTEM_OF_UNDYING),
                    "keepInventory control proves ritual damage did not consume the totem");
            helper.assertTrue(source != null && source.getMsgId().equals("faction_reversion_vampire"),
                    "death source preserves the pre-transition Vampire identity");
        } finally {
            helper.getLevel().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY)
                    .set(oldKeepInventory, helper.getLevel().getServer());
        }
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 80)
    public void lethalHunterRitualBypassesTotemAndKeepsDistinctSource(GameTestHelper helper) {
        boolean oldKeepInventory = helper.getLevel().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY);
        helper.getLevel().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY)
                .set(true, helper.getLevel().getServer());
        try {
            ServerPlayer player = player(helper, VReference.HUNTER_FACTION);
            player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
            boolean completed = FactionPlayerHandler.getOpt(player).orElseThrow().leaveFactionFromRitual(true, () -> { });
            DamageSource source = player.getLastDamageSource();
            helper.assertTrue(completed && !player.isAlive(), "the lethal Hunter ritual kills rather than triggering totem rescue");
            helper.assertTrue(player.getOffhandItem().is(Items.TOTEM_OF_UNDYING),
                    "keepInventory control proves Hunter ritual damage did not consume the totem");
            helper.assertTrue(source != null && source.getMsgId().equals("faction_reversion_hunter"),
                    "death source preserves the pre-transition Hunter identity");
        } finally {
            helper.getLevel().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY)
                    .set(oldKeepInventory, helper.getLevel().getServer());
        }
        helper.succeed();
    }

    private static ServerPlayer player(GameTestHelper helper,
                                       de.teamlapen.vampirism.api.entity.factions.IPlayableFaction<?> faction) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.setInvulnerable(false);
        helper.assertTrue(FactionPlayerHandler.getOpt(player).orElseThrow().setFactionAndLevel(faction, 2),
                "fixture joins the requested faction through the production handler");
        return player;
    }

    private static BlockPos placeChair(GameTestHelper helper) {
        BlockPos bottom = helper.absolutePos(BlockPos.ZERO);
        BlockState state = ModBlocks.MED_CHAIR.defaultBlockState()
                .setValue(MedChairBlock.FACING, Direction.NORTH)
                .setValue(MedChairBlock.PART, MedChairBlock.Part.BOTTOM);
        helper.setBlock(bottom, state);
        helper.setBlock(bottom.relative(Direction.SOUTH), state.setValue(MedChairBlock.PART, MedChairBlock.Part.TOP));
        return bottom;
    }

    private static BlockHitResult hit(BlockPos pos) {
        return new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
    }
}
