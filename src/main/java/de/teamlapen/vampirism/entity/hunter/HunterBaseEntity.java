package de.teamlapen.vampirism.entity.hunter;

import de.teamlapen.vampirism.advancements.trigger.VampireActionCriterionTrigger;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.hunter.IHunterMob;
import de.teamlapen.vampirism.core.ModAdvancements;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.entity.VampirismEntity;
import de.teamlapen.vampirism.util.Helper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.npc.Npc;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Base class for all vampire hunter mobs.
 *
 * <p>Shared hunter-mob behavior includes faction identity, spawn rules,
 * frozen-hunter kill advancement dispatch, and camp-home helpers.
 */
public abstract class HunterBaseEntity extends VampirismEntity implements IHunterMob, Npc {

    protected final int MOVE_TO_RESTRICT_PRIO = 3;
    private final boolean countAsMonster;

    public HunterBaseEntity(EntityType<? extends HunterBaseEntity> type, Level world, boolean countAsMonster) {
        super(type, world);
        this.countAsMonster = countAsMonster;
    }

    /**
     * Shared spawn predicate for hunter mobs: requires non-peaceful difficulty
     * and passes vanilla mob spawn rules.
     */
    public static boolean spawnPredicateHunter(
            @NotNull EntityType<? extends HunterBaseEntity> entityType,
            @NotNull LevelAccessor world,
            MobSpawnType spawnReason,
            @NotNull BlockPos blockPos,
            RandomSource random) {
        return world.getDifficulty() != Difficulty.PEACEFUL
                && Mob.checkMobSpawnRules(entityType, world, spawnReason, blockPos, random);
    }

    protected static AttributeSupplier.@NotNull Builder createHunterAttributes(double maxHealth, double attackDamage,
                                                                               double movementSpeed, double followRange) {
        return VampirismEntity.getAttributeBuilder()
                .add(Attributes.MAX_HEALTH, maxHealth)
                .add(Attributes.ATTACK_DAMAGE, attackDamage)
                .add(Attributes.MOVEMENT_SPEED, movementSpeed)
                .add(Attributes.FOLLOW_RANGE, followRange);
    }

    protected @NotNull Predicate<LivingEntity> vampireFactionTarget(boolean includePlayers, boolean includeMobs) {
        // Forge's standard Hunter predicate accepts any registered opposing faction.
        return VampirismAPI.factionRegistry()
                .getPredicate(getFaction(), includePlayers, includeMobs, false, false, null);
    }

    @Override
    public @NotNull LivingEntity getRepresentingEntity() {
        return this;
    }

    @Override
    public void die(@NotNull DamageSource cause) {
        super.die(cause);
        if (cause.getEntity() instanceof ServerPlayer serverPlayer
                && Helper.isVampire(serverPlayer)
                && this.getEffect(ModEffects.FREEZE.get()) != null) {
            ModAdvancements.TRIGGER_VAMPIRE_ACTION.trigger(
                    serverPlayer, VampireActionCriterionTrigger.Action.KILL_FROZEN_HUNTER);
        }
    }

    /**
     * Binds this hunter to a camp position, restricting movement within 10 blocks.
     */
    public void makeCampHunter(@NotNull BlockPos pos) {
        super.setHome(new AABB(pos.getX(), pos.getY(), pos.getZ(),
                pos.getX() + 1, pos.getY() + 1, pos.getZ() + 1).inflate(10));
        this.setMoveTowardsRestriction(MOVE_TO_RESTRICT_PRIO, true);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(0, new FloatGoal(this));
    }

    /**
     * Attempts to cure a sanguinare infection on the given player.
     *
     * @return {@code true} if the player was cured.
     */
    protected boolean tryCureSanguinare(@NotNull Player player) {
        if (!this.level().isClientSide && player.hasEffect(ModEffects.SANGUINARE.get())) {
            player.removeEffect(ModEffects.SANGUINARE.get());
            player.sendSystemMessage(Component.translatable("text.vampirism.hunter.cured_sanguinare"));
            return true;
        }
        return false;
    }

    // ─── Equipment enums ─────────────────────────────────────────────────────────

    /**
     * Main-hand / off-hand equipment preset for a hunter.
     */
    public enum EquipmentType {
        NONE(null, null),
        STAKE(() -> ModItems.STAKE, null),
        AXE(() -> ModItems.HUNTER_AXE_NORMAL, null),
        AXE_STAKE(() -> ModItems.HUNTER_AXE_NORMAL, () -> ModItems.STAKE),
        CROSSBOW(() -> ModItems.BASIC_CROSSBOW, null),
        DOUBLE_AXE(() -> ModItems.HUNTER_AXE_NORMAL, () -> ModItems.HUNTER_AXE_NORMAL);

        private final Supplier<? extends Item> mainHand;
        private final Supplier<? extends Item> offHand;

        EquipmentType(Supplier<? extends Item> mainHand, Supplier<? extends Item> offHand) {
            this.mainHand = mainHand;
            this.offHand = offHand;
        }

        public static @NotNull EquipmentType get(String value) {
            try {
                return EquipmentType.valueOf(value.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return NONE;
            }
        }

        public ItemStack getMainHand() {
            if (this.mainHand == null) return ItemStack.EMPTY;
            return this.mainHand.get().getDefaultInstance();
        }

        public ItemStack getOffHand() {
            if (this.offHand == null) return ItemStack.EMPTY;
            return this.offHand.get().getDefaultInstance();
        }
    }

    /**
     * Head-slot hat preset for a hunter.
     */
    public enum HatType {
        NONE(null),
        HAT_0(() -> ModItems.HUNTER_HAT_HEAD_0),
        HAT_1(() -> ModItems.HUNTER_HAT_HEAD_1);

        private final Supplier<? extends Item> headItem;

        HatType(Supplier<? extends Item> headItem) {
            this.headItem = headItem;
        }

        public static @NotNull HatType get(String value) {
            try {
                return HatType.valueOf(value.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return NONE;
            }
        }

        public ItemStack getHeadItem() {
            if (this.headItem == null) return ItemStack.EMPTY;
            return this.headItem.get().getDefaultInstance();
        }
    }
}
