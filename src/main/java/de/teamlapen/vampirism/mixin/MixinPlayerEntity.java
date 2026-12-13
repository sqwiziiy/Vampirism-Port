package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.api.items.IFactionExclusiveItem;
import de.teamlapen.vampirism.api.items.IFactionLevelItem;
import de.teamlapen.vampirism.api.items.IFactionSlayerItem;
import de.teamlapen.vampirism.api.items.IVampirismCrossbow;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.IVampirismPlayer;
import de.teamlapen.vampirism.entity.player.VampirismPlayerAttributes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Predicate;

/**
 * Mixin to inject VampirismPlayerAttributes into Player and implement weapon rejection.
 * 
 * Phase 13A6: Adds cached player attributes for performance and prevents players from
 * picking up items from opposing factions (e.g., hunter can't pick up vampire swords).
 */
@Mixin(Player.class)
public abstract class MixinPlayerEntity implements IVampirismPlayer {

    @Unique
    private final VampirismPlayerAttributes vampirismPlayerAttributes = new VampirismPlayerAttributes();

    @Unique
    private float vampirism$factionSlayerDamageBonus;

    @Override
    public VampirismPlayerAttributes getVampAtts() {
        return vampirismPlayerAttributes;
    }

    /**
     * Forge equivalent: redirect both predicates used by Player.getProjectile so
     * Vampirism crossbows apply their per-stack ammunition selection during held-item
     * and inventory lookup. Vanilla projectile weapons keep their own predicates.
     */
    @org.spongepowered.asm.mixin.injection.Redirect(
            method = "getProjectile",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ProjectileWeaponItem;getSupportedHeldProjectiles()Ljava/util/function/Predicate;"))
    private Predicate<ItemStack> vampirism$getSelectedHeldProjectiles(ProjectileWeaponItem weapon, ItemStack crossbow) {
        if (weapon instanceof IVampirismCrossbow vampirismCrossbow) {
            return vampirismCrossbow.getSupportedProjectiles(crossbow);
        }
        return weapon.getSupportedHeldProjectiles();
    }

    @org.spongepowered.asm.mixin.injection.Redirect(
            method = "getProjectile",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ProjectileWeaponItem;getAllSupportedProjectiles()Ljava/util/function/Predicate;"))
    private Predicate<ItemStack> vampirism$getSelectedInventoryProjectiles(ProjectileWeaponItem weapon, ItemStack crossbow) {
        if (weapon instanceof IVampirismCrossbow vampirismCrossbow) {
            return vampirismCrossbow.getSupportedProjectiles(crossbow);
        }
        return weapon.getAllSupportedProjectiles();
    }

    /**
     * Prevents players from picking up items exclusive to opposing factions.
     * Forge equivalent: MixinPlayerEntity.canTakeItem in Vampirism/src/main/java/de/teamlapen/vampirism/mixin/MixinPlayerEntity.java
     */
    @Inject(method = "canTakeItem", at = @At("HEAD"), cancellable = true)
    private void canTakeItem(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (stack.getItem() instanceof IFactionExclusiveItem item) {
            IFaction<?> exclusiveFaction = item.getExclusiveFaction(stack);
            if (exclusiveFaction != null && exclusiveFaction != this.vampirismPlayerAttributes.faction) {
                cir.setReturnValue(false);
            }
        }
    }

    @org.spongepowered.asm.mixin.injection.ModifyVariable(method = "attack(Lnet/minecraft/world/entity/Entity;)V", at = @org.spongepowered.asm.mixin.injection.At(value = "STORE", ordinal = 0), ordinal = 1)
    public float vampireSlayerEnchantment(float damage, Entity target) {
        return damage + de.teamlapen.vampirism.util.MixinHooks.calculateVampireSlayerEnchantments(target, ((Player) (Object) this).getMainHandItem());
    }

    /**
     * Forge checks faction and level weapon requirements in AttackEntityEvent. Fabric's
     * AttackEntityCallback is a client interaction hook, so repeat this check at the
     * authoritative Player.attack entry point.
     */
    @Inject(method = "attack(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
    private void vampirism$checkFactionAttackPermission(Entity target, CallbackInfo ci) {
        Player player = (Player) (Object) this;
        ItemStack stack = player.getMainHandItem();
        vampirism$factionSlayerDamageBonus = 0.0F;
        if (!vampirism$canUseAttackItem(player, stack)) {
            ci.cancel();
            return;
        }

        if (stack.isEmpty() || !(stack.getItem() instanceof IFactionSlayerItem slayer)) {
            return;
        }
        IFaction<?> targetFaction = VampirismAPI.factionRegistry().getFaction(target);
        IFaction<?> slayedFaction = slayer.getSlayedFaction();
        if (targetFaction == null || slayedFaction == null || !targetFaction.equals(slayedFaction)) {
            return;
        }

        float attackStrength = player.getAttackStrengthScale(0.5F);
        float scaledWeaponDamage = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE)
                * (0.2F + attackStrength * attackStrength * 0.8F);
        boolean vanillaCritical = attackStrength > 0.9F
                && player.fallDistance > 0.0F
                && !player.onGround()
                && !player.onClimbable()
                && !player.isInWater()
                && !player.hasEffect(MobEffects.BLINDNESS)
                && !player.isPassenger()
                && target instanceof LivingEntity
                && !player.isSprinting();
        float vanillaCriticalModifier = vanillaCritical ? 1.5F : 1.0F;
        vampirism$factionSlayerDamageBonus = scaledWeaponDamage * vanillaCriticalModifier
                * (slayer.getDamageMultiplierForFaction(stack) - 1.0F);
    }

    @Unique
    private static boolean vampirism$canUseAttackItem(Player player, ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof IFactionExclusiveItem factionItem)) {
            return true;
        }
        if (!player.isAlive()) {
            return false;
        }

        FactionPlayerHandler handler = FactionPlayerHandler.getOpt(player).orElse(null);
        IFaction<?> requiredFaction = factionItem.getExclusiveFaction(stack);
        if (requiredFaction != null && (handler == null || !handler.isInFaction(requiredFaction))) {
            if (!player.level().isClientSide) {
                player.displayClientMessage(Component.translatable("text.vampirism.can_not_be_used_faction"), true);
            }
            return false;
        }

        if (stack.getItem() instanceof IFactionLevelItem<?> levelItem) {
            if (handler == null || handler.getCurrentLevel() < levelItem.getMinLevel(stack)) {
                if (!player.level().isClientSide) {
                    player.displayClientMessage(Component.translatable("text.vampirism.can_not_be_used_level"), true);
                }
                return false;
            }
            ISkill<?> requiredSkill = levelItem.getRequiredSkill(stack);
            if (requiredSkill != null) {
                IFactionPlayer<?> factionPlayer = handler.getCurrentFactionPlayer().orElse(null);
                if (factionPlayer == null || !factionPlayer.getSkillHandler().isSkillEnabled(requiredSkill)) {
                    if (!player.level().isClientSide) {
                        player.displayClientMessage(Component.translatable("text.vampirism.can_not_be_used_skill"), true);
                    }
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Forge's CriticalHitEvent scales the weapon component of the hit, leaving enchantment
     * damage untouched. Apply the same extra amount at the actual melee damage call.
     */
    @ModifyArg(
            method = "attack(Lnet/minecraft/world/entity/Entity;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z", ordinal = 0),
            index = 1)
    private float vampirism$applyFactionSlayerDamageBonus(float damage) {
        return damage + vampirism$factionSlayerDamageBonus;
    }
}
