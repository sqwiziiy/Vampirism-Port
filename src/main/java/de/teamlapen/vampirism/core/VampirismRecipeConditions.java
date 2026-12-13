package de.teamlapen.vampirism.core;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import de.teamlapen.vampirism.config.VampirismConfig;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;

/** Registers Fabric resource conditions that mirror Forge's config-gated recipes. */
public final class VampirismRecipeConditions {

    private static final ResourceLocation CONFIG_CONDITION = new ResourceLocation("vampirism", "config");

    private VampirismRecipeConditions() {
    }

    public static void register() {
        ResourceConditions.register(CONFIG_CONDITION, VampirismRecipeConditions::matchesConfig);
    }

    private static boolean matchesConfig(JsonObject condition) {
        String option = GsonHelper.getAsString(condition, "option");
        return switch (option) {
            case "umbrella" -> VampirismConfig.COMMON.umbrella.get();
            case "auto_convert" -> VampirismConfig.COMMON.autoConvertGlassBottles.get();
            default -> throw new JsonParseException("Unknown Vampirism recipe config option: " + option);
        };
    }
}
