package de.teamlapen.vampirism.entity.hunter;

import de.teamlapen.vampirism.api.entity.ICaptureIgnore;
import de.teamlapen.vampirism.entity.VampirismEntity;
import de.teamlapen.vampirism.entity.vampire.VampireBaseEntity;
import de.teamlapen.vampirism.util.Helper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;

/** Undercover trainer used while a village is not controlled by Hunters. */
public final class DummyHunterTrainerEntity extends VampirismEntity implements ICaptureIgnore {
    private static final int MOVE_TO_RESTRICT_PRIORITY = 3;

    public DummyHunterTrainerEntity(@NotNull EntityType<? extends DummyHunterTrainerEntity> type,
                                    @NotNull Level level) {
        super(type, level);
        saveHome = true;
        hasArms = true;
        ((GroundPathNavigation) getNavigation()).setCanOpenDoors(true);
        setDontDropEquipment();
        peaceful = true;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return super.removeWhenFarAway(distanceToClosestPlayer) && getHome() != null;
    }

    @Override
    public boolean shouldShowName() {
        return true;
    }

    @Override
    public void setHome(AABB box) {
        super.setHome(box);
        setMoveTowardsRestriction(MOVE_TO_RESTRICT_PRIORITY, true);
    }

    @Override
    protected @NotNull InteractionResult mobInteract(@NotNull Player player, @NotNull InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        boolean usingSpawnEgg = !held.isEmpty() && held.getItem() instanceof SpawnEggItem;
        if (!usingSpawnEgg && isAlive() && !player.isShiftKeyDown()) {
            if (!level().isClientSide) {
                player.sendSystemMessage(Component.translatable(Helper.isHunter(player)
                        ? "text.vampirism.trainer_disabled_hunter"
                        : "text.vampirism.trainer_disabled"));
            }
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.0D, false));
        goalSelector.addGoal(6, new RandomStrollGoal(this, 0.7D));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 13.0F));
        goalSelector.addGoal(9, new LookAtPlayerGoal(this, VampireBaseEntity.class, 17.0F));
        goalSelector.addGoal(10, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }
}
