package de.teamlapen.vampirism.advancements.trigger;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.mixin.PlayerAdvancementsAccessor;
import net.minecraft.advancements.CriterionTriggerInstance;
import net.minecraft.advancements.critereon.AbstractCriterionTriggerInstance;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.DeserializationContext;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/** Reusable faction and level criterion used by faction progression advancements. */
public final class FactionCriterionTrigger extends SimpleCriterionTrigger<FactionCriterionTrigger.Instance> {
    public static final ResourceLocation ID = new ResourceLocation("vampirism", "faction");

    public void trigger(ServerPlayer player, @Nullable IPlayableFaction<?> faction, int level, int lordLevel) {
        trigger(player, instance -> instance.matches(faction, level, lordLevel));
    }

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    public void revokeAll(ServerPlayer player) {
        revoke(player, instance -> true);
    }

    public void revokeLevel(ServerPlayer player, @Nullable IPlayableFaction<?> faction, Type type, int newLevel) {
        revoke(player, instance -> instance.matchesRevocation(faction, type, newLevel));
    }

    private void revoke(ServerPlayer player, java.util.function.Predicate<Instance> predicate) {
        PlayerAdvancements advancements = player.getAdvancements();
        ((PlayerAdvancementsAccessor) advancements).getProgress().entrySet().stream()
                .filter(entry -> !entry.getValue().isDone())
                .forEach(entry -> {
                    boolean hasMatchingCriterion = entry.getKey().getCriteria().values().stream().anyMatch(criterion -> {
                        CriterionTriggerInstance trigger = criterion.getTrigger();
                        return trigger != null && ID.equals(trigger.getCriterion())
                                && predicate.test((Instance) trigger);
                    });
                    if (hasMatchingCriterion) {
                        entry.getValue().getCompletedCriteria().forEach(criterion ->
                                advancements.revoke(entry.getKey(), criterion));
                    }
                });
    }

    @Override
    protected Instance createInstance(JsonObject json, ContextAwarePredicate predicate, DeserializationContext context) {
        Type type = Type.valueOf(json.has("type") ? json.get("type").getAsString().toUpperCase(java.util.Locale.ROOT) : "LEVEL");
        IPlayableFaction<?> faction = null;
        if (json.has("faction") && !json.get("faction").isJsonNull()
                && !"null".equals(json.get("faction").getAsString())) {
            ResourceLocation factionId = new ResourceLocation(json.get("faction").getAsString());
            if (VampirismAPI.factionRegistry() != null) {
                for (IPlayableFaction<?> candidate : VampirismAPI.factionRegistry().getPlayableFactions()) {
                    if (factionId.equals(candidate.getID())) {
                        faction = candidate;
                        break;
                    }
                }
            }
            if (faction == null) {
                throw new JsonParseException("Unknown Vampirism faction criterion id: " + factionId);
            }
        }
        int level = json.has("level") ? json.get("level").getAsInt() : 1;
        return new Instance(ID, predicate, type, faction, level);
    }

    public enum Type {
        LEVEL,
        LORD
    }

    public static final class Instance extends AbstractCriterionTriggerInstance {
        private final Type type;
        @Nullable
        private final IPlayableFaction<?> faction;
        private final int level;

        public Instance(ResourceLocation id, ContextAwarePredicate predicate, Type type,
                        @Nullable IPlayableFaction<?> faction, int level) {
            super(id, predicate);
            this.type = type;
            this.faction = faction;
            this.level = level;
        }

        public boolean matches(@Nullable IPlayableFaction<?> currentFaction, int currentLevel, int currentLordLevel) {
            if (!Objects.equals(faction, currentFaction)) {
                return false;
            }
            return (type == Type.LORD ? currentLordLevel : currentLevel) >= level;
        }

        boolean matchesRevocation(@Nullable IPlayableFaction<?> currentFaction, Type currentType, int newLevel) {
            return AdvancementCriterionRevocationPolicy.shouldRevoke(
                    faction == null ? null : faction.getID().toString(),
                    type == Type.LORD ? AdvancementCriterionRevocationPolicy.LevelType.LORD
                            : AdvancementCriterionRevocationPolicy.LevelType.LEVEL,
                    level,
                    currentFaction == null ? null : currentFaction.getID().toString(),
                    currentType == Type.LORD ? AdvancementCriterionRevocationPolicy.LevelType.LORD
                            : AdvancementCriterionRevocationPolicy.LevelType.LEVEL,
                    newLevel);
        }

        @Override
        public JsonObject serializeToJson(net.minecraft.advancements.critereon.SerializationContext context) {
            JsonObject json = super.serializeToJson(context);
            json.addProperty("type", type.name());
            json.addProperty("faction", faction == null ? "null" : faction.getID().toString());
            json.addProperty("level", level);
            return json;
        }
    }
}
