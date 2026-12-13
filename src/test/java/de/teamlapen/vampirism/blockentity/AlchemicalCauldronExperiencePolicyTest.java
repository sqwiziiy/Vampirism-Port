package de.teamlapen.vampirism.blockentity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AlchemicalCauldronExperiencePolicyTest {
    @Test
    void roundsWholeAndFractionalCookExperienceLikeVanillaFurnaces() {
        assertEquals(0, AlchemicalCauldronExperiencePolicy.rollExperience(0, 1.0F, 0.0));
        assertEquals(2, AlchemicalCauldronExperiencePolicy.rollExperience(1, 1.25F, 0.24));
        assertEquals(1, AlchemicalCauldronExperiencePolicy.rollExperience(1, 1.25F, 0.25));
        assertEquals(1, AlchemicalCauldronExperiencePolicy.rollExperience(2, 0.25F, 0.49));
        assertEquals(0, AlchemicalCauldronExperiencePolicy.rollExperience(2, 0.25F, 0.5));
    }

    @Test
    void countIsCompletedCooksRatherThanOutputItemCountAndRecipesRoundSeparately() {
        assertEquals(1, AlchemicalCauldronExperiencePolicy.rollExperience(1, 1.0F, 0.99));
        int firstRecipe = AlchemicalCauldronExperiencePolicy.rollExperience(1, 0.4F, 0.1);
        int secondRecipe = AlchemicalCauldronExperiencePolicy.rollExperience(1, 0.4F, 0.1);
        assertEquals(2, firstRecipe + secondRecipe);
    }
}
