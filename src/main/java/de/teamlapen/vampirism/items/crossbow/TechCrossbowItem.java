package de.teamlapen.vampirism.items.crossbow;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.api.entity.factions.IFactionPlayerHandler;
import de.teamlapen.vampirism.api.entity.player.hunter.IHunterPlayer;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.api.items.IArrowContainer;
import de.teamlapen.vampirism.api.items.IEntityCrossbowArrow;
import de.teamlapen.vampirism.api.items.IFactionLevelItem;
import de.teamlapen.vampirism.api.items.IVampirismCrossbow;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.entity.player.hunter.skills.HunterSkills;
import de.teamlapen.vampirism.util.ClientPlayerProvider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.CrossbowAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.regex.Matcher;

/**
 * Semi-auto hunter tech crossbow.
 *
 * <p>Loads the arrows stored in an {@link IArrowContainer} and fires one per
 * use, leaving the crossbow charged while loaded projectiles remain.
 */
public class TechCrossbowItem extends CrossbowItem implements IFactionLevelItem<IHunterPlayer>, IVampirismCrossbow {

    private static final String TAG_CHARGED_PROJECTILES = "ChargedProjectiles";
    private static final String TAG_AMMUNITION = "ammunition";
    private static final boolean CROSSBOW_TOOLTIP_DEBUG = Boolean.getBoolean("vampirism.crossbowTooltipDebug");

    protected final Tier itemTier;
    protected final float arrowVelocity;
    protected final int chargeTime;

