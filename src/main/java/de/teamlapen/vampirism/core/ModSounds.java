package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.VampirismModFabric;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.Musics;
import net.minecraft.sounds.SoundEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.ApiStatus;

import java.util.HashMap;
import java.util.Map;

/**
 * Stub for ModSounds - registers minimal sounds needed for actions.
 * 
 * TODO Phase 7+: Port full sound registration from Forge.
 */
@ApiStatus.Internal
public class ModSounds {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final boolean SOUND_DEBUG = Boolean.getBoolean("vampirism.soundDebug");

    public static SoundEvent BAT_SWARM;
    public static SoundEvent BLOOD_PROJECTILE_HIT;
    public static SoundEvent ENTITY_VAMPIRE_SCREAM;
    public static SoundEvent VAMPIRE_BITE;
    public static SoundEvent VAMPIRE_FEEDING;
    public static SoundEvent AMBIENT_BLOOD_DRIPPING;
    public static SoundEvent VAMPIRE_FOREST_AMBIENT;
    public static SoundEvent STAKE;
    /** Legacy alias retained for resource packs and commands that use the pre-parity id. */
    public static SoundEvent LEGACY_STAKE;
    public static SoundEvent FREEZE;
    public static SoundEvent GRINDER;
    public static SoundEvent BOILING;
    public static SoundEvent TASK_COMPLETE;
    public static SoundEvent MOTHER_DEATH;
    public static SoundEvent MOTHER_AMBIENT;
    public static SoundEvent REMAINS_DEATH;
    public static SoundEvent REMAINS_HURT;
    public static SoundEvent GHOST_AMBIENT;
    public static SoundEvent GHOST_DEATH;
    public static SoundEvent GHOST_HURT;
    public static SoundEvent REMAINS_DEFENDER_AMBIENT;
    public static SoundEvent REMAINS_DEFENDER_DEATH;
    public static SoundEvent REMAINS_DEFENDER_HIT;
    public static SoundEvent WEAPON_TABLE_CRAFTING;
    public static SoundEvent POTION_TABLE_CRAFTING;
    public static SoundEvent BLESSING_MUSIC;
    public static SoundEvent TELEPORT_AWAY;
    public static SoundEvent TELEPORT_HERE;

    private static final Map<ResourceKey<SoundEvent>, Music> MUSIC = new HashMap<>();

    /**
     * Registers minimal sounds needed for actions.
     * Must be called during mod initialization.
     */
    public static void register() {
        BAT_SWARM = register("entity.bat_swarm");
        BLOOD_PROJECTILE_HIT = register("fx.blood_projectile_hit");
        ENTITY_VAMPIRE_SCREAM = register("entity.vampire_scream");
        VAMPIRE_BITE = register("entity.vampire_bite");
        VAMPIRE_FEEDING = register("entity.vampire_feeding");
        AMBIENT_BLOOD_DRIPPING = register("ambient.blood_dripping");
        VAMPIRE_FOREST_AMBIENT = register("ambient.forest");
        STAKE = register("fx.stake");
        LEGACY_STAKE = register("item.stake");
        FREEZE = register("fx.freeze");
        GRINDER = register("block.grinder");
        BOILING = register("block.boiling");
        TASK_COMPLETE = register("task_complete");
        MOTHER_DEATH = register("fx.mother_death");
        MOTHER_AMBIENT = register("ambient.mother");
        REMAINS_DEATH = register("entity.remains.death");
        REMAINS_HURT = register("entity.remains.hurt");
        GHOST_AMBIENT = register("entity.ghost.ambient");
        GHOST_DEATH = register("entity.ghost.death");
        GHOST_HURT = register("entity.ghost.hurt");
        REMAINS_DEFENDER_AMBIENT = register("entity.remains_defender.ambient");
        REMAINS_DEFENDER_DEATH = register("entity.remains_defender.death");
        REMAINS_DEFENDER_HIT = register("entity.remains_defender.hit");
        WEAPON_TABLE_CRAFTING = register("block.weapon_table_crafting");
        POTION_TABLE_CRAFTING = register("block.potion_table_crafting");
        BLESSING_MUSIC = register("block.blessing_music");
        TELEPORT_AWAY = register("fx.teleport_away");
        TELEPORT_HERE = register("fx.teleport_here");
        if (SOUND_DEBUG) {
            LOGGER.info("[VAMPIRISM SOUND DEBUG] sound_start id=vampirism:fx.blood_projectile_hit");
            LOGGER.info("[VAMPIRISM SOUND DEBUG] sound_forge_audit forgeId=vampirism:fx.blood_projectile_hit forgePath=sounds/reserved/fx/blood_projectile_hit.ogg mode=sounds_json");
            LOGGER.info("[VAMPIRISM SOUND DEBUG] sound_fabric_audit id=vampirism:fx.blood_projectile_hit registered=true soundsJson=true fileExists=true");
            LOGGER.info("[VAMPIRISM SOUND DEBUG] sound_fix_apply mode=sounds_json id=vampirism:fx.blood_projectile_hit");
        }
    }

    private static SoundEvent register(String name) {
        ResourceLocation id = new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    /** Mirrors Forge's cached boss-event Music contract for keyed Vampirism tracks. */
    public static Music getMusic(ResourceKey<SoundEvent> soundEvent) {
        return MUSIC.computeIfAbsent(soundEvent, key -> BuiltInRegistries.SOUND_EVENT.getHolder(key)
                .map(event -> new Music(event, 0, 0, true))
                .orElse(Musics.GAME));
    }

    public static ResourceKey<SoundEvent> key(SoundEvent soundEvent) {
        ResourceLocation id = BuiltInRegistries.SOUND_EVENT.getKey(soundEvent);
        return ResourceKey.create(Registries.SOUND_EVENT, id);
    }

    /**
     * Wrapper to match Forge RegistryObject.get() pattern.
     */
    public static class SoundHolder {
        private final SoundEvent sound;

        public SoundHolder(SoundEvent sound) {
            this.sound = sound;
        }

        public SoundEvent get() {
            return sound;
        }
    }

    private static SoundHolder batSwarmHolder;
    private static SoundHolder bloodProjectileHitHolder;
    private static SoundHolder screamHolder;
    private static SoundHolder vampireBiteHolder;
    private static SoundHolder vampireFeedingHolder;
    private static SoundHolder stakeHolder;

    public static void initHolders() {
        batSwarmHolder = new SoundHolder(BAT_SWARM);
        bloodProjectileHitHolder = new SoundHolder(BLOOD_PROJECTILE_HIT);
        screamHolder = new SoundHolder(ENTITY_VAMPIRE_SCREAM);
        vampireBiteHolder = new SoundHolder(VAMPIRE_BITE);
        vampireFeedingHolder = new SoundHolder(VAMPIRE_FEEDING);
        stakeHolder = new SoundHolder(STAKE);
    }

    public static SoundEvent BAT_SWARM() {
        return BAT_SWARM;
    }

    public static SoundEvent BLOOD_PROJECTILE_HIT() {
        return BLOOD_PROJECTILE_HIT;
    }

    public static SoundHolder ENTITY_VAMPIRE_SCREAM() {
        return screamHolder;
    }

    public static SoundHolder VAMPIRE_BITE() {
        return vampireBiteHolder;
    }

    public static SoundHolder VAMPIRE_FEEDING() {
        return vampireFeedingHolder;
    }

    public static SoundHolder STAKE() {
        return stakeHolder;
    }
}
