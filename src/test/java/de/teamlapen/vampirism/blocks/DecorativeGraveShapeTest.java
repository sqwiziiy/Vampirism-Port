package de.teamlapen.vampirism.blocks;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.teamlapen.lib.lib.util.UtilLib;
import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DecorativeGraveShapeTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/vampirism");

    @BeforeAll
    static void bootstrapVanilla() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void allFourDecorationsMatchEveryModelBoxAndBlockstateRotation() throws IOException {
        Map<String, VoxelShape> shapes = Map.of(
                "tombstone1", VampirismVoxelShapes.TOMBSTONE1,
                "tombstone2", VampirismVoxelShapes.TOMBSTONE2,
                "tombstone3", VampirismVoxelShapes.TOMBSTONE3,
                "grave_cage", VampirismVoxelShapes.GRAVE_CAGE);
        for (var entry : shapes.entrySet()) {
            String name = entry.getKey();
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                int rotation = modelRotation(name, facing);
                VoxelShape expected = expectedModel(name, rotation);
                VoxelShape actual = rotate(entry.getValue(), facing);
                assertEquivalent(expected, actual, name + "/" + facing);
                assertTrue(Shapes.joinIsNotEmpty(actual, Shapes.block(), BooleanOp.NOT_SAME), name + " is not a full cube");
            }
        }
    }

    @Test
    void largeModelIsPartitionedAtTheBlockBoundaryForAllFacings() throws IOException {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VoxelShape bottom = rotate(VampirismVoxelShapes.TOMBSTONE3_MAIN, facing);
            VoxelShape top = rotate(VampirismVoxelShapes.TOMBSTONE3_SUB, facing);
            assertEquals(1.0, bottom.bounds().maxY, 1e-9);
            assertEquals(0.0, top.bounds().minY, 1e-9);
            assertEquals(11.0 / 16.0, top.bounds().maxY, 1e-9);
            assertEquivalent(expectedModel("tombstone3", modelRotation("tombstone3", facing)),
                    Shapes.or(bottom, top.move(0.0, 1.0, 0.0)), facing.toString());
        }
    }

    @Test
    void graveCageHasBarsAndRealGapsInsteadOfAnEnclosingCuboid() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VoxelShape actual = rotate(VampirismVoxelShapes.GRAVE_CAGE, facing);
            assertEquals(0.75, actual.bounds().maxY, 1e-9);
            VoxelShape center = Shapes.box(0.48, 0.1, 0.48, 0.52, 0.2, 0.52);
            assertFalse(Shapes.joinIsNotEmpty(actual, center, BooleanOp.AND), facing.toString());
            VoxelShape corner = rotate(Shapes.box(0.025, 0.1, 0.025, 0.075, 0.2, 0.075), facing);
            assertTrue(Shapes.joinIsNotEmpty(actual, corner, BooleanOp.AND), facing.toString());
        }
    }

    private static VoxelShape expectedModel(String name, int rotation) throws IOException {
        JsonArray elements = read(ASSETS.resolve("models/block/" + name + ".json")).getAsJsonArray("elements");
        List<VoxelShape> boxes = new ArrayList<>();
        for (var element : elements) {
            JsonObject box = element.getAsJsonObject();
            if (box.has("rotation")) {
                assertEquals(0.0, box.getAsJsonObject("rotation").get("angle").getAsDouble(),
                        "This axis-aligned contract must be updated for a slanted model");
            }
            JsonArray from = box.getAsJsonArray("from");
            JsonArray to = box.getAsJsonArray("to");
            double x1 = from.get(0).getAsDouble(), x2 = to.get(0).getAsDouble();
            double z1 = from.get(2).getAsDouble(), z2 = to.get(2).getAsDouble();
            double minX, maxX, minZ, maxZ;
            switch (rotation) {
                case 0 -> { minX = x1; maxX = x2; minZ = z1; maxZ = z2; }
                case 90 -> { minX = 16 - z2; maxX = 16 - z1; minZ = x1; maxZ = x2; }
                case 180 -> { minX = 16 - x2; maxX = 16 - x1; minZ = 16 - z2; maxZ = 16 - z1; }
                case 270 -> { minX = z1; maxX = z2; minZ = 16 - x2; maxZ = 16 - x1; }
                default -> throw new AssertionError("Unexpected blockstate Y rotation: " + rotation);
            }
            boxes.add(Shapes.box(minX / 16, from.get(1).getAsDouble() / 16, minZ / 16,
                    maxX / 16, to.get(1).getAsDouble() / 16, maxZ / 16));
        }
        VoxelShape expected = Shapes.empty();
        for (VoxelShape box : boxes) {
            expected = Shapes.or(expected, box);
        }
        return expected;
    }

    private static int modelRotation(String name, Direction facing) throws IOException {
        JsonObject variants = read(ASSETS.resolve("blockstates/" + name + ".json")).getAsJsonObject("variants");
        String prefix = "facing=" + facing.getName();
        JsonObject model = variants.getAsJsonObject(name.equals("tombstone3") ? prefix + ",part=main" : prefix);
        assertEquals("vampirism:block/" + name, model.get("model").getAsString());
        int y = model.has("y") ? model.get("y").getAsInt() : 0;
        if (name.equals("tombstone3")) {
            // Existing partial variants apply to either value of the new paired property.
            JsonObject sub = variants.getAsJsonObject(prefix + ",part=sub");
            assertEquals(model, sub);
        }
        return y;
    }

    private static JsonObject read(Path path) throws IOException {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }

    private static VoxelShape rotate(VoxelShape north, Direction direction) {
        return switch (direction) {
            case NORTH -> north;
            case EAST -> UtilLib.rotateShape(north, UtilLib.RotationAmount.NINETY);
            case SOUTH -> UtilLib.rotateShape(north, UtilLib.RotationAmount.HUNDRED_EIGHTY);
            case WEST -> UtilLib.rotateShape(north, UtilLib.RotationAmount.TWO_HUNDRED_SEVENTY);
            default -> throw new AssertionError(direction);
        };
    }

    private static void assertEquivalent(VoxelShape expected, VoxelShape actual, String message) {
        assertFalse(Shapes.joinIsNotEmpty(expected, actual, BooleanOp.NOT_SAME), message);
    }
}
