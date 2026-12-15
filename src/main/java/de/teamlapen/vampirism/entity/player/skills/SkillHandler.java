package de.teamlapen.vampirism.entity.player.skills;

import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.api.entity.player.refinement.IRefinement;
import de.teamlapen.vampirism.api.entity.player.refinement.IRefinementSet;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.api.entity.player.skills.ISkillHandler;
import de.teamlapen.vampirism.api.entity.player.skills.ISkillType;
import de.teamlapen.vampirism.api.items.IRefinementItem;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModAdvancements;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.util.RegUtil;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;

/**
 * Fabric skill handler backed by {@link de.teamlapen.vampirism.api.VampirismRegistries#SKILLS}.
 *
 * <p>The old skill tree resource format is not ported yet, so parent/sibling checks
 * remain conservative. Registry presence, faction ownership, skill points, NBT and
 * sync updates are real and server-authoritative.
 */
public class SkillHandler<T extends IFactionPlayer<T>> implements ISkillHandler<T> {
    private static final Logger LOGGER = LogManager.getLogger(SkillHandler.class);
    private static final boolean LORD_DEBUG = Boolean.getBoolean("vampirism.lordDebug");

    private final T player;
    private final IPlayableFaction<T> faction;
    private final ArrayList<ISkill<T>> enabledSkills = new ArrayList<>();
    private final NonNullList<ItemStack> refinementItems = NonNullList.withSize(3, ItemStack.EMPTY);
    private final Set<IRefinement> activeRefinements = new HashSet<>();
    /**
     * Tracks AttributeModifiers applied by internal refinement items (server-side only).
     */
    private final Map<IRefinement, AttributeModifier> refinementModifier = new HashMap<>();
    private int maxSkillPoints;
    private boolean dirty = false;

    public SkillHandler(@NotNull T player, @NotNull IPlayableFaction<T> faction) {
        this.player = player;
        this.faction = faction;
    }

    public @NotNull Optional<SkillNode> anyLastNode() {
        SkillTree skillTree = SkillTreeManager.getInstance().getSkillTree();
        Map<ResourceLocation, SkillNode> rootsById = new HashMap<>();
        for (SkillNode root : skillTree.getRootNodes()) {
            rootsById.put(root.getId(), root);
        }

        Queue<SkillNode> queue = new ArrayDeque<>();
        for (ISkillType skillType : VampirismAPI.skillManager().getSkillTypes()) {
            if (skillType.isForFaction(faction)) {
                SkillNode root = rootsById.get(skillType.createIdForFaction(faction.getID()));
                if (root != null) {
                    queue.add(root);
                }
            }
        }

        for (SkillNode skillNode = queue.poll(); skillNode != null; skillNode = queue.poll()) {
            List<SkillNode> enabledChildren = skillNode.getChildren().stream()
                    .filter(this::isNodeEnabled)
                    .toList();
            if (!enabledChildren.isEmpty()) {
                queue.addAll(enabledChildren);
            } else if (skillNode.getParent() != null) {
                return Optional.of(skillNode);
            }
        }
        return Optional.empty();
    }

