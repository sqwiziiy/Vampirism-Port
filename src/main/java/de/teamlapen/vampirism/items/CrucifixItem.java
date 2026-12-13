package de.teamlapen.vampirism.items;

import com.google.common.collect.Lists;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.api.entity.player.hunter.IHunterPlayer;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.api.items.IFactionExclusiveItem;
import de.teamlapen.vampirism.api.items.IFactionLevelItem;
import de.teamlapen.vampirism.api.items.IItemWithTier;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.core.ModRefinements;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.VampirismPlayerAttributes;
import de.teamlapen.vampirism.entity.player.hunter.skills.HunterSkills;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.entity.vampire.AdvancedVampireEntity;
import de.teamlapen.vampirism.entity.vampire.VampireBaronEntity;
import de.teamlapen.vampirism.util.ClientPlayerProvider;
import de.teamlapen.vampirism.util.Helper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class CrucifixItem extends Item implements IItemWithTier, IFactionExclusiveItem, IFactionLevelItem<IHunterPlayer> {

    private final TIER tier;
    private static final Set<CrucifixItem> ALL_CRUCIFIX = Collections.synchronizedSet(new HashSet<>());

    public CrucifixItem(IItemWithTier.TIER tier) {
        super(new Properties().stacksTo(1));
        this.tier = tier;
        ALL_CRUCIFIX.add(this);
    }

    @Override
    public int getMinLevel(@NotNull ItemStack stack) {
        return 1;
    }

    @Override
    public @Nullable ISkill<IHunterPlayer> getRequiredSkill(@NotNull ItemStack stack) {
        return tier == TIER.ULTIMATE ? HunterSkills.ULTIMATE_CRUCIFIX : HunterSkills.CRUCIFIX_WIELDER;
    }

    @Override
    public @Nullable IFaction<?> getExclusiveFaction(@NotNull ItemStack stack) {
        return VReference.HUNTER_FACTION;
    }

    @Override
    public @NotNull TIER getVampirismTier() {
        return tier;
    }

    @Override
    public @NotNull UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.NONE;
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(Level level, @NotNull Player player, InteractionHand hand) {
        ItemStack itemStack = player.getItemInHand(hand);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(itemStack);
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable Level level, @NotNull List<Component> tooltip,
                                @NotNull TooltipFlag flag) {
        this.addTierInformation(tooltip);
        this.addFactionToolTips(stack, level, tooltip, flag, ClientPlayerProvider.getClientPlayer());
    }

    @Override
    public void inventoryTick(@NotNull ItemStack stack, @NotNull Level level, @NotNull Entity entity, int slot, boolean selected) {
        if (entity instanceof LivingEntity living
                && entity.tickCount % 16 == 8
                && (living.getOffhandItem() == stack || living.getMainHandItem() == stack)
                && Helper.isVampire(entity)) {
            living.addEffect(new MobEffectInstance(ModEffects.POISON.get(), 20, 1));
            if (entity instanceof Player player) {
                player.getInventory().removeItem(stack);
                player.drop(stack, true);
            }
        }
    }

    @Override
    public void releaseUsing(@NotNull ItemStack stack, @NotNull Level level, @NotNull LivingEntity entity, int timeLeft) {
        if (entity instanceof Player player) {
            ALL_CRUCIFIX.forEach(item -> player.getCooldowns().addCooldown(item, getCooldown(stack)));
        }
    }

    @Override
    public int getUseDuration(@NotNull ItemStack stack) {
        return 72000;
    }

    @Override
    public void onUseTick(@NotNull Level level, @NotNull LivingEntity entity, @NotNull ItemStack stack, int count) {
        for (LivingEntity nearbyEntity : entity.level().getNearbyEntities(
                LivingEntity.class,
                TargetingConditions.forCombat().selector(this::affectsEntity),
                entity,
                entity.getBoundingBox().inflate(getRange(stack)))) {
            Vec3 baseVector = entity.position().subtract(nearbyEntity.position()).multiply(1, 0, 1).normalize();
            Vec3 oldDelta = nearbyEntity.getDeltaMovement();
            Vec3 horizontalDelta = oldDelta.multiply(1, 0, 1);
            double parallelScale = baseVector.dot(horizontalDelta);
            if (parallelScale > 0) {
                Vec3 parallelPart = baseVector.scale(parallelScale);
                double scale = determineSlowdown(determineEntityTier(nearbyEntity));
                Vec3 newDelta = oldDelta.subtract(parallelPart.scale(scale));
                if (newDelta.lengthSqr() > oldDelta.lengthSqr()) {
                    newDelta = Vec3.ZERO;
                }
                Vec3 collisionDelta = Entity.collideBoundingBox(nearbyEntity, newDelta, nearbyEntity.getBoundingBox(),
                        nearbyEntity.level(), Lists.newArrayList(nearbyEntity.level().getBlockCollisions(
                                nearbyEntity, nearbyEntity.getBoundingBox().expandTowards(newDelta))));
                if (collisionDelta.y != newDelta.y && newDelta.y < 0) {
                    newDelta = newDelta.multiply(1, 0, 1);
                }
                nearbyEntity.setDeltaMovement(newDelta);
            }
        }
    }

    protected boolean affectsEntity(@NotNull LivingEntity entity) {
        return entity.getMobType() == MobType.UNDEAD || Helper.isVampire(entity);
    }

    protected int getCooldown(ItemStack stack) {
        return switch (tier) {
            case ENHANCED -> 100;
            case ULTIMATE -> 60;
            default -> 140;
        };
    }

    protected double determineSlowdown(int entityTier) {
        return switch (tier) {
            case NORMAL -> entityTier > 1 ? 0.1 : 0.5;
            case ENHANCED -> entityTier > 2 ? 0.1 : 0.5;
            case ULTIMATE -> entityTier > 3 ? 0.3 : 0.5;
        };
    }

    protected int getRange(ItemStack stack) {
        return switch (tier) {
            case ENHANCED -> 8;
            case ULTIMATE -> 10;
            default -> 4;
        };
    }

    protected static int determineEntityTier(LivingEntity entity) {
        if (entity instanceof Player player) {
            int level = VampirismPlayerAttributes.get(player).vampireLevel;
            int tier = 1;
            if (level == VReference.VAMPIRE_FACTION.getHighestReachableLevel()) {
                tier = 3;
            } else if (level >= 8) {
                tier = 2;
            }
            if (VampirePlayer.getOpt(player).map(VampirePlayer::getSkillHandler)
                    .map(handler -> handler.isRefinementEquipped(ModRefinements.CRUCIFIX_RESISTANT.get()))
                    .orElse(false)) {
                tier++;
            }
            return tier;
        } else if (entity instanceof VampireBaronEntity) {
            return 3;
        } else if (entity instanceof AdvancedVampireEntity) {
            return 2;
        }
        return 1;
    }
}
