package de.teamlapen.vampirism.items;

import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.skills.SkillTreeManager;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;

/**
 * Applies the progressive Oblivion effect to reset the current faction's skills.
 */
public class OblivionPotionItem extends Item {
    
    public OblivionPotionItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.UNCOMMON));
    }

    @Override
    public @NotNull InteractionResult interactLivingEntity(@NotNull ItemStack stack, @NotNull Player player, @NotNull LivingEntity entity, @NotNull InteractionHand hand) {
        if (entity instanceof de.teamlapen.vampirism.entity.minion.MinionInventoryAccess minion) {
            if (player.level().isClientSide) {
                return InteractionResult.SUCCESS;
            }
            if (minion.upgradeMinionStat(-1, player)) {
                return InteractionResult.SUCCESS;
            }
        }
        return InteractionResult.PASS;
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player, @NotNull InteractionHand hand) {
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public @NotNull ItemStack finishUsingItem(@NotNull ItemStack stack, @NotNull Level level, @NotNull LivingEntity entity) {
        if (entity instanceof ServerPlayer serverPlayer) {
            // Trigger potion consumption advancement
            CriteriaTriggers.CONSUME_ITEM.trigger(serverPlayer, stack);
            serverPlayer.awardStat(Stats.ITEM_USED.get(this));
            
            FactionPlayerHandler.getOpt(serverPlayer).ifPresent(handler -> {
                IFactionPlayer<?> factionPlayer = handler.getCurrentFactionPlayer().orElse(null);
                if (factionPlayer != null && hasEnabledSkillBelowRoot(factionPlayer)) {
                    serverPlayer.addEffect(new MobEffectInstance(ModEffects.OBLIVION.get(), Integer.MAX_VALUE, 4));
                }
            });
        }

        stack.shrink(1);
        return stack;
    }

    private static boolean hasEnabledSkillBelowRoot(@NotNull IFactionPlayer<?> factionPlayer) {
        return SkillTreeManager.getInstance().getSkillTree().getRootNodes().stream()
                .filter(root -> root.getFaction().equals(factionPlayer.getFaction()))
                .flatMap(root -> root.getChildren().stream())
                .flatMap(node -> Arrays.stream(node.getElements()))
                .anyMatch(factionPlayer.getSkillHandler()::isSkillEnabled);
    }

    @Override
    public int getUseDuration(@NotNull ItemStack stack) {
        return 32; // Same as vanilla potions
    }

    @Override
    public @NotNull UseAnim getUseAnimation(@NotNull ItemStack stack) {
        return UseAnim.DRINK;
    }
}