    @Override
    public @NotNull Result canSkillBeEnabled(@NotNull ISkill<T> skill) {
        if (player.getRepresentingPlayer().hasEffect(ModEffects.OBLIVION.get())) {
            return Result.LOCKED_BY_PLAYER_STATE;
        }
        if (!RegUtil.has(skill)) return Result.NOT_FOUND;
        if (skill.getFaction().filter(f -> f != faction).isPresent()) return Result.NOT_FOUND;
        SkillNode node = findSkillNodeForSkillInFactionTree(skill);
        if (node == null) {
            debug("skill purchase rejected player={} skill={} declaredType={} reason=node_not_found faction={}",
                    player.getRepresentingPlayer().getGameProfile().getName(),
                    RegUtil.id(skill),
                    skill.getType().getRegistryName(),
                    faction.getID());
            return Result.NOT_FOUND;
        }
        ISkillType effectiveType = node.getType();
        if (!isSkillTypeUnlocked(effectiveType)) {
            debug("skill purchase rejected player={} skill={} type={} reason=skill_type_locked lordLevel={}",
                    player.getRepresentingPlayer().getGameProfile().getName(),
                    RegUtil.id(skill),
                    effectiveType.getRegistryName(),
                    FactionPlayerHandler.getOpt(player.getRepresentingPlayer()).map(FactionPlayerHandler::getLordLevel).orElse(0));
            return Result.LOCKED_BY_PLAYER_STATE;
        }
        if (isSkillEnabled(skill)) return Result.ALREADY_ENABLED;
        
        // Check if ActionSkill references a null/unregistered action
        if (skill instanceof de.teamlapen.vampirism.entity.player.skills.ActionSkill) {
            try {
                // This will throw if action is null
                ((de.teamlapen.vampirism.entity.player.skills.ActionSkill<T>) skill).getActionID();
            } catch (IllegalStateException e) {
                LOGGER.warn("Cannot enable skill {} - action not yet ported: {}", RegUtil.id(skill), e.getMessage());
                return Result.NOT_FOUND; // Treat as not available
            }
        }
        
        if (isSkillNodeLocked(node)) {
            debug("skill purchase rejected player={} skill={} node={} type={} root={} reason=locked_by_other_node",
                    player.getRepresentingPlayer().getGameProfile().getName(), RegUtil.id(skill), node.getId(), effectiveType.getRegistryName(), node.isRoot());
            return Result.LOCKED_BY_OTHER_NODE;
        }

        if (!node.isRoot() && !isNodeEnabled(node.getParent())) {
            debug("skill purchase rejected player={} skill={} node={} type={} parent={} reason=parent_not_enabled",
                    player.getRepresentingPlayer().getGameProfile().getName(), RegUtil.id(skill), node.getId(), effectiveType.getRegistryName(),
                    node.getParent() != null ? node.getParent().getId() : "none");
            return Result.PARENT_NOT_ENABLED;
        }

        if (getLeftSkillPoints() < skill.getSkillPointCost()) {
            debug("skill purchase rejected player={} skill={} node={} type={} cost={} leftPoints={} maxPoints={} rootCost={} nonRootCost={} reason=no_points",
                    player.getRepresentingPlayer().getGameProfile().getName(), RegUtil.id(skill), node.getId(), effectiveType.getRegistryName(),
                    skill.getSkillPointCost(), getLeftSkillPoints(), getMaxSkillPoints(), getRootSkillPointCost(), getNonRootSkillPointCost());
            return Result.NO_POINTS;
        }

        if (isNodeEnabled(node)) {
            debug("skill purchase rejected player={} skill={} node={} type={} reason=other_skill_in_node_enabled",
                    player.getRepresentingPlayer().getGameProfile().getName(), RegUtil.id(skill), node.getId(), effectiveType.getRegistryName());
            return Result.OTHER_NODE_SKILL;
        }

        debug("skill purchase available player={} skill={} node={} type={} cost={} leftPoints={} maxPoints={} rootCost={} nonRootCost={}",
                player.getRepresentingPlayer().getGameProfile().getName(), RegUtil.id(skill), node.getId(), effectiveType.getRegistryName(),
                skill.getSkillPointCost(), getLeftSkillPoints(), getMaxSkillPoints(), getRootSkillPointCost(), getNonRootSkillPointCost());
        return Result.OK;
    }

    @Override
    public ItemStack @NotNull [] createRefinementItems() {
        return refinementItems.toArray(ItemStack[]::new);
    }

    @Override
    public NonNullList<ItemStack> getRefinementItems() {
        return refinementItems;
    }

