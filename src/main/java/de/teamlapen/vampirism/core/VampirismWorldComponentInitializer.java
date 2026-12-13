package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.world.VampirismWorldComponent;
import dev.onyxstudios.cca.api.v3.world.WorldComponentFactoryRegistry;
import dev.onyxstudios.cca.api.v3.world.WorldComponentInitializer;
import de.teamlapen.vampirism.core.VampirismComponentKeys;

/**
 * CCA entrypoint: attaches Vampirism components to worlds (Level).
 *
 * Registered via fabric.mod.json "cardinal-components-world" entrypoint key.
 *
 * VampirismWorld is runtime-only (no persistence): garlic strength map,
 * totem data cached at runtime. The original Forge implementation had
 * an empty saveNBTData/loadNBTData in VampirismWorld.
 */
public class VampirismWorldComponentInitializer implements WorldComponentInitializer {

    @Override
    public void registerWorldComponentFactories(WorldComponentFactoryRegistry registry) {
        registry.register(VampirismComponentKeys.VAMPIRISM_WORLD, VampirismWorldComponent::new);
    }
}
