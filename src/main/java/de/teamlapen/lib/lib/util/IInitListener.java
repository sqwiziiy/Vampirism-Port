package de.teamlapen.lib.lib.util;

/**
 * Simple interface providing init step callbacks.
 * Replaces Forge's FMLCommonSetupEvent / ParallelDispatchEvent based pattern.
 */
public interface IInitListener {

    default void onInitStep(Step step) {
    }

    enum Step {
        CLIENT_SETUP, COMMON_SETUP, LOAD_COMPLETE
    }
}
