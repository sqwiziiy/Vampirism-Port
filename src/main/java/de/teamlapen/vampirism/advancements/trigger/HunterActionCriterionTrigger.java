package de.teamlapen.vampirism.advancements.trigger;

import com.google.gson.JsonObject;
import de.teamlapen.vampirism.REFERENCE;
import net.minecraft.advancements.critereon.AbstractCriterionTriggerInstance;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.DeserializationContext;
import net.minecraft.advancements.critereon.SerializationContext;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Forge-compatible advancement trigger for hunter actions. */
public final class HunterActionCriterionTrigger extends SimpleCriterionTrigger<HunterActionCriterionTrigger.Instance> {
    public static final ResourceLocation ID = new ResourceLocation(REFERENCE.MODID, "hunter_action");
    private static final Logger LOGGER = LogManager.getLogger();

    public void trigger(ServerPlayer player, Action action) {
        trigger(player, instance -> instance.action == action);
    }

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    protected Instance createInstance(JsonObject json, ContextAwarePredicate predicate, DeserializationContext context) {
        Action action = Action.NONE;
        if (json.has("action")) {
            try {
                action = Action.valueOf(json.get("action").getAsString().toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException exception) {
                LOGGER.warn("Action {} does not exist", json.get("action").getAsString());
            }
        } else {
            LOGGER.warn("Action not specified");
        }
        return new Instance(action);
    }

    public enum Action {
        STAKE, NONE
    }

    public static final class Instance extends AbstractCriterionTriggerInstance {
        private final Action action;

        private Instance(Action action) {
            super(ID, ContextAwarePredicate.ANY);
            this.action = action;
        }

        @Override
        public JsonObject serializeToJson(SerializationContext context) {
            JsonObject json = super.serializeToJson(context);
            json.addProperty("action", action.name());
            return json;
        }
    }
}
