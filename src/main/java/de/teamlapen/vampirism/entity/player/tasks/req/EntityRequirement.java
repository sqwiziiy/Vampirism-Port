package de.teamlapen.vampirism.entity.player.tasks.req;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.api.entity.player.task.TaskRequirement;
import de.teamlapen.vampirism.core.ModTasks;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.EntityType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Optional;

public record EntityRequirement(@NotNull ResourceLocation id, @NotNull EntityType<?> entityType,
                                @Range(from = 0, to = Integer.MAX_VALUE) int amount,
                                @NotNull Component description) implements TaskRequirement.Requirement<EntityType<?>> {

    public static final Codec<EntityRequirement> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            ResourceLocation.CODEC.optionalFieldOf("id").forGetter(s -> Optional.of(s.id)),
            BuiltInRegistries.ENTITY_TYPE.byNameCodec().fieldOf("entityType").forGetter(i -> i.entityType),
            Codec.INT.fieldOf("amount").forGetter(s -> s.amount),
            ExtraCodecs.COMPONENT.fieldOf("description").forGetter(s -> s.description)
    ).apply(inst, (id, type, amount, desc) -> new EntityRequirement(id.orElseGet(() -> BuiltInRegistries.ENTITY_TYPE.getKey(type)), type, amount, desc)));

    public EntityRequirement(@NotNull EntityType<?> entityType, int amount, Component component) {
        this(BuiltInRegistries.ENTITY_TYPE.getKey(entityType), entityType, amount, component);
    }

    @Override
    public int getAmount(IFactionPlayer<?> player) {
        return amount;
    }

    @Override
    public @NotNull EntityType<?> getStat(IFactionPlayer<?> player) {
        return entityType;
    }

    @Override
    public @NotNull TaskRequirement.Type getType() {
        return TaskRequirement.Type.ENTITY;
    }

    @Override
    public Codec<? extends TaskRequirement.Requirement<?>> codec() {
        return ModTasks.ENTITY_REQUIREMENT;
    }
}
