package de.teamlapen.vampirism.blockentity;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AlchemicalCauldronRecipeUseTrackerTest {
    @Test
    void completedCookCountsArePersistableAndDrainedOnlyOnce() {
        AlchemicalCauldronRecipeUseTracker tracker = new AlchemicalCauldronRecipeUseTracker();
        tracker.record("vampirism:alchemy/pure_salt");
        tracker.record("vampirism:alchemy/pure_salt");
        tracker.record("vampirism:alchemy/pure_blood");

        Map<String, Integer> savedCounts = tracker.snapshot();
        AlchemicalCauldronRecipeUseTracker reloaded = new AlchemicalCauldronRecipeUseTracker();
        savedCounts.forEach(reloaded::loadEntry);

        assertEquals(Map.of("vampirism:alchemy/pure_salt", 2, "vampirism:alchemy/pure_blood", 1),
                reloaded.drain());
        assertTrue(reloaded.drain().isEmpty(), "A repeated result callback cannot award the same cooks again");
    }

    @Test
    void oldNbtDefaultsToEmptyAndUnknownOrMalformedEntriesAreIgnored() {
        AlchemicalCauldronRecipeUseTracker tracker = new AlchemicalCauldronRecipeUseTracker();
        assertTrue(tracker.drain().isEmpty(), "A save without RecipesUsed behaves like an empty legacy value");

        tracker.loadEntry("vampirism:known", 2);
        tracker.loadEntry("vampirism:unknown", 3);
        tracker.loadEntry("malformed id", 4);
        tracker.loadEntry("vampirism:zero", 0);
        tracker.loadEntry("vampirism:negative", -1);

        Map<String, Integer> known = AlchemicalCauldronRecipeUseTracker.resolveKnown(
                tracker.drain(), "vampirism:known"::equals);
        assertEquals(Map.of("vampirism:known", 2), known);
    }

    @Test
    void blockEntityPersistsAndReloadsTheTrackerAsRecipesUsedNbt() throws Exception {
        String source = Files.readString(Path.of(
                "src/main/java/de/teamlapen/vampirism/blockentity/AlchemicalCauldronBlockEntity.java"));

        assertTrue(source.contains("tag.contains(\"RecipesUsed\", Tag.TAG_COMPOUND)"));
        assertTrue(source.contains("recipeUseTracker.loadEntry(recipeId, recipesUsed.getInt(recipeId))"));
        assertTrue(source.contains("recipeUseTracker.snapshot().forEach(recipesUsed::putInt)"));
        assertTrue(source.contains("tag.put(\"RecipesUsed\", recipesUsed)"));
    }

    @Test
    void onlySuccessfulCookAndOneResultCollectionHookRecordAndAwardRecipes() throws Exception {
        String blockEntity = Files.readString(Path.of(
                "src/main/java/de/teamlapen/vampirism/blockentity/AlchemicalCauldronBlockEntity.java"));
        String menu = Files.readString(Path.of(
                "src/main/java/de/teamlapen/vampirism/inventory/AlchemicalCauldronMenu.java"));
        int finishStart = blockEntity.indexOf("private boolean finishCooking(");
        int finishEnd = blockEntity.indexOf("private boolean consumeGenericFluid(", finishStart);
        String finishCooking = blockEntity.substring(finishStart, finishEnd);
        int ingredientConsumed = finishCooking.indexOf("items.get(SLOT_INGREDIENT).shrink(1);");
        int recipeRecorded = finishCooking.indexOf("recipeUseTracker.record(recipe.getId().toString());");

        assertTrue(finishCooking.contains("if (!canBurn(level, recipe) || !canPlayerCook(recipe))"));
        assertTrue(finishCooking.contains("return false;"));
        assertTrue(ingredientConsumed >= 0 && recipeRecorded > ingredientConsumed,
                "Failed cooks must return before a completed-cook record is written");
        assertEquals(1, occurrences(finishCooking, "recipeUseTracker.record("));
        assertEquals(1, occurrences(menu, "cauldron.awardUsedRecipesAndPopExperience(serverPlayer)"));
    }

    private static int occurrences(String source, String value) {
        int count = 0;
        int from = 0;
        while ((from = source.indexOf(value, from)) >= 0) {
            count++;
            from += value.length();
        }
        return count;
    }
}
