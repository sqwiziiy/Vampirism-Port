package de.teamlapen.vampirism.gametest;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.entity.player.task.ITaskInstance;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.ModTasks;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.player.TaskManager;
import de.teamlapen.vampirism.entity.player.tasks.TaskInstance;
import de.teamlapen.vampirism.entity.vampire.VampireTaskMasterEntity;
import de.teamlapen.vampirism.entity.vampire.VampireBaronEntity;
import de.teamlapen.vampirism.inventory.TaskBoardMenu;
import de.teamlapen.vampirism.inventory.TaskMenu;
import de.teamlapen.vampirism.network.ServerboundTaskActionPacket;
import de.teamlapen.vampirism.util.VampireBookManager;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.UUID;

/** Production task-master interaction and authenticated task-action claim path fixtures. */
public final class TaskRewardGameTest {

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 420)
    public void genericVampireBookIsConsumedOnceAtRegisteredTaskClaim(GameTestHelper helper) {
        ClaimFixture fixture = openEnhancedVampireUpgradeTask(helper);
        ServerPlayer owner = fixture.owner();
        TaskManager manager = fixture.manager();
        TaskInstance active = fixture.activeTask();

        owner.getInventory().setItem(5, new ItemStack(Items.DIAMOND_BLOCK, 4));
        owner.getInventory().setItem(6, new ItemStack(ModItems.HUMAN_HEART, 20));
        owner.getInventory().setItem(7, new ItemStack(ModItems.HUMAN_HEART, 15));
        awardRealBaronKills(helper, owner, 10);
        ItemStack namedBook = VampireBookManager.getInstance().getAllBookItems().get(0).copy();
        ItemStack generic = new ItemStack(ModItems.VAMPIRE_BOOK);
        owner.getInventory().setItem(0, generic.copy());
        owner.getInventory().setItem(1, generic.copy());
        owner.getInventory().setItem(2, namedBook.copy());

        helper.assertTrue(manager.canCompleteTask(active),
                "registered vampire_minion_upgrade_enhanced must be complete with its real Baron-stat and item requirements");
        owner.getInventory().setItem(0, ItemStack.EMPTY);
        owner.getInventory().setItem(1, ItemStack.EMPTY);
        owner.getInventory().setItem(2, ItemStack.EMPTY);
        helper.assertTrue(!manager.canCompleteTask(active), "the generic Vampire Book is a required delivery item");
        ServerboundTaskActionPacket.handle(fixture.completePacket(), owner);
        helper.assertTrue(!manager.wasTaskCompleted(ModTasks.VAMPIRE_MINION_UPGRADE_ENHANCED)
                        && count(owner, ModItems.VAMPIRE_MINION_UPGRADE_ENHANCED) == 0
                        && count(owner, Items.DIAMOND_BLOCK) == 4
                        && count(owner, ModItems.HUMAN_HEART) == 35,
                "rejected claim without the required book must not consume other requirements or award the upgrade");

        owner.getInventory().setItem(0, generic.copy());
        owner.getInventory().setItem(1, generic.copy());
        owner.getInventory().setItem(2, namedBook.copy());
        helper.assertTrue(manager.canCompleteTask(active), "two generic books plus a separately tagged named book satisfy the item count");
        ServerboundTaskActionPacket.handle(fixture.completePacket(), owner);

        helper.assertTrue(manager.wasTaskCompleted(ModTasks.VAMPIRE_MINION_UPGRADE_ENHANCED)
                        && count(owner, ModItems.VAMPIRE_BOOK) == 2
                        && countMatching(owner, generic) == 1
                        && countMatching(owner, namedBook) == 1
                        && count(owner, Items.DIAMOND_BLOCK) == 1
                        && count(owner, ModItems.HUMAN_HEART) == 3
                        && count(owner, ModItems.VAMPIRE_MINION_UPGRADE_ENHANCED) == 1
                        && owner.getStats().getValue(Stats.ENTITY_KILLED.get(ModEntities.VAMPIRE_BARON)) == 10,
                "claim must debit one exact generic book, split-counted item requirements only, preserve unmatched NBT and surplus, and deliver one reward");

        ServerboundTaskActionPacket.handle(fixture.completePacket(), owner);
        helper.assertTrue(count(owner, ModItems.VAMPIRE_BOOK) == 2
                        && count(owner, ModItems.VAMPIRE_MINION_UPGRADE_ENHANCED) == 1,
                "a stale/replayed COMPLETE action must not consume another book or duplicate the reward");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 420)
    public void namedVampireBookClaimMatchesPinnedForgeTagConsumptionRule(GameTestHelper helper) {
        ClaimFixture fixture = openEnhancedVampireUpgradeTask(helper);
        ServerPlayer owner = fixture.owner();
        TaskManager manager = fixture.manager();
        TaskInstance active = fixture.activeTask();

        owner.getInventory().setItem(5, new ItemStack(Items.DIAMOND_BLOCK, 3));
        owner.getInventory().setItem(6, new ItemStack(ModItems.HUMAN_HEART, 32));
        awardRealBaronKills(helper, owner, 10);
        ItemStack namedBook = VampireBookManager.getInstance().getAllBookItems().get(0).copy();
        owner.getInventory().setItem(0, namedBook.copy());

        helper.assertTrue(manager.canCompleteTask(active),
                "Forge and Fabric count an item requirement by item ID plus potion/oil checks, so a named Vampire Book qualifies");
        ServerboundTaskActionPacket.handle(fixture.completePacket(), owner);
        helper.assertTrue(manager.wasTaskCompleted(ModTasks.VAMPIRE_MINION_UPGRADE_ENHANCED)
                        && countMatching(owner, namedBook) == 1
                        && count(owner, ModItems.VAMPIRE_MINION_UPGRADE_ENHANCED) == 1,
                "pinned Forge removal uses same-item-and-same-tags; a named book does not match the generic no-NBT requirement and remains");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 420)
    public void genericBookInCraftingGridIsConsumedWhenNamedBookSatisfiesItemCount(GameTestHelper helper) {
        ClaimFixture fixture = openEnhancedVampireUpgradeTask(helper);
        ServerPlayer owner = fixture.owner();
        TaskManager manager = fixture.manager();
        TaskInstance active = fixture.activeTask();

        owner.getInventory().setItem(5, new ItemStack(Items.DIAMOND_BLOCK, 3));
        owner.getInventory().setItem(6, new ItemStack(ModItems.HUMAN_HEART, 32));
        awardRealBaronKills(helper, owner, 10);
        ItemStack namedBook = VampireBookManager.getInstance().getAllBookItems().get(0).copy();
        owner.getInventory().setItem(0, namedBook.copy());
        owner.inventoryMenu.getCraftSlots().setItem(0, new ItemStack(ModItems.VAMPIRE_BOOK));

        helper.assertTrue(manager.canCompleteTask(active),
                "the named inventory book satisfies Forge's item-id count while the generic crafting-grid book is an exact removal match");
        ServerboundTaskActionPacket.handle(fixture.completePacket(), owner);

        helper.assertTrue(manager.wasTaskCompleted(ModTasks.VAMPIRE_MINION_UPGRADE_ENHANCED)
                        && owner.inventoryMenu.getCraftSlots().getItem(0).isEmpty()
                        && countMatching(owner, namedBook) == 1
                        && count(owner, ModItems.VAMPIRE_MINION_UPGRADE_ENHANCED) == 1,
                "the Forge inventory removal path consumes the matching generic crafting-grid book and retains the named inventory book");
        helper.succeed();
    }

    private static ClaimFixture openEnhancedVampireUpgradeTask(GameTestHelper helper) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        owner.setPos(origin.getX() + 1.5D, origin.getY() + 1.0D, origin.getZ() + 1.5D);
        helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(owner)
                        .setFactionAndLevel(VReference.VAMPIRE_FACTION, VReference.VAMPIRE_FACTION.getHighestReachableLevel()),
                "fixture owner must enter the Vampire faction using the production faction handler");
        helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(owner).setLordLevel(3),
                "fixture owner must meet the registered task's Lord 3 unlocker");
        owner.getAbilities().instabuild = false;

        TaskManager manager = (TaskManager) VampirismComponentKeys.VAMPIRE_PLAYER.get(owner).getTaskManager();
        VampireTaskMasterEntity board = ModEntities.TASK_MASTER_VAMPIRE.create(helper.getLevel());
        helper.assertTrue(board != null, "registered Vampire TaskMaster must be available");
        board.setNoAi(true);
        board.setPos(origin.getX() + 2.5D, origin.getY() + 1.0D, origin.getZ() + 1.5D);

        int oldOfferLimit = VampirismConfig.BALANCE.taskMasterMaxTaskAmount.get();
        TaskInstance offered = null;
        UUID boardId = board.getUUID();
        try {
            int allTasksWithMargin = Math.max(1000, helper.getLevel().registryAccess()
                    .registryOrThrow(de.teamlapen.vampirism.api.VampirismRegistries.TASK_ID).size() * 4 + 10);
            VampirismConfig.BALANCE.taskMasterMaxTaskAmount.set(allTasksWithMargin);
            for (int attempt = 0; attempt < 16 && offered == null; attempt++) {
                boardId = board.getUUID();
                manager.getVisibleTaskCount(boardId);
                offered = findTask(manager, ModTasks.VAMPIRE_MINION_UPGRADE_ENHANCED, boardId);
                if (offered == null) {
                    board.setUUID(UUID.randomUUID());
                }
            }
        } finally {
            VampirismConfig.BALANCE.taskMasterMaxTaskAmount.set(oldOfferLimit);
        }
        helper.assertTrue(offered != null, "registered Lord 3 Vampire upgrade task must be offered by the production TaskManager");
        helper.assertTrue(board.getUUID().equals(boardId), "TaskMaster UUID must match the production offer's board key");
        helper.assertTrue(helper.getLevel().addFreshEntity(board), "real registered Vampire TaskMaster must enter the server fixture");
        helper.assertTrue(owner.interactOn(board, InteractionHand.MAIN_HAND).consumesAction()
                        && owner.containerMenu instanceof TaskBoardMenu,
                "the owner must open the real TaskMaster TaskBoardMenu through entity interaction");
        TaskBoardMenu menu = (TaskBoardMenu) owner.containerMenu;
        helper.assertTrue(menu.isValidServerBoard(owner, boardId), "the action handler must see the authenticated live board");

        manager.acceptTask(offered.getTaskBoard(), offered.getId());
        TaskInstance active = findTask(manager, boardId, offered.getId());
        helper.assertTrue(active != null && active.isAccepted(),
                "the registered offer must be accepted through the production TaskManager API"
                        + " [unlocked=" + manager.isTaskUnlocked(ModTasks.VAMPIRE_MINION_UPGRADE_ENHANCED)
                        + ", boardMatches=" + offered.getTaskBoard().equals(boardId)
                        + ", offeredAcceptedBefore=" + offered.isAccepted()
                        + ", acceptedCount=" + manager.getAcceptedTaskCount()
                        + ", wrappers=" + manager.getActiveTaskCount()
                        + ", activeFound=" + (active != null)
                        + ", activeAccepted=" + (active != null && active.isAccepted())
                        + ", serialized=" + describeTasks(manager) + "]");
        return new ClaimFixture(owner, manager, active,
                new ServerboundTaskActionPacket(active.getId(), active.getTaskBoard(), TaskMenu.TaskAction.COMPLETE));
    }

    private static void awardRealBaronKills(GameTestHelper helper, ServerPlayer owner, int amount) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        for (int i = 0; i < amount; i++) {
            VampireBaronEntity baron = ModEntities.VAMPIRE_BARON.create(helper.getLevel());
            helper.assertTrue(baron != null, "registered Vampire Baron target must be created");
            baron.setNoAi(true);
            baron.setPos(origin.getX() + 4.5D + (i % 3), origin.getY() + 1.0D, origin.getZ() + 2.5D + (i / 3));
            helper.assertTrue(helper.getLevel().addFreshEntity(baron), "Baron must enter the disposable test world");
            baron.setHealth(1.0F);
            helper.assertTrue(baron.hurt(owner.damageSources().playerAttack(owner), 100.0F) && baron.isDeadOrDying(),
                    "Lord-task fixture prerequisites must use actual registered Baron death callbacks");
        }
    }

    private static TaskInstance findTask(TaskManager manager,
                                         net.minecraft.resources.ResourceKey<de.teamlapen.vampirism.api.entity.player.task.Task> taskKey,
                                         UUID expectedBoardId) {
        CompoundTag saved = new CompoundTag();
        manager.writeNBT(saved);
        ListTag wrappers = saved.getList("taskWrapper", Tag.TAG_COMPOUND);
        for (int i = 0; i < wrappers.size(); i++) {
            TaskManager.TaskWrapper wrapper = TaskManager.TaskWrapper.CODEC
                    .parse(NbtOps.INSTANCE, wrappers.getCompound(i)).result().orElse(null);
            if (wrapper == null) continue;
            if (!wrapper.getId().equals(expectedBoardId)) continue;
            for (ITaskInstance instance : wrapper.getTaskInstances()) {
                if (instance.getTask().equals(taskKey) && instance instanceof TaskInstance concrete) {
                    return concrete;
                }
            }
        }
        return null;
    }

    private static TaskInstance findTask(TaskManager manager, UUID expectedBoardId, UUID expectedInstanceId) {
        CompoundTag saved = new CompoundTag();
        manager.writeNBT(saved);
        ListTag wrappers = saved.getList("taskWrapper", Tag.TAG_COMPOUND);
        for (int i = 0; i < wrappers.size(); i++) {
            TaskManager.TaskWrapper wrapper = TaskManager.TaskWrapper.CODEC
                    .parse(NbtOps.INSTANCE, wrappers.getCompound(i)).result().orElse(null);
            if (wrapper == null || !wrapper.getId().equals(expectedBoardId)) continue;
            for (ITaskInstance instance : wrapper.getTaskInstances()) {
                if (instance.getId().equals(expectedInstanceId) && instance instanceof TaskInstance concrete) {
                    return concrete;
                }
            }
        }
        return null;
    }

    private static int count(ServerPlayer player, Item item) {
        int amount = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(item)) amount += stack.getCount();
        }
        return amount;
    }

    private static int countMatching(ServerPlayer player, ItemStack template) {
        int amount = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (ItemStack.isSameItemSameTags(stack, template)) amount += stack.getCount();
        }
        return amount;
    }

    private static String describeTasks(TaskManager manager) {
        CompoundTag saved = new CompoundTag();
        manager.writeNBT(saved);
        ListTag wrappers = saved.getList("taskWrapper", Tag.TAG_COMPOUND);
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < wrappers.size(); i++) {
            TaskManager.TaskWrapper wrapper = TaskManager.TaskWrapper.CODEC
                    .parse(NbtOps.INSTANCE, wrappers.getCompound(i)).result().orElse(null);
            if (wrapper == null) continue;
            for (ITaskInstance task : wrapper.getTaskInstances()) {
                result.append("{wrapper=").append(wrapper.getId())
                        .append(", board=").append(task.getTaskBoard())
                        .append(", instance=").append(task.getId())
                        .append(", key=").append(task.getTask().location())
                        .append(", accepted=").append(task.isAccepted()).append('}');
            }
        }
        return result.toString();
    }

    private record ClaimFixture(ServerPlayer owner, TaskManager manager, TaskInstance activeTask,
                                ServerboundTaskActionPacket completePacket) {
    }
}
