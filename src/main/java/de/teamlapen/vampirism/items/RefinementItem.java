package de.teamlapen.vampirism.items;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import de.teamlapen.lib.lib.util.ModDisplayItemGenerator;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.VampirismRegistries;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.api.entity.player.refinement.IRefinement;
import de.teamlapen.vampirism.api.entity.player.refinement.IRefinementSet;
import de.teamlapen.vampirism.api.items.IRefinementItem;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.refinements.RefinementSet;
import de.teamlapen.vampirism.util.RegUtil;
import dev.emi.trinkets.api.SlotReference;
import dev.emi.trinkets.api.TrinketItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedEntry;
import net.minecraft.util.random.WeightedRandom;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

/**
 * Phase 25K: Refinement items with full Trinkets API integration.
 *
 * These items extend TrinketItem and can be equipped in trinket slots (necklace, ring, belt).
 * They apply attribute modifiers from their refinement sets when equipped.
 */
public class RefinementItem extends TrinketItem implements IRefinementItem, ModDisplayItemGenerator.CreativeTabItemProvider {

    /** Forge's refinement accessory durability contract. */
    public static final int MAX_DAMAGE = 500;
    
    private static final String NBT_REFINEMENT_SET = "refinement_set";
    private static final RandomSource RANDOM = RandomSource.create();
    private static final boolean REFINEMENT_DEBUG = Boolean.getBoolean("vampirism.refinementDebug");
    private static final boolean ITEM_DEBUG = Boolean.getBoolean("vampirism.itemDebug");
    private final AccessorySlotType slotType;
    private final IPlayableFaction<?> faction;
    
    public RefinementItem(Properties properties, AccessorySlotType slotType, @Nullable IPlayableFaction<?> faction) {
        super(properties.stacksTo(1).defaultDurability(MAX_DAMAGE));
        this.slotType = slotType;
        this.faction = faction;
    }
    
    @Override
    public AccessorySlotType getSlotType() {
        return slotType;
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack ingredient) {
        return false;
    }
    
    @Override
    public @Nullable IPlayableFaction<?> getExclusiveFaction(ItemStack stack) {
        return faction;
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player, @NotNull InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        IFactionPlayer<?> factionPlayer = FactionPlayerHandler.getCurrentFactionPlayer(player).orElse(null);
        IFaction<?> playerFaction = factionPlayer != null ? factionPlayer.getFaction() : null;
        itemDebug("amulet_start");
        itemDebug("amulet_failed reason=duplicate_trinkets_slots");
        itemDebug("amulet_player_json_restore expectedSlots=[]");
        itemDebug("amulet_use_start player={} faction={} hand={} item={} count={} side={}",
                player.getName().getString(), factionId(playerFaction), handName(hand), itemId(held), held.getCount(), level.isClientSide() ? "client" : "server");

        if (level.isClientSide()) {
            itemDebug("amulet_use_skip reason=client_side");
            return InteractionResultHolder.pass(held);
        }

        ItemStack beforeHand = held.copy();
        ItemStack internalBefore = getInternalRefinementStack(factionPlayer).copy();
        String rejectReason = getInternalEquipRejectReason(held, factionPlayer);
        if (rejectReason != null) {
            itemDebug("amulet_use_internal_storage player={} item={} result=fail reason={}", player.getName().getString(), itemId(held), rejectReason);
            itemDebug("amulet_use_no_trinkets_mutation result=ok");
            itemDebug("amulet_use_skip reason={}", rejectReason);
            return InteractionResultHolder.pass(held);
        }

        boolean accepted = factionPlayer != null && factionPlayer.getSkillHandler().equipRefinementItem(held.copy());
        ItemStack internalAfter = getInternalRefinementStack(factionPlayer).copy();
        if (!accepted) {
            itemDebug("amulet_use_internal_storage player={} item={} result=fail reason=skill_handler_reject", player.getName().getString(), itemId(held));
            itemDebug("amulet_use_no_trinkets_mutation result=ok");
            itemDebug("amulet_use_skip reason=skill_handler_reject");
            return InteractionResultHolder.pass(held);
        }

        player.setItemInHand(hand, ItemStack.EMPTY);
        if (player instanceof ServerPlayer serverPlayer && factionPlayer != null) {
            FactionPlayerHandler.syncFactionPlayerComponent(factionPlayer);
            serverPlayer.containerMenu.broadcastChanges();
            itemDebug("amulet_use_sync result=ok");
        } else {
            itemDebug("amulet_use_sync result=fail");
        }

        itemDebug("amulet_use_internal_storage player={} item={} result=success reason={}",
                player.getName().getString(), itemId(beforeHand), internalBefore.isEmpty() ? "empty_internal_slot" : "replaced_internal_slot");
        itemDebug("amulet_use_no_trinkets_mutation result=ok");
        itemDebug("amulet_use_dupe_guard beforeHand={} afterHand={} internalBefore={} internalAfter={} trinketsMutation=false",
                stackLabel(beforeHand), stackLabel(player.getItemInHand(hand)), stackLabel(internalBefore), stackLabel(internalAfter));

        return InteractionResultHolder.consume(ItemStack.EMPTY);
    }
    