    @Override
    public void damageRefinements() {
        boolean brokeRefinement = false;
        for (ItemStack stack : refinementItems) {
            if (stack.isEmpty() || !(stack.getItem() instanceof IRefinementItem refinementItem)) continue;

            IRefinementSet set = refinementItem.getRefinementSet(stack);
            int rarity = set != null ? set.getRarity().weight : 1;
            int damage = 40 + (rarity - 1) * 10 + player.getRepresentingPlayer().getRandom().nextInt(60);
            Integer unbreakingLevel = EnchantmentHelper.getEnchantments(stack).get(Enchantments.UNBREAKING);
            if (unbreakingLevel != null) {
                damage = (int) (damage / (1f / (1.6f / (unbreakingLevel + 1f))));
            }
            stack.setDamageValue(stack.getDamageValue() + damage);
            if (stack.getDamageValue() >= stack.getMaxDamage()) {
                stack.setCount(0);
                brokeRefinement = true;
            }
        }
        if (brokeRefinement) {
            rebuildActiveRefinements();
        }
        dirty = true;
    }

    @Override
    public void disableSkill(@NotNull ISkill<T> skill) {
        if (enabledSkills.remove(skill)) {
            skill.onDisable(player);
            dirty = true;
        }
    }

    @Override
    public void enableSkill(@NotNull ISkill<T> skill) {
        if (!RegUtil.has(skill)) {
            LOGGER.warn("Cannot enable unregistered skill {}", skill);
            return;
        }
        if (!enabledSkills.contains(skill) && skill.getFaction().filter(f -> f != faction).isEmpty()) {
            // Additional safety check for ActionSkill with null actions
            if (skill instanceof de.teamlapen.vampirism.entity.player.skills.ActionSkill) {
                try {
                    ((de.teamlapen.vampirism.entity.player.skills.ActionSkill<T>) skill).getActionID();
                } catch (IllegalStateException e) {
                    LOGGER.error("Cannot enable skill {} - action not yet ported: {}", RegUtil.id(skill), e.getMessage());
                    return;
                }
            }
            
            skill.onEnable(player);
            enabledSkills.add(skill);
            dirty = true;
            if (player.getRepresentingPlayer() instanceof ServerPlayer serverPlayer && serverPlayer.connection != null) {
                ModAdvancements.TRIGGER_SKILL_UNLOCKED.trigger(serverPlayer, skill);
            }
        }
    }

    @Override
    public boolean equipRefinementItem(@NotNull ItemStack stack) {
        if (!(stack.getItem() instanceof IRefinementItem refinementItem)) return false;
        IFaction<?> exclusive = refinementItem.getExclusiveFaction(stack);
        if (exclusive != null && exclusive != faction) return false;
        IRefinementSet set = refinementItem.getRefinementSet(stack);
        if (set != null && set.getFaction() != faction) return false;
        int slot = refinementItem.getSlotType().getSlot();
        removeRefinementItem(slot);
        refinementItems.set(slot, stack.copy());
        applyRefinementSet(set);
        dirty = true;
        return true;
    }

    @Override
    public void removeRefinementItem(IRefinementItem.@NotNull AccessorySlotType slot) {
        removeRefinementItem(slot.getSlot());
        dirty = true;
    }

    @Override
    public int getLeftSkillPoints() {
        if (hasUnlimitedSkillPointsAtMaxLevel()) {
            return Integer.MAX_VALUE;
        }
        return Math.max(0, maxSkillPoints - enabledSkills.stream().mapToInt(ISkill::getSkillPointCost).sum());
    }

    private boolean hasUnlimitedSkillPointsAtMaxLevel() {
        boolean enabled = player.isRemote()
                ? VampirismConfig.CLIENT.serverUnlockAllSkills.get()
                : VampirismConfig.SERVER.unlockAllSkills.get();
        if (!enabled) {
            return false;
        }

        FactionPlayerHandler handler = FactionPlayerHandler.getOpt(player.getRepresentingPlayer()).orElse(null);
        if (handler == null || !faction.equals(handler.getCurrentFaction())) {
            return false;
        }

        int maxFactionLevel = faction.getHighestReachableLevel();
        int maxLordLevel = faction.getHighestLordLevel();
        int currentLevel = handler.getCurrentLevel();
        int currentLordLevel = handler.getLordLevel();
        if (maxFactionLevel <= 0 || currentLevel != maxFactionLevel || currentLordLevel < 0 || maxLordLevel < 0) {
            return false;
        }

        return maxLordLevel == 0
                ? currentLordLevel == 0
                : currentLordLevel == maxLordLevel;
    }

