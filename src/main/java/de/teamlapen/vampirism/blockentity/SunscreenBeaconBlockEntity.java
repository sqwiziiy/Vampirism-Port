package de.teamlapen.vampirism.blockentity;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.core.ModBlockEntities;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.entity.player.VampirismPlayerAttributes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.Predicate;

public class SunscreenBeaconBlockEntity extends BlockEntity {
    private static final boolean BEACON_DEBUG = Boolean.getBoolean("vampirism.beaconDebug");
    private BlockPos oldPos;
    private Predicate<Player> selector;

    public SunscreenBeaconBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        super(ModBlockEntities.SUNSCREEN_BEACON, pos, state);
    }

    public static void serverTick(@NotNull Level level, @NotNull BlockPos pos, BlockState state, @NotNull SunscreenBeaconBlockEntity blockEntity) {
        if (level.getGameTime() % 80L != 0L) {
            return;
        }
        blockEntity.logDebug("vampirism_beacon_start");
        if (blockEntity.oldPos == null || blockEntity.selector == null || !blockEntity.oldPos.equals(pos)) {
            blockEntity.oldPos = pos;
            long distanceSquared = (long) VampirismConfig.SERVER.sunscreenBeaconDistance.get()
                    * VampirismConfig.SERVER.sunscreenBeaconDistance.get();
            BlockPos center = new BlockPos(pos.getX(), 0, pos.getZ());
            blockEntity.selector = player -> {
                if (player == null) {
                    return false;
                }
                BlockPos playerPos = new BlockPos((int) player.getX(), 0, (int) player.getZ());
                return playerPos.distSqr(center) < distanceSquared;
            };
        }

        MobEffect sunscreen = ModEffects.SUNSCREEN == null ? null : ModEffects.SUNSCREEN.get();
        boolean validSunscreen = sunscreen != null && isRegisteredEffect(sunscreen);
        blockEntity.logDebug("vampirism_beacon_selected_effect_check stage=tick selected={} valid={} sanitized={}",
                sunscreen == null ? "null" : effectId(sunscreen), validSunscreen, !validSunscreen);
        blockEntity.logDebug("vampirism_beacon_block_entity_nbt_check beacon=sunscreen stage=tick nbt=runtime_only result={}",
                validSunscreen ? "ok" : "sanitized");
        if (!validSunscreen) {
            blockEntity.logDebug("vampirism_beacon_invalid_player_data_audit signature=invalid_sunscreen_effect source=player_effect");
            return;
        }

        int affected = 0;
        List<? extends Player> players = level.players();
        for (Player player : players) {
            if (player.isAlive() && blockEntity.selector.test(player)) {
                if (VampirismPlayerAttributes.get(player).vampireLevel > 0) {
                    String activeBefore = player.getActiveEffects().stream().map(effect -> effectId(effect.getEffect())).sorted().reduce((a, b) -> a + "," + b).orElse("none");
                    boolean applied = player.addEffect(new MobEffectInstance(sunscreen, 160, 5, true, false));
                    String activeAfter = player.getActiveEffects().stream().map(effect -> effectId(effect.getEffect())).sorted().reduce((a, b) -> a + "," + b).orElse("none");
                    blockEntity.logDebug("vampirism_beacon_effect_apply_attempt beacon=sunscreen player={} faction=vampire effect={} result={} reason={}",
                            player.getStringUUID(), effectId(sunscreen), applied ? "ok" : "skip", applied ? "add_effect" : "add_effect_rejected");
                    blockEntity.logDebug("vampirism_beacon_player_data_guard player={} activeEffectsBefore={} activeEffectsAfter={} invalidEffectDetected={}",
                            player.getStringUUID(), activeBefore, activeAfter, hasInvalidEffect(player));
                    affected++;
                } else {
                    blockEntity.logDebug("vampirism_beacon_effect_apply_attempt beacon=sunscreen player={} faction=other effect={} result=skip reason=non_vampire",
                            player.getStringUUID(), effectId(sunscreen));
                }
            }
        }
        if (BEACON_DEBUG) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON DEBUG] vampirism_beacon_function_check id={} method={} result={} affected={} radius={}",
                    "sunscreen_beacon", "tick/area_effect", affected > 0 ? "ok" : "deferred", affected,
                    VampirismConfig.SERVER.sunscreenBeaconDistance.get());
        }
    }

    private void logDebug(String message, Object... args) {
        if (BEACON_DEBUG) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON DEBUG] " + message, args);
        }
    }

    private static boolean hasInvalidEffect(@NotNull Player player) {
        return player.getActiveEffects().stream()
                .map(effect -> BuiltInRegistries.MOB_EFFECT.getKey(effect.getEffect()))
                .anyMatch(id -> id == null);
    }

    private static boolean isRegisteredEffect(@NotNull MobEffect effect) {
        ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(effect);
        return id != null && BuiltInRegistries.MOB_EFFECT.getOptional(id).isPresent();
    }

    private static String effectId(@NotNull MobEffect effect) {
        ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(effect);
        return id == null ? "unknown" : id.toString();
    }
}
