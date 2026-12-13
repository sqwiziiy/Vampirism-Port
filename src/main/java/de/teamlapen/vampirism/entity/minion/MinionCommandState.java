package de.teamlapen.vampirism.entity.minion;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;
import java.util.Optional;

public enum MinionCommandState {
    FOLLOW_LORD("text.vampirism.minion.command.follow_lord", true, 0),
    STAY("text.vampirism.minion.command.stay", false, 5),
    DEFEND_AREA("text.vampirism.minion.command.defend_area", false, 10),
    PROTECT_LORD("text.vampirism.minion.command.protect_lord", true, 0);

    private final String translationKey;
    private final boolean followOwner;
    private final int restrictionRadius;

    MinionCommandState(@NotNull String translationKey, boolean followOwner, int restrictionRadius) {
        this.translationKey = translationKey;
        this.followOwner = followOwner;
        this.restrictionRadius = restrictionRadius;
    }

    public static @NotNull MinionCommandState byOrdinal(int ordinal) {
        MinionCommandState[] values = values();
        if (ordinal < 0 || ordinal >= values.length) {
            return STAY;
        }
        return values[ordinal];
    }

    public static @NotNull MinionCommandState byName(@NotNull String name) {
        for (MinionCommandState state : values()) {
            if (state.name().equalsIgnoreCase(name)) {
                return state;
            }
        }
        return STAY;
    }

    public static @NotNull Optional<MinionCommandState> byTaskId(@NotNull ResourceLocation taskId) {
        if (!"vampirism".equals(taskId.getNamespace())) {
            return Optional.empty();
        }
        String path = taskId.getPath();
        for (MinionCommandState state : values()) {
            if (state.taskId().getPath().equals(path)) {
                return Optional.of(state);
            }
        }
        return Optional.empty();
    }

    public @NotNull MinionCommandState cycle() {
        return switch (this) {
            case STAY -> FOLLOW_LORD;
            case FOLLOW_LORD -> DEFEND_AREA;
            case DEFEND_AREA -> PROTECT_LORD;
            case PROTECT_LORD -> STAY;
        };
    }

    public boolean shouldFollowOwner() {
        return followOwner;
    }

    public boolean usesRestriction() {
        return this.restrictionRadius > 0;
    }

    public int restrictionRadius() {
        return restrictionRadius;
    }

    public @NotNull String translationKey() {
        return translationKey;
    }

    public @NotNull ResourceLocation taskId() {
        return new ResourceLocation("vampirism", this.name().toLowerCase(Locale.ROOT));
    }
}
