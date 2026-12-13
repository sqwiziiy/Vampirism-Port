package de.teamlapen.vampirism.entity.player.tasks.reward;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.api.entity.player.task.ITaskRewardInstance;
import de.teamlapen.vampirism.api.entity.player.task.TaskReward;
import de.teamlapen.vampirism.core.ModTasks;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ExtraCodecs;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;

public class LordLevelReward implements TaskReward, ITaskRewardInstance {
    private static final Logger LOGGER = LogManager.getLogger(LordLevelReward.class);
    private static final boolean LORD_DEBUG = Boolean.getBoolean("vampirism.lordDebug");

    public static final Codec<LordLevelReward> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            Codec.INT.fieldOf("targetLevel").forGetter(i -> i.targetLevel),
            ExtraCodecs.COMPONENT.fieldOf("description").forGetter(i -> i.description)
    ).apply(inst, LordLevelReward::new));

    public final int targetLevel;
    private final Component description;

    public LordLevelReward(int targetLevel, Component description) {
        this.targetLevel = targetLevel;
        this.description = description;
    }

    public LordLevelReward(int targetLevel) {
        this(targetLevel, Component.translatable("task_reward.vampirism.lord_level_reward", targetLevel));
    }

    @Override
    public void applyReward(@NotNull IFactionPlayer<?> player) {
        FactionPlayerHandler.getOpt(player.getRepresentingPlayer()).ifPresent(handler -> {
            debug("attempt player={} faction={} factionLevel={} lordBefore={} target={}",
                    player.getRepresentingPlayer().getGameProfile().getName(), player.getFaction().getID(),
                    handler.getCurrentLevel(), handler.getLordLevel(), targetLevel);
            if (handler.getLordLevel() == targetLevel - 1) {
                handler.setLordLevel(targetLevel);
            }
            debug("result player={} lordAfter={}", player.getRepresentingPlayer().getGameProfile().getName(), handler.getLordLevel());
        });
    }

    @Override
    public @NotNull ITaskRewardInstance createInstance(IFactionPlayer<?> player) {
        return this;
    }

    @Override
    public Codec<LordLevelReward> codec() {
        return ModTasks.LORD_LEVEL_REWARD;
    }

    @Override
    public Component description() {
        return this.description;
    }

    private static void debug(@NotNull String message, Object... args) {
        if (LORD_DEBUG) {
            LOGGER.info("[VAMPIRISM LORD DEBUG] lord reward " + message, args);
        }
    }
}
