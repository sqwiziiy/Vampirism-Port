package de.teamlapen.vampirism.world.gen.structure.huntercamp;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class TentModelLayoutResourceTest {
    @Test
    void eachQuadrantSelectsItsMatchingCanopyAndBackPanelForAllFacings() {
        JsonArray tent = resource("assets/vampirism/blockstates/tent.json").getAsJsonArray("multipart");
        JsonArray tentMain = resource("assets/vampirism/blockstates/tent_main.json").getAsJsonArray("multipart");
        assertEquals(tent, tentMain, "the main block must render the same quadrant geometry");

        for (String facing : List.of("north", "east", "south", "west")) {
            int rotation = facingRotation(facing);
            for (int position = 0; position < 4; position++) {
                List<ModelPart> actual = partsFor(tent, facing, position);
                List<ModelPart> expected = new ArrayList<>();
                expected.add(new ModelPart(switch (position) {
                    case 0 -> "tent_br";
                    case 1 -> "tent_bl";
                    case 2 -> "tent_tl";
                    case 3 -> "tent_tr";
                    default -> throw new AssertionError(position);
                }, rotation));
                if (position == 2) {
                    expected.add(new ModelPart("tentback", (rotation + 180) % 360));
                } else if (position == 3) {
                    expected.add(new ModelPart("tentback_flipped", rotation));
                }
                assertEquals(expected, actual, "facing=" + facing + " position=" + position);
            }
        }
    }

    @Test
    void canopyQuadrantsShareOneParentAndBackPanelsKeepTheirOneSixtyFourthBlockSeam() {
        JsonObject parent = resource("assets/vampirism/models/block/tent.json");
        JsonArray elements = parent.getAsJsonArray("elements");
        assertEquals(3, elements.size());
        assertEquals(21, elements.get(1).getAsJsonObject().getAsJsonArray("to").get(0).getAsInt(),
                "the canopy sheet reaches into its neighboring quadrant");
        assertEquals(45, elements.get(1).getAsJsonObject().getAsJsonObject("rotation").get("angle").getAsInt());

        for (String quadrant : List.of("tent_br", "tent_bl", "tent_tl", "tent_tr")) {
            JsonObject model = resource("assets/vampirism/models/block/" + quadrant + ".json");
            assertEquals("vampirism:block/tent", model.get("parent").getAsString());
        }
        assertBackPanel("tentback.json");
        assertBackPanel("tentback_flipped.json");
    }

    private static void assertBackPanel(String path) {
        JsonObject panel = resource("assets/vampirism/models/block/" + path);
        JsonArray elements = panel.getAsJsonArray("elements");
        assertEquals(1, elements.size());
        JsonArray from = elements.get(0).getAsJsonObject().getAsJsonArray("from");
        JsonArray to = elements.get(0).getAsJsonObject().getAsJsonArray("to");
        assertEquals(16, from.get(2).getAsInt());
        assertEquals(16.0625, to.get(2).getAsDouble(), 0.000001,
                "the visible rear panel extends one sixteenth of a pixel beyond the block");
    }

    private static List<ModelPart> partsFor(JsonArray multipart, String facing, int position) {
        List<ModelPart> result = new ArrayList<>();
        for (int index = 0; index < multipart.size(); index++) {
            JsonObject part = multipart.get(index).getAsJsonObject();
            JsonObject when = part.getAsJsonObject("when");
            if (!facing.equals(when.get("facing").getAsString())
                    || !Integer.toString(position).equals(when.get("position").getAsString())) {
                continue;
            }
            JsonObject apply = part.getAsJsonObject("apply");
            String model = apply.get("model").getAsString();
            result.add(new ModelPart(model.substring(model.lastIndexOf('/') + 1),
                    apply.has("y") ? apply.get("y").getAsInt() : 0));
        }
        return result;
    }

    private static int facingRotation(String facing) {
        return switch (facing) {
            case "north" -> 0;
            case "east" -> 90;
            case "south" -> 180;
            case "west" -> 270;
            default -> throw new AssertionError(facing);
        };
    }

    private static JsonObject resource(String path) {
        InputStream stream = TentModelLayoutResourceTest.class.getClassLoader().getResourceAsStream(path);
        assertNotNull(stream, "Missing resource " + path);
        try (InputStream input = stream;
             InputStreamReader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (Exception exception) {
            throw new AssertionError("Could not parse " + path, exception);
        }
    }

    private record ModelPart(String name, int yRotation) {
    }
}
