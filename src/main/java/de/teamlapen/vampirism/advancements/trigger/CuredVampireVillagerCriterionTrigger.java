package de.teamlapen.vampirism.advancements.trigger;

import com.google.gson.JsonObject;
import de.teamlapen.vampirism.REFERENCE;
import net.minecraft.advancements.critereon.AbstractCriterionTriggerInstance;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.DeserializationContext;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.SerializationContext;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.storage.loot.LootContext;

/** Forge-compatible advancement trigger for curing a vampire villager. */
public final class CuredVampireVillagerCriterionTrigger extends SimpleCriterionTrigger<CuredVampireVillagerCriterionTrigger.Instance> {
    public static final ResourceLocation ID = new ResourceLocation(REFERENCE.MODID, "cured_vampire_villager");

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    public void trigger(ServerPlayer player, Entity vampire, Villager villager) {
        LootContext vampireContext = EntityPredicate.createContext(player, vampire);
        LootContext villagerContext = EntityPredicate.createContext(player, villager);
        trigger(player, instance -> instance.vampire.matches(vampireContext) && instance.villager.matches(villagerContext));
    }

    @Override
    protected Instance createInstance(JsonObject json, ContextAwarePredicate predicate, DeserializationContext context) {
        ContextAwarePredicate vampire = EntityPredicate.fromJson(json, "vampire", context);
        ContextAwarePredicate villager = EntityPredicate.fromJson(json, "villager", context);
        return new Instance(predicate, vampire, villager);
    }

    public static final class Instance extends AbstractCriterionTriggerInstance {
        private final ContextAwarePredicate vampire;
        private final ContextAwarePredicate villager;

        private Instance(ContextAwarePredicate player, ContextAwarePredicate vampire, ContextAwarePredicate villager) {
            super(ID, player);
            this.vampire = vampire;
            this.villager = villager;
        }

        @Override
        public JsonObject serializeToJson(SerializationContext context) {
            JsonObject json = super.serializeToJson(context);
            json.add("vampire", vampire.toJson(context));
            json.add("villager", villager.toJson(context));
            return json;
        }
    }
}
