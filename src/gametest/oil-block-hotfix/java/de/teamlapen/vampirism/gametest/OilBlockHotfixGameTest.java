package de.teamlapen.vampirism.gametest;

import de.teamlapen.vampirism.api.items.IOilItem;
import de.teamlapen.vampirism.api.items.oil.IApplicableOil;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.ModOils;
import de.teamlapen.vampirism.items.oil.EvasionOil;
import de.teamlapen.vampirism.recipes.ApplicableOilRecipe;
import de.teamlapen.vampirism.util.OilUtils;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameType;

import java.util.ArrayList;
import java.util.List;

/** Production-path regression coverage for evasion oil and registered slab loot. */
public final class OilBlockHotfixGameTest {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void registeredEvasionOilAvoidsOnePhysicalHitAndConsumesOneUse(GameTestHelper helper) {
        ServerPlayer crafter = helper.makeMockServerPlayerInLevel();
        Zombie victim = makeZombie(helper, 0.5D);
        Zombie attacker = makeZombie(helper, 2.5D);
        ItemStack coatedArmor = craftEvasionOilArmor(helper, crafter);
        victim.setItemSlot(EquipmentSlot.CHEST, coatedArmor);
        victim.setHealth(victim.getMaxHealth());
        victim.invulnerableTime = 0;

        float chanceRoll = peekLevelRandom(helper, 5120L);
        float healthBefore = victim.getHealth();
        boolean accepted = victim.hurt(helper.getLevel().damageSources().mobAttack(attacker), 8.0F);
        int remainingUses = ModOils.EVASION.get().getDuration(victim.getItemBySlot(EquipmentSlot.CHEST));
        System.out.println("[OIL-BLOCK-O01] attack=mob_attack tagged="
                + helper.getLevel().damageSources().mobAttack(attacker).is(de.teamlapen.vampirism.core.ModTags.DamageTypes.ENTITY_PHYSICAL)
                + " roll=" + chanceRoll + " health=" + healthBefore + "->" + victim.getHealth()
                + " oilUses=60->" + remainingUses + " accepted=" + accepted);

