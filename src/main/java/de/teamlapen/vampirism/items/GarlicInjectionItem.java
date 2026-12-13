package de.teamlapen.vampirism.items;

import de.teamlapen.vampirism.core.ModEffects;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

public class GarlicInjectionItem extends Item {

    public GarlicInjectionItem(@NotNull Properties properties) {
        super(properties);
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player,
                                                           @NotNull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.hasEffect(ModEffects.SANGUINARE.get())) {
            return InteractionResultHolder.pass(stack);
        }
        if (!level.isClientSide) {
            player.removeEffect(ModEffects.SANGUINARE.get());
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
