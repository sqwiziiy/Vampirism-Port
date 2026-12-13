package de.teamlapen.vampirism.entity.player.tasks.reward;

import com.google.common.base.Preconditions;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.VampirismRegistries;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.api.entity.player.refinement.IRefinementSet;
import de.teamlapen.vampirism.api.entity.player.task.ITaskRewardInstance;
import de.teamlapen.vampirism.api.entity.player.task.TaskReward;
import de.teamlapen.vampirism.api.items.IRefinementItem;
import de.teamlapen.vampirism.core.ModTasks;
import de.teamlapen.vampirism.entity.player.refinements.RefinementSet;
import de.teamlapen.vampirism.util.RegUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.util.random.WeightedEntry;
import net.minecraft.util.random.WeightedRandom;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

public class RefinementItemReward extends ItemReward {

    public static final Codec<RefinementItemReward> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            BuiltInRegistries.ITEM.byNameCodec().optionalFieldOf("item")
                    .forGetter(i -> Optional.ofNullable(i.item.get()).map(IRefinementItem::asItem)),
            IFaction.CODEC.optionalFieldOf("faction")
                    .forGetter(i -> Optional.ofNullable(i.faction)),
            StringRepresentable.fromEnum(IRefinementSet.Rarity::values).optionalFieldOf("rarity")
                    .forGetter(i -> Optional.ofNullable(i.rarity))
    ).apply(inst, (reward, faction, rarity) -> {
        Preconditions.checkArgument(reward.isEmpty() || reward.get() instanceof IRefinementItem, "Item must be a refinement item");
        Preconditions.checkArgument(reward.isEmpty() || matchFaction(((IRefinementItem) reward.get()).getExclusiveFaction(reward.get().getDefaultInstance()), faction.orElse(null)), "Faction must match item faction");
        return new RefinementItemReward((IRefinementItem) reward.orElse(null), faction.orElse(null), rarity.orElse(null));
    }));

    private static final RandomSource RANDOM = RandomSource.create();
    private static final boolean REFINEMENT_DEBUG = Boolean.getBoolean("vampirism.refinementDebug");

    private final @NotNull Supplier<@Nullable IRefinementItem> item;
    private final @Nullable IFaction<?> faction;
    private final @Nullable IRefinementSet.Rarity rarity;

    public RefinementItemReward(@Nullable IFaction<?> faction) {
        this(faction, null);
    }

    public RefinementItemReward(@Nullable IFaction<?> faction, IRefinementSet.@Nullable Rarity refinementRarity) {
        this(faction, () -> null, refinementRarity);
    }

    public RefinementItemReward(@Nullable IFaction<?> faction, @NotNull Supplier<@Nullable IRefinementItem> item, IRefinementSet.@Nullable Rarity refinementRarity) {
        super(ItemStack.EMPTY);
        this.item = item;
        this.faction = faction;
        this.rarity = refinementRarity;
    }

    private RefinementItemReward(@Nullable IRefinementItem reward, @Nullable IFaction<?> faction, IRefinementSet.@Nullable Rarity rarity) {
        super(ItemStack.EMPTY);
        this.item = () -> reward;
        this.faction = faction;
        this.rarity = rarity;
    }

    @Override
    public @NotNull ITaskRewardInstance createInstance(IFactionPlayer<?> player) {
        return new Instance(createItem());
    }

    @Override
    public List<ItemStack> getAllPossibleRewards() {
        IRefinementItem fixedItem = this.item.get();
        return fixedItem != null ? Collections.singletonList(new ItemStack(fixedItem.asItem())) : getAllRefinementItems();
    }

    protected <Z extends Item & IRefinementItem> @NotNull ItemStack createItem() {
        if (this.faction != null && !(this.faction instanceof IPlayableFaction<?>)) {
            VampirismModFabric.LOGGER.warn("Cannot create refinement reward for non-playable faction {}", this.faction.getID());
            return ItemStack.EMPTY;
        }

        IPlayableFaction<?> targetFaction = (IPlayableFaction<?>) this.faction;
        IRefinementItem fixedItem = this.item.get();
        if (targetFaction == null) {
            if (fixedItem != null) {
                targetFaction = (IPlayableFaction<?>) fixedItem.getExclusiveFaction(fixedItem.asItem().getDefaultInstance());
            } else {
                targetFaction = getRandomFactionWithAccessories();
            }
            if (targetFaction == null) {
                VampirismModFabric.LOGGER.warn("Cannot create refinement reward because no playable faction has refinement items registered yet");
                return ItemStack.EMPTY;
            }
        }

        Z rewardItem = fixedItem != null
                ? (Z) fixedItem
                : targetFaction.getRefinementItem(IRefinementItem.AccessorySlotType.values()[RANDOM.nextInt(IRefinementItem.AccessorySlotType.values().length)]);
        IRefinementItem.AccessorySlotType slot = rewardItem.getSlotType();

        List<WeightedEntry.Wrapper<IRefinementSet>> sets = new ArrayList<>();
        for (IRefinementSet set : VampirismRegistries.REFINEMENT_SETS.get()) {
            if (set.getFaction() == targetFaction
                    && (this.rarity == null || set.getRarity().ordinal() >= this.rarity.ordinal())
                    && set.getSlotType().map(restricted -> restricted == slot).orElse(true)
                    && set instanceof RefinementSet refinementSet) {
                sets.add(refinementSet.getWeightedRandom());
            }
        }

        ItemStack stack = new ItemStack(rewardItem);
        IPlayableFaction<?> selectedFaction = targetFaction;
        if (!sets.isEmpty()) {
            WeightedRandom.getRandomItem(RANDOM, sets)
                    .map(WeightedEntry.Wrapper::getData)
                    .ifPresent(set -> {
                        rewardItem.applyRefinementSet(stack, set);
                        debug("task reward refinement item={} faction={} slot={} rarityRequirement={} selected={} candidates={}",
                                rewardItem.asItem(), selectedFaction.getID(), slot, this.rarity, RegUtil.id(set), sets.size());
                    });
        } else {
            debug("task reward refinement item={} faction={} slot={} rarityRequirement={} result=missing_set",
                    rewardItem.asItem(), selectedFaction.getID(), slot, this.rarity);
        }
        return stack;
    }

    private @NotNull List<ItemStack> getAllRefinementItems() {
        IPlayableFaction<?>[] factions = this.faction instanceof IPlayableFaction<?> playable
                ? new IPlayableFaction[]{playable}
                : VampirismAPI.factionRegistry().getPlayableFactions();
        return Arrays.stream(factions)
                .filter(IPlayableFaction::hasRefinements)
                .flatMap(faction -> Arrays.stream(IRefinementItem.AccessorySlotType.values())
                        .map(faction::getRefinementItem))
                .map(item -> new ItemStack((Item) item))
                .toList();
    }

    private static @Nullable IPlayableFaction<?> getRandomFactionWithAccessories() {
        List<IPlayableFaction<?>> factions = Arrays.stream(VampirismAPI.factionRegistry().getPlayableFactions())
                .filter(IPlayableFaction::hasRefinements)
                .toList();
        if (factions.isEmpty()) {
            return null;
        }
        return factions.get(RANDOM.nextInt(factions.size()));
    }

    @Override
    public Codec<? extends TaskReward> codec() {
        return ModTasks.REFINEMENT_REWARD;
    }

    private static boolean matchFaction(@Nullable IFaction<?> target, @Nullable IFaction<?> faction) {
        return target == null || faction == null || target == faction;
    }

    private static void debug(@NotNull String message, Object... args) {
        if (REFINEMENT_DEBUG) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM REFINEMENT DEBUG] " + message, args);
        }
    }
}
