package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.core.ModOils;
import de.teamlapen.vampirism.util.Helper;
import de.teamlapen.vampirism.util.OilUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.SimpleContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.Optional;
import java.util.function.Consumer;

@Mixin(LootTable.class)
public abstract class SmeltingOilLootMixin {

    @ModifyVariable(
            method = "getRandomItems(Lnet/minecraft/world/level/storage/loot/LootContext;Ljava/util/function/Consumer;)V",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private Consumer<ItemStack> vampirism$smeltLootWithContext(Consumer<ItemStack> output, LootContext context) {
        return vampirism$smeltingConsumer(
                output,
                context.getParamOrNull(LootContextParams.THIS_ENTITY),
                context.getParamOrNull(LootContextParams.TOOL),
                context.getLevel()
        );
    }

    @ModifyVariable(
            method = "getRandomItems(Lnet/minecraft/world/level/storage/loot/LootParams;JLjava/util/function/Consumer;)V",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private Consumer<ItemStack> vampirism$smeltLootWithSeed(Consumer<ItemStack> output, LootParams params, long seed) {
        return vampirism$smeltingConsumer(
                output,
                params.getParamOrNull(LootContextParams.THIS_ENTITY),
                params.getParamOrNull(LootContextParams.TOOL),
                params.getLevel()
        );
    }

    @ModifyVariable(
            method = "getRandomItems(Lnet/minecraft/world/level/storage/loot/LootParams;Ljava/util/function/Consumer;)V",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private Consumer<ItemStack> vampirism$smeltLootWithParams(Consumer<ItemStack> output, LootParams params) {
        return vampirism$smeltingConsumer(
                output,
                params.getParamOrNull(LootContextParams.THIS_ENTITY),
                params.getParamOrNull(LootContextParams.TOOL),
                params.getLevel()
        );
    }

    @Unique
    private Consumer<ItemStack> vampirism$smeltingConsumer(
            Consumer<ItemStack> output,
            Entity thisEntity,
            ItemStack tool,
            ServerLevel level
    ) {
        if (level.isClientSide
                || !(thisEntity instanceof Player player)
                || !Helper.isHunter(player)
                || tool == null
                || OilUtils.getAppliedOil(tool).filter(oil -> oil == ModOils.SMELT.get()).isEmpty()) {
            return output;
        }

        boolean[] reducedOil = {false};
        return drop -> {
            Optional<ItemStack> smelted = level.getRecipeManager()
                    .getRecipeFor(RecipeType.SMELTING, new SimpleContainer(drop), level)
                    .map(recipe -> recipe.getResultItem(level.registryAccess()))
                    .filter(result -> !result.isEmpty());

            if (smelted.isEmpty()) {
                output.accept(drop);
                return;
            }

            if (!reducedOil[0]) {
                OilUtils.reduceAppliedOilDuration(player.getMainHandItem());
                reducedOil[0] = true;
            }
            output.accept(smelted.get());
        };
    }
}
