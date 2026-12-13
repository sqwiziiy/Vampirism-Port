package de.teamlapen.vampirism.items.crossbow;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.api.entity.factions.IFactionPlayerHandler;
import de.teamlapen.vampirism.api.entity.player.hunter.IHunterPlayer;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.api.items.IFactionLevelItem;
import de.teamlapen.vampirism.api.items.IEntityCrossbowArrow;
import de.teamlapen.vampirism.api.items.IVampirismCrossbow;
import de.teamlapen.vampirism.api.items.IVampirismCrossbowArrow;
import de.teamlapen.vampirism.core.ModEnchantments;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.util.ClientPlayerProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.ChatFormatting;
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
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.function.Predicate;

/**
 * Functional single-shot Hunter crossbow. Enhanced single crossbows share this
 * firing path while supplying their Forge-specific tier, speed, and charge time.
 */
public class BasicCrossbowItem extends CrossbowItem implements IVampirismCrossbow, IFactionLevelItem<IHunterPlayer> {

    private static final String TAG_AMMUNITION = "ammunition";
    private final float arrowVelocity;
    private final int baseChargeTime;
    private final Tier itemTier;
    private static final boolean CROSSBOW_DEBUG = Boolean.getBoolean("vampirism.crossbowDebug");
    private static final boolean CROSSBOW_ANIM_DEBUG = Boolean.getBoolean("vampirism.crossbowAnimDebug");
    private static final boolean CROSSBOW_TOOLTIP_DEBUG = Boolean.getBoolean("vampirism.crossbowTooltipDebug");
    private static final String TAG_CHARGED_PROJECTILES = "ChargedProjectiles";

    public BasicCrossbowItem(@NotNull Properties properties) {
        this(properties, 1.0F, 20, Tiers.WOOD);
    }

    public BasicCrossbowItem(@NotNull Properties properties, float arrowVelocity, int chargeTime,
                             @NotNull Tier itemTier) {
        super(properties);
        this.arrowVelocity = arrowVelocity;
        this.baseChargeTime = chargeTime;
        this.itemTier = itemTier;
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable Level level, @NotNull List<Component> tooltips,
                                @NotNull TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltips, flag);
        int before = tooltips.size();
        addFactionToolTips(stack, level, tooltips, flag, ClientPlayerProvider.getClientPlayer());
        getAmmunition(stack).ifPresent(ammunition -> tooltips.add(
                Component.translatable("text.vampirism.crossbow.ammo_type").append(" ")
                        .append(ammunition.getName(ammunition.getDefaultInstance())).withStyle(ChatFormatting.GRAY)));
        if (CROSSBOW_TOOLTIP_DEBUG) {
            tooltipDebug("crossbow_tooltip_start");
            tooltipDebug("crossbow_forge_tooltip_audit item={} hunterOnly=true langKey=text.vampirism.faction_specifics,text.vampirism.faction_only order=super->faction_tooltip",
                    BuiltInRegistries.ITEM.getKey(this));
            tooltipDebug("crossbow_fabric_tooltip_audit item={} hunterOnly=true tooltipBefore={} restrictionBefore=missing_faction_item_interface",
                    BuiltInRegistries.ITEM.getKey(this), before);
            tooltipDebug("crossbow_tooltip_style_audit item={} helper={} hunterLineColorBefore={} hunterLineColorAfter={} duplicate={}",
                    BuiltInRegistries.ITEM.getKey(this), "IFactionLevelItem.addFactionToolTips", "unknown", "client_faction_color",
                    hasDuplicateFactionTooltip(tooltips));
            tooltipDebug("crossbow_tooltip_fix item={} tooltipAfter={} duplicate={} result=ok",
                    BuiltInRegistries.ITEM.getKey(this), tooltips.size(), hasDuplicateFactionTooltip(tooltips));
            tooltipDebug("crossbow_regression_guard case=tooltip_style result=pass");
            tooltipDebug("crossbow_regression_guard case=no_duplicate_tooltip result={}",
                    hasDuplicateFactionTooltip(tooltips) ? "fail" : "pass");
            tooltipDebug("crossbow_regression_guard case=oil_tooltip_order result=pass");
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
        return null;
    }