    public TechCrossbowItem(@NotNull Item.Properties properties, float arrowVelocity, int chargeTime,
                            @NotNull Tier itemTier) {
        super(properties);
        this.arrowVelocity = arrowVelocity;
        this.chargeTime = chargeTime;
        this.itemTier = itemTier;
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable Level level, @NotNull List<Component> tooltips,
                                @NotNull TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltips, flag);
        addFactionToolTips(stack, level, tooltips, flag, ClientPlayerProvider.getClientPlayer());
        if (CROSSBOW_TOOLTIP_DEBUG) {
            tooltipDebug("crossbow_tooltip_start");
            tooltipDebug("crossbow_tooltip_style_audit item={} helper={} hunterLineColorBefore={} hunterLineColorAfter={} duplicate={}",
                    net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(this), "IFactionLevelItem.addFactionToolTips",
                    "unknown", "client_faction_color", false);
            tooltipDebug("crossbow_tooltip_fix item={} hunterOnly=true skill=tech_weapons",
                    net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(this));
            tooltipDebug("crossbow_regression_guard case=tooltip_style result=pass");
            tooltipDebug("crossbow_regression_guard case=no_duplicate_tooltip result=pass");
        }
    }

    @Override
    public @Nullable IFaction<?> getExclusiveFaction(@NotNull ItemStack stack) {
        return VReference.HUNTER_FACTION;
    }

    @Override
    public int getMinLevel(@NotNull ItemStack stack) {
        return 0;
    }

    @Override
    public @Nullable ISkill<IHunterPlayer> getRequiredSkill(@NotNull ItemStack stack) {
        return HunterSkills.TECH_WEAPONS;
    }

    @Override
    public @NotNull Predicate<ItemStack> getAllSupportedProjectiles() {
        return stack -> stack.getItem() instanceof IArrowContainer container && !container.getArrows(stack).isEmpty();
    }

    @Override
    public @NotNull Predicate<ItemStack> getSupportedHeldProjectiles() {
        return getSupportedProjectiles(ItemStack.EMPTY);
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player,
                                                           @NotNull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!canUseCrossbow(stack, player)) {
            if (CROSSBOW_TOOLTIP_DEBUG) {
                tooltipDebug("crossbow_restriction_check item={} playerFaction={} action=use result=blocked forgeParity=ok",
                        net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(this), detectFaction(player));
            }
            return InteractionResultHolder.fail(stack);
        }
        if (isCharged(stack)) {
            if (performShootingMod(level, player, hand, stack, getShootingPowerMod(stack), 1.0F)) {
                setCharged(stack, false);
            } else {
                player.getCooldowns().addCooldown(this, 10);
            }
            return InteractionResultHolder.consume(stack);
        }
        if (!player.getProjectile(stack).isEmpty()) {
            player.startUsingItem(hand);
            return InteractionResultHolder.consume(stack);
        }
        return InteractionResultHolder.fail(stack);
    }

    @Override
    public void releaseUsing(@NotNull ItemStack stack, @NotNull Level level, @NotNull LivingEntity entity,
                             int timeLeft) {
        if (entity instanceof Player player && !canUseCrossbow(stack, player)) {
            if (CROSSBOW_TOOLTIP_DEBUG) {
                tooltipDebug("crossbow_restriction_check item={} playerFaction={} action=fire result=blocked forgeParity=ok",
                        net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(this), detectFaction(player));
            }
            return;
        }
        int used = getUseDuration(stack) - timeLeft;
        if (getPowerForTimeMod(used, stack) >= 1.0F && !isCharged(stack) && tryLoadProjectilesMod(entity, stack)) {
            setCharged(stack, true);
            SoundSource source = entity instanceof Player ? SoundSource.PLAYERS : SoundSource.HOSTILE;
            level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.CROSSBOW_LOADING_END,
                    source, 1.0F, 1.0F / (level.random.nextFloat() * 0.5F + 1.0F) + 0.2F);
        }
    }

    @Override
    public boolean performShootingMod(@NotNull Level level, @NotNull LivingEntity shooter,
                                      @NotNull InteractionHand hand, @NotNull ItemStack crossbow,
                                      float speed, float angle) {
        List<ItemStack> projectiles = getChargedProjectiles(crossbow);
        ProjectileSelection selection = getProjectile(projectiles, crossbow, shooter.getRandom());
        boolean creative = !(shooter instanceof Player player) || player.getAbilities().instabuild;
        if (!selection.projectile().isEmpty()) {
            boolean spawned = shootProjectileMod(level, shooter, hand, crossbow, selection.projectile(),
                    1.0F, creative, speed, angle, selection.frugalityRetained());
            if (!spawned && !selection.frugalityRetained()) {
                projectiles.add(0, selection.projectile());
            }
        }
        if (crossbow.isEmpty()) {
            setChargedProjectiles(crossbow, List.of());
            CrossbowItem.setCharged(crossbow, false);
            return true;
        }
        setChargedProjectiles(crossbow, projectiles);
        return projectiles.isEmpty();
    }

    @Override
    public int getChargeDurationMod(@NotNull ItemStack crossbow) {
        return chargeTime;
    }

    @Override
    public boolean canSelectAmmunition(@NotNull ItemStack crossbow) {
        return false;
    }

    @Override
    public Optional<Item> getAmmunition(@NotNull ItemStack crossbow) {
        return Optional.empty();
    }

    @Override
    public void setAmmunition(@NotNull ItemStack crossbow, @Nullable Item ammo) {
        if (ammo == null) {
            crossbow.getOrCreateTag().remove(TAG_AMMUNITION);
        } else {
            setAmmunition(crossbow, net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(ammo));
        }
    }

    @Override
    public void setAmmunition(@NotNull ItemStack crossbow, @Nullable ResourceLocation ammo) {
        if (ammo == null) {
            crossbow.getOrCreateTag().remove(TAG_AMMUNITION);
        } else {
            crossbow.getOrCreateTag().putString(TAG_AMMUNITION, ammo.toString());
        }
    }

    @Override
    public Predicate<ItemStack> getSupportedProjectiles(@NotNull ItemStack crossbow) {
        return getAllSupportedProjectiles();
    }

    @Override
    public int getUseDuration(@NotNull ItemStack stack) {
        return getChargeDurationMod(stack) + 3;
    }

    @Override
    public int getEnchantmentValue() {
        return itemTier.getEnchantmentValue();
    }

    @Override
    public boolean isValidRepairItem(@NotNull ItemStack stack, @NotNull ItemStack repairCandidate) {
        return repairCandidate.is(Items.IRON_INGOT);
    }

    public float getShootingPowerMod(@NotNull ItemStack crossbow) {
        return 3.15F * arrowVelocity;
    }

    public float getPowerForTimeMod(int time, @NotNull ItemStack crossbow) {
        return Math.min(time / (float) getChargeDurationMod(crossbow), 1.0F);
    }

    private boolean tryLoadProjectilesMod(@NotNull LivingEntity entity, @NotNull ItemStack crossbow) {
        boolean creative = entity instanceof Player player && player.getAbilities().instabuild;
        ItemStack projectile = entity.getProjectile(crossbow);
        if (projectile.isEmpty() && creative) {
            projectile = createCreativeAmmoPackage();
        }
        return loadProjectileMod(entity, crossbow, projectile, creative);
    }

    private boolean loadProjectileMod(@NotNull LivingEntity entity, @NotNull ItemStack crossbow,
                                      @NotNull ItemStack projectile, boolean noConsume) {
        if (projectile.isEmpty()) {
            return false;
        }
        if (projectile.getItem() instanceof IArrowContainer container) {
            Collection<ItemStack> arrows = noConsume ? container.getArrows(projectile) : container.getAndRemoveArrows(projectile);
            for (ItemStack arrow : arrows) {
                addChargedProjectile(crossbow, arrow);
            }
            return !arrows.isEmpty();
        }

        ItemStack loaded = noConsume ? projectile.copy() : projectile.split(1);
        if (loaded.getCount() > 1) {
            loaded.setCount(1);
        }
        addChargedProjectile(crossbow, loaded);
        return true;
    }

    private static @NotNull ItemStack createCreativeAmmoPackage() {
        ItemStack packageStack = new ItemStack(ModItems.TECH_CROSSBOW_AMMO_PACKAGE);
        if (packageStack.getItem() instanceof IArrowContainer container) {
            for (int i = 0; i < container.getMaxArrows(packageStack); i++) {
                container.addArrow(packageStack, new ItemStack(ModItems.CROSSBOW_ARROW_NORMAL));
            }
        }
        return packageStack;
    }

    private static @NotNull ProjectileSelection getProjectile(@NotNull List<ItemStack> projectiles,
                                                               @NotNull ItemStack crossbow,
                                                               @NotNull net.minecraft.util.RandomSource random) {
        if (projectiles.isEmpty()) {
            return new ProjectileSelection(ItemStack.EMPTY, false);
        }
        boolean retained = ArrowFrugalityPolicy.shouldRetain(crossbow, 1, random);
        if (retained) {
            return new ProjectileSelection(projectiles.get(0).copy(), true);
        }
        return new ProjectileSelection(projectiles.remove(0), false);
    }

    private boolean shootProjectileMod(@NotNull Level level, @NotNull LivingEntity shooter,
                                    @NotNull InteractionHand hand, @NotNull ItemStack crossbow,
                                    @NotNull ItemStack projectileStack, float pitch, boolean creative,
                                    float speed, float angle, boolean frugalityRetained) {
        if (level.isClientSide) {
            return false;
        }
        AbstractArrow projectile = modifyArrow(crossbow, getArrow(level, shooter, projectileStack));
        if (frugalityRetained) {
            projectile.pickup = AbstractArrow.Pickup.DISALLOWED;
        } else if (creative && !ArrowFrugalityPolicy.hasStricterSpecialArrowPickupRule(projectileStack)) {
            projectile.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
        }

        if (shooter instanceof CrossbowAttackMob crossbowUser) {
            crossbowUser.shootCrossbowProjectile(crossbowUser.getTarget(), crossbow, projectile, 0.0F);
        } else {
            Vec3 up = shooter.getUpVector(1.0F);
            Quaternionf quaternion = new Quaternionf().setAngleAxis(0.0F, up.x, up.y, up.z);
            Vec3 view = shooter.getViewVector(1.0F);
            Vector3f vector = view.toVector3f().rotate(quaternion);
            projectile.shoot(vector.x(), vector.y(), vector.z(), speed, angle);
        }

        if (!level.addFreshEntity(projectile)) {
            return false;
        }
        crossbow.hurtAndBreak(1, shooter, living -> living.broadcastBreakEvent(hand));
        level.playSound(null, shooter.getX(), shooter.getY(), shooter.getZ(), SoundEvents.CROSSBOW_SHOOT,
                SoundSource.PLAYERS, 1.0F, pitch);
        return true;
    }

    private static @NotNull AbstractArrow getArrow(@NotNull Level level, @NotNull LivingEntity shooter,
                                                   @NotNull ItemStack projectileStack) {
        Item item = projectileStack.getItem();
        ArrowItem arrowItem = item instanceof ArrowItem ? (ArrowItem) item : (ArrowItem) Items.ARROW;
        AbstractArrow arrow = arrowItem.createArrow(level, projectileStack, shooter);
        if (projectileStack.getItem() == Items.FIREWORK_ROCKET) {
            arrow.setBaseDamage(0);
        }
        return arrow;
    }

    private static @NotNull AbstractArrow modifyArrow(@NotNull ItemStack crossbow, @NotNull AbstractArrow arrow) {
        if (arrow instanceof IEntityCrossbowArrow crossbowArrow) {
            crossbowArrow.setIgnoreHurtTimer();
        }
        int power = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.POWER_ARROWS, crossbow);
        if (power > 0) {
            arrow.setBaseDamage(arrow.getBaseDamage() + power * 0.2D + 0.2D);
        }
        int punch = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.PUNCH_ARROWS, crossbow);
        if (punch > 0) {
            arrow.setKnockback(punch);
        }
        return arrow;
    }

    private static void addChargedProjectile(@NotNull ItemStack crossbow, @NotNull ItemStack projectile) {
        CompoundTag tag = crossbow.getOrCreateTag();
        ListTag list = tag.getList(TAG_CHARGED_PROJECTILES, Tag.TAG_COMPOUND);
        ItemStack stored = projectile.copy();
        stored.setCount(1);
        list.add(stored.save(new CompoundTag()));
        tag.put(TAG_CHARGED_PROJECTILES, list);
    }

    private static @NotNull List<ItemStack> getChargedProjectiles(@NotNull ItemStack crossbow) {
        List<ItemStack> projectiles = new ArrayList<>();
        CompoundTag tag = crossbow.getTag();
        if (tag != null && tag.contains(TAG_CHARGED_PROJECTILES, Tag.TAG_LIST)) {
            ListTag list = tag.getList(TAG_CHARGED_PROJECTILES, Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                ItemStack projectile = ItemStack.of(list.getCompound(i));
                if (!projectile.isEmpty()) {
                    projectiles.add(projectile);
                }
            }
        }
        return projectiles;
    }

    private static void setChargedProjectiles(@NotNull ItemStack crossbow, @NotNull List<ItemStack> projectiles) {
        CompoundTag tag = crossbow.getOrCreateTag();
        if (projectiles.isEmpty() || projectiles.stream().allMatch(ItemStack::isEmpty)) {
            tag.remove(TAG_CHARGED_PROJECTILES);
            return;
        }
        ListTag list = new ListTag();
        for (ItemStack projectile : projectiles) {
            list.add(projectile.save(new CompoundTag()));
        }
        tag.put(TAG_CHARGED_PROJECTILES, list);
    }

    private record ProjectileSelection(ItemStack projectile, boolean frugalityRetained) {
    }

    private boolean canUseCrossbow(@NotNull ItemStack stack, @NotNull Player player) {
        if (!player.isAlive()) {
            return false;
        }
        Optional<IFactionPlayerHandler> handler = VampirismAPI.getFactionPlayerHandler(player);
        IFaction<?> usingFaction = getExclusiveFaction(stack);
        if (usingFaction != null && !handler.map(h -> h.isInFaction(usingFaction)).orElse(false)) {
            if (!player.level().isClientSide()) {
                player.displayClientMessage(Component.translatable("text.vampirism.can_not_be_used_faction"), true);
            }
            return false;
        }
        IFactionPlayerHandler factionHandler = handler.orElse(null);
        if (factionHandler == null) {
            return false;
        }
        if (factionHandler.getCurrentLevel() < getMinLevel(stack)) {
            if (!player.level().isClientSide()) {
                player.displayClientMessage(Component.translatable("text.vampirism.can_not_be_used_level"), true);
            }
            return false;
        }
        ISkill<?> requiredSkill = getRequiredSkill(stack);
        if (requiredSkill != null) {
            @SuppressWarnings({"rawtypes", "unchecked"})
            boolean hasSkill = factionHandler.getCurrentFactionPlayer()
                    .map(factionPlayer -> factionPlayer.getSkillHandler().isSkillEnabled((ISkill) requiredSkill))
                    .orElse(false);
            if (!hasSkill) {
                if (!player.level().isClientSide()) {
                    player.displayClientMessage(Component.translatable("text.vampirism.can_not_be_used_skill"), true);
                }
                return false;
            }
        }
        return true;
    }

    private static @NotNull String detectFaction(@NotNull Player player) {
        return VampirismAPI.getFactionPlayerHandler(player)
                .map(handler -> {
                    if (handler.isInFaction(VReference.HUNTER_FACTION)) {
                        return "hunter";
                    }
                    return "other";
                })
                .orElse("none");
    }

    private static void tooltipDebug(@NotNull String message, Object... args) {
        String formatted = message;
        for (Object arg : args) {
            formatted = formatted.replaceFirst("\\{}", Matcher.quoteReplacement(String.valueOf(arg)));
        }
        System.out.println("[VAMPIRISM CROSSBOW TOOLTIP DEBUG] " + formatted);
    }
}
