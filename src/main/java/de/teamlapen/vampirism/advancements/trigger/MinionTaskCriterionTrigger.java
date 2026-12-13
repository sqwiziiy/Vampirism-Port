package de.teamlapen.vampirism.advancements.trigger;

import com.google.gson.JsonObject;
import de.teamlapen.vampirism.REFERENCE;
import de.teamlapen.vampirism.api.entity.minion.IMinionTask;
import de.teamlapen.vampirism.util.RegUtil;
import net.minecraft.advancements.critereon.AbstractCriterionTriggerInstance;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.DeserializationContext;
import net.minecraft.advancements.critereon.SerializationContext;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Forge-compatible advancement trigger for completed minion tasks. */
public final class MinionTaskCriterionTrigger extends SimpleCriterionTrigger<MinionTaskCriterionTrigger.Instance> {
    public static final ResourceLocation ID = new ResourceLocation(REFERENCE.MODID, "minion_tasks");

    public void trigger(ServerPlayer player, IMinionTask<?, ?> task) {
        trigger(player, instance -> instance.task == task);
    }

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    protected Instance createInstance(JsonObject json, ContextAwarePredicate predicate, DeserializationContext context) {
        IMinionTask<?, ?> task = RegUtil.getMinionTask(new ResourceLocation(json.get("action").getAsString()));
        if (task == null) {
            throw new IllegalArgumentException("Could not deserialize minion trigger");
        }
        return new Instance(task);
    }

    public static final class Instance extends AbstractCriterionTriggerInstance {
        private final IMinionTask<?, ?> task;

        private Instance(IMinionTask<?, ?> task) {
            super(ID, ContextAwarePredicate.ANY);
            this.task = task;
        }

        @Override
        public JsonObject serializeToJson(SerializationContext context) {
            JsonObject json = super.serializeToJson(context);
            json.addProperty("action", RegUtil.id(task).toString());
            return json;
        }
    }
}