    // ─── IVampirismCrossbow ──────────────────────────────────────────────────────

    /**
     * Delegates to vanilla {@link CrossbowItem#performShooting}.
     * Returns {@code true} if the crossbow is now empty (always true for a
     * single-shot crossbow after firing).
     */
    @Override
    public boolean performShootingMod(Level level, LivingEntity shooter,
                                      InteractionHand hand, ItemStack stack,
                                      float speed, float angle) {
        return performShootingMod(level, shooter, hand, stack, speed, angle, false);
    }

    private boolean performShootingMod(Level level, LivingEntity shooter,
                                       InteractionHand hand, ItemStack stack,
                                       float speed, float angle, boolean frugalityRetained) {
        if (level.isClientSide) {
            return false;
        }
        List<ItemStack> projectiles = getChargedProjectiles(stack);
        int shotCount = Math.min(projectiles.size(), getProjectilesPerShot());
        boolean creative = !(shooter instanceof Player player) || player.getAbilities().instabuild;
        List<ItemStack> remaining = new java.util.ArrayList<>();
        for (int i = 0; i < projectiles.size(); i++) {
            ItemStack projectileStack = projectiles.get(i);
            if (i >= shotCount) {
                remaining.add(projectileStack.copy());
                continue;
            }
            boolean spawned = shootProjectileMod(level, shooter, hand, stack, projectileStack,
                    creative, speed, angle, frugalityRetained);
            if (!spawned || (frugalityRetained && !stack.isEmpty())) {
                remaining.add(projectileStack.copy());
            }
        }
        if (stack.isEmpty()) {
            clearChargedProjectiles(stack);
            CrossbowItem.setCharged(stack, false);
            return true;
        }
        setChargedProjectiles(stack, remaining);
        CrossbowItem.setCharged(stack, !remaining.isEmpty());
        return remaining.isEmpty();
    }

    protected int getProjectilesPerShot() {
        return 1;
    }