        helper.assertTrue(chanceRoll < 0.01F,
                "the deterministic registered-world roll must land inside Forge's 1% evasion threshold");
        helper.assertTrue(accepted && victim.getHealth() == healthBefore && remainingUses == 59,
                "a successful physical evasion must suppress only health damage and consume exactly one oil use; hp="
                        + healthBefore + "->" + victim.getHealth() + ", uses=" + remainingUses);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void evasionChecksArmorSlotsAndStopsAfterTheFirstSuccessfulAvoidance(GameTestHelper helper) {
        ServerPlayer crafter = helper.makeMockServerPlayerInLevel();
        Zombie victim = makeZombie(helper, 0.5D);
        Zombie attacker = makeZombie(helper, 2.5D);
        ItemStack sourceArmor = craftEvasionOilArmor(helper, crafter);
        for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
            victim.setItemSlot(slot, sourceArmor.copy());
        }
        victim.setHealth(victim.getMaxHealth());
        victim.invulnerableTime = 0;
        float healthBefore = victim.getHealth();
        helper.getLevel().getRandom().setSeed(2L);
        boolean accepted = victim.hurt(helper.getLevel().damageSources().mobAttack(attacker), 8.0F);
        int totalUses = 0;
        List<String> slotUses = new ArrayList<>();
        for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
            int uses = ModOils.EVASION.get().getDuration(victim.getItemBySlot(slot));
            totalUses += uses;
            slotUses.add(slot.name() + "=" + uses);
        }
        System.out.println("[OIL-BLOCK-O02] rolls=0.7311,0.2934,0.9014,0.0042 health="
                + healthBefore + "->" + victim.getHealth() + " slotUses=" + slotUses + " accepted=" + accepted);
        helper.assertTrue(accepted && victim.getHealth() == healthBefore && totalUses == 239,
                "Forge scans equipped armor in order and consumes one use only on the first successful evasion; uses="
                        + slotUses + ", hp=" + healthBefore + "->" + victim.getHealth());
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void evasionMissNonphysicalDamageAndPlainArmorControls(GameTestHelper helper) {
        ServerPlayer crafter = helper.makeMockServerPlayerInLevel();
        Zombie victim = makeZombie(helper, 0.5D);
        Zombie attacker = makeZombie(helper, 2.5D);
        victim.setItemSlot(EquipmentSlot.CHEST, craftEvasionOilArmor(helper, crafter));
        victim.setHealth(victim.getMaxHealth());
        victim.invulnerableTime = 0;

        helper.getLevel().getRandom().setSeed(0L);
        float beforePhysical = victim.getHealth();
        victim.hurt(helper.getLevel().damageSources().mobAttack(attacker), 8.0F);
        float afterPhysical = victim.getHealth();
        int usesAfterMiss = ModOils.EVASION.get().getDuration(victim.getItemBySlot(EquipmentSlot.CHEST));

        victim.invulnerableTime = 0;
        float beforeMagic = victim.getHealth();
        DamageSource magic = helper.getLevel().damageSources().magic();
        helper.getLevel().getRandom().setSeed(5120L);
        victim.hurt(magic, 4.0F);
        float afterMagic = victim.getHealth();
        int usesAfterMagic = ModOils.EVASION.get().getDuration(victim.getItemBySlot(EquipmentSlot.CHEST));

        Zombie plainVictim = makeZombie(helper, 4.5D);
        Zombie plainAttacker = makeZombie(helper, 4.5D);
        plainVictim.setHealth(plainVictim.getMaxHealth());
        plainVictim.invulnerableTime = 0;
        float plainBefore = plainVictim.getHealth();
        plainVictim.hurt(helper.getLevel().damageSources().mobAttack(plainAttacker), 8.0F);
        float plainAfter = plainVictim.getHealth();

        System.out.println("[OIL-BLOCK-O03] physicalMiss=" + beforePhysical + "->" + afterPhysical
                + " uses=" + usesAfterMiss + "; magic=" + beforeMagic + "->" + afterMagic
                + " uses=" + usesAfterMagic + "; plainPhysical=" + plainBefore + "->" + plainAfter);
        helper.assertTrue(afterPhysical < beforePhysical && usesAfterMiss == 60,
                "a failed 1% roll must apply ordinary damage and preserve oil duration");
        helper.assertTrue(afterMagic < beforeMagic && usesAfterMagic == 60,
                "non-physical magic damage must bypass evasion even when the seeded roll is successful");
        helper.assertTrue(plainAfter < plainBefore,
                "an uncoated victim remains a positive control for ordinary physical damage");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void registeredSlabLootMatchesSingleAndDoubleStateCounts(GameTestHelper helper) {
        var level = helper.getLevel();
        ServerPlayer breaker = helper.makeMockServerPlayerInLevel();
        ItemStack tool = new ItemStack(Items.DIAMOND_PICKAXE);
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        List<String> results = new ArrayList<>();
        boolean passed = true;

        for (Block block : registeredSlabs()) {
            SlabBlock slab = (SlabBlock) block;
            for (SlabType type : List.of(SlabType.BOTTOM, SlabType.TOP, SlabType.DOUBLE)) {
                var state = slab.defaultBlockState().setValue(SlabBlock.TYPE, type);
                level.setBlock(pos, state, Block.UPDATE_ALL);
                List<ItemStack> drops = Block.getDrops(state, level, pos, level.getBlockEntity(pos), breaker, tool);
                int count = drops.stream().filter(stack -> stack.is(block.asItem())).mapToInt(ItemStack::getCount).sum();
                int expected = type == SlabType.DOUBLE ? 2 : 1;
                String row = BuiltInRegistries.BLOCK.getKey(block) + " " + type + " expected=" + expected + " actual=" + count;
                results.add(row);
                passed &= count == expected;
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }

        var vanillaDouble = Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE);
        level.setBlock(pos, vanillaDouble, Block.UPDATE_ALL);
        List<ItemStack> vanillaDrops = Block.getDrops(vanillaDouble, level, pos, level.getBlockEntity(pos), breaker, tool);
        int vanillaCount = vanillaDrops.stream().filter(stack -> stack.is(Items.OAK_SLAB)).mapToInt(ItemStack::getCount).sum();
        results.add("minecraft:oak_slab DOUBLE expected=2 actual=" + vanillaCount);
        passed &= vanillaCount == 2;
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);

        System.out.println("[BLOCK-HOTFIX-B02] " + String.join("; ", results));
        helper.assertTrue(passed,
                "every registered Vampirism slab must use vanilla state-aware loot: single=1, double=2; " + results);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void placedBrickDoubleSlabBreaksIntoTwoItems(GameTestHelper helper) {
        var level = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.getAbilities().instabuild = false;
        BlockPos supportPos = helper.absolutePos(new BlockPos(2, 1, 2));
        BlockPos slabPos = supportPos.above();
        level.setBlock(supportPos, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        ItemStack slabs = new ItemStack(ModBlocks.DARK_STONE_BRICK_SLAB.asItem(), 2);
        player.getInventory().setItem(0, slabs);

        BlockHitResult firstHit = new BlockHitResult(Vec3.atCenterOf(supportPos), Direction.UP, supportPos, false);
        BlockPlaceContext firstContext = new BlockPlaceContext(player, InteractionHand.MAIN_HAND, slabs, firstHit);
        ((BlockItem) slabs.getItem()).useOn(firstContext);
        BlockHitResult secondHit = new BlockHitResult(
                new Vec3(slabPos.getX() + 0.5D, slabPos.getY() + 0.75D, slabPos.getZ() + 0.5D),
                Direction.UP, slabPos, false);
        BlockPlaceContext secondContext = new BlockPlaceContext(player, InteractionHand.MAIN_HAND, slabs, secondHit);
        ((BlockItem) slabs.getItem()).useOn(secondContext);

        var placedState = level.getBlockState(slabPos);
        boolean becameDouble = placedState.is(ModBlocks.DARK_STONE_BRICK_SLAB)
                && placedState.getValue(SlabBlock.TYPE) == SlabType.DOUBLE;
        int inventoryBeforeBreak = player.getInventory().getItem(0).getCount();
        player.getInventory().setItem(0, new ItemStack(Items.DIAMOND_PICKAXE));
        player.gameMode.destroyBlock(slabPos);
        helper.runAfterDelay(1, () -> {
            int dropped = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                            new net.minecraft.world.phys.AABB(slabPos).inflate(2.0D)).stream()
                    .filter(item -> item.getItem().is(ModBlocks.DARK_STONE_BRICK_SLAB.asItem()))
                    .mapToInt(item -> item.getItem().getCount()).sum();
            System.out.println("[BLOCK-HOTFIX-B03] state=" + placedState + " double=" + becameDouble
                    + " inventoryBeforeBreak=" + inventoryBeforeBreak + " dropped=" + dropped
                    + " remainingStack=" + player.getInventory().getItem(0).getCount());
            helper.assertTrue(becameDouble && dropped == 2,
                    "two real BlockItem uses must create a double brick slab and survival break must drop two; state="
                            + placedState + ", dropped=" + dropped);
            helper.succeed();
        });
    }

    private static ItemStack craftEvasionOilArmor(GameTestHelper helper, ServerPlayer player) {
        ItemStack bottle = ((IOilItem) ModItems.OIL_BOTTLE).withOil(ModOils.EVASION.get());
        ItemStack baseArmor = new ItemStack(Items.DIAMOND_CHESTPLATE);
        var menu = new CraftingMenu(0, player.getInventory());
        CraftingContainer grid = new TransientCraftingContainer(menu, 3, 3);
        grid.setItem(0, bottle);
        grid.setItem(1, baseArmor);
        CraftingRecipe recipe = helper.getLevel().getServer().getRecipeManager()
                .getRecipeFor(RecipeType.CRAFTING, grid, helper.getLevel()).orElse(null);
        helper.assertTrue(recipe instanceof ApplicableOilRecipe && recipe.matches(grid, helper.getLevel()),
                "the registered Applicable Oil recipe must match the registered Evasion Oil bottle and armor");
        ItemStack result = recipe.assemble(grid, helper.getLevel().registryAccess());
        IApplicableOil appliedOil = OilUtils.getAppliedOil(result).orElse(null);
        helper.assertTrue(appliedOil == ModOils.EVASION.get() && appliedOil.getDuration(result) == 60,
                "crafting must produce armor carrying 60 registered Evasion Oil uses; result=" + result);
        return result;
    }

    private static List<Block> registeredSlabs() {
        return List.of(
                ModBlocks.DARK_SPRUCE_SLAB,
                ModBlocks.CURSED_SPRUCE_SLAB,
                ModBlocks.DARK_STONE_SLAB,
                ModBlocks.DARK_STONE_BRICK_SLAB,
                ModBlocks.COBBLED_DARK_STONE_SLAB,
                ModBlocks.POLISHED_DARK_STONE_SLAB,
                ModBlocks.DARK_STONE_TILES_SLAB,
                ModBlocks.PURPLE_STONE_BRICK_SLAB,
                ModBlocks.PURPLE_STONE_TILES_SLAB
        );
    }

    private static Zombie makeZombie(GameTestHelper helper, double xOffset) {
        Zombie zombie = EntityType.ZOMBIE.create(helper.getLevel());
        if (zombie == null) {
            throw new IllegalStateException("registered Zombie entity could not be created");
        }
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        zombie.setPos(origin.getX() + xOffset, origin.getY() + 1.0D, origin.getZ() + 0.5D);
        zombie.setNoAi(true);
        helper.getLevel().addFreshEntity(zombie);
        return zombie;
    }

    private static float peekLevelRandom(GameTestHelper helper, long seed) {
        helper.getLevel().getRandom().setSeed(seed);
        float next = helper.getLevel().getRandom().nextFloat();
        helper.getLevel().getRandom().setSeed(seed);
        return next;
    }
}
