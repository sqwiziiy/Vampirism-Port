package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.entity.effect.EffectInstanceWithSource;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mixin to add EffectInstanceWithSource functionality to vanilla MobEffectInstance.
 * This allows tracking which action/source applied an effect, enabling proper removal.
 */
@Mixin(MobEffectInstance.class)
public abstract class MixinMobEffectInstance implements EffectInstanceWithSource {
    @Unique
    private static final boolean VAMPIRISM_BEACON_DEBUG = Boolean.getBoolean("vampirism.beaconDebug");
    @Unique
    private static final boolean VAMPIRISM_BEACON_GUI_DEBUG = Boolean.getBoolean("vampirism.beaconGuiDebug");
    @Unique
    private static final boolean VAMPIRISM_EFFECT_DEBUG = Boolean.getBoolean("vampirism.effectDebug");

    @Shadow
    int duration;

    @Shadow
    @Nullable
    private MobEffectInstance hiddenEffect;

    @Shadow
    @Final
    private MobEffect effect;

    @Unique
    private @Nullable ResourceLocation vampirism$source;

    /**
     * Load source from NBT when deserializing effect instance
     */
    @Inject(
            method = "loadSpecifiedEffect(Lnet/minecraft/world/effect/MobEffect;Lnet/minecraft/nbt/CompoundTag;)Lnet/minecraft/world/effect/MobEffectInstance;",
            at = @At("RETURN")
    )
    private static void vampirism$readSource(MobEffect effect, @NotNull CompoundTag nbt, @NotNull CallbackInfoReturnable<MobEffectInstance> cir) {
        if (nbt.contains("source")) {
            String sourceId = nbt.getString("source");
            ResourceLocation parsed = ResourceLocation.tryParse(sourceId);
            MobEffectInstance instance = cir.getReturnValue();
            if (parsed != null && instance instanceof EffectInstanceWithSource withSource) {
                withSource.setSource(parsed);
                vampirism$logGuiDebug("ancient_beacon_effect_source_nbt_check source={} valid=true sanitized=false result=ok", parsed);
            } else {
                vampirism$logGuiDebug("ancient_beacon_effect_source_nbt_check source={} valid=false sanitized=true result=ok", sourceId);
                vampirism$logGuiDebug("ancient_beacon_invalid_player_data_audit signature=invalid_effect_source_tag source=effect_source");
                if (VAMPIRISM_BEACON_DEBUG) {
                    VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON DEBUG] vampirism_beacon_invalid_player_data_audit signature=invalid_effect_source_tag source=player_effect");
                }
            }
        }
    }

    /**
     * Save source to NBT when serializing effect instance
     */
    @Inject(method = "writeDetailsTo(Lnet/minecraft/nbt/CompoundTag;)V", at = @At("TAIL"))
    private void vampirism$writeSource(@NotNull CompoundTag nbt, CallbackInfo ci) {
        if (vampirism$source != null && ResourceLocation.tryParse(vampirism$source.toString()) != null) {
            String source = vampirism$source.toString();
            nbt.putString("source", source);
            vampirism$logGuiDebug("ancient_beacon_effect_source_nbt_check source={} valid=true sanitized=false result=ok", source);
        } else if (vampirism$source != null) {
            vampirism$logGuiDebug("ancient_beacon_effect_source_nbt_check source={} valid=false sanitized=true result=ok", vampirism$source);
            vampirism$source = null;
        }
    }

    /**
     * Copy source when updating effect instance
     */
    @Inject(method = "update(Lnet/minecraft/world/effect/MobEffectInstance;)Z", at = @At(value = "JUMP", ordinal = 2))
    private void vampirism$copySourceOnUpdate(@NotNull MobEffectInstance other, CallbackInfoReturnable<Boolean> cir) {
        this.vampirism$source = other instanceof EffectInstanceWithSource withSource ? vampirism$sanitizeSource(withSource.getSource()) : null;
    }

    /**
     * Copy source when setting details from another effect instance
     */
    @Inject(method = "setDetailsFrom(Lnet/minecraft/world/effect/MobEffectInstance;)V", at = @At("TAIL"))
    private void vampirism$copySourceOnSetDetails(@NotNull MobEffectInstance other, CallbackInfo ci) {
        this.vampirism$source = other instanceof EffectInstanceWithSource withSource ? vampirism$sanitizeSource(withSource.getSource()) : null;
    }

    // EffectInstanceWithSource implementation

    @Override
    @Nullable
    public MobEffectInstance getHiddenEffect() {
        return this.hiddenEffect;
    }

    @Override
    @Nullable
    public ResourceLocation getSource() {
        return this.vampirism$source;
    }

    @Override
    public void setSource(@Nullable ResourceLocation source) {
        this.vampirism$source = vampirism$sanitizeSource(source);
    }

    @Override
    public boolean hasSource() {
        return this.vampirism$source != null;
    }

    @Override
    public void removeEffect() {
        this.duration = 1;
    }

    @Unique
    private static @Nullable ResourceLocation vampirism$sanitizeSource(@Nullable ResourceLocation source) {
        if (source == null) {
            return null;
        }
        ResourceLocation parsed = ResourceLocation.tryParse(source.toString());
        if (parsed == null) {
            vampirism$logGuiDebug("ancient_beacon_effect_source_nbt_check source={} valid=false sanitized=true result=ok", source);
        }
        return parsed;
    }

    @Unique
    private static void vampirism$logGuiDebug(String message, Object... args) {
        if (VAMPIRISM_BEACON_GUI_DEBUG || VAMPIRISM_BEACON_DEBUG || VAMPIRISM_EFFECT_DEBUG) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON GUI DEBUG] " + message, args);
        }
    }
}
