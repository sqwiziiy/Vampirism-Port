package de.teamlapen.vampirism.particle;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.brigadier.StringReader;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GenericParticleOptionsTest {

    @Test
    void codecAndNetworkSerializerPreserveTextureLifetimeColorAndSpeed() throws Exception {
        GenericParticleOptions expected = new GenericParticleOptions(
                new ResourceLocation("minecraft", "generic_4"), 20, 0x7F36A2C0, 0.2F);

        var encoded = GenericParticleOptions.CODEC.encodeStart(JsonOps.INSTANCE, expected).getOrThrow(false, ignored -> { });
        assertEquals(expected, GenericParticleOptions.CODEC.parse(JsonOps.INSTANCE, encoded)
                .getOrThrow(false, ignored -> { }));

        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        expected.writeToNetwork(buffer);
        assertEquals(expected, GenericParticleOptions.DESERIALIZER.fromNetwork(null, buffer));
        buffer.release();
    }

    @Test
    void commandDeserializerAcceptsOptionalSpeedAndDefaultsItToForgeValue() throws Exception {
        var type = new ResourceLocation("minecraft", "generic_4");
        GenericParticleOptions withSpeed = GenericParticleOptions.DESERIALIZER.fromCommand(null,
                new StringReader(" minecraft:generic_4 12 14688288 0.4"));
        GenericParticleOptions defaultSpeed = GenericParticleOptions.DESERIALIZER.fromCommand(null,
                new StringReader(" minecraft:generic_4 12 14688288"));

        assertEquals(new GenericParticleOptions(type, 12, 0xE02020, 0.4F), withSpeed);
        assertEquals(new GenericParticleOptions(type, 12, 0xE02020, 1.0F), defaultSpeed);
    }

    @Test
    void truncatedNetworkPayloadFailsClosedAndUnknownSpriteIdsRemainData() throws Exception {
        FriendlyByteBuf truncated = new FriendlyByteBuf(Unpooled.buffer());
        truncated.writeResourceLocation(new ResourceLocation("example", "missing_sprite"));
        assertThrows(RuntimeException.class, () -> GenericParticleOptions.DESERIALIZER.fromNetwork(null, truncated));
        truncated.release();

        GenericParticleOptions unknownSprite = new GenericParticleOptions(
                new ResourceLocation("example", "missing_sprite"), 5, 0xFFFFFFFF, 1.0F);
        var encoded = GenericParticleOptions.CODEC.encodeStart(JsonOps.INSTANCE, unknownSprite)
                .getOrThrow(false, ignored -> { });
        assertEquals(unknownSprite, GenericParticleOptions.CODEC.parse(JsonOps.INSTANCE, encoded)
                .getOrThrow(false, ignored -> { }));
    }

    @Test
    void particleDescriptionDeclaresEveryProductionSprite() throws Exception {
        var resource = GenericParticleOptionsTest.class.getResourceAsStream(
                "/assets/vampirism/particles/generic.json");
        assertNotNull(resource);

        Set<String> textures;
        try (var reader = new InputStreamReader(resource, StandardCharsets.UTF_8)) {
            textures = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("textures")
                    .asList().stream().map(JsonElement::getAsString).collect(Collectors.toSet());
        }

        assertEquals(Set.of("minecraft:generic_4", "minecraft:spell_1", "minecraft:spell_4",
                "minecraft:spell_6", "minecraft:effect_4", "minecraft:effect_6"), textures);
    }
}
