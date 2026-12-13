package de.teamlapen.vampirism.world.gen.structure.templatesystem;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import de.teamlapen.vampirism.config.VampirismConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TotemFactionConfigCodecTest {
    @AfterEach
    void resetChance() {
        VampirismConfig.COMMON.villageTotemFactionChance.reset();
    }

    @Test
    void omittedProcessorChanceUsesLoadedCommonSettingAndExplicitDataStillWins() {
        VampirismConfig.COMMON.villageTotemFactionChance.set(0.0);
        var fromConfig = TotemFactionStructureProcessor.CODEC.parse(JsonOps.INSTANCE,
                JsonParser.parseString("{}")).getOrThrow(false, ignored -> { });
        assertEquals(0.0F, fromConfig.chance());

        VampirismConfig.COMMON.villageTotemFactionChance.set(1.0);
        var explicit = TotemFactionStructureProcessor.CODEC.parse(JsonOps.INSTANCE,
                JsonParser.parseString("{\"chance\":0.25}")).getOrThrow(false, ignored -> { });
        assertEquals(0.25F, explicit.chance());
    }
}
