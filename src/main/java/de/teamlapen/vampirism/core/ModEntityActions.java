package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.VampirismRegistries;
import de.teamlapen.vampirism.api.entity.EntityClassType;
import de.teamlapen.vampirism.api.entity.actions.EntityActionTier;
import de.teamlapen.vampirism.api.entity.actions.IEntityAction;
import de.teamlapen.vampirism.entity.vampire.action.BatsSpawnEntityAction;
import de.teamlapen.vampirism.entity.vampire.action.DarkProjectileEntityAction;
import de.teamlapen.vampirism.entity.hunter.action.GarlicAOFEntityAction;
import de.teamlapen.vampirism.entity.vampire.action.HealEntityAction;
import de.teamlapen.vampirism.entity.vampire.action.IgnoreSunDamageEntityAction;
import de.teamlapen.vampirism.entity.vampire.action.InvisibleEntityAction;
import de.teamlapen.vampirism.entity.vampire.action.RegenerationAOFEntityAction;
import de.teamlapen.vampirism.entity.vampire.action.RegenerationEntityAction;
import de.teamlapen.vampirism.entity.vampire.action.SpeedEntityAction;
import de.teamlapen.vampirism.entity.vampire.action.SunscreenEntityAction;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Supplier;

/**
 * Fabric port of Forge EntityActions.
 * Registers real entity actions into the vampirism:entityactions custom registry.
 *
 * <p>Phase 6B7 registers all 10 Forge entity actions with real behavior.
 *
 * <p>Registry IDs match Forge EntityActions exactly.
 * Must be called after {@link ModRegistries#init()}.
 */
public class ModEntityActions {

    // ── Vampire entity actions (Phase 6B5: ported) ────────────────────────────
    public static Supplier<InvisibleEntityAction<?>> ENTITY_INVISIBLE;
    public static Supplier<HealEntityAction<?>> ENTITY_HEAL;
    public static Supplier<RegenerationAOFEntityAction<?>> ENTITY_REGENERATION_AREAOFEFFECT;
    public static Supplier<RegenerationEntityAction<?>> ENTITY_REGENERATION;
    public static Supplier<SpeedEntityAction<?>> ENTITY_SPEED;

    // ── Hunter entity actions (Phase 6B6: ported) ───────────────────────────
    public static Supplier<GarlicAOFEntityAction<?>> ENTITY_GARLIC_AREAOFEFFECT;

    // ── Sunscreen / sundamage vampire actions (Phase 6B6: ported) ─────────────
    public static Supplier<SunscreenEntityAction<?>> ENTITY_SUNSCREEN;
    public static Supplier<IgnoreSunDamageEntityAction<?>> ENTITY_IGNORESUNDAMAGE;

        // ── Vampire entity actions (Phase 6B7: ported) ────────────────────────────
        public static Supplier<BatsSpawnEntityAction<?>> ENTITY_BAT_SPAWN;
        public static Supplier<DarkProjectileEntityAction<?>> ENTITY_DARK_PROJECTILE;

    /**
     * Registers all portable entity actions.
     * Must be called after {@link ModRegistries#init()}.
     */
    public static void register() {
        Registry<IEntityAction> registry = VampirismRegistries.ENTITY_ACTIONS.get();

        ENTITY_INVISIBLE = reg(registry, "entity_invisible",
                new InvisibleEntityAction<>(EntityActionTier.Medium, EntityClassType.Assassin));
        ENTITY_HEAL = reg(registry, "entity_heal",
                new HealEntityAction<>(EntityActionTier.High, EntityClassType.Fighter));
        ENTITY_REGENERATION_AREAOFEFFECT = reg(registry, "entity_regeneration_areaofeffect",
                new RegenerationAOFEntityAction<>(EntityActionTier.Medium, EntityClassType.Support));
        ENTITY_REGENERATION = reg(registry, "entity_regeneration",
                new RegenerationEntityAction<>(EntityActionTier.Medium, EntityClassType.Fighter));
        ENTITY_SPEED = reg(registry, "entity_speed",
                new SpeedEntityAction<>(EntityActionTier.Medium, EntityClassType.Assassin, EntityClassType.Fighter));

        ENTITY_SUNSCREEN = reg(registry, "entity_sunscreen",
                new SunscreenEntityAction<>(EntityActionTier.Medium, EntityClassType.Assassin, EntityClassType.Fighter));
        ENTITY_IGNORESUNDAMAGE = reg(registry, "entity_ignoresundamage",
                new IgnoreSunDamageEntityAction<>(EntityActionTier.Medium, EntityClassType.Assassin, EntityClassType.Fighter));
        ENTITY_GARLIC_AREAOFEFFECT = reg(registry, "entity_garlic_areaofeffect",
                new GarlicAOFEntityAction<>(EntityActionTier.Medium, EntityClassType.Support));
        ENTITY_BAT_SPAWN = reg(registry, "entity_bat_spawn",
                new BatsSpawnEntityAction<>(EntityActionTier.Medium, EntityClassType.Assassin, EntityClassType.Support));
        ENTITY_DARK_PROJECTILE = reg(registry, "entity_dark_projectile",
                new DarkProjectileEntityAction<>(EntityActionTier.Medium, EntityClassType.Assassin, EntityClassType.Fighter));
    }

    @SuppressWarnings("unchecked")
    private static <T extends IEntityAction> Supplier<T> reg(Registry<IEntityAction> registry, String path, T value) {
        ResourceLocation id = new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, path);
        Registry.register(registry, id, value);
        return () -> value;
    }
}