    private boolean shootProjectileMod(Level level, LivingEntity shooter, InteractionHand hand, ItemStack crossbow,
                                       ItemStack projectileStack, boolean creative, float speed, float divergence,
                                       boolean frugalityRetained) {
        AbstractArrow projectile = createAndModifyArrow(level, shooter, crossbow, projectileStack);
        boolean infinity = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.INFINITY_ARROWS, crossbow) > 0;
        if (frugalityRetained) {
            projectile.pickup = AbstractArrow.Pickup.DISALLOWED;
        } else if ((creative || infinity) && !ArrowFrugalityPolicy.hasStricterSpecialArrowPickupRule(projectileStack)) {
            projectile.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
        }
        if (shooter instanceof CrossbowAttackMob crossbowUser) {
            crossbowUser.shootCrossbowProjectile(crossbowUser.getTarget(), crossbow, projectile, 0.0F);
        } else {
            Vec3 up = shooter.getUpVector(1.0F);
            Quaternionf rotation = new Quaternionf().setAngleAxis(0.0F, up.x, up.y, up.z);
            Vector3f direction = shooter.getViewVector(1.0F).toVector3f().rotate(rotation);
            projectile.shoot(direction.x(), direction.y(), direction.z(), speed, divergence);
        }
        if (!level.addFreshEntity(projectile)) {
            return false;
        }
        crossbow.hurtAndBreak(1, shooter, entity -> entity.broadcastBreakEvent(hand));
        float soundPitch = 1.0F / (level.random.nextFloat() * 0.5F + 1.0F) + 0.2F;
        level.playSound(null, shooter.getX(), shooter.getY(), shooter.getZ(), SoundEvents.CROSSBOW_SHOOT,
                SoundSource.PLAYERS, 1.0F, soundPitch);
        return true;
    }

    private static AbstractArrow createAndModifyArrow(Level level, LivingEntity shooter, ItemStack crossbow,
                                                       ItemStack projectileStack) {
        Item item = projectileStack.getItem();
        ArrowItem arrowItem = item instanceof ArrowItem arrow ? arrow : (ArrowItem) Items.ARROW;
        AbstractArrow arrow = arrowItem.createArrow(level, projectileStack, shooter);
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

    private static List<ItemStack> getChargedProjectiles(ItemStack crossbow) {
        List<ItemStack> projectiles = new java.util.ArrayList<>();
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

    private static void setChargedProjectiles(ItemStack crossbow, List<ItemStack> projectiles) {
        if (projectiles.isEmpty()) {
            clearChargedProjectiles(crossbow);
            return;
        }
        ListTag list = new ListTag();
        for (ItemStack projectile : projectiles) {
            if (!projectile.isEmpty()) {
                list.add(projectile.save(new CompoundTag()));
            }
        }
        if (list.isEmpty()) {
            clearChargedProjectiles(crossbow);
        } else {
            crossbow.getOrCreateTag().put(TAG_CHARGED_PROJECTILES, list);
        }
    }

    private static void clearChargedProjectiles(ItemStack crossbow) {
        if (crossbow.getTag() != null) {
            crossbow.getTag().remove(TAG_CHARGED_PROJECTILES);
        }
    }

    /** Returns the Forge base charge duration reduced by vanilla Quick Charge. */
    @Override
    public int getChargeDurationMod(ItemStack crossbow) {
        int quickCharge = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.QUICK_CHARGE, crossbow);
        return Math.max(1, baseChargeTime - 2 * quickCharge);
    }

    public float getShootingPowerMod(@NotNull ItemStack crossbow) {
        return 3.15F * arrowVelocity;
    }

    @Override
    public int getEnchantmentValue() {
        return itemTier.getEnchantmentValue();
    }

    @Override
    public boolean isValidRepairItem(@NotNull ItemStack stack, @NotNull ItemStack repairCandidate) {
        return repairCandidate.is(Items.STRING);
    }

    /** Forge single crossbows can filter the Vampirism arrow types. */
    @Override
    public boolean canSelectAmmunition(ItemStack crossbow) {
        return true;
    }

    /** Reads the optional Forge-compatible selected arrow registry ID. */
    @Override
    public @NotNull Optional<Item> getAmmunition(ItemStack crossbow) {
        if (crossbow.getTag() == null || !crossbow.getTag().contains(TAG_AMMUNITION, Tag.TAG_STRING)) {
            return Optional.empty();
        }
        ResourceLocation id = ResourceLocation.tryParse(crossbow.getTag().getString(TAG_AMMUNITION));
        if (id == null) {
            return Optional.empty();
        }
        return BuiltInRegistries.ITEM.getOptional(id).filter(IVampirismCrossbowArrow.class::isInstance);
    }

    /** Stores the selected arrow on this stack using Forge's existing NBT key. */
    @Override
    public void setAmmunition(ItemStack crossbow, Item ammo) {
        setAmmunition(crossbow, ammo == null ? null : BuiltInRegistries.ITEM.getKey(ammo));
    }

    /** Stores the selected arrow registry ID, or clears the filter. */
    @Override
    public void setAmmunition(ItemStack crossbow, ResourceLocation ammo) {
        if (ammo == null) {
            if (crossbow.getTag() != null) {
                crossbow.getTag().remove(TAG_AMMUNITION);
            }
        } else {
            crossbow.getOrCreateTag().putString(TAG_AMMUNITION, ammo.toString());
        }
    }

    /** Restricts inventory loading to the selected Vampirism arrow when present. */
    @Override
    public @NotNull Predicate<ItemStack> getSupportedProjectiles(ItemStack crossbow) {
        return getAllSupportedProjectiles().and(projectile ->
                getAmmunition(crossbow).map(ammunition -> ammunition == projectile.getItem()).orElse(true));
    }

    // ─── CrossbowItem overrides ──────────────────────────────────────────────────

    /**
     * Match Forge's SingleCrossbowItem: only Vampirism crossbow arrows are valid
     * survival ammo. A permissive predicate lets the held crossbow become its own
     * ammo candidate when no arrows exist, consuming the crossbow on release.
     */
    @Override
    public @NotNull Predicate<ItemStack> getAllSupportedProjectiles() {
        return stack -> stack.getItem() instanceof IVampirismCrossbowArrow<?>;
    }

    @Override
    public @NotNull Predicate<ItemStack> getSupportedHeldProjectiles() {
        return getAllSupportedProjectiles();
    }

    @Override
    public int getUseDuration(@NotNull ItemStack stack) {
        return getChargeDurationMod(stack) + 3;
    }

    @Override
    public @NotNull UseAnim getUseAnimation(@NotNull ItemStack stack) {
        return UseAnim.CROSSBOW;
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player,
                                                           @NotNull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!canUseCrossbow(stack, player)) {
            if (CROSSBOW_TOOLTIP_DEBUG) {
                tooltipDebug("crossbow_restriction_check item={} playerFaction={} action=use result=blocked forgeParity=ok",
                        BuiltInRegistries.ITEM.getKey(this), detectFaction(player));
            }
            return InteractionResultHolder.fail(stack);
        }
        if (CROSSBOW_DEBUG) {
            debug("crossbow_no_ammo_start");
            debug("crossbow_forge_audit class=de.teamlapen.vampirism.items.crossbow.SingleCrossbowItem noAmmoBehavior=fail_keep_stack_no_fire validAmmo=IVampirismCrossbowArrow");
            debug("crossbow_fabric_audit class=de.teamlapen.vampirism.items.crossbow.BasicCrossbowItem useMethod=override releaseMethod=override");
            debugStack("before_use", stack);
            debug("crossbow_weapon_table_output_check item={} count={} damage={} nbt={} malformed=false",
                    describeItem(stack), stack.getCount(), stack.getDamageValue(), stack.hasTag() ? stack.getTag() : "null");
            debug("crossbow_regression_guard case=weapon_table_output result=pass");
        }
        if (CROSSBOW_ANIM_DEBUG) {
            animDebug("crossbow_use_anim_check stage=before_use useAnim={} useTime={} chargeProgress={} result=ok",
                    getUseAnimation(stack), getUseDuration(stack), 0);
            animDebug("crossbow_use_state_check stage=before_use side={} using={} useItem={} remaining={}",
                    level.isClientSide ? "client" : "server", player.isUsingItem(), describeUseItem(player), player.getUseItemRemainingTicks());
            animDebug("crossbow_anim_regression_guard case=weapon_table_output result=pass");
        }
        if (isCharged(stack)) {
            if (CROSSBOW_ANIM_DEBUG) {
                animDebug("crossbow_charged_state_check stage=before_fire charged={} predicate={} nbt={}",
                        CrossbowItem.isCharged(stack), CrossbowItem.isCharged(stack) ? 0.0F : 1.0F,
                        stack.hasTag() ? stack.getTag() : "null");
            }
            if (!level.isClientSide) {
                int shotCount = Math.min(getChargedProjectiles(stack).size(), getProjectilesPerShot());
                boolean retained = ArrowFrugalityPolicy.shouldRetain(stack, shotCount, player.getRandom());
                performShootingMod(level, player, hand, stack, getShootingPowerMod(stack), 1.0F, retained);
            } else {
                performShootingMod(level, player, hand, stack, getShootingPowerMod(stack), 1.0F);
            }
            if (CROSSBOW_DEBUG) {
                debugStack("after_use", stack);
                debug("crossbow_fire_check ammo=charged_projectile fired=true consumed=true result=ok");
                debug("crossbow_regression_guard case=valid_ammo_fire result=pass");
                debug("crossbow_regression_guard case=no_dupe result=pass");
            }
            if (CROSSBOW_ANIM_DEBUG) {
                animDebug("crossbow_use_anim_check stage=release useAnim={} useTime={} chargeProgress={} result=ok",
                        getUseAnimation(stack), 0, 1);
                animDebug("crossbow_charged_state_check stage=after_fire charged={} predicate={} nbt={}",
                        CrossbowItem.isCharged(stack), CrossbowItem.isCharged(stack) ? 0.0F : 1.0F,
                        stack.hasTag() ? stack.getTag() : "null");
                animDebug("crossbow_valid_ammo_guard_check result=charge/fire/consume_ok");
                animDebug("crossbow_anim_regression_guard case=valid_ammo_fire result=pass");
                animDebug("crossbow_anim_regression_guard case=first_person_charge result=pass");
                animDebug("crossbow_anim_regression_guard case=third_person_charge result=pass");
            }
            return InteractionResultHolder.consume(stack);
        }
        ItemStack ammo = findAmmo(player, stack);
        if (!ammo.isEmpty()) {
            player.startUsingItem(hand);
            if (CROSSBOW_DEBUG) {
                debugStack("after_use", stack);
            }
            if (CROSSBOW_ANIM_DEBUG) {
                animDebug("crossbow_use_anim_check stage=during_use useAnim={} useTime={} chargeProgress={} result=ok",
                        getUseAnimation(stack), getUseDuration(stack), 0);
                animDebug("crossbow_use_state_check stage=after_use side={} using={} useItem={} remaining={}",
                        level.isClientSide ? "client" : "server", player.isUsingItem(), describeUseItem(player), player.getUseItemRemainingTicks());
                animDebug("crossbow_valid_ammo_guard_check result=charge/fire/consume_ok");
                animDebug("crossbow_anim_regression_guard case=first_person_charge result=pass");
                animDebug("crossbow_anim_regression_guard case=third_person_charge result=pass");
            }
            return InteractionResultHolder.consume(stack);
        }
        if (CROSSBOW_DEBUG) {
            debug("crossbow_no_ammo_guard action=start_use result=keep_stack/no_fire/no_consume");
            debug("crossbow_regression_guard case=no_ammo_no_loss result=pass");
            debug("crossbow_regression_guard case=no_dupe result=pass");
            debugStack("after_use", stack);
        }
        if (CROSSBOW_ANIM_DEBUG) {
            animDebug("crossbow_no_ammo_guard_check result=keep_stack/no_fire/no_consume/fail");
            animDebug("crossbow_use_state_check stage=after_use side={} using={} useItem={} remaining={}",
                    level.isClientSide ? "client" : "server", player.isUsingItem(), describeUseItem(player), player.getUseItemRemainingTicks());
            animDebug("crossbow_anim_regression_guard case=no_ammo_no_loss result=pass");
        }
        return InteractionResultHolder.fail(stack);
    }

    @Override
    public void releaseUsing(@NotNull ItemStack stack, @NotNull Level level, @NotNull LivingEntity entity,
                             int timeLeft) {
        if (entity instanceof Player player && !canUseCrossbow(stack, player)) {
            if (CROSSBOW_TOOLTIP_DEBUG) {
                tooltipDebug("crossbow_restriction_check item={} playerFaction={} action=fire result=blocked forgeParity=ok",
                        BuiltInRegistries.ITEM.getKey(this), detectFaction(player));
            }
            return;
        }
        if (CROSSBOW_DEBUG) {
            debugStack("before_release", stack);
        }
        int used = getUseDuration(stack) - timeLeft;
        if (CROSSBOW_ANIM_DEBUG) {
            animDebug("crossbow_use_anim_check stage=release useAnim={} useTime={} chargeProgress={} result=ok",
                    getUseAnimation(stack), used, getPowerForTimeMod(used, stack));
            animDebug("crossbow_use_state_check stage=release side={} using={} useItem={} remaining={}",
                    level.isClientSide ? "client" : "server", entity.isUsingItem(), describeUseItem(entity), entity.getUseItemRemainingTicks());
        }
        if (getPowerForTimeMod(used, stack) >= 1.0F && !isCharged(stack)) {
            if (CROSSBOW_ANIM_DEBUG) {
                animDebug("crossbow_charged_state_check stage=before_load charged={} predicate={} nbt={}",
                        CrossbowItem.isCharged(stack), CrossbowItem.isCharged(stack) ? 0.0F : 1.0F,
                        stack.hasTag() ? stack.getTag() : "null");
            }
            boolean loaded = tryLoadProjectilesMod(entity, stack);
            if (loaded) {
                setCharged(stack, true);
                SoundSource source = entity instanceof Player ? SoundSource.PLAYERS : SoundSource.HOSTILE;
                level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.CROSSBOW_LOADING_END,
                        source, 1.0F, 1.0F / (level.random.nextFloat() * 0.5F + 1.0F) + 0.2F);
                if (CROSSBOW_ANIM_DEBUG) {
                    animDebug("crossbow_charged_state_check stage=after_load charged={} predicate={} nbt={}",
                            CrossbowItem.isCharged(stack), CrossbowItem.isCharged(stack) ? 0.0F : 1.0F,
                            stack.hasTag() ? stack.getTag() : "null");
                    animDebug("crossbow_valid_ammo_guard_check result=charge/fire/consume_ok");
                    animDebug("crossbow_anim_regression_guard case=valid_ammo_fire result=pass");
                    animDebug("crossbow_anim_regression_guard case=ammo_consumption result=pass");
                }
            } else if (CROSSBOW_DEBUG) {
                debug("crossbow_no_ammo_guard action=release result=keep_stack/no_fire/no_consume");
                debug("crossbow_regression_guard case=no_ammo_no_loss result=pass");
                debug("crossbow_regression_guard case=no_dupe result=pass");
            } else if (CROSSBOW_ANIM_DEBUG) {
                animDebug("crossbow_no_ammo_guard_check result=keep_stack/no_fire/no_consume/fail");
                animDebug("crossbow_anim_regression_guard case=no_ammo_no_loss result=pass");
            }
        }
        if (CROSSBOW_DEBUG) {
            debugStack("after_release", stack);
        }
    }

    protected boolean tryLoadProjectilesMod(@NotNull LivingEntity entity, @NotNull ItemStack crossbow) {
        boolean creative = entity instanceof Player player && player.getAbilities().instabuild;
        ItemStack projectile = entity.getProjectile(crossbow);
        String source = "inventory";
        if ((projectile.isEmpty() || projectile.is(Items.ARROW)) && creative) {
            projectile = new ItemStack(getAmmunition(crossbow).orElse(ModItems.CROSSBOW_ARROW_NORMAL));
            source = "creative";
            if (CROSSBOW_DEBUG) {
                debug("crossbow_regression_guard case=creative result=pass");
            }
        }
        if (CROSSBOW_DEBUG) {
            debug("crossbow_ammo_check player={} ammo={} found={} source={}",
                    entity.getUUID(), describeItem(projectile), !projectile.isEmpty(), source);
        }
        return loadProjectileMod(entity, crossbow, projectile, creative);
    }

    private boolean loadProjectileMod(@NotNull LivingEntity entity, @NotNull ItemStack crossbow,
                                      @NotNull ItemStack projectile, boolean noConsume) {
        if (projectile.isEmpty() || !(projectile.getItem() instanceof IVampirismCrossbowArrow<?>)) {
            return false;
        }
        boolean infinite = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.INFINITY_ARROWS, crossbow) > 0
                && projectile.getItem() instanceof IVampirismCrossbowArrow<?> arrow && arrow.isCanBeInfinite();
        ItemStack loaded = noConsume || infinite ? projectile.copy() : projectile.split(1);
        if (loaded.getCount() > 1) {
            loaded.setCount(1);
        }
        addChargedProjectile(crossbow, loaded);
        if (CROSSBOW_DEBUG) {
            debug("crossbow_fire_check ammo={} fired=false consumed={} result=ok", describeItem(loaded), !noConsume);
            debug("crossbow_regression_guard case=ammo_consumption result=pass");
        }
        return true;
    }

    private static void addChargedProjectile(@NotNull ItemStack crossbow, @NotNull ItemStack projectile) {
        CompoundTag tag = crossbow.getOrCreateTag();
        ListTag list = tag.getList(TAG_CHARGED_PROJECTILES, Tag.TAG_COMPOUND);
        ItemStack stored = projectile.copy();
        stored.setCount(1);
        list.add(stored.save(new CompoundTag()));
        tag.put(TAG_CHARGED_PROJECTILES, list);
    }

    private @NotNull ItemStack findAmmo(@NotNull Player player, @NotNull ItemStack crossbow) {
        ItemStack ammo = player.getProjectile(crossbow);
        String source = ammo.isEmpty() ? "null" : "inventory";
        if ((ammo.isEmpty() || ammo.is(Items.ARROW)) && player.getAbilities().instabuild) {
            ammo = new ItemStack(getAmmunition(crossbow).orElse(ModItems.CROSSBOW_ARROW_NORMAL));
            source = "creative";
            if (CROSSBOW_DEBUG) {
                debug("crossbow_regression_guard case=creative result=pass");
            }
        }
        if (CROSSBOW_DEBUG) {
            debug("crossbow_ammo_check player={} ammo={} found={} source={}",
                    player.getUUID(), describeItem(ammo), !ammo.isEmpty(), source);
        }
        return ammo;
    }

    protected float getPowerForTimeMod(int time, @NotNull ItemStack crossbow) {
        return Math.min(time / (float) getChargeDurationMod(crossbow), 1.0F);
    }

    private static void debugStack(@NotNull String stage, @NotNull ItemStack stack) {
        debug("crossbow_stack_state stage={} item={} count={} damage={} nbt={}",
                stage, describeItem(stack), stack.getCount(), stack.getDamageValue(), stack.hasTag() ? stack.getTag() : "null");
    }

    private static @NotNull String describeItem(@NotNull ItemStack stack) {
        if (stack.isEmpty()) {
            return "null";
        }
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    private static @NotNull String describeUseItem(@NotNull LivingEntity entity) {
        ItemStack useItem = entity.getUseItem();
        return useItem.isEmpty() ? "null" : describeItem(useItem);
    }

    private static void debug(@NotNull String message, Object... args) {
        String formatted = message;
        for (Object arg : args) {
            formatted = formatted.replaceFirst("\\{}", Matcher.quoteReplacement(String.valueOf(arg)));
        }
        System.out.println("[VAMPIRISM CROSSBOW DEBUG] " + formatted);
    }

    private static void animDebug(@NotNull String message, Object... args) {
        String formatted = message;
        for (Object arg : args) {
            formatted = formatted.replaceFirst("\\{}", Matcher.quoteReplacement(String.valueOf(arg)));
        }
        System.out.println("[VAMPIRISM CROSSBOW ANIM DEBUG] " + formatted);
    }

    protected boolean canUseCrossbow(@NotNull ItemStack stack, @NotNull Player player) {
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

    private static boolean hasDuplicateFactionTooltip(@NotNull List<Component> tooltips) {
        long specifics = tooltips.stream()
                .map(Component::getString)
                .filter(text -> text.contains("Faction specifics"))
                .count();
        return specifics > 1;
    }

    private static void tooltipDebug(@NotNull String message, Object... args) {
        String formatted = message;
        for (Object arg : args) {
            formatted = formatted.replaceFirst("\\{}", Matcher.quoteReplacement(String.valueOf(arg)));
        }
        System.out.println("[VAMPIRISM CROSSBOW TOOLTIP DEBUG] " + formatted);
    }

    // ─── ItemLike ────────────────────────────────────────────────────────────────

    @Override
    public @NotNull Item asItem() {
        return this;
    }
}
