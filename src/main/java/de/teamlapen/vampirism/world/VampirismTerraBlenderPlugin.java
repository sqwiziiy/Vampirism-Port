package de.teamlapen.vampirism.world;

import terrablender.api.Regions;
import terrablender.api.TerraBlenderApi;

/**
 * TerraBlender entrypoint for Vampirism.
 *
 * <p>Phase 32C-fix-2: Regions.register() must be called from TerraBlender's own
 * entrypoint, NOT from the standard Fabric "main" initialiser. Calling it during
 * normal mod init caused an ExceptionInInitializerError because TerraBlender's
 * static registry structures (Regions.REGIONS, TerraBlender.CONFIG, etc.) are not
 * yet fully initialised when the "main" entrypoints run.
 *
 * <p>Fabric Loader discovers this class via the "terrablender" key in fabric.mod.json
 * and calls {@link #onTerraBlenderInitialized()} at the correct point in startup.
 */
public class VampirismTerraBlenderPlugin implements TerraBlenderApi {

    @Override
    public void onTerraBlenderInitialized() {
        Regions.register(new VampirismTerraBlenderRegion());
    }
}
