package de.teamlapen.vampirism.entity.player.vampire.actions;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.VampirismRegistries;
import de.teamlapen.vampirism.api.entity.player.actions.IAction;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.ApiStatus;

/**
 * Registers and holds all actions for vampire players (Fabric port).
 * 
 * Phase 8B: 13 actions ported, 1 deferred.
 */
@ApiStatus.Internal
public class VampireActions {

    // Phase 6B3 - Initial 3 actions
    public static IAction<IVampirePlayer> HISSING;
    public static IAction<IVampirePlayer> JUMP_BOOST;
    public static IAction<IVampirePlayer> VAMPIRE_INVISIBILITY;
    
    // Phase 7A - 7 new actions
    public static IAction<IVampirePlayer> FREEZE;
    public static IAction<IVampirePlayer> SUNSCREEN;
    public static IAction<IVampirePlayer> REGEN;
    public static IAction<IVampirePlayer> DARK_BLOOD_PROJECTILE;
    public static IAction<IVampirePlayer> SUMMON_BAT;
    public static IAction<IVampirePlayer> TELEPORT;
    public static IAction<IVampirePlayer> VAMPIRE_RAGE;
    
    // Still deferred - require complex systems
    public static BatVampireAction BAT;
    public static DisguiseVampireAction DISGUISE_VAMPIRE;
    public static IAction<IVampirePlayer> HALF_INVULNERABLE;  // Ported in Phase 7C
    public static IAction<IVampirePlayer> INFECT;

    /**
     * Registers all vampire actions into the Fabric registry.
     * Must be called during mod initialization, after ModRegistries.init().
     */
    public static void register() {
        Registry<IAction<?>> registry = VampirismRegistries.ACTIONS.get();

        // Phase 6B3 - Initial 3 actions
        HISSING = register(registry, "hissing", new HissingAction());
        JUMP_BOOST = register(registry, "jump_boost", new JumpBoostAction());
        VAMPIRE_INVISIBILITY = register(registry, "vampire_invisibility", new InvisibilityVampireAction());
        
        // Phase 7A - 7 new actions (registry IDs match Forge exactly)
        FREEZE = register(registry, "freeze", new FreezeVampireAction());
        SUNSCREEN = register(registry, "sunscreen", new SunscreenVampireAction());
        REGEN = register(registry, "regen", new RegenVampireAction());
        DARK_BLOOD_PROJECTILE = register(registry, "dark_blood_projectile", new DarkBloodProjectileAction());
        BAT = register(registry, "bat", new BatVampireAction());
        SUMMON_BAT = register(registry, "summon_bat", new SummonBatVampireAction());
        TELEPORT = register(registry, "teleport", new TeleportVampireAction());
        VAMPIRE_RAGE = register(registry, "vampire_rage", new RageVampireAction());
        HALF_INVULNERABLE = register(registry, "half_invulnerable", new HalfInvulnerableAction());
        DISGUISE_VAMPIRE = register(registry, "disguise_vampire", new DisguiseVampireAction());
        INFECT = register(registry, "infect", new InfectAction());
        
        VampirismModFabric.LOGGER.info("Registered {} vampire actions", 14);
    }

    @SuppressWarnings("unchecked")
    private static <T extends IAction<IVampirePlayer>> T register(Registry<IAction<?>> registry, String name, T action) {
        return (T) Registry.register(registry, new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, name), action);
    }
}