    @Override
    public int getMaxSkillPoints() {
        return maxSkillPoints;
    }

    @Override
    public void addSkillPoints(int points) {
        maxSkillPoints = Math.max(0, maxSkillPoints + points);
        dirty = true;
    }

    @Override
    public ISkill<T> @Nullable [] getParentSkills(ISkill<T> skill) {
        return null;
    }

    @Override
    public boolean isRefinementEquipped(IRefinement refinement) {
        return activeRefinements.contains(refinement);
    }

    @Override
    public boolean isSkillEnabled(ISkill<?> skill) {
        return enabledSkills.contains(skill);
    }

    public void refreshDisguisePassiveModifiers() {
        if (player.isRemote()) return;
        for (ISkill<T> skill : enabledSkills) {
            if (skill instanceof de.teamlapen.vampirism.api.entity.player.skills.DefaultSkill<?> defaultSkill) {
                defaultSkill.refreshAttributeModifiers(player.getRepresentingPlayer(), attribute ->
                        de.teamlapen.vampirism.entity.player.vampire.VampirePlayer
                                .isDisguisePassiveAttributeSuppressed(player.getRepresentingPlayer(), attribute));
            }
        }
        rebuildActiveRefinements();
    }

    @Override
    public void resetRefinements() {
        // Ensure any applied modifiers are removed before clearing items
        removeAllRefinementModifiers();
        for (int i = 0; i < refinementItems.size(); i++) {
            refinementItems.set(i, ItemStack.EMPTY);
        }
        activeRefinements.clear();
        dirty = true;
    }

    @Override
    public void resetSkills() {
        disableAllSkills();
        enableRootSkills();
    }

    @Override
    public void enableRootSkill(@NotNull ISkillType type) {
        if (!type.isForFaction(faction) || !isSkillTypeUnlocked(type)) return;
        SkillNode rootNode = SkillTreeManager.getInstance().getSkillTree().getRootNodeForFaction(faction.getID(), type);
        if (rootNode != null) {
            for (ISkill<?> rootSkill : rootNode.getElements()) {
                @SuppressWarnings("unchecked")
                ISkill<T> typed = (ISkill<T>) rootSkill;
                enableSkill(typed);
            }
            debug("root skill enabled player={} faction={} type={} root={} maxPoints={} leftPoints={}",
                    player.getRepresentingPlayer().getGameProfile().getName(), faction.getID(), type.getRegistryName(), rootNode.getId(), getMaxSkillPoints(), getLeftSkillPoints());
        }
    }

    @Override
    public void enableRootSkills() {
        for (ISkillType type : VampirismAPI.skillManager().getSkillTypes()) {
            if (type.isForFaction(faction) && isSkillTypeUnlocked(type)) {
                enableRootSkill(type);
            }
        }
    }

    @Override
    public void reset() {
        disableAllSkills();
        resetRefinements();
        maxSkillPoints = 0;
        dirty = true;
    }

    public boolean isDirty() {
        return dirty;
    }

    public int getSpentSkillPoints(@Nullable ISkillType type) {
        return enabledSkills.stream()
                .filter(skill -> type == null || getEffectiveSkillType(skill).equals(type))
                .mapToInt(ISkill::getSkillPointCost)
                .sum();
    }

    public int getEnabledSkillCount(@Nullable ISkillType type) {
        return (int) enabledSkills.stream()
                .filter(skill -> type == null || getEffectiveSkillType(skill).equals(type))
                .count();
    }

    public int getRootSkillPointCost() {
        return enabledSkills.stream()
                .filter(skill -> {
                    SkillNode node = findSkillNodeForSkillInFactionTree(skill);
                    return node != null && node.isRoot();
                })
                .mapToInt(ISkill::getSkillPointCost)
                .sum();
    }

