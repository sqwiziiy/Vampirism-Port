package de.teamlapen.vampirism.core;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

class CreativeTabParityResourceTest {
    @Test
    void ownerObservedItemsRemainInTheirForgeCreativeGroups() throws IOException {
        String order = Files.readString(Path.of("src/main/resources/vampirism-creative-tab-order.txt"));
        assertTrue(order.lines().anyMatch(line -> line.equals("addBlock|DIRECT_CURSED_BARK|plants")));
        assertTrue(order.lines().anyMatch(line -> line.equals("addBlock|CROSS|decorative_blocks")));
        assertTrue(order.lines().anyMatch(line -> line.equals("addItem|WEAK_HUMAN_HEART|items")));
    }
}
