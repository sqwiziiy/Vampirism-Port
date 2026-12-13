package de.teamlapen.vampirism.items;

import de.teamlapen.vampirism.api.entity.vampire.IVampire;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.entity.vampire.DrinkBloodContext;
import de.teamlapen.vampirism.util.Helper;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

/**
 * A food item with separate stats for vampires and humans.
 *
 * <p>Phase 11B: Ported from Forge VampirismItemBloodFoodItem.
 * For vampires: restores blood via {@link VampirePlayer#drinkBlood}.
 * For non-vampires: vanilla food effect plus Confusion for 20 seconds.
 */
public class VampirismItemBloodFoodItem extends Item {

    private final FoodProperties vampireFood;

    /**
     * @param vampireFood nutrition/saturation values for vampires (blood drain)
     * @param humanFood   nutrition/saturation for non-vampires (vanilla food)
     */
    public VampirismItemBloodFoodItem(FoodProperties vampireFood, @NotNull FoodProperties humanFood) {
        super(new Properties().food(humanFood));
        this.vampireFood = vampireFood;
    }

    @NotNull
    @Override
    public ItemStack finishUsingItem(@NotNull ItemStack stack, @NotNull Level worldIn, @NotNull LivingEntity entityLiving) {
        if (entityLiving instanceof Player player) {
            // Restore blood for vampire players (does not shrink stack yet)
            VampirePlayer.getOpt(player).ifPresent(v ->
                    v.drinkBlood(vampireFood.getNutrition(), vampireFood.getSaturationModifier(), new DrinkBloodContext(stack)));
        }
        if (entityLiving instanceof IVampire vampire) {
            // Generic vampire entity (not player)
            vampire.drinkBlood(vampireFood.getNutrition(), vampireFood.getSaturationModifier(), new DrinkBloodContext(stack));
            stack.shrink(1);
        } else {
            // Non-vampire: vanilla eat (shrinks stack, applies human food stats)
            entityLiving.eat(worldIn, stack);
        }
        worldIn.playSound(null,
                entityLiving.getX(), entityLiving.getY(), entityLiving.getZ(),
                SoundEvents.PLAYER_BURP, SoundSource.PLAYERS,
                0.5F, worldIn.random.nextFloat() * 0.1F + 0.9F);
        if (!Helper.isVampire(entityLiving)) {
            entityLiving.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 20 * 20));
        }
        return stack;
    }
}
