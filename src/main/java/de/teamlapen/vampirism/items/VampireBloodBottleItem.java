package de.teamlapen.vampirism.items;

import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.player.vampire.IBloodStats;
import de.teamlapen.vampirism.entity.vampire.DrinkBloodContext;
import de.teamlapen.vampirism.util.Helper;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

/**
 * Vampire blood bottle — drinkable item that drops from BasicVampireEntity.
 *
 * <p>Vampires: restores 4 blood at medium saturation via {@code IVampire.drinkBlood()}.
 * <p>Non-vampires: applies 20 s Nausea.
 *
 * <p>Ported in Phase 10O. Forge source was a stub; drinking logic adapted from
 * {@code VampirismItemBloodFoodItem} and fits the existing Fabric blood API.
 */
public class VampireBloodBottleItem extends Item {

    /** Blood restored when a vampire drinks this bottle. */
    private static final int BLOOD_AMOUNT = 4;

    public VampireBloodBottleItem() {
        super(new Properties());
    }

    // ─── Use animation ────────────────────────────────────────────────────────

    @Override
    public @NotNull UseAnim getUseAnimation(@NotNull ItemStack stack) {
        return UseAnim.DRINK;
    }

    @Override
    public int getUseDuration(@NotNull ItemStack stack) {
        return 32;
    }

    // ─── Initiate use ────────────────────────────────────────────────────────

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player, @NotNull InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    // ─── Finish use ───────────────────────────────────────────────────────────

    @Override
    public @NotNull ItemStack finishUsingItem(@NotNull ItemStack stack, @NotNull Level level, @NotNull LivingEntity entity) {
        if (!level.isClientSide()) {
            // Restore blood for vampire players
            if (entity instanceof Player player) {
                VampirismAPI.getVampirePlayer(player).ifPresent(v ->
                        v.drinkBlood(BLOOD_AMOUNT, IBloodStats.MEDIUM_SATURATION, new DrinkBloodContext(stack)));
            }

            // Nausea for non-vampires
            if (!Helper.isVampire(entity)) {
                entity.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 20 * 20));
            }

            // Burp sound
            level.playSound(null,
                    entity.getX(), entity.getY(), entity.getZ(),
                    SoundEvents.PLAYER_BURP, SoundSource.PLAYERS,
                    0.5F, level.random.nextFloat() * 0.1F + 0.9F);
        }

        stack.shrink(1);
        return stack;
    }
}
