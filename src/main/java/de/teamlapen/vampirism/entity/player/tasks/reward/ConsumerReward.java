package de.teamlapen.vampirism.entity.player.tasks.reward;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.entity.player.FactionPlayerConsumer;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.api.entity.player.task.ITaskRewardInstance;
import de.teamlapen.vampirism.api.entity.player.task.TaskReward;
import de.teamlapen.vampirism.core.ModTasks;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ExtraCodecs;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class ConsumerReward implements TaskReward, ITaskRewardInstance {

    public static final Codec<ConsumerReward> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            FactionPlayerConsumer.CODEC.fieldOf("consumer").forGetter(i -> i.consumer),
            ExtraCodecs.COMPONENT.fieldOf("description").forGetter(i -> i.description)
    ).apply(inst, ConsumerReward::new));

    private final @Nullable FactionPlayerConsumer consumer;
    private final Component description;

    public ConsumerReward(@Nullable FactionPlayerConsumer consumer, Component description) {
        this.consumer = consumer;
        this.description = description;
    }

    @Override
    public ITaskRewardInstance createInstance(IFactionPlayer<?> player) {
        return this;
    }

    @Override
    public Codec<ConsumerReward> codec() {
        return ModTasks.CONSUMER;
    }

    @Override
    public Component description() {
        return this.description;
    }

    @Override
    public void applyReward(IFactionPlayer<?> player) {
        if (this.consumer == null) {
            VampirismModFabric.LOGGER.warn("Skipping task consumer reward because its consumer id is not registered");
            return;
        }
        this.consumer.accept(player);
    }
}
