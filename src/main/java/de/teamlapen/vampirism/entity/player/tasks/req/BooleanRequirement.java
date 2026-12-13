package de.teamlapen.vampirism.entity.player.tasks.req;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.entity.player.FactionPlayerBooleanSupplier;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.api.entity.player.task.TaskRequirement;
import de.teamlapen.vampirism.core.ModTasks;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public record BooleanRequirement(@NotNull ResourceLocation id, @Nullable FactionPlayerBooleanSupplier function,
                                 @NotNull Component description) implements TaskRequirement.Requirement<Boolean> {

    public static final Codec<BooleanRequirement> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            ResourceLocation.CODEC.optionalFieldOf("id").forGetter(s -> Optional.of(s.id)),
            FactionPlayerBooleanSupplier.CODEC.fieldOf("function").forGetter(i -> i.function),
            ExtraCodecs.COMPONENT.fieldOf("description").forGetter(s -> s.description)
    ).apply(inst, (id, supplier, desc) -> new BooleanRequirement(id.orElseGet(() -> getSupplierId(supplier)), supplier, desc)));

    public BooleanRequirement(@Nullable FactionPlayerBooleanSupplier function, Component description) {
        this(getSupplierId(function), function, description);
    }

    @Override
    public @NotNull Boolean getStat(IFactionPlayer<?> player) {
        if (this.function == null) {
            VampirismModFabric.LOGGER.warn("Task boolean requirement {} cannot run because its function id is not registered", this.id);
            return false;
        }
        return this.function.apply(player);
    }

    @Override
    public Codec<? extends TaskRequirement.Requirement<?>> codec() {
        return ModTasks.BOOLEAN_REQUIREMENT;
    }

    private static @NotNull ResourceLocation getSupplierId(@Nullable FactionPlayerBooleanSupplier supplier) {
        if (supplier != null) {
            ResourceLocation id = FactionPlayerBooleanSupplier.getId(supplier);
            if (id != null) {
                return id;
            }
        }
        return new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "unknown_boolean_requirement");
    }
}