    public int getNonRootSkillPointCost() {
        return enabledSkills.stream()
                .filter(skill -> {
                    SkillNode node = findSkillNodeForSkillInFactionTree(skill);
                    return node == null || !node.isRoot();
                })
                .mapToInt(ISkill::getSkillPointCost)
                .sum();
    }

    public boolean isRootSkill(@NotNull ISkill<?> skill) {
        SkillNode node = findSkillNodeForSkillInFactionTree(skill);
        return node != null && node.isRoot();
    }

    public @Nullable ResourceLocation getSkillNodeId(@NotNull ISkill<?> skill) {
        SkillNode node = findSkillNodeForSkillInFactionTree(skill);
        return node != null ? node.getId() : null;
    }

    public void loadFromNbt(@NotNull CompoundTag nbt) {
        if (player.isRemote()) {
            readUpdateFromServer(nbt);
            return;
        }
        disableAllSkills();
        if (nbt.contains("skills")) {
            CompoundTag skills = nbt.getCompound("skills");
            for (String id : skills.getAllKeys()) {
                @SuppressWarnings("unchecked")
                ISkill<T> skill = (ISkill<T>) RegUtil.getSkill(new net.minecraft.resources.ResourceLocation(id));
                if (skill == null) {
                    LOGGER.warn("Skill {} does not exist anymore", id);
                } else {
                    enableSkill(skill);
                }
            }
        }
        loadRefinementItems(nbt);
        if (nbt.contains("skill_points")) {
            maxSkillPoints = nbt.getInt("skill_points");
        }
        dirty = false;
    }

    public void readUpdateFromServer(@NotNull CompoundTag nbt) {
        if (nbt.contains("skills")) {
            List<ISkill<T>> old = new ArrayList<>(enabledSkills);
            for (String id : nbt.getCompound("skills").getAllKeys()) {
                @SuppressWarnings("unchecked")
                ISkill<T> skill = (ISkill<T>) RegUtil.getSkill(new ResourceLocation(id));
                if (skill == null) {
                    LOGGER.error("Skill {} does not exist on client", id);
                } else if (!old.remove(skill)) {
                    enableSkill(skill);
                }
            }
            for (ISkill<T> skill : old) {
                disableSkill(skill);
            }
        }
        if (nbt.contains("refinement_items") || nbt.contains("refinement_set")) {
            loadRefinementItems(nbt);
        }
        if (nbt.contains("skill_points")) {
            maxSkillPoints = nbt.getInt("skill_points");
        }
        dirty = false;
    }

    public void saveToNbt(@NotNull CompoundTag nbt) {
        CompoundTag skills = new CompoundTag();
        for (ISkill<T> skill : enabledSkills) {
            skills.putBoolean(RegUtil.id(skill).toString(), true);
        }
        nbt.put("skills", skills);
        saveRefinementItems(nbt);
        nbt.putInt("skill_points", maxSkillPoints);
    }

    public void writeUpdateForClient(@NotNull CompoundTag nbt) {
        saveToNbt(nbt);
        dirty = false;
    }

    private void disableAllSkills() {
        for (ISkill<T> skill : new ArrayList<>(enabledSkills)) {
            skill.onDisable(player);
        }
        enabledSkills.clear();
        dirty = true;
    }

    private void removeRefinementItem(int slot) {
        if (slot < 0 || slot >= refinementItems.size()) return;
        refinementItems.set(slot, ItemStack.EMPTY);
        rebuildActiveRefinements();
    }

