package de.teamlapen.vampirism.misc;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import de.teamlapen.vampirism.api.settings.Supporter;
import net.minecraft.resources.ResourceLocation;

import java.lang.reflect.Type;
import java.util.Map;

public final class SupporterDeserializer implements JsonDeserializer<Supporter> {
    @Override
    public Supporter deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context) throws JsonParseException {
        JsonObject object = json.getAsJsonObject();
        String faction = object.get("faction").getAsString();
        String name = object.get("name").getAsString();
        String texture = object.get("texture").getAsString();
        String bookId = object.has("bookId") && !object.get("bookId").isJsonNull()
                ? object.get("bookId").getAsString() : null;
        JsonElement appearanceJson = object.get("appearance");
        Map<String, String> appearance = appearanceJson != null && appearanceJson.isJsonObject()
                ? context.deserialize(appearanceJson, Map.class) : Map.of();
        return new Supporter(new ResourceLocation(faction), name, texture, bookId, appearance);
    }
}
