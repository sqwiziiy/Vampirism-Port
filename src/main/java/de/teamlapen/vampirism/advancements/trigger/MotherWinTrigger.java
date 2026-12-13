package de.teamlapen.vampirism.advancements.trigger;

import com.google.gson.JsonObject;
import net.minecraft.advancements.critereon.AbstractCriterionTriggerInstance;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.DeserializationContext;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Server-side criterion fired when a player participates in a completed Mother encounter. */
public final class MotherWinTrigger extends SimpleCriterionTrigger<MotherWinTrigger.Instance> {
    public static final ResourceLocation ID = new ResourceLocation("vampirism", "mother_win");

    public void trigger(ServerPlayer player) {
        trigger(player, instance -> true);
    }

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    protected Instance createInstance(JsonObject json, ContextAwarePredicate predicate, DeserializationContext context) {
        return new Instance(ID, predicate);
    }

    public static final class Instance extends AbstractCriterionTriggerInstance {
        public Instance(ResourceLocation id, ContextAwarePredicate predicate) {
            super(id, predicate);
        }
    }
}