    private void applyRefinementSet(@Nullable IRefinementSet set) {
        if (set == null) return;
        for (java.util.function.Supplier<? extends IRefinement> supplier : set.getRefinements()) {
            if (supplier == null) continue;
            IRefinement refinement = supplier.get();
            if (refinement == null) continue;

            // Track active refinement
            activeRefinements.add(refinement);

            // Server-side attribute application
            if (!player.isRemote() && refinement.getAttribute() != null
                    && !de.teamlapen.vampirism.entity.player.vampire.VampirePlayer
                    .isDisguisePassiveAttributeSuppressed(player.getRepresentingPlayer(), refinement.getAttribute())) {
                AttributeInstance attributeInstance = player.getRepresentingPlayer().getAttribute(refinement.getAttribute());
                if (attributeInstance != null) {
                    double value = refinement.getModifierValue();
                    java.util.UUID rid = refinement.getUUID();
                    if (rid != null) {
                        AttributeModifier existing = attributeInstance.getModifier(rid);
                        if (existing != null) {
                            attributeInstance.removeModifier(existing);
                            value += existing.getAmount();
                        }
                    }
                    AttributeModifier newModifier = refinement.createAttributeModifier(rid, value);
                    if (newModifier != null) {
                        refinementModifier.put(refinement, newModifier);
                        attributeInstance.addTransientModifier(newModifier);
                    }
                } else {
                    LOGGER.warn("Player object does not have attribute {}", refinement.getAttribute().getDescriptionId());
                }
            }
        }
    }

    private void rebuildActiveRefinements() {
        // Remove all previously applied modifiers before rebuild
        removeAllRefinementModifiers();

        activeRefinements.clear();
        for (ItemStack stack : refinementItems) {
            if (!stack.isEmpty() && stack.getItem() instanceof IRefinementItem refinementItem) {
                applyRefinementSet(refinementItem.getRefinementSet(stack));
            }
        }
    }

    private void loadRefinementItems(@NotNull CompoundTag nbt) {
        resetRefinements();
        if (nbt.contains("refinement_items")) {
            ListTag refinements = nbt.getList("refinement_items", 10);
            for (int i = 0; i < refinements.size(); i++) {
                CompoundTag stackNbt = refinements.getCompound(i);
                int slot = stackNbt.getInt("slot");
                if (slot >= 0 && slot < refinementItems.size()) {
                    ItemStack stack = ItemStack.of(stackNbt);
                    refinementItems.set(slot, stack);
                }
            }
        } else {
            loadLegacyRefinementItems(nbt);
        }
        rebuildActiveRefinements();
    }

    private void loadLegacyRefinementItems(@NotNull CompoundTag nbt) {
        if (!nbt.contains("refinement_set")) return;
        CompoundTag sets = nbt.getCompound("refinement_set");
        IRefinementItem.AccessorySlotType[] slots = IRefinementItem.AccessorySlotType.values();
        for (String slotKey : sets.getAllKeys()) {
            final int slot;
            try {
                slot = Integer.parseInt(slotKey);
            } catch (NumberFormatException e) {
                LOGGER.warn("Ignoring legacy refinement with invalid slot {}", slotKey);
                continue;
            }
            if (slot < 0 || slot >= refinementItems.size() || slot >= slots.length) {
                LOGGER.warn("Ignoring legacy refinement with out-of-range slot {}", slotKey);
                continue;
            }

            CompoundTag setNbt = sets.getCompound(slotKey);
            String setName = setNbt.getString("id");
            if (setName.isEmpty() || "none".equals(setName)) continue;

            final ResourceLocation setId;
            try {
                setId = new ResourceLocation(setName);
            } catch (IllegalArgumentException e) {
                LOGGER.warn("Ignoring legacy refinement with invalid set id {}", setName);
                continue;
            }
            IRefinementSet set = RegUtil.getRefinementSet(setId);
            if (set == null) {
                LOGGER.warn("Legacy refinement set {} is no longer registered", setId);
                continue;
            }

            IRefinementItem item = faction.getRefinementItem(slots[slot]);
            ItemStack stack = new ItemStack((Item) faction.getRefinementItem(slots[slot]));
            stack.setDamageValue(setNbt.getInt("damage"));
            if (item.applyRefinementSet(stack, set)) {
                refinementItems.set(slot, stack);
            } else {
                LOGGER.warn("Legacy refinement set {} is invalid for slot {}", setId, slotKey);
            }
        }
    }

    private void saveRefinementItems(@NotNull CompoundTag nbt) {
        ListTag refinements = new ListTag();
        for (int i = 0; i < refinementItems.size(); i++) {
            ItemStack stack = refinementItems.get(i);
            if (!stack.isEmpty()) {
                CompoundTag stackNbt = new CompoundTag();
                stackNbt.putInt("slot", i);
                stack.save(stackNbt);
                refinements.add(stackNbt);
            }
        }
        nbt.put("refinement_items", refinements);
    }

