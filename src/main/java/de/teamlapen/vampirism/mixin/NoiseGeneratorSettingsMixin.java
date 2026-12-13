package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.world.VampirismSurfaceRules;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.SurfaceRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mixin to inject Vampirism surface rules into the world generator.
 * 
 * <p>Phase 31B: Integrates {@link VampirismSurfaceRules} to ensure the Vampire Forest
 * generates with cursed_grass and cursed_earth instead of vanilla grass and dirt.
 * 
 * <p>This mixin targets {@link NoiseGeneratorSettings#surfaceRule()} and prepends
 * Vampirism's rules to the vanilla surface rules, ensuring our biome-specific rules
 * take priority while maintaining compatibility with other biomes.
 * 
 * <p>Forge equivalent: {@code NoiseGeneratorSettingsMixin} in Vampirism/src/main/java/de/teamlapen/vampirism/mixin/
 */
@Mixin(NoiseGeneratorSettings.class)
public class NoiseGeneratorSettingsMixin {

    /**
     * Inject Vampirism surface rules into the surface rule chain.
     * 
     * <p>The injection point is at the RETURN of {@code surfaceRule()}, allowing us to
     * wrap the existing rules with our own. We use {@code SurfaceRules.sequence()} to
     * prepend Vampirism rules, ensuring they are evaluated first.
     * 
     * <p>Rule evaluation order:
     * <ol>
     *   <li>Vampirism rules (vampire_forest → cursed_grass/cursed_earth)
     *   <li>Vanilla rules (all other biomes)
     * </ol>
     * 
     * <p>This ensures that:
     * <ul>
     *   <li>Vampire Forest generates with cursed blocks
     *   <li>Other biomes are unaffected (vanilla rules still apply)
     *   <li>No conflicts with other mods (our rules are biome-specific)
     * </ul>
     * 
     * @param cir Callback info returnable containing the original surface rule
     */
    @Inject(method = "surfaceRule", at = @At("RETURN"), cancellable = true)
    private void injectVampirismSurfaceRules(CallbackInfoReturnable<SurfaceRules.RuleSource> cir) {
        // Forge delegates registration to TerraBlender when it is installed.
        // Keep the mixin as a fallback for a runtime without TerraBlender.
        if (FabricLoader.getInstance().isModLoaded("terrablender")) {
            return;
        }

        // Get the original vanilla surface rules
        SurfaceRules.RuleSource vanillaRules = cir.getReturnValue();
        
        // Prepend Vampirism rules to the vanilla rules
        // sequence() evaluates rules in order, stopping at the first match
        SurfaceRules.RuleSource combinedRules = SurfaceRules.sequence(
            VampirismSurfaceRules.makeRules(),  // Vampirism rules (evaluated first)
            vanillaRules                         // Vanilla rules (fallback)
        );
        
        // Replace the return value with our combined rules
        cir.setReturnValue(combinedRules);
    }
}
