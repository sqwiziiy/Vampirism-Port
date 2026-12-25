package de.teamlapen.vampirism.items;

import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.core.ModItems;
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
import net.minecraft.world.entity.player.Inventory;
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
        if (player.hasEffect(ModEffects.OBLIVION.get())) {
            return InteractionResultHolder.fail(player.getItemInHand(hand));
        }
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public @NotNull ItemStack finishUsingItem(@NotNull ItemStack stack, @NotNull Level level, @NotNull LivingEntity entity) {
        // The GUI and drinking can overlap in flight. Never consume a second potion
        // or refresh an already-running reset.
        if (entity instanceof Player player && player.hasEffect(ModEffects.OBLIVION.get())) {
            return stack;
        }
        if (entity instanceof ServerPlayer serverPlayer) {
            // Trigger potion consumption advancement
            CriteriaTriggers.CONSUME_ITEM.trigger(serverPlayer, stack);
            serverPlayer.awardStat(Stats.ITEM_USED.get(this));
            
            FactionPlayerHandler.getOpt(serverPlayer).ifPresent(handler -> {
                IFactionPlayer<?> factionPlayer = handler.getCurrentFactionPlayer().orElse(null);
                if (factionPlayer != null) {
                    startResetEffect(serverPlayer, factionPlayer);
                }
            });
        }

        stack.shrink(1);
        return stack;
    }

    /**
     * Server-authoritative skill screen action. Like drinking, removing learned
     * nodes through Oblivion returns their spent points without recalculating the
     * earned pool (including lord levels and configurable point awards).
     */
    public static void resetFromInventory(@NotNull ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()
                || player.hasEffect(ModEffects.OBLIVION.get())
                || (player.isUsingItem() && player.getUseItem().is(ModItems.OBLIVION_POTION))) {
            return;
        }
        FactionPlayerHandler.getOpt(player).flatMap(FactionPlayerHandler::getCurrentFactionPlayer)
                .filter(factionPlayer -> factionPlayer.getLevel() >= 2)
                .ifPresent(factionPlayer -> {
                    Inventory inventory = player.getInventory();
                    for (int slot = 0; slot < inventory.getContainerSize(); ++slot) {
                        ItemStack potion = inventory.getItem(slot);
                        if (!potion.is(ModItems.OBLIVION_POTION)) {
                            continue;
                        }
                        if (startResetEffect(player, factionPlayer)) {
                            potion.shrink(1);
                            inventory.setChanged();
                        }
                        return;
                    }
                });
    }

    private static boolean startResetEffect(@NotNull ServerPlayer player,
                                            @NotNull IFactionPlayer<?> factionPlayer) {
        return !player.hasEffect(ModEffects.OBLIVION.get())
                && hasEnabledSkillBelowRoot(factionPlayer)
                && player.addEffect(new MobEffectInstance(ModEffects.OBLIVION.get(), Integer.MAX_VALUE, 4));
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
