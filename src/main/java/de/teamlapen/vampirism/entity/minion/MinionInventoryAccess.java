package de.teamlapen.vampirism.entity.minion;

import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.api.items.IFactionExclusiveItem;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.lib.lib.network.ISyncable;
import de.teamlapen.vampirism.entity.minion.management.MinionInventory;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.function.Predicate;
import java.util.UUID;

public interface MinionInventoryAccess extends ISyncable {
    int MAX_MINION_NAME_LENGTH = 15;

    @NotNull MinionInventory getMinionInventory();

    boolean isOwnedBy(@NotNull Player player);

    @NotNull Optional<UUID> getOwnerUUID();

    @NotNull IFaction<?> getMinionFaction();

    @NotNull MinionCommandState getCommandState();

    void setCommandState(@NotNull MinionCommandState state, @NotNull String reason);

    boolean isTaskLocked();

    void setTaskLocked(boolean locked, @NotNull String reason);

    @NotNull String getMinionName();

    void applyMinionAppearance(@NotNull String name, int skinType, int flags, int hatType, @NotNull String reason);

    void previewMinionSkinType(int skinType);

    void previewUseLordSkin(boolean useLordSkin);

    int getMinionSkinType();

    int getMaxMinionSkinType();

    int getMinionHatType();

    boolean shouldRenderLordSkin();

    default boolean supportsLordSkin() {
        return true;
    }

    int getMinionLevel();

    int getInventoryLevel();

    int getHealthLevel();

    int getStrengthLevel();

    int getExtraStatLevel();

    int getRemainingStatPoints();

    int getInventorySize();

    boolean applyLevelUpgrade(@NotNull Player player, @NotNull ItemStack stack);

    boolean upgradeMinionStat(int statId, @NotNull Player player);

    void updateMinionAttributes(boolean healToFull);

    void syncToTrackingPlayers();

    @NotNull Component getMinionMenuTitle();

    /** Apply the owner storage's authoritative name without treating this projection as a rename. */
    void setMinionNameFromStorage(@Nullable String canonicalName, @NotNull String reason);

    default @NotNull Predicate<ItemStack> getEquipmentPredicate(@NotNull EquipmentSlot slotType) {
        return stack -> !(stack.getItem() instanceof IFactionExclusiveItem item) || this.getMinionFaction().equals(item.getExclusiveFaction(stack));
    }

    default boolean canEditMinion(@NotNull Player player) {
        return FactionPlayerHandler.getOpt(player)
                .map(FactionPlayerHandler::getCurrentFaction)
                .map(faction -> faction.getID().equals(this.getMinionFaction().getID()))
                .orElse(false);
    }

    default boolean hasUsedSkillPoints() {
        return this.getInventoryLevel() + this.getHealthLevel() + this.getStrengthLevel() + this.getExtraStatLevel() > 0;
    }

    default boolean hasOblivionPotionInMinionInventory() {
        MinionInventory minionInventory = this.getMinionInventory();
        for (int i = 0; i < minionInventory.getContainerSize(); i++) {
            if (minionInventory.getItem(i).is(ModItems.OBLIVION_POTION)) {
                return true;
            }
        }
        return false;
    }

    default boolean hasOblivionPotionInPlayerInventory(@NotNull Player player) {
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(ModItems.OBLIVION_POTION)) {
                return true;
            }
        }
        return false;
    }

    default boolean hasOblivionPotion(@NotNull Player player) {
        return hasOblivionPotionInMinionInventory() || hasOblivionPotionInPlayerInventory(player);
    }

    default @NotNull LivingEntity asLivingEntity() {
        return (LivingEntity) this;
    }

    static @Nullable String getSafeCustomMinionName(@Nullable String name) {
        if (name == null) {
            return null;
        }
        String stripped = stripControlCharacters(name).trim();
        if (stripped.isEmpty()) {
            return null;
        }
        if (stripped.equals(Component.translatable("text.vampirism.minion").getString())) {
            return null;
        }
        return clampUtfLength(stripped, MAX_MINION_NAME_LENGTH);
    }

    static @NotNull String sanitizeMinionName(@NotNull String name) {
        String safe = getSafeCustomMinionName(name);
        return safe == null ? "" : safe;
    }

    static @NotNull Component getSafeMinionDisplayName(@Nullable Component customName) {
        if (customName == null || customName.getString().isBlank()) {
            return Component.translatable("text.vampirism.minion");
        }
        return customName;
    }

    static @Nullable MutableComponent writeSafeCustomName(@Nullable String name) {
        String safe = getSafeCustomMinionName(name);
        return safe == null ? null : Component.literal(safe);
    }

    static @NotNull String readSafeCustomName(@Nullable Component customName) {
        String safe = getSafeCustomMinionName(customName == null ? null : customName.getString());
        return safe == null ? "" : safe;
    }

    static @NotNull MutableComponent formatMinionName(@NotNull String name) {
        MutableComponent safe = writeSafeCustomName(name);
        return safe == null ? Component.literal("") : safe;
    }

    private static @NotNull String stripControlCharacters(@NotNull String value) {
        StringBuilder cleaned = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char current = value.charAt(i);
            if (!Character.isISOControl(current)) {
                cleaned.append(current);
            }
        }
        return cleaned.toString();
    }

    private static @NotNull String clampUtfLength(@NotNull String value, int maxLength) {
        return value.length() > maxLength ? value.substring(0, maxLength) : value;
    }
}
