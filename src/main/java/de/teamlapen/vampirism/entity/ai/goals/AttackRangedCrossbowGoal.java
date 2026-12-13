package de.teamlapen.vampirism.entity.ai.goals;

import de.teamlapen.vampirism.api.entity.hunter.IVampirismCrossbowUser;
import de.teamlapen.vampirism.api.items.IVampirismCrossbow;
import de.teamlapen.vampirism.items.crossbow.TechCrossbowItem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.TimeUtil;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;

import java.util.EnumSet;

/**
 * Ranged crossbow attack AI goal for hunter mobs.
 *
 * <p>Phase 10Q Fabric port — differences from Forge original:
 * <ul>
 *   <li>{@code ForgeHooks.getProjectile} removed — crossbow loading relies on
 *       the entity's own {@code getProjectile(ItemStack)} override in
 *       BasicHunterEntity which returns {@code ModItems.CROSSBOW_ARROW_NORMAL}
 *       directly.</li>
 *   <li>{@code ProjectileUtil.getWeaponHoldingHand(entity, Predicate)} Forge
 *       overload replaced with {@link #getCrossbowHand(LivingEntity)} which
 *       checks both hands for an {@link IVampirismCrossbow} item. Vanilla
 *       1.20.1 {@code ProjectileUtil.getWeaponHoldingHand} only accepts a
 *       concrete {@code Item} not a {@code Predicate}.</li>
 *   <li>{@code CrossbowItemMixin.getChargedProjectiles(stack).isEmpty()} replaced
 *       with {@code !CrossbowItem.isCharged(stack)} — both check the same
 *       CHARGED_PROJECTILES NBT tag; the vanilla public API suffices.</li>
 *   <li>Tech crossbows use their Forge semi-auto 10 tick follow-up delay.</li>
 * </ul>
 *
 * @param <T> Entity type that is both a {@link PathfinderMob}, a
 *            {@link RangedAttackMob}, and an {@link IVampirismCrossbowUser}.
 */
public class AttackRangedCrossbowGoal<T extends PathfinderMob & RangedAttackMob & IVampirismCrossbowUser> extends Goal {

    public static final UniformInt PATHFINDING_DELAY_RANGE = TimeUtil.rangeOfSeconds(1, 2);

    private final T mob;
    private CrossbowState crossbowState = CrossbowState.UNCHARGED;
    private final double speedModifier;
    private final float attackRadiusSqr;
    private int seeTime;
    private int attackDelay;
    private int updatePathDelay;