    private boolean isSkillTypeUnlocked(@NotNull ISkillType type) {
        return FactionPlayerHandler.getOpt(player.getRepresentingPlayer())
                .map(type::isUnlocked)
                .orElse(false);
    }

    public @NotNull ISkillType getEffectiveSkillType(@NotNull ISkill<?> skill) {
        SkillNode node = findSkillNodeForSkillInFactionTree(skill);
        if (node != null) {
            return node.getType();
        }
        return skill.getType();
    }

    private @Nullable SkillNode findSkillNodeForSkillInFactionTree(@NotNull ISkill<?> skill) {
        try {
            SkillTree skillTree = SkillTreeManager.getInstance().getSkillTree();
            SkillNode node = findSkillNodeInTypeTree(skillTree, skill.getType(), skill);
            if (node != null) {
                return node;
            }
            for (ISkillType type : VampirismAPI.skillManager().getSkillTypes()) {
                if (!type.equals(skill.getType())) {
                    node = findSkillNodeInTypeTree(skillTree, type, skill);
                    if (node != null) {
                        return node;
                    }
                }
            }
        } catch (Exception e) {
            debug("skill node lookup failed player={} skill={} reason={}", player.getRepresentingPlayer().getGameProfile().getName(), RegUtil.id(skill), e.getMessage());
        }
        return null;
    }

    private @Nullable SkillNode findSkillNodeInTypeTree(@NotNull SkillTree skillTree, @NotNull ISkillType type, @NotNull ISkill<?> skill) {
        if (!type.isForFaction(faction)) return null;
        try {
            return findSkillNode(skillTree.getRootNodeForFaction(faction.getID(), type), skill);
        } catch (IllegalStateException e) {
            return null;
        }
    }

    private @Nullable SkillNode findSkillNode(@NotNull SkillNode node, @NotNull ISkill<?> skill) {
        if (node.containsSkill(skill)) {
            return node;
        }
        for (SkillNode child : node.getChildren()) {
            SkillNode result = findSkillNode(child, skill);
            if (result != null) {
                return result;
            }
        }
        return null;
    }

    private boolean isNodeEnabled(@Nullable SkillNode node) {
        if (node == null) return false;
        return Arrays.stream(node.getElements()).anyMatch(this::isSkillEnabled);
    }

    private boolean isSkillNodeLocked(@NotNull SkillNode node) {
        SkillTree skillTree = SkillTreeManager.getInstance().getSkillTree();
        for (ResourceLocation lockingNodeId : node.getLockingNodes()) {
            SkillNode lockingNode = skillTree.getNodeFromId(lockingNodeId);
            if (lockingNode != null && isNodeEnabled(lockingNode)) {
                return true;
            }
        }
        return false;
    }

    private static void debug(@NotNull String message, Object... args) {
        if (LORD_DEBUG) {
            LOGGER.info("[VAMPIRISM LORD DEBUG] skill handler " + message, args);
        }
    }

    /**
     * Remove all AttributeModifiers previously applied by internal refinement items and clear the tracking map.
     * Client side: just clear the map since attributes are server authoritative.
     */
    private void removeAllRefinementModifiers() {
        if (player.isRemote()) {
            refinementModifier.clear();
            return;
        }
        for (Map.Entry<IRefinement, AttributeModifier> entry : refinementModifier.entrySet()) {
            IRefinement refinement = entry.getKey();
            AttributeModifier modifier = entry.getValue();
            if (refinement == null || modifier == null || refinement.getAttribute() == null) continue;
            AttributeInstance attributeInstance = player.getRepresentingPlayer().getAttribute(refinement.getAttribute());
            if (attributeInstance != null) {
                // Prefer UUID-based removal for cross-version safety
                attributeInstance.removeModifier(modifier.getId());
            }
        }
        refinementModifier.clear();
    }
}
