package de.teamlapen.vampirism.core;

import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CreativeTabOrderResourceTest {
    private static final String RESOURCE_NAME = "vampirism-creative-tab-order.txt";
    private static final int FORGE_EXPLICIT_ENTRY_COUNT = 254;
    private static final String FORGE_ORDER_SHA256 = "a6631b066f504d2b7d38d31df01578ae04e3e988e1a29816f9e8b82c0ba68d97";
    private static final Set<String> SUPPORTED_KINDS = Set.of("addItem", "addBlock", "addGen", "oil_loop");

    @Test
    void resourceIsAvailableExactlyOnceAtClasspathRoot() throws IOException {
        ClassLoader classLoader = getClass().getClassLoader();
        Enumeration<URL> resources = classLoader.getResources(RESOURCE_NAME);
        List<URL> matches = new ArrayList<>();
        while (resources.hasMoreElements()) {
            matches.add(resources.nextElement());
        }

        assertEquals(1, matches.size(), "creative order must be packaged once at the classpath root");
        assertNotNull(classLoader.getResource(RESOURCE_NAME), "creative order must be available from the classpath root");
        assertFalse(readRows(classLoader).isEmpty(), "creative order resource must not be empty");
    }

    @Test
    void resourceRowsPreserveThePinnedForgeExplicitOrder() throws Exception {
        List<String[]> rows = readRows(getClass().getClassLoader());
        assertEquals(FORGE_EXPLICIT_ENTRY_COUNT, rows.size(), "254 explicit Forge generator entries; expanded stacks are counted separately");

        Set<String> observedKinds = new HashSet<>();
        StringBuilder orderedCalls = new StringBuilder();
        for (int index = 0; index < rows.size(); index++) {
            String[] fields = rows.get(index);
            assertEquals(3, fields.length, "row " + (index + 1) + " must have exactly three fields");
            for (String field : fields) {
                assertFalse(field.isBlank(), "row " + (index + 1) + " must not contain blank fields");
            }
            assertTrue(SUPPORTED_KINDS.contains(fields[0]), "row " + (index + 1) + " has unsupported kind " + fields[0]);
            observedKinds.add(fields[0]);
            orderedCalls.append(fields[0]).append('|').append(fields[1]).append('\n');
        }

        assertEquals(SUPPORTED_KINDS, observedKinds, "all Forge call kinds must retain their distinct handling");
        assertEquals("HEART_SEEKER_NORMAL", rows.get(0)[1], "first explicit Forge entry changed");
        assertTrue(rows.stream().anyMatch(row -> row[0].equals("addBlock") && row[1].equals("VAMPIRE_BEACON")),
                "known Forge block sentinel is missing");
        String actualOrderHash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(orderedCalls.toString().getBytes(StandardCharsets.UTF_8)));
        assertEquals(FORGE_ORDER_SHA256, actualOrderHash, "explicit Forge call order or kind changed");
    }

    private static List<String[]> readRows(ClassLoader classLoader) throws IOException {
        InputStream stream = classLoader.getResourceAsStream(RESOURCE_NAME);
        assertNotNull(stream, "missing /" + RESOURCE_NAME + " from processed resources");
        List<String[]> rows = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                assertFalse(line.isBlank(), "creative order contains a blank row");
                String[] fields = line.split("\\|", -1);
                assertEquals(3, fields.length, "malformed creative order row: " + line);
                rows.add(fields);
            }
        }
        return rows;
    }
}