    public AttackRangedCrossbowGoal(T mob, double speedModifier, float attackRadius) {
        this.mob = mob;
        this.speedModifier = speedModifier;
        this.attackRadiusSqr = attackRadius * attackRadius;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    // ─── Goal lifecycle ──────────────────────────────────────────────────────────

    @Override
    public boolean canUse() {
        return isValidTarget() && isHoldingCrossbow() && canUseCrossbow();
    }

    @Override
    public boolean canContinueToUse() {
        return isValidTarget() && (canUse() || !this.mob.getNavigation().isDone()) && isHoldingCrossbow();
    }

    @Override
    public void stop() {
        super.stop();
        this.mob.setAggressive(false);
        this.mob.setTarget(null);
        this.seeTime = 0;
        if (this.mob.isUsingItem()) {
            this.mob.stopUsingItem();
            this.mob.setChargingCrossbow(false);
        }
    }

    @Override
    public void tick() {
        LivingEntity target = this.mob.getTarget();
        if (target == null) return;

        boolean inSight = this.mob.getSensing().hasLineOfSight(target);
        boolean wasSeen = this.seeTime > 0;
        if (inSight != wasSeen) {
            this.seeTime = 0;
        }
        if (inSight) {
            ++this.seeTime;
        } else {
            --this.seeTime;
        }

        double distSq = this.mob.distanceToSqr(target);
        boolean tooFarOrNotSeen = (distSq > this.attackRadiusSqr || this.seeTime < 5) && this.attackDelay == 0;

        if (tooFarOrNotSeen) {
            --this.updatePathDelay;
            if (this.updatePathDelay <= 0) {
                this.mob.getNavigation().moveTo(target,
                        canRun() ? this.speedModifier : this.speedModifier * 0.5);
                this.updatePathDelay = PATHFINDING_DELAY_RANGE.sample(this.mob.getRandom());
            }
        } else {
            this.updatePathDelay = 0;
            this.mob.getNavigation().stop();
        }

        this.mob.getLookControl().setLookAt(target, 30.0F, 30.0F);

        switch (this.crossbowState) {
            case UNCHARGED -> {
                if (!tooFarOrNotSeen) {
                    this.mob.startUsingItem(getCrossbowHand(this.mob));
                    this.crossbowState = CrossbowState.CHARGING;
                    this.mob.setChargingCrossbow(true);
                }
            }
            case CHARGING -> {
                if (!this.mob.isUsingItem()) {
                    this.crossbowState = CrossbowState.UNCHARGED;
                    return;
                }
                int ticksUsing = this.mob.getTicksUsingItem();
                ItemStack usingStack = this.mob.getUseItem();
                if (ticksUsing >= ((IVampirismCrossbow) usingStack.getItem()).getChargeDurationMod(usingStack)) {
                    this.mob.releaseUsingItem();
                    this.crossbowState = CrossbowState.CHARGED;
                    int delay = getAttackDelay(usingStack);
                    this.attackDelay = delay + this.mob.getRandom().nextInt(delay);
                    this.mob.setChargingCrossbow(false);
                }
            }
            case CHARGED -> {
                --this.attackDelay;
                if (this.attackDelay == 0) {
                    this.crossbowState = CrossbowState.READY_TO_ATTACK;
                }
            }
            case READY_TO_ATTACK -> {
                if (inSight) {
                    this.mob.performRangedAttack(target, 1.0F);
                    InteractionHand hand = getCrossbowHand(this.mob);
                    ItemStack firedStack = this.mob.getItemInHand(hand);
                    // Match Forge's list-based check: the Charged boolean can stay true after
                    // a shot empties ChargedProjectiles.
                    CompoundTag firedTag = firedStack.getTag();
                    boolean hasChargedProjectiles = firedTag != null
                            && !firedTag.getList("ChargedProjectiles", Tag.TAG_COMPOUND).isEmpty();
                    if (!hasChargedProjectiles) {
                        if (!firedStack.isEmpty()) {
                            CrossbowItem.setCharged(firedStack, false);
                        }
                        this.crossbowState = CrossbowState.UNCHARGED;
                    } else {
                        int delay = getAttackDelay(firedStack);
                        this.attackDelay = delay + this.mob.getRandom().nextInt(delay);
                        this.crossbowState = CrossbowState.CHARGED;
                    }
                }
            }
        }
    }

    // ─── Helpers ─────────────────────────────────────────────────────────────────

    private boolean isHoldingCrossbow() {
        return this.mob.isHolding(stack -> stack.getItem() instanceof IVampirismCrossbow);
    }

    private boolean canUseCrossbow() {
        ItemStack main = this.mob.getMainHandItem();
        if (main.getItem() instanceof IVampirismCrossbow) {
            return this.mob.canUseCrossbow(main);
        }
        ItemStack off = this.mob.getOffhandItem();
        if (off.getItem() instanceof IVampirismCrossbow) {
            return this.mob.canUseCrossbow(off);
        }
        return false;
    }

    private boolean isValidTarget() {
        return this.mob.getTarget() != null
                && this.mob.getTarget().isAlive()
                && this.mob.distanceToSqr(this.mob.getTarget()) >= 3;
    }

    private boolean canRun() {
        return this.crossbowState == CrossbowState.UNCHARGED;
    }

    /**
     * Vanilla 1.20.1 replacement for Forge's
     * {@code ProjectileUtil.getWeaponHoldingHand(entity, Predicate)}.
     *
     * <p>Vanilla only offers {@code getWeaponHoldingHand(LivingEntity, Item)},
     * which requires a concrete Item rather than a Predicate. Since we need
     * to match any {@link IVampirismCrossbow} regardless of which concrete
     * subclass it is, we do the check manually.
     *
     * @return the hand holding an {@link IVampirismCrossbow}, defaulting to
     *         {@link InteractionHand#MAIN_HAND} if neither hand holds one.
     */
    private static InteractionHand getCrossbowHand(LivingEntity entity) {
        if (entity.getItemInHand(InteractionHand.MAIN_HAND).getItem() instanceof IVampirismCrossbow) {
            return InteractionHand.MAIN_HAND;
        }
        if (entity.getItemInHand(InteractionHand.OFF_HAND).getItem() instanceof IVampirismCrossbow) {
            return InteractionHand.OFF_HAND;
        }
        return InteractionHand.MAIN_HAND;
    }

    /**
     * Attack delay in ticks between shots.
     *
     * <p>Forge returns 10 for {@code TechCrossbowItem} and 20 for all others.
     */
    private int getAttackDelay(ItemStack stack) {
        return stack.getItem() instanceof TechCrossbowItem ? 10 : 20;
    }

    // ─── State enum ──────────────────────────────────────────────────────────────

    private enum CrossbowState {
        UNCHARGED,
        CHARGING,
        CHARGED,
        READY_TO_ATTACK
    }
}
