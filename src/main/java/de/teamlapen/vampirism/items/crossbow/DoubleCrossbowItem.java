package de.teamlapen.vampirism.items.crossbow;

import de.teamlapen.vampirism.api.entity.player.hunter.IHunterPlayer;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.entity.player.hunter.skills.HunterSkills;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Functional two-shot hunter crossbow matching Forge's {@code DoubleCrossbowItem}. */
public final class DoubleCrossbowItem extends BasicCrossbowItem {
    public DoubleCrossbowItem(@NotNull Item.Properties properties, float arrowVelocity, int chargeTime,
                              @NotNull net.minecraft.world.item.Tier itemTier) {
        super(properties, arrowVelocity, chargeTime, itemTier);
    }

    @Override
    public @Nullable ISkill<IHunterPlayer> getRequiredSkill(@NotNull ItemStack stack) {
        return HunterSkills.DOUBLE_CROSSBOW;
    }

    @Override
    protected int getProjectilesPerShot() {
        return 2;
    }

    @Override
    public void releaseUsing(@NotNull ItemStack stack, @NotNull Level level, @NotNull LivingEntity entity,
                             int timeLeft) {
        if (entity instanceof Player player && !canUseCrossbow(stack, player)) {
            return;
        }

        int used = getUseDuration(stack) - timeLeft;
        if (getPowerForTimeMod(used, stack) < 1.0F || CrossbowItem.isCharged(stack)) {
            return;
        }

        boolean firstLoaded = tryLoadProjectilesMod(entity, stack);
        boolean secondLoaded = tryLoadProjectilesMod(entity, stack);
        if (!firstLoaded && !secondLoaded) {
            return;
        }

        CrossbowItem.setCharged(stack, true);
        SoundSource source = entity instanceof Player ? SoundSource.PLAYERS : SoundSource.HOSTILE;
        level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.CROSSBOW_LOADING_END,
                source, 1.0F, 1.0F / (level.random.nextFloat() * 0.5F + 1.0F) + 0.2F);
    }
}
