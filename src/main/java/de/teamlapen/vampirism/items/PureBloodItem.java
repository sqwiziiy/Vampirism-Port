package de.teamlapen.vampirism.items;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.entity.player.vampire.VampireLeveling;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.vampire.DrinkBloodContext;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Pure Blood item — used in the Altar of Infusion ritual for vampire levels 5+.
 *
 * <p>Phase 12C: ported from Forge {@code PureBloodItem}.
 * Forge adaptations:
 * <ul>
 *   <li>{@code @OnlyIn(Dist.CLIENT)} replaced with regular override.</li>
 *   <li>{@code VampirismAPI.getFactionPlayerHandler} → {@code FactionPlayerHandler.getOpt}.</li>
 *   <li>{@code ModEffects.SATURATION.get()} → {@code ModEffects.SATURATION.get()} (same).</li>
 * </ul>
 */
public class PureBloodItem extends Item {

    public static final int COUNT = 5;
    private static final Logger LOGGER = LogManager.getLogger();

    /**
     * Returns the {@link PureBloodItem} instance for the given purity tier (0–4).
     * The items must already be registered in {@link ModItems}.
     */
    public static @NotNull PureBloodItem getBloodItemForLevel(int level) {
        Item item = switch (level) {
            case 0 -> ModItems.PURE_BLOOD_0;
            case 1 -> ModItems.PURE_BLOOD_1;
            case 2 -> ModItems.PURE_BLOOD_2;
            case 3 -> ModItems.PURE_BLOOD_3;
            case 4 -> ModItems.PURE_BLOOD_4;
            default -> {
                LOGGER.warn("Pure blood of level {} does not exist, using tier 4", level);
                yield ModItems.PURE_BLOOD_4;
            }
        };
        if (item instanceof PureBloodItem pbi) return pbi;
        LOGGER.error("PURE_BLOOD_{} is not a PureBloodItem — registration error!", level);
        // Fallback: construct a temporary object so callers never get null.
        return new PureBloodItem(level);
    }

    private final int level;

    public PureBloodItem(int level) {
        super(new Properties());
        this.level = level;
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable Level worldIn,
                                @NotNull List<Component> tooltip, @NotNull TooltipFlag flagIn) {
        tooltip.add(Component.translatable("item.vampirism.pure_blood.purity")
                .append(Component.literal(": " + (level + 1) + "/" + COUNT))
                .withStyle(ChatFormatting.RED));
    }

    @NotNull
    @Override
    public ItemStack finishUsingItem(@NotNull ItemStack stack, @NotNull Level worldIn,
                                     @NotNull LivingEntity entityLiving) {
        if (entityLiving instanceof Player player) {
            VampirePlayer.getOpt(player).ifPresent(v -> {
                v.drinkBlood(50, 0.4f + (0.15f * getLevel()), false, new DrinkBloodContext(stack));
                entityLiving.addEffect(new MobEffectInstance(ModEffects.SATURATION.get()));
                stack.shrink(1);
            });
        }
        return stack;
    }

    /** Purity tier (0 = lowest, 4 = highest). */
    public int getLevel() {
        return level;
    }

    /** Localised name including the purity tier number. */
    public @NotNull Component getCustomName() {
        return Component.translatable(this.getOrCreateDescriptionId())
                .append(Component.literal(" " + (level + 1)));
    }

    @Override
    public int getUseDuration(@NotNull ItemStack stack) {
        return 30;
    }

    @Override
    public @NotNull UseAnim getUseAnimation(@NotNull ItemStack stack) {
        return UseAnim.DRINK;
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level worldIn, @NotNull Player playerIn,
                                                           @NotNull InteractionHand handIn) {
        int playerLevel = FactionPlayerHandler.getOpt(playerIn)
                .map(fph -> fph.getCurrentLevel(VReference.VAMPIRE_FACTION))
                .orElse(0);
        // Allow drinking only if the player's infusion requirement is at or above this tier.
        if (VampireLeveling.getInfusionRequirement(playerLevel)
                .filter(x -> x.pureBloodLevel() < getLevel())
                .isPresent()) {
            playerIn.startUsingItem(handIn);
            return InteractionResultHolder.sidedSuccess(playerIn.getItemInHand(handIn), worldIn.isClientSide);
        }
        return super.use(worldIn, playerIn, handIn);
    }
}