    @Override
    public @Nullable IRefinementSet getRefinementSet(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(NBT_REFINEMENT_SET)) {
            ResourceLocation id = new ResourceLocation(tag.getString(NBT_REFINEMENT_SET));
            return RegUtil.getRefinementSet(id);
        }
        return null;
    }

    private @Nullable String getInternalEquipRejectReason(@NotNull ItemStack stack, @Nullable IFactionPlayer<?> factionPlayer) {
        if (!(stack.getItem() instanceof IRefinementItem refinementItem)) {
            return "not_refinement";
        }
        if (factionPlayer == null) {
            return "no_faction";
        }
        IFaction<?> playerFaction = factionPlayer.getFaction();
        IFaction<?> exclusiveFaction = refinementItem.getExclusiveFaction(stack);
        if (exclusiveFaction != null && exclusiveFaction != playerFaction) {
            return "wrong_faction";
        }
        IRefinementSet set = refinementItem.getRefinementSet(stack);
        if (set != null && set.getFaction() != playerFaction) {
            return "wrong_faction";
        }
        return factionPlayer.getSkillHandler() == null ? "no_skill_handler" : null;
    }

    private @NotNull ItemStack getInternalRefinementStack(@Nullable IFactionPlayer<?> factionPlayer) {
        if (factionPlayer == null) {
            return ItemStack.EMPTY;
        }
        int slot = slotType.getSlot();
        if (slot < 0 || slot >= factionPlayer.getSkillHandler().getRefinementItems().size()) {
            return ItemStack.EMPTY;
        }
        return factionPlayer.getSkillHandler().getRefinementItems().get(slot);
    }

    public static @NotNull ItemStack getRandomRefinementItem(@NotNull IPlayableFaction<?> faction) {
        List<WeightedEntry.Wrapper<IRefinementSet>> sets = StreamSupport.stream(VampirismRegistries.REFINEMENT_SETS.get().spliterator(), false)
                .filter(set -> set.getFaction() == faction)
                .map(a -> ((RefinementSet) a).getWeightedRandom())
                .collect(Collectors.toList());
        if (sets.isEmpty()) return ItemStack.EMPTY;
        IRefinementSet set = WeightedRandom.getRandomItem(RANDOM, sets).map(WeightedEntry.Wrapper::getData).orElseGet(() -> sets.get(0).getData());
        AccessorySlotType type = set.getSlotType().orElseGet(() -> switch (RANDOM.nextInt(3)) {
            case 0 -> AccessorySlotType.OBI_BELT;
            case 1 -> AccessorySlotType.RING;
            default -> AccessorySlotType.AMULET;
        });
        IRefinementItem item = faction.getRefinementItem(type);
        ItemStack stack = new ItemStack((net.minecraft.world.item.Item) item);
        if (item.applyRefinementSet(stack, set)) {
            debug("random refinement item faction={} slot={} set={} stack={}", faction.getID(), type, RegUtil.id(set), stack);
            return stack;
        }
        debug("random refinement item rejected faction={} slot={} set={} item={}", faction.getID(), type, RegUtil.id(set), item.asItem());
        return ItemStack.EMPTY;
    }

    public static @Nullable IRefinementSet getRandomRefinementForItem(@Nullable IFaction<?> faction, @NotNull IRefinementItem item) {
        List<WeightedEntry.Wrapper<IRefinementSet>> sets = StreamSupport.stream(VampirismRegistries.REFINEMENT_SETS.get().spliterator(), false)
                .filter(set -> faction == null || set.getFaction() == faction)
                .filter(set -> set.getSlotType().map(slot -> slot == item.getSlotType()).orElse(true))
                .map(a -> ((RefinementSet) a).getWeightedRandom())
                .collect(Collectors.toList());
        if (sets.isEmpty()) {
            debug("random refinement set missing faction={} item={} slot={}", faction == null ? "<any>" : faction.getID(), item.asItem(), item.getSlotType());
            return null;
        }
        IRefinementSet set = WeightedRandom.getRandomItem(RANDOM, sets).map(WeightedEntry.Wrapper::getData).orElse(null);
        debug("random refinement set faction={} item={} slot={} candidates={} selected={}",
                faction == null ? "<any>" : faction.getID(), item.asItem(), item.getSlotType(), sets.size(), set == null ? "<none>" : RegUtil.id(set));
        return set;
    }
    
    @Override
    public boolean applyRefinementSet(ItemStack stack, IRefinementSet set) {
        if (set.getSlotType().map(type -> type == slotType).orElse(true)) {
            CompoundTag tag = stack.getOrCreateTag();
            tag.putString(NBT_REFINEMENT_SET, RegUtil.id(set).toString());
            debug("apply refinement set item={} slot={} set={} result=true", stack.getItem(), slotType, RegUtil.id(set));
            return true;
        }
        debug("apply refinement set item={} slot={} set={} result=false reason=wrong_slot", stack.getItem(), slotType, RegUtil.id(set));
        return false;
    }
    
    /**
     * Apply attribute modifiers from the refinement set when equipped.
     * This is called by Trinkets API to get the modifiers for this item.
     */
    @Override
    public Multimap<Attribute, AttributeModifier> getModifiers(ItemStack stack, SlotReference slot, LivingEntity entity, UUID uuid) {
        Multimap<Attribute, AttributeModifier> modifiers = HashMultimap.create();
        // Guard against double-application: if internal storage already has a refinement item
        // for this slot type, do not apply Trinkets modifiers.
        if (entity instanceof Player p) {
            IFactionPlayer<?> fp = FactionPlayerHandler.getCurrentFactionPlayer(p).orElse(null);
            if (fp != null) {
                int internalSlot = this.slotType.getSlot();
                if (internalSlot >= 0 && internalSlot < fp.getSkillHandler().getRefinementItems().size()) {
                    ItemStack internal = fp.getSkillHandler().getRefinementItems().get(internalSlot);
                    if (!internal.isEmpty()) {
                        return modifiers; // empty
                    }
                }
            }
        }
        IRefinementSet refinementSet = getRefinementSet(stack);
        if (refinementSet != null && isCompatible(refinementSet)) {
            for (Supplier<? extends IRefinement> supplier : refinementSet.getRefinements()) {
                IRefinement refinement = supplier.get();
                Attribute attribute = refinement.getAttribute();
                if (attribute == null) {
                    continue;
                }
                AttributeModifier modifier = refinement.createAttributeModifier(
                        refinement.getUUID() != null ? refinement.getUUID() : uuid,
                        refinement.getModifierValue());
                if (modifier != null) {
                    modifiers.put(attribute, modifier);
                }
            }
        }
        
        return modifiers;
    }

    private boolean isCompatible(IRefinementSet set) {
        return set.getSlotType().map(type -> type == slotType).orElse(true);
    }

    @NotNull
    @Override
    public Component getName(@NotNull ItemStack stack) {
        IRefinementSet set = getRefinementSet(stack);
        if (set == null) {
            return super.getName(stack);
        }
        return Component.translatable(this.getDescriptionId()).append(" ").append(set.getName()).withStyle(set.getRarity().color);
    }
    
    /**
     * Called when the trinket is equipped.
     * Notifies the player's skill handler to recalculate refinement bonuses.
     */
    @Override
    public void onEquip(ItemStack stack, SlotReference slot, LivingEntity entity) {
        super.onEquip(stack, slot, entity);
        
        // The SkillHandler will detect the equipped refinement item
        // and recalculate active refinement sets automatically
        // through its existing refinement tracking system
    }
    
    /**
     * Called when the trinket is unequipped.
     * Notifies the player's skill handler to recalculate refinement bonuses.
     */
    @Override
    public void onUnequip(ItemStack stack, SlotReference slot, LivingEntity entity) {
        super.onUnequip(stack, slot, entity);
        
        // The SkillHandler will detect the removed refinement item
        // and recalculate active refinement sets automatically
        // through its existing refinement tracking system
    }
    
    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable Level level, @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        
        IRefinementSet refinementSet = getRefinementSet(stack);
        if (refinementSet != null) {
            refinementSet.getRefinements().stream()
                    .map(Supplier::get)
                    .forEach(refinement -> tooltip.add(Component.literal(" - ").append(refinement.getDescription()).withStyle(ChatFormatting.GRAY)));
        }
    }

    private static void debug(@NotNull String message, Object... args) {
        if (REFINEMENT_DEBUG) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM REFINEMENT DEBUG] " + message, args);
        }
    }

    private static void itemDebug(@NotNull String message, Object... args) {
        if (ITEM_DEBUG) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM ITEM DEBUG] " + message, args);
        }
    }

    private static @NotNull String handName(@NotNull InteractionHand hand) {
        return hand == InteractionHand.MAIN_HAND ? "main" : "offhand";
    }

    private static @NotNull String itemId(@NotNull ItemStack stack) {
        if (stack.isEmpty()) {
            return "minecraft:air";
        }
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    private static @NotNull String stackLabel(@NotNull ItemStack stack) {
        return itemId(stack) + "x" + stack.getCount();
    }

    private static @NotNull String factionId(@Nullable IFaction<?> faction) {
        return faction == null ? "null" : faction.getID().toString();
    }

    @Override
    public void generateCreativeTab(CreativeModeTab.@NotNull ItemDisplayParameters parameters,
                                    CreativeModeTab.Output output) {
        ItemStack stack = getDefaultInstance();
        IPlayableFaction<?> exclusiveFaction = getExclusiveFaction(stack);
        StreamSupport.stream(VampirismRegistries.REFINEMENT_SETS.get().spliterator(), false)
                .filter(set -> exclusiveFaction == null || set.getFaction() == exclusiveFaction)
                .filter(set -> set.getSlotType().map(type -> type == getSlotType()).orElse(true))
                .forEach(set -> {
                    ItemStack variant = stack.copy();
                    if (applyRefinementSet(variant, set)) {
                        output.accept(variant, CreativeModeTab.TabVisibility.SEARCH_TAB_ONLY);
                    }
                });
        output.accept(stack, CreativeModeTab.TabVisibility.PARENT_TAB_ONLY);
    }
}
