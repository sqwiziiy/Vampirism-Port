package de.teamlapen.vampirism.entity;

import de.teamlapen.vampirism.config.VampirismConfig;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ImobConversionPolicyTest {

    @Test
    void dedicatedModesMatchForgeAndSmartRemainsNonHostile() {
        assertEquals(Optional.of(true), decision(true, VampirismConfig.Server.IMobOptions.ALWAYS_IMOB,
                false, false, false, false));
        assertEquals(Optional.of(false), decision(true, VampirismConfig.Server.IMobOptions.NEVER_IMOB,
                false, false, false, true));
        assertEquals(Optional.of(false), decision(true, VampirismConfig.Server.IMobOptions.SMART,
                false, false, false, true));
    }

    @Test
    void integratedSmartUsesOnlyTheHostFactionAndRequiresALiveHost() {
        var smart = VampirismConfig.Server.IMobOptions.SMART;
        assertEquals(Optional.empty(), decision(false, smart, false, true, false, true));
        assertEquals(Optional.of(true), decision(false, smart, true, true, false, true));
        assertEquals(Optional.of(false), decision(false, smart, true, true, false, false));
        assertEquals(Optional.of(false), decision(false, smart, true, false, true, true));
        assertEquals(Optional.of(true), decision(false, smart, true, false, false, true));
    }

    @Test
    void explicitModesIgnoreIntegratedFactionContext() {
        assertEquals(Optional.of(true), decision(false, VampirismConfig.Server.IMobOptions.ALWAYS_IMOB,
                false, false, true, false));
        assertEquals(Optional.of(false), decision(false, VampirismConfig.Server.IMobOptions.NEVER_IMOB,
                false, true, false, true));
    }

    private static Optional<Boolean> decision(boolean dedicated, VampirismConfig.Server.IMobOptions mode,
                                              boolean hostAvailable, boolean hostNeutral, boolean sameFaction,
                                              boolean mobHostileTowardsNeutral) {
        return ImobConversionPolicy.desiredEnemyState(dedicated, mode, hostAvailable, hostNeutral, sameFaction,
                mobHostileTowardsNeutral);
    }
}
