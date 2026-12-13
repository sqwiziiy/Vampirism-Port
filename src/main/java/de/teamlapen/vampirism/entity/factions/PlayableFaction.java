package de.teamlapen.vampirism.entity.factions;

import de.teamlapen.vampirism.api.entity.factions.*;
import de.teamlapen.vampirism.api.entity.minion.IMinionData;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.api.items.IRefinementItem;
import dev.onyxstudios.cca.api.v3.component.ComponentKey;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Fabric port of Forge PlayableFaction.
 * Uses CCA ComponentKey instead of Forge Capability for getPlayerCapability().
 *
 * @param <T> The IFactionPlayer interface for this faction
 */
public class PlayableFaction<T extends IFactionPlayer<T> & dev.onyxstudios.cca.api.v3.component.Component>
        implements IPlayableFaction<T> {

    private final ResourceLocation id;
    private final Class<T> entityInterface;
    private final Supplier<ComponentKey<T>> playerCapabilitySupplier;
    private final int highestLevel;
    private final int highestLordLevel;
    private final BiFunction<Integer, Boolean, Component> lordTitleFunction;
    private final @Nullable Function<IRefinementItem.AccessorySlotType, IRefinementItem> refinementItemBySlot;
    private final boolean hasLordSkills;
    private final int color;
    private final @Nullable TextColor chatColor;
    private final String nameKey;
    private final String namePluralKey;
    private final boolean hostileTowardsNeutral;
    private final Map<ResourceKey<? extends Registry<?>>, TagKey<?>> factionTags;
    private final IFactionVillage villageData;

    PlayableFaction(Builder<T> b) {
        this.id = b.id;
        this.entityInterface = b.entityInterface;
        this.playerCapabilitySupplier = b.playerCapabilitySupplier;
        this.highestLevel = b.highestLevel;
        this.highestLordLevel = b.highestLordLevel;
        this.lordTitleFunction = b.lordTitleFunction != null ? b.lordTitleFunction : (l, f) -> Component.literal("Lord");
        this.refinementItemBySlot = b.refinementItemBySlot;
        this.hasLordSkills = b.hasLordSkills;
        this.color = b.color;
        this.chatColor = b.chatColor;
        this.nameKey = b.nameKey;
        this.namePluralKey = b.namePluralKey;
        this.hostileTowardsNeutral = b.hostileTowardsNeutral;
        this.factionTags = new HashMap<>(b.factionTags);
        this.villageData = b.villageData;
    }

    // ── IPlayableFaction ─────────────────────────────────────────────────────

    /** Uses CCA ComponentKey to retrieve the player component. No mixin or capability needed. */
    @Override
    public Optional<T> getPlayerCapability(Player player) {
        return Optional.ofNullable(playerCapabilitySupplier.get().getNullable(player));
    }

    @Override public Class<T> getFactionPlayerInterface() { return entityInterface; }
    @Override public int getHighestReachableLevel() { return highestLevel; }
    @Override public int getHighestLordLevel() { return highestLordLevel; }
    @Override public boolean hasLordSkills() { return hasLordSkills; }
    @Override public boolean hasRefinements() { return refinementItemBySlot != null; }

    @SuppressWarnings("unchecked")
    @Override
    public <Z extends Item & IRefinementItem> Z getRefinementItem(IRefinementItem.AccessorySlotType type) {
        return (Z) Objects.requireNonNull(refinementItemBySlot).apply(type);
    }

    @Override
    public Component getLordTitle(int level, boolean female) {
        return lordTitleFunction.apply(level, female);
    }

    // ── IFaction ─────────────────────────────────────────────────────────────

    @Override public TextColor getChatColor() { return chatColor != null ? chatColor : TextColor.fromRgb(color); }
    @Override public int getColor() { return color; }
    @Override public Class<T> getFactionEntityInterface() { return entityInterface; }
    @Override public ResourceLocation getID() { return id; }
    @Override public Component getName() { return Component.translatable(nameKey); }
    @Override public Component getNamePlural() { return Component.translatable(namePluralKey); }
    @Override public @NotNull IFactionVillage getVillageData() { return villageData; }
    @Override public boolean isEntityOfFaction(PathfinderMob creature) { return entityInterface.isInstance(creature); }
    @Override public boolean isHostileTowardsNeutral() { return hostileTowardsNeutral; }

    @SuppressWarnings("unchecked")
    @Override
    public <Z> Optional<TagKey<Z>> getTag(ResourceKey<? extends Registry<Z>> registryKey) {
        return Optional.ofNullable((TagKey<Z>) factionTags.get(registryKey));
    }

    @Override
    public String toString() {
        return "PlayableFaction{id='" + id + "'}";
    }

    // ── Builder ───────────────────────────────────────────────────────────────

    static class Builder<T extends IFactionPlayer<T> & dev.onyxstudios.cca.api.v3.component.Component>
            implements IPlayableFactionBuilder<T> {

        final ResourceLocation id;
        final Class<T> entityInterface;
        final Supplier<ComponentKey<T>> playerCapabilitySupplier;
        final FactionRegistry registry;
        int highestLevel = 1;
        int highestLordLevel = 0;
        @Nullable BiFunction<Integer, Boolean, Component> lordTitleFunction = null;
        @Nullable Function<IRefinementItem.AccessorySlotType, IRefinementItem> refinementItemBySlot = null;
        boolean hasLordSkills = false;
        int color = 0xFFFFFF;
        @Nullable TextColor chatColor = null;
        String nameKey = "";
        String namePluralKey = "";
        boolean hostileTowardsNeutral = false;
        IFactionVillage villageData = EmptyFactionVillage.INSTANCE;
        final Map<ResourceKey<? extends Registry<?>>, TagKey<?>> factionTags = new HashMap<>();

        Builder(ResourceLocation id, Class<T> entityInterface,
                Supplier<ComponentKey<T>> cap, FactionRegistry registry) {
            this.id = id;
            this.entityInterface = entityInterface;
            this.playerCapabilitySupplier = cap;
            this.registry = registry;
        }

        @Override public IPlayableFactionBuilder<T> color(int c) { this.color = c; return this; }
        @Override public IPlayableFactionBuilder<T> hostileTowardsNeutral() { this.hostileTowardsNeutral = true; return this; }
        @Override public IPlayableFactionBuilder<T> highestLevel(int l) { this.highestLevel = l; return this; }
        @Override public IPlayableFactionBuilder<T> refinementItems(@NotNull Function<IRefinementItem.AccessorySlotType, IRefinementItem> fn) { this.refinementItemBySlot = fn; return this; }
        @Override public IPlayableFactionBuilder<T> chatColor(TextColor c) { this.chatColor = c; return this; }
        @Override public IPlayableFactionBuilder<T> chatColor(ChatFormatting c) { this.chatColor = TextColor.fromLegacyFormat(c); return this; }
        @Override public IPlayableFactionBuilder<T> name(@NotNull String k) { this.nameKey = k; return this; }
        @Override public IPlayableFactionBuilder<T> namePlural(@NotNull String k) { this.namePluralKey = k; return this; }
        @Override
        public IPlayableFactionBuilder<T> village(@NotNull Consumer<IFactionVillageBuilder> b) {
            FactionVillageBuilder builder = new FactionVillageBuilder();
            b.accept(builder);
            this.villageData = builder.build();
            return this;
        }

        @Override
        public <Z> IPlayableFactionBuilder<T> addTag(ResourceKey<? extends Registry<Z>> rk, TagKey<Z> tag) {
            factionTags.put(rk, tag);
            return this;
        }

        @Override
        public ILordPlayerBuilder<T> lord() {
            return new LordBuilder<>(this);
        }

        @Override
        public IPlayableFaction<T> register() {
            PlayableFaction<T> faction = new PlayableFaction<>(this);
            registry.addFaction(faction);
            return faction;
        }
    }

    // ── LordBuilder ───────────────────────────────────────────────────────────

    static class LordBuilder<T extends IFactionPlayer<T> & dev.onyxstudios.cca.api.v3.component.Component>
            implements ILordPlayerBuilder<T> {

        private final Builder<T> parent;

        LordBuilder(Builder<T> parent) { this.parent = parent; }

        @Override public ILordPlayerBuilder<T> lordLevel(int l) { parent.highestLordLevel = l; return this; }
        @Override public ILordPlayerBuilder<T> lordTitle(@NotNull BiFunction<Integer, Boolean, Component> fn) { parent.lordTitleFunction = fn; return this; }
        @Override public ILordPlayerBuilder<T> enableLordSkills() { parent.hasLordSkills = true; return this; }

        @Override
        public IMinionBuilder<T> minion(ResourceLocation minionId) {
            return new MinionBuilder<>(this);
        }

        @Override public IPlayableFactionBuilder<T> build() { return parent; }
    }

    // ── MinionBuilder ─────────────────────────────────────────────────────────

    static class MinionBuilder<T extends IFactionPlayer<T> & dev.onyxstudios.cca.api.v3.component.Component>
            implements IMinionBuilder<T> {

        private final LordBuilder<T> lord;

        MinionBuilder(LordBuilder<T> lord) { this.lord = lord; }

        @Override public IMinionBuilder<T> minionData(@NotNull Supplier<IMinionData> data) { return this; } // Phase 6
        @Override public ILordPlayerBuilder<T> build() { return lord; }
    }
}
