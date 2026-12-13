package de.teamlapen.vampirism.entity;

import de.teamlapen.vampirism.util.DamageHandler;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import org.jetbrains.annotations.NotNull;

public class VampirismVillagerEntity extends Villager {

    protected boolean peaceful;

    public VampirismVillagerEntity(@NotNull EntityType<? extends VampirismVillagerEntity> type, @NotNull Level level) {
        super(type, level);
    }

    public static AttributeSupplier.@NotNull Builder getAttributeBuilder() {
        return Villager.createAttributes()
                .add(Attributes.ATTACK_DAMAGE);
    }

    @Override
    public void aiStep() {
        this.updateSwingTime();
        super.aiStep();
    }

    @Override
    public boolean checkSpawnRules(@NotNull LevelAccessor level, @NotNull MobSpawnType spawnReason) {
        return (peaceful || level.getDifficulty() != Difficulty.PEACEFUL) && super.checkSpawnRules(level, spawnReason);
    }

    @Override
    public boolean doHurtTarget(@NotNull Entity entity) {
        float damage = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE);
        int knockback = 0;
        if (entity instanceof LivingEntity living) {
            damage += EnchantmentHelper.getDamageBonus(this.getMainHandItem(), living.getMobType());
            knockback += EnchantmentHelper.getKnockbackBonus(this);
        }
        boolean hurt = DamageHandler.hurtVanilla(entity, sources -> sources.mobAttack(this), damage);
        if (hurt) {
            if (knockback > 0) {
                entity.push(-Mth.sin(this.getYRot() * (float) Math.PI / 180.0F) * knockback * 0.5F,
                        0.1D,
                        Mth.cos(this.getYRot() * (float) Math.PI / 180.0F) * knockback * 0.5F);
                this.setDeltaMovement(this.getDeltaMovement().multiply(0.6D, 1.0D, 0.6D));
            }
            int fireAspect = EnchantmentHelper.getFireAspect(this);
            if (fireAspect > 0) {
                entity.setSecondsOnFire(fireAspect * 4);
            }
            this.doEnchantDamageEffects(this, entity);
        }
        return hurt;
    }

    @Override
    public boolean hurt(@NotNull DamageSource source, float amount) {
        if (this.isInvulnerableTo(source)) {
            return false;
        }
        if (super.hurt(source, amount)) {
            if (source.getEntity() instanceof LivingEntity living) {
                this.setTarget(living);
            }
            return true;
        }
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide && !peaceful && this.level().getDifficulty() == Difficulty.PEACEFUL) {
            this.discard();
        }
    }
}
