package de.teamlapen.vampirism.entity.minion.management;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MinionRecallLocationDataTest {
    @Test
    void worldIndexPersistsOwnerScopedLocationAndKeepsTheNewerRecordDuringLegacyMigration() {
        UUID owner = UUID.randomUUID();
        UUID entity = UUID.randomUUID();
        MinionRecallLocation original = new MinionRecallLocation(new ResourceLocation("minecraft", "overworld"), 12, -7);
        MinionRecallLocation newer = new MinionRecallLocation(new ResourceLocation("minecraft", "the_nether"), -3, 9);
        MinionRecallLocationData data = new MinionRecallLocationData();

        assertTrue(data.record(owner, entity, newer));
        assertFalse(data.recordIfAbsent(owner, entity, original), "legacy player data must not replace a world-index update");
        assertTrue(data.recordIfAbsent(owner, UUID.randomUUID(), original), "a legacy location should seed a missing world-index entry");

        CompoundTag saved = data.save(new CompoundTag());
        MinionRecallLocationData restored = MinionRecallLocationData.load(saved);

        assertEquals(newer, restored.find(owner, entity).orElseThrow());
        assertTrue(restored.find(UUID.randomUUID(), entity).isEmpty(), "location lookup must include the owner UUID");
        restored.remove(owner, entity);
        assertTrue(restored.find(owner, entity).isEmpty());
    }

    @Test
    void removedSlotRetirementSurvivesSaveAndRejectsStaleLocationRecreation() {
        UUID owner = UUID.randomUUID();
        UUID entity = UUID.randomUUID();
        MinionRecallLocation location = new MinionRecallLocation(new ResourceLocation("minecraft", "overworld"), 4, 9);
        MinionRecallLocationData data = new MinionRecallLocationData();
        assertTrue(data.record(owner, entity, location));

        data.retire(owner, entity);
        assertTrue(data.find(owner, entity).isEmpty(), "retiring a removed slot must clear its recall location");
        assertFalse(data.record(owner, entity, location), "a late callback must not recreate a retired entity location");
        assertFalse(data.recordIfAbsent(owner, entity, location), "legacy migration must respect a retired incarnation");

        MinionRecallLocationData restored = MinionRecallLocationData.load(data.save(new CompoundTag()));
        assertTrue(restored.isRetired(owner, entity), "retirement must survive SavedData serialization");
        assertFalse(restored.record(owner, entity, location), "reloaded retirement must block stale callback writes");
        restored.clearRetired(owner, entity);
        assertFalse(restored.isRetired(owner, entity));
        assertTrue(restored.record(owner, entity, location), "a later non-retired incarnation may be indexed again");
    }
}
