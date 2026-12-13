package de.teamlapen.vampirism.items;

import de.teamlapen.lib.lib.util.UtilLib;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.hunter.skills.HunterSkills;
import de.teamlapen.vampirism.util.Helper;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class BlessableItem extends Item {

    private final Supplier<Item> blessedItem;
    @Nullable
    private final Supplier<Item> enhancedBlessedItem;

    private static final List<BlessableItem> BLESSABLE_ITEMS = new ArrayList<>();

    public static @NotNull List<Recipe> getBlessableRecipes() {
        List<Recipe> recipes = new ArrayList<>();
        for (BlessableItem i : BLESSABLE_ITEMS) {
            recipes.add(new Recipe(false, i, i.blessedItem.get()));
            if (i.enhancedBlessedItem != null) {
                recipes.add(new Recipe(true, i, i.enhancedBlessedItem.get()));
            }
        }
        return recipes;
    }

    public static class Recipe {
        public final boolean enhanced;
        public final BlessableItem input;
        public final Item output;

        public Recipe(boolean enhanced, BlessableItem input, Item output) {
            this.enhanced = enhanced;
            this.input = input;
            this.output = output;
        }
    }

    public BlessableItem(@NotNull Properties properties, Supplier<Item> blessedItem, @Nullable Supplier<Item> enhancedBlessedItem) {
        super(properties);
        this.blessedItem = blessedItem;
        this.enhancedBlessedItem = enhancedBlessedItem;
        BLESSABLE_ITEMS.add(this);
    }

    @Override
    public @NotNull UseAnim getUseAnimation(@NotNull ItemStack stack) {
        return UseAnim.BLOCK;
    }

    @Override
    public int getUseDuration(@NotNull ItemStack stack) {
        return 316;
    }

    @Override
    public @NotNull InteractionResult useOn(@NotNull UseOnContext context) {
        if (context.getLevel().getBlockState(context.getClickedPos()).is(ModBlocks.ALTAR_CLEANSING)) {
            if (!Helper.isHunter(context.getPlayer())) {
                return InteractionResult.PASS;
            }
            Player player = context.getPlayer();
            if (player != null) {
                player.startUsingItem(context.getHand());
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2));
                player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 2));
            }
            return InteractionResult.CONSUME;
        }
        return super.useOn(context);
    }

    @Override
    public void onUseTick(@NotNull Level level, @NotNull LivingEntity livingEntity, @NotNull ItemStack stack, int remainingUseDuration) {
        if (remainingUseDuration % 20 == 1) {
            Vec3 mainPos = livingEntity.position().add(0.0D, livingEntity.getBbHeight() * 0.75D, 0.0D);
            for (int j = 0; j < 3; ++j) {
                Vec3 pos = mainPos.add(
                        (livingEntity.getRandom().nextFloat() - 0.5f) * 0.1f,
                        (livingEntity.getRandom().nextFloat() - 0.3f) * 0.9f,
                        (livingEntity.getRandom().nextFloat() - 0.5f) * 0.1f
                );
                UtilLib.spawnParticles(level, ParticleTypes.ENCHANT, pos.x, pos.y, pos.z, 0, 0, 0, 10, 0.4f);
            }
            if (remainingUseDuration > 21) {
                livingEntity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2));
                livingEntity.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 2));
            }
        }
    }

    @Override
    public @NotNull ItemStack finishUsingItem(@NotNull ItemStack stack, @NotNull Level level, @NotNull LivingEntity livingEntity) {
        if (enhancedBlessedItem != null && livingEntity instanceof Player player) {
            boolean enhanced = FactionPlayerHandler.getOpt(player)
                    .filter(handler -> handler.isInFaction(VReference.HUNTER_FACTION))
                    .flatMap(FactionPlayerHandler::getCurrentFactionPlayer)
                    .map(IFactionPlayer::getSkillHandler)
                    .map(skillHandler -> skillHandler.isSkillEnabled(HunterSkills.ENHANCED_BLESSING))
                    .orElse(false);
            return new ItemStack(enhanced ? enhancedBlessedItem.get() : blessedItem.get(), stack.getCount());
        }
        return new ItemStack(blessedItem.get(), stack.getCount());
    }

    public Item getBlessedItem() {
        return blessedItem.get();
    }
}
