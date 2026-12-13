package de.teamlapen.vampirism.entity.minion.management;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MinionRecallLocationTest {
    @Test
    void optionalLocationRoundTripsDimensionAndChunkCoordinates() {
        MinionRecallLocation expected = new MinionRecallLocation(new ResourceLocation("minecraft", "the_nether"), -17, 42);
        CompoundTag tag = new CompoundTag();

        expected.write(tag);

        assertEquals(expected, MinionRecallLocation.read(tag).orElseThrow());
    }

    @Test
    void legacyRecordWithoutLocationStaysReadableAsUnlocated() {
        CompoundTag oldEntry = new CompoundTag();
        oldEntry.putString("lifecycle", "ACTIVE");

        assertTrue(MinionRecallLocation.read(oldEntry).isEmpty());
        assertEquals("ACTIVE", oldEntry.getString("lifecycle"));
    }

    @Test
    void incompleteLocationIsNotPartiallyAccepted() {
        CompoundTag tag = new CompoundTag();
        tag.putString("last_location_dimension", "minecraft:overworld");
        tag.putInt("last_location_chunk_x", 3);

        assertTrue(MinionRecallLocation.read(tag).isEmpty());
    }

    @Test
    void malformedDimensionIsRejectedWithoutChangingOtherNbt() {
        CompoundTag tag = new CompoundTag();
        tag.putString("last_location_dimension", "bad id with spaces");
        tag.putInt("last_location_chunk_x", -2);
        tag.putInt("last_location_chunk_z", 9);

        assertFalse(MinionRecallLocation.read(tag).isPresent());
        assertEquals(-2, tag.getInt("last_location_chunk_x"));
    }
}
