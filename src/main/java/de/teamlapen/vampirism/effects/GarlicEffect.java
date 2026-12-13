package de.teamlapen.vampirism.effects;

import it.unimi.dsi.fastutil.objects.Object2IntArrayMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.UUID;

/**
 * Vampirism garlic debuff applied by garlic area-of-effect entity action and garlic blocks.
 * Fabric port of Forge GarlicEffect.
 *
 * <p>Applies:
 * <ul>
 *   <li>ATTACK_DAMAGE: -20% MULTIPLY_TOTAL (applies at amplifier 0+)</li>
 *   <li>MOVEMENT_SPEED: -15% MULTIPLY_TOTAL (starts applying from amplifier 1+)</li>
 * </ul>
 * The min-amplifier map ensures MOVEMENT_SPEED only takes effect when amplifier >= 1,
 * matching Forge behavior exactly.
 */
public class GarlicEffect extends MobEffect {

    private static final String DAMAGE_UUID = "cd20a795-04b7-4093-ac61-0eaaa63f65ee";
    private static final String SPEED_UUID  = "b769af2a-ecb0-4441-9a9f-c9d92f9050b3";

    /** Minimum amplifier required for each modifier UUID to take effect. */
    private final Object2IntMap<UUID> minAttributeLevel;

    public GarlicEffect() {
        super(MobEffectCategory.HARMFUL, 0xFFFFFF);
        this.addAttributeModifier(Attributes.ATTACK_DAMAGE, DAMAGE_UUID, -0.2, AttributeModifier.Operation.MULTIPLY_TOTAL);
        this.addAttributeModifier(Attributes.MOVEMENT_SPEED, SPEED_UUID, -0.15, AttributeModifier.Operation.MULTIPLY_TOTAL);
        this.minAttributeLevel = new Object2IntArrayMap<>();
        this.minAttributeLevel.put(UUID.fromString(SPEED_UUID), 1);
    }

    @Override
    public double getAttributeModifierValue(int amplifier, AttributeModifier modifier) {
        if (minAttributeLevel.containsKey(modifier.getId())) {
            int minLevel = minAttributeLevel.getInt(modifier.getId());
            if (amplifier >= minLevel) {
                return super.getAttributeModifierValue(amplifier - minLevel, modifier);
            }
            // Amplifier below minimum — modifier has no effect (return 0 magnitude)
            return 0.0;
        }
        return super.getAttributeModifierValue(amplifier, modifier);
    }
}
