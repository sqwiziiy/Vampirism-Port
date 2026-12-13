package de.teamlapen.vampirism.items;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import com.google.common.collect.Streams;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.api.items.IBloodChargeable;
import de.teamlapen.vampirism.api.items.IFactionExclusiveItem;
import de.teamlapen.vampirism.api.items.IFactionLevelItem;
import de.teamlapen.vampirism.api.items.IItemWithTier;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModRefinements;
import de.teamlapen.vampirism.core.ModTags;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.entity.player.vampire.skills.VampireSkills;
import de.teamlapen.vampirism.particle.GenericParticleOptions;
import de.teamlapen.vampirism.core.ModParticles;
import de.teamlapen.vampirism.util.DamageHandler;
import de.teamlapen.vampirism.util.Helper;
import de.teamlapen.vampirism.util.ClientPlayerProvider;
import de.teamlapen.vampirism.util.ToolMaterial;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.item.v1.FabricItem;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

public abstract class VampirismVampireSwordItem extends VampirismSwordItem
        implements IBloodChargeable, IFactionExclusiveItem, IFactionLevelItem<IVampirePlayer>, FabricItem {

    public static final String DO_NOT_NAME_STRING = "DO_NOT_NAME";

    private static final String KEY_CHARGED = "charged";
    private static final String KEY_TRAINED = "trained";
    private static final String KEY_LEVEL_CACHE = "vampire-level-cache";
    private static final String KEY_DONT_NAME = "dont_name";
    private static final float MIN_STRENGTH = 0.2F;

    private final float trainedAttackSpeedIncrease;

    public VampirismVampireSwordItem(@NotNull VampireSwordMaterial material, int attackDamage, @NotNull Properties properties) {
        super(material, attackDamage, material.getSpeed(), properties);
        this.trainedAttackSpeedIncrease = material.getTrainedSpeedIncrease();
    }

    @Environment(EnvType.CLIENT)
    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable Level level, @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
        tooltip.add(Component.translatable("text.vampirism.sword_charged")
                .append(Component.literal(" " + (int) Math.ceil(getChargePercentage(stack) * 100F) + "%"))
                .withStyle(ChatFormatting.DARK_AQUA));
        tooltip.add(Component.translatable("text.vampirism.sword_trained")
                .append(Component.literal(" " + (int) Math.ceil(getTrained(stack) * 100F) + "%"))
                .withStyle(ChatFormatting.DARK_AQUA));
        super.appendHoverText(stack, level, tooltip, flag);
        this.addFactionToolTips(stack, level, tooltip, flag, ClientPlayerProvider.getClientPlayer());
    }

    @Override
    public boolean canBeCharged(@NotNull ItemStack stack) {
        return getChargePercentage(stack) < 1F;
    }

    @Override
    public int charge(@NotNull ItemStack stack, int amount) {
        float factor = getChargingFactor(stack);
        if (factor <= 0F || amount <= 0) {
            return 0;
        }
        float charge = getChargePercentage(stack);
        float actual = Math.min(factor * amount, 1F - charge);
        setCharged(stack, charge + actual);
        return (int) (actual / factor);
    }

    public void doNotName(@NotNull ItemStack stack) {
        stack.getOrCreateTag().putByte(KEY_DONT_NAME, Byte.MAX_VALUE);
    }

    @Override
    public @Nullable IFaction<?> getExclusiveFaction(@NotNull ItemStack stack) {
        return VReference.VAMPIRE_FACTION;
    }

    @Override
    public int getMinLevel(@NotNull ItemStack stack) {
        return 0;
    }

    @Override
    public @Nullable ISkill<IVampirePlayer> getRequiredSkill(@NotNull ItemStack stack) {
        return null;
    }

    @Override
    public int getUseDuration(@NotNull ItemStack stack) {
        return 40;
    }

    @Override
    public @NotNull ItemStack finishUsingItem(@NotNull ItemStack stack, @NotNull Level level, @NotNull LivingEntity entity) {
        // FABRIC API RULE 1: Server-side only logic
        if (!level.isClientSide && entity instanceof Player player) {
            VampirePlayer.getOpt(player).ifPresent(vampire -> {
                int amount = isBloodChargeSpeedRefined(vampire)
                        ? VampirismConfig.BALANCE.vrBloodChargeSpeedMod.get()
                        : 2;
                if (player.isCreative() || vampire.useBlood(amount, false)) {
                    charge(stack, amount * VReference.FOOD_TO_FLUID_BLOOD);
                    // FABRIC API RULE 2: setChanged() after NBT changes (Vanilla Minecraft API)
                    player.getInventory().setChanged();
                    // CRITICAL: Sync to client for immediate UI update
                    player.inventoryMenu.broadcastChanges();
                }
            });
            if (getChargePercentage(stack) == 1F) {
                tryName(stack, player);
            }
        }
        return stack;
    }

    @Override
    public boolean hurtEnemy(@NotNull ItemStack stack, @NotNull LivingEntity target, @NotNull LivingEntity attacker) {
        // FABRIC API RULE 1: Server-side only logic for training increment
        if (!attacker.level().isClientSide) {
            if (attacker instanceof Player player && !Helper.isVampire(target)
                    && !target.getType().is(ModTags.Entities.IGNORE_VAMPIRE_SWORD_FINISHER)) {
                double threshold = VampirismConfig.BALANCE.vsSwordFinisherMaxHealth.get()
                        * VampirePlayer.getOpt(player).map(vampire -> vampire.getSkillHandler().isSkillEnabled(VampireSkills.SWORD_FINISHER)
                                ? (vampire.getSkillHandler().isRefinementEquipped(ModRefinements.SWORD_FINISHER.get())
                                ? VampirismConfig.BALANCE.vrSwordFinisherThresholdMod.get() : 1.0D)
                                : 0.0D).orElse(0.0D);
                List<IItemWithTier.TIER> hunterCoatArmor = Streams.stream(target.getArmorSlots())
                        .filter(armor -> armor.getItem() instanceof HunterCoatItem)
                        .map(armor -> ((HunterCoatItem) armor.getItem()).getVampirismTier())
                        .toList();
                if (hunterCoatArmor.size() == 4) {
                    IItemWithTier.TIER level = hunterCoatArmor.stream()
                            .min(java.util.Comparator.comparingInt(Enum::ordinal))
                            .orElse(IItemWithTier.TIER.NORMAL);
                    threshold *= 1.0D - switch (level) {
                        case NORMAL -> 0.25D;
                        case ENHANCED -> 0.30D;
                        case ULTIMATE -> 0.35D;
                    };
                }
                if (threshold > 0.0D && target.getHealth() <= target.getMaxHealth() * threshold) {
                    DamageHandler.hurtModded(target,
                            sources -> sources.getPlayerAttackWithBypassArmor(player), 10000.0F);
                    Vec3 center = Vec3.atLowerCornerOf(target.blockPosition()).add(0.0D, target.getBbHeight() / 2.0D, 0.0D);
                    ModParticles.spawnParticlesServer(target.level(),
                            new GenericParticleOptions(new ResourceLocation("minecraft", "effect_4"), 12, 0xE02020),
                            center.x, center.y, center.z, 15, 0.5D, 0.5D, 0.5D, 0.0D);
                }
            }

            if (target.getHealth() <= 0.0F && Helper.isVampire(attacker)) {
                float trained = getTrained(stack, attacker);
                int exp = target instanceof Player ? 10 : 5;
                float newTrained = exp / 5F * (1.0F - trained) / 15F;
                if (attacker instanceof Player player && isSwordTrainingRefined(player)) {
                    newTrained *= VampirismConfig.BALANCE.vrSwordTrainingSpeedMod.get().floatValue();
                }
                setTrained(stack, attacker, trained + newTrained);
            }

            setCharged(stack, getChargePercentage(stack) - getChargeUsage());
            
            // FABRIC API RULE 2: setChanged() after NBT changes (Vanilla Minecraft API)
            if (attacker instanceof Player player) {
                player.getInventory().setChanged();
                // CRITICAL: Sync to client for immediate UI update
                player.inventoryMenu.broadcastChanges();
            }
        }
        return super.hurtEnemy(stack, target, attacker);
    }

    @Override
    public void inventoryTick(@NotNull ItemStack stack, @NotNull Level level, @NotNull Entity entity, int slot, boolean selected) {
        if (!level.isClientSide && entity instanceof LivingEntity living) {
            updateLevelCache(stack, living);
        }
        super.inventoryTick(stack, level, entity, slot, selected);
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player, @NotNull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        return VampirePlayer.getOpt(player).map(vampire -> {
            if (vampire.getLevel() == 0) {
                return InteractionResultHolder.pass(stack);
            }
            int amount = isBloodChargeSpeedRefined(vampire)
                    ? VampirismConfig.BALANCE.vrBloodChargeSpeedMod.get()
                    : 2;
            if (canBeCharged(stack)
                    && player.isShiftKeyDown()
                    && vampire.getSkillHandler().isSkillEnabled(VampireSkills.BLOOD_CHARGE)
                    && (player.isCreative() || vampire.getBloodLevel() >= amount)) {
                player.startUsingItem(hand);
                return new InteractionResultHolder<>(InteractionResult.SUCCESS, stack);
            }
            return InteractionResultHolder.pass(stack);
        }).orElse(InteractionResultHolder.pass(stack));
    }

    @Override
    public @NotNull Multimap<Attribute, AttributeModifier> getAttributeModifiers(@NotNull ItemStack stack, @NotNull EquipmentSlot slot) {
        Multimap<Attribute, AttributeModifier> modifiers = HashMultimap.create();
        if (slot == EquipmentSlot.MAINHAND) {
            modifiers.put(Attributes.ATTACK_DAMAGE, new AttributeModifier(
                    BASE_ATTACK_DAMAGE_UUID,
                    "Weapon modifier",
                    this.getDamage() + getAttackDamageModifier(stack),
                    AttributeModifier.Operation.ADDITION));
            modifiers.put(Attributes.ATTACK_SPEED, new AttributeModifier(
                    BASE_ATTACK_SPEED_UUID,
                    "Weapon modifier",
                    this.getTier().getSpeed() + getSpeedModifier(stack),
                    AttributeModifier.Operation.ADDITION));
        }
        return modifiers;
    }

    public @NotNull Multimap<Attribute, AttributeModifier> getAttributeModifiers(@NotNull EquipmentSlot slot,
                                                                                  @NotNull ItemStack stack,
                                                                                  @NotNull LivingEntity entity) {
        return getAttributeModifiers(stack, slot);
    }

    @Override
    public boolean allowNbtUpdateAnimation(Player player, InteractionHand hand, ItemStack oldStack, ItemStack newStack) {
        return false;
    }

    @Override
    public boolean allowContinuingBlockBreaking(Player player, ItemStack oldStack, ItemStack newStack) {
        return true;
    }

    public boolean isFullyCharged(@NotNull ItemStack stack) {
        return getChargePercentage(stack) == 1F;
    }

    public void setCharged(@NotNull ItemStack stack, float value) {
        // FABRIC API RULE 3: Use vanilla NBT (stack.getOrCreateNbt())
        // FABRIC API RULE 4: Lazy initialization - only write if value changed
        float clamped = Mth.clamp(value, 0F, 1F);
        CompoundTag nbt = stack.getOrCreateTag();
        
        // Lazy initialization: check if value actually changed
        if (!nbt.contains(KEY_CHARGED, Tag.TAG_FLOAT) || Math.abs(nbt.getFloat(KEY_CHARGED) - clamped) > 0.0001F) {
            nbt.putFloat(KEY_CHARGED, clamped);
            // Note: setChanged() and broadcastChanges() are called by the caller (hurtEnemy, finishUsingItem)
        }
    }

    public void setTrained(@NotNull ItemStack stack, @NotNull LivingEntity player, float value) {
        CompoundTag tag = stack.getOrCreateTag();
        CompoundTag trainedTag = tag.contains(KEY_TRAINED, Tag.TAG_COMPOUND)
                ? tag.getCompound(KEY_TRAINED)
                : new CompoundTag();

        float clamped = Mth.clamp(value, 0F, 1F);
        String uuidKey = player.getUUID().toString();

        // Пишем только если значение реально поменялось
        if (!trainedTag.contains(uuidKey, Tag.TAG_FLOAT) || Math.abs(trainedTag.getFloat(uuidKey) - clamped) > 0.0001F) {
            trainedTag.putFloat(uuidKey, clamped);
            tag.put(KEY_TRAINED, trainedTag);

            if (player instanceof Player p && !p.level().isClientSide) {
                p.getInventory().setChanged();
                p.inventoryMenu.broadcastChanges(); // Принудительно пушим клиенту весь инвентарь
            }
        }
    }

    public void tryName(@NotNull ItemStack stack, @NotNull Player player) {
        // NameSwordScreen and its packet are not ported yet.
    }


    protected float getAttackDamageModifier(@NotNull ItemStack stack) {
        return (getChargePercentage(stack) > 0F ? 1F : MIN_STRENGTH) + getLevelTrainingDamageModifier(stack);
    }

    protected float getSpeedModifier(@NotNull ItemStack stack) {
        return getTrained(stack) * this.trainedAttackSpeedIncrease;
    }

    @Override
    public float getChargePercentage(@NotNull ItemStack stack) {
        return stack.hasTag() ? Mth.clamp(stack.getTag().getFloat(KEY_CHARGED), 0F, 1F) : 0F;
    }

    protected float getTrained(@NotNull ItemStack stack) {
        return getHighestStoredTrained(stack);
    }

    protected float getTrained(@NotNull ItemStack stack, @Nullable LivingEntity player) {
        if (player == null) {
            return getTrained(stack);
        }
        
        if (!stack.hasTag()) return 0F;
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(KEY_TRAINED, Tag.TAG_COMPOUND)) return 0F;

        CompoundTag trainedTag = tag.getCompound(KEY_TRAINED);
        String uuid = player.getUUID().toString();

        if (!trainedTag.contains(uuid, Tag.TAG_FLOAT)) return 0F;
        return trainedTag.getFloat(uuid);
    }

    protected abstract float getChargeUsage();

    protected abstract float getChargingFactor(ItemStack stack);

    public boolean refreshCachedState(@NotNull ItemStack stack, @NotNull LivingEntity living) {
        return updateLevelCache(stack, living);
    }

    private boolean updateLevelCache(@NotNull ItemStack stack, @NotNull LivingEntity living) {
        if (living.level().isClientSide) {
            return false;
        }
        
        int level = living instanceof Player player
                ? VampirePlayer.getOpt(player).map(VampirePlayer::getLevel).orElse(0)
                : Helper.isVampire(living) ? 1 : 0;
        
        CompoundTag tag = stack.getOrCreateTag();
        
        if (!tag.contains(KEY_LEVEL_CACHE, Tag.TAG_INT) || tag.getInt(KEY_LEVEL_CACHE) != level) {
            tag.putInt(KEY_LEVEL_CACHE, level);
            
            if (living instanceof Player player) {
                player.getInventory().setChanged();
                player.inventoryMenu.broadcastChanges();
            }
            return true;
        }
        return false;
    }

    @Nullable
    private static Float getStoredTrained(@NotNull ItemStack stack, @NotNull UUID playerId) {
        CompoundTag trained = stack.getTagElement(KEY_TRAINED);
        String key = playerId.toString();
        return trained != null && trained.contains(key, Tag.TAG_FLOAT)
                ? Mth.clamp(trained.getFloat(key), 0F, 1F)
                : null;
    }

    private static float getHighestStoredTrained(@NotNull ItemStack stack) {
        CompoundTag trained = stack.getTagElement(KEY_TRAINED);
        if (trained == null) {
            return 0F;
        }
        float fallback = 0F;
        for (String key : trained.getAllKeys()) {
            if (trained.contains(key, Tag.TAG_FLOAT)) {
                fallback = Math.max(fallback, trained.getFloat(key));
            }
        }
        return Mth.clamp(fallback, 0F, 1F);
    }


    private float getLevelTrainingDamageModifier(@NotNull ItemStack stack) {
        CompoundTag tag = stack.getTag();
        int cachedLevel = tag == null ? 0 : tag.getInt(KEY_LEVEL_CACHE);
        int maxLevel = VReference.VAMPIRE_FACTION == null ? 14 : Math.max(1, VReference.VAMPIRE_FACTION.getHighestReachableLevel());
        return getTrained(stack) * Mth.clamp(cachedLevel / (float) maxLevel, 0F, 1F);
    }

    private static boolean isBloodChargeSpeedRefined(@NotNull VampirePlayer vampire) {
        return ModRefinements.BLOOD_CHARGE_SPEED != null
                && vampire.getSkillHandler().isRefinementEquipped(ModRefinements.BLOOD_CHARGE_SPEED.get());
    }

    private static boolean isSwordTrainingRefined(@NotNull Player player) {
        return ModRefinements.SWORD_TRAINED_AMOUNT != null
                && VampirePlayer.getOpt(player)
                        .map(VampirePlayer::getSkillHandler)
                        .map(handler -> handler.isRefinementEquipped(ModRefinements.SWORD_TRAINED_AMOUNT.get()))
                        .orElse(false);
    }

    /**
     * DEPRECATED: Use player.getInventory().setChanged() directly instead.
     * This method is kept for compatibility but should not be used in new code.
     *
     * FABRIC API RULE 2: Always call setChanged() after NBT changes to ensure persistence.
     */
    @Deprecated
    private static void markStackChanged(@NotNull ItemStack stack, @NotNull LivingEntity holder) {
        if (holder instanceof Player player) {
            // Vanilla Minecraft API: setChanged() is the correct way to mark inventory changes
            player.getInventory().setChanged();
            // Sync to client for UI updates
            player.containerMenu.broadcastChanges();
        }
    }

    public static class VampireSwordMaterial extends ToolMaterial.Tiered {
        private final float trainedSpeedIncrease;

        public VampireSwordMaterial(IItemWithTier.TIER tier, int level, int uses, float speed, float damage,
                                    int enchantmentValue, Supplier<Ingredient> repairIngredient,
                                    float trainedSpeedIncrease) {
            super(tier, level, uses, speed, damage, enchantmentValue, repairIngredient);
            this.trainedSpeedIncrease = trainedSpeedIncrease;
        }

        public float getTrainedSpeedIncrease() {
            return trainedSpeedIncrease;
        }
    }
}
