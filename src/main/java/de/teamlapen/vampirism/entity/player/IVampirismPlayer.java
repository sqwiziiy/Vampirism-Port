package de.teamlapen.vampirism.entity.player;

/**
 * Interface injected into Player via Mixin to provide access to VampirismPlayerAttributes.
 * Implemented by {@link de.teamlapen.vampirism.mixin.MixinPlayerEntity}
 */
public interface IVampirismPlayer {
    /**
     * @return The cached player attributes for quick access
     */
    VampirismPlayerAttributes getVampAtts();
}
