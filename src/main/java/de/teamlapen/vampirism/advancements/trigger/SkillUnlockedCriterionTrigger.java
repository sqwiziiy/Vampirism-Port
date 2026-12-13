package de.teamlapen.vampirism.advancements.trigger;

import com.google.gson.JsonObject;
import de.teamlapen.vampirism.REFERENCE;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.util.RegUtil;
import net.minecraft.advancements.critereon.AbstractCriterionTriggerInstance;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.DeserializationContext;
import net.minecraft.advancements.critereon.SerializationContext;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.GsonHelper;

/** Forge-compatible advancement trigger for unlocking a skill. */
public final class SkillUnlockedCriterionTrigger extends SimpleCriterionTrigger<SkillUnlockedCriterionTrigger.Instance> {
    public static final ResourceLocation ID = new ResourceLocation(REFERENCE.MODID, "skill_unlocked");

    public void trigger(ServerPlayer player, ISkill<?> skill) {
        ResourceLocation id = RegUtil.id(skill);
        trigger(player, instance -> instance.skillId.equals(id));
    }

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    protected Instance createInstance(JsonObject json, ContextAwarePredicate predicate, DeserializationContext context) {
        return new Instance(new ResourceLocation(GsonHelper.getAsString(json, "skill")));
    }

    public static final class Instance extends AbstractCriterionTriggerInstance {
        private final ResourceLocation skillId;

        private Instance(ResourceLocation skillId) {
            super(ID, ContextAwarePredicate.ANY);
            this.skillId = skillId;
        }

        @Override
        public JsonObject serializeToJson(SerializationContext context) {
            JsonObject json = super.serializeToJson(context);
            json.addProperty("skill", skillId.toString());
            return json;
        }
    }
}
