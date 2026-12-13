package de.teamlapen.vampirism.gametest;

import de.teamlapen.vampirism.blockentity.BloodContainerBlockEntity;
import de.teamlapen.vampirism.blockentity.BloodContainerItemModelState;
import de.teamlapen.vampirism.blocks.BloodContainerBlock;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModFluids;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Proves the selector reads actual canonical item state and leaves it untouched. */
public final class BloodContainerItemModelStateGameTest {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 180)
    public void creativeStackAndAllVariantBoundariesSelectForgeModelsWithoutMutation(GameTestHelper helper) {
        List<ItemStack> creativeEntries = new ArrayList<>();
        ModBlocks.BLOOD_CONTAINER.generateCreativeTab(null,
                (ItemStack stack, CreativeModeTab.TabVisibility visibility) -> creativeEntries.add(stack.copy()));
        helper.assertTrue(creativeEntries.size() == 2, "Blood Container creative provider should produce empty and full stacks");

        ItemStack empty = creativeEntries.get(0);
        helper.assertTrue(empty.getTag() == null && BloodContainerItemModelState.fromStack(empty) == 0,
                "actual creative empty stack must retain no tag and select the base model");
        ItemStack full = creativeEntries.get(1);
        CompoundTag fullBefore = full.getTag().copy();
        helper.assertTrue(BloodContainerBlock.getBloodFromItemStack(full) == BloodContainerBlockEntity.CAPACITY
                        && BloodContainerItemModelState.fromStack(full) == 14
                        && fullBefore.equals(full.getTag()),
                "actual creative full clean stack must select level 14 without changing NBT");

        ItemStack stack = new ItemStack(ModBlocks.BLOOD_CONTAINER);
        for (int level = 1; level <= 14; level++) {
            int amount = level * BloodContainerBlockEntity.LEVEL_AMOUNT;
            for (FluidVariant variant : new FluidVariant[]{FluidVariant.of(ModFluids.BLOOD),
                    FluidVariant.of(ModFluids.IMPURE_BLOOD)}) {
                BloodContainerBlock.writeFluidToItemStack(stack, variant, amount);
                CompoundTag before = stack.getTag().copy();
                int expected = variant.equals(FluidVariant.of(ModFluids.BLOOD)) ? level : 14 + level;
                helper.assertTrue(BloodContainerItemModelState.fromStack(stack) == expected
                                && before.equals(stack.getTag()),
                        "threshold " + amount + " variant " + variant + " must map to " + expected + " read-only");
                if (level < 14) {
                    BloodContainerBlock.writeFluidToItemStack(stack, variant, amount + 899);
                    before = stack.getTag().copy();
                    helper.assertTrue(BloodContainerItemModelState.fromStack(stack) == expected
                                    && before.equals(stack.getTag()),
                            "pre-next-level amount must retain level " + expected + " read-only");
                }
            }
        }

        ItemStack legacy = new ItemStack(ModBlocks.BLOOD_CONTAINER);
        legacy.getOrCreateTag().putInt(BloodContainerBlockEntity.TAG_BLOOD, 1);
        CompoundTag legacyBefore = legacy.getTag().copy();
        helper.assertTrue(BloodContainerItemModelState.fromStack(legacy) == 1
                        && legacyBefore.equals(legacy.getTag()),
                "legacy root blood amount should use the existing clean-fluid fallback");

        ItemStack malformed = new ItemStack(ModBlocks.BLOOD_CONTAINER);
        CompoundTag fluid = malformed.getOrCreateTag().getCompound("fluid");
        fluid.putString("FluidName", "unknown:fluid");
        fluid.putInt("Amount", 12_600);
        malformed.getTag().put("fluid", fluid);
        malformed.getTag().putInt(BloodContainerBlockEntity.TAG_BLOOD, 12_600);
        CompoundTag malformedBefore = malformed.getTag().copy();
        helper.assertTrue(BloodContainerItemModelState.fromStack(malformed) == 0
                        && malformedBefore.equals(malformed.getTag()),
                "unknown nested fluid must safely select empty even alongside a legacy amount");

        helper.assertTrue(BloodContainerItemModelState.fromStack(empty) == 0
                        && BloodContainerItemModelState.fromStack(full) == 14,
                "sequential stack reads must not leak the prior selected state");
        helper.succeed();
    }
}
