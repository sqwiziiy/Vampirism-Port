package de.teamlapen.vampirism.entity.hunter;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.entity.ICaptureIgnore;
import de.teamlapen.vampirism.entity.VampirismEntity;
import de.teamlapen.vampirism.entity.ai.goals.ForceLookEntityGoal;
import de.teamlapen.vampirism.entity.player.hunter.HunterLeveling;
import de.teamlapen.vampirism.entity.vampire.VampireBaseEntity;
import de.teamlapen.vampirism.inventory.HunterTrainerMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Hunter trainer entity used for hunter levels 5-14.
 */
public class HunterTrainerEntity extends HunterBaseEntity implements ForceLookEntityGoal.TaskOwner, ICaptureIgnore {

    private static final Logger LOGGER = LogManager.getLogger(HunterTrainerEntity.class);
    private static final boolean VILLAGE_DEBUG = Boolean.getBoolean("vampirism.villageDebug");
    private static final Component NAME = Component.translatable("container.huntertrainer");
    private static final int MOVE_TO_RESTRICT_PRIO = 3;
    private static final double MAX_HEALTH = 300.0D;

    @Nullable
    private Player trainee;
    private boolean shouldCreateHome;

    public HunterTrainerEntity(EntityType<? extends HunterTrainerEntity> type, Level level) {
        super(type, level, false);
        this.saveHome = true;
        this.hasArms = true;
        ((GroundPathNavigation) this.getNavigation()).setCanOpenDoors(true);
        this.peaceful = true;
        this.setDontDropEquipment();
    }

    public static AttributeSupplier.@NotNull Builder getAttributeBuilder() {
        return VampirismEntity.getAttributeBuilder()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ATTACK_DAMAGE, 19)
                .add(Attributes.MOVEMENT_SPEED, 0.17)
                .add(Attributes.FOLLOW_RANGE, 5);
    }

    public static AttributeSupplier.@NotNull Builder createAttributes() {
        return getAttributeBuilder();
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("createHome", this.shouldCreateHome);
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("createHome") && (this.shouldCreateHome = tag.getBoolean("createHome"))
                && this.getRestrictCenter().equals(BlockPos.ZERO)) {
            this.restrictTo(this.blockPosition(), 5);
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        ensurePositiveHealth();
        if (trainee != null && !(trainee.containerMenu instanceof HunterTrainerMenu)) {
            this.trainee = null;
        }
    }

    @Override
    public @NotNull Optional<Player> getForceLookTarget() {
        return Optional.ofNullable(trainee);
    }

    @Override
    public boolean hurt(@NotNull DamageSource source, float amount) {
        return super.hurt(source, amount);
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(@NotNull ServerLevelAccessor level, @NotNull DifficultyInstance difficulty,
                                        @NotNull MobSpawnType reason, @Nullable SpawnGroupData spawnData,
                                        @Nullable CompoundTag dataTag) {
        this.setItemSlot(EquipmentSlot.HEAD, HatType.HAT_0.getHeadItem());
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, spawnData, dataTag);
        ensurePositiveHealth();
        this.setHealth(this.getMaxHealth());
        return result;
    }

    @Override
    public void die(@NotNull DamageSource cause) {
        super.die(cause);
        LOGGER.error("Hunter died instantly! Cause: {} | Max HP was: {}", cause.getMsgId(), this.getMaxHealth());
    }

    private void ensurePositiveHealth() {
        AttributeInstance maxHealth = this.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth != null && maxHealth.getBaseValue() < 1.0D) {
            maxHealth.setBaseValue(MAX_HEALTH);
        }
        if (this.getHealth() <= 0.0F && this.isAlive()) {
            this.setHealth(Math.max(1.0F, this.getMaxHealth()));
        }
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return super.removeWhenFarAway(distanceToClosestPlayer) && getHome() == null;
    }

    @Override
    public void setHome(@Nullable AABB box) {
        super.setHome(box);
        this.setMoveTowardsRestriction(MOVE_TO_RESTRICT_PRIO, true);
    }

    @Override
    public boolean shouldShowName() {
        return true;
    }

    @Override
    protected @NotNull InteractionResult mobInteract(@NotNull Player player, @NotNull InteractionHand hand) {
        if (tryCureSanguinare(player)) {
            return InteractionResult.SUCCESS;
        }
        ItemStack stack = player.getItemInHand(hand);
        boolean isSpawnEgg = !stack.isEmpty() && stack.getItem() instanceof SpawnEggItem;
        if (!isSpawnEgg && this.isAlive() && !player.isShiftKeyDown() && hand == InteractionHand.MAIN_HAND) {
            int level = de.teamlapen.vampirism.entity.factions.FactionPlayerHandler.getOpt(player)
                    .map(handler -> handler.getCurrentLevel(VReference.HUNTER_FACTION))
                    .orElse(0);
            if (!this.level().isClientSide && level > 0) {
                if (HunterLeveling.getTrainerRequirement(level + 1).isPresent()) {
                    if (trainee == null) {
                        debug("opening menu trainer={} player={} hunterLevel={}", this.blockPosition(),
                                player.getGameProfile().getName(), level);
                        player.openMenu(new SimpleMenuProvider(
                                (id, inventory, menuPlayer) -> new HunterTrainerMenu(id, inventory, this),
                                NAME));
                        this.trainee = player;
                        this.getNavigation().stop();
                    } else {
                        debug("interaction rejected busy trainer={} player={} trainee={}", this.blockPosition(),
                                player.getGameProfile().getName(), trainee.getGameProfile().getName());
                        player.sendSystemMessage(Component.translatable("text.vampirism.i_am_busy_right_now"));
                    }
                } else {
                    debug("interaction rejected no requirement trainer={} player={} hunterLevel={}", this.blockPosition(),
                            player.getGameProfile().getName(), level);
                    player.sendSystemMessage(Component.translatable("text.vampirism.hunter_trainer.trainer_level_wrong"));
                }
            } else if (!this.level().isClientSide) {
                debug("interaction rejected non-hunter trainer={} player={} hunterLevel={}", this.blockPosition(),
                        player.getGameProfile().getName(), level);
            }
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    private static void debug(@NotNull String message, Object... args) {
        if (VILLAGE_DEBUG) {
            LOGGER.info("[VAMPIRISM VILLAGE DEBUG] HunterTrainer " + message, args);
        }
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        this.goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.0, false));
        this.goalSelector.addGoal(5, new ForceLookEntityGoal<>(this));
        this.goalSelector.addGoal(6, new RandomStrollGoal(this, 0.7));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 13F));
        this.goalSelector.addGoal(9, new LookAtPlayerGoal(this, VampireBaseEntity.class, 17F));
        this.goalSelector.addGoal(10, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 5, true, false,
                vampireFactionTarget(true, false)));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, PathfinderMob.class, 5, true, false,
                vampireFactionTarget(false, true)));
    }
}
