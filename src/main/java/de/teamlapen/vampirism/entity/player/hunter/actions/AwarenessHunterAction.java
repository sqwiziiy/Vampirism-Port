package de.teamlapen.vampirism.entity.player.hunter.actions;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.api.entity.player.actions.ILastingAction;
import de.teamlapen.vampirism.api.entity.player.hunter.DefaultHunterAction;
import de.teamlapen.vampirism.api.entity.player.hunter.IHunterPlayer;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.entity.player.hunter.HunterPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Hunter awareness action - detects nearby vampires.
 * Fabric port of Forge AwarenessHunterAction.
 */
public class AwarenessHunterAction extends DefaultHunterAction implements ILastingAction<IHunterPlayer> {

    private static final Logger LOGGER = LoggerFactory.getLogger(AwarenessHunterAction.class);
    private static final boolean ABILITY_DEBUG = Boolean.getBoolean("vampirism.abilityDebug");
    private final TargetingConditions vampirePredicate = TargetingConditions.forNonCombat().selector(VampirismAPI.factionRegistry().getPredicate(VReference.HUNTER_FACTION, true, true, false, false, VReference.VAMPIRE_FACTION));

    public AwarenessHunterAction() {
        super();
    }

    @Override
    public boolean canBeUsedBy(@NotNull IHunterPlayer player) {
        return HunterActions.DISGUISE_HUNTER == null || !player.getActionHandler().isActionActive(HunterActions.DISGUISE_HUNTER);
    }

    @Override
    public int getCooldown(IHunterPlayer player) {
        return VampirismConfig.BALANCE.haAwarenessCooldown.get();
    }

    @Override
    public int getDuration(IHunterPlayer player) {
        return VampirismConfig.BALANCE.haAwarenessDuration.get();
    }

    @Override
    public boolean isEnabled() {
        return VampirismConfig.BALANCE.haAwarenessEnabled.get();
    }

    @Override
    public void onActivatedClient(@NotNull IHunterPlayer player) {
        if (ABILITY_DEBUG) {
            LOGGER.info("[VAMPIRISM ABILITY DEBUG] awareness_start");
        }
        logActionState(player, "onActivatedClient");
        onUpdate(player);
    }

    @Override
    public void onDeactivated(@NotNull IHunterPlayer player) {
        clearNearbyState(player, "deactivate");
        logActionState(player, "onDeactivated");
    }

    @Override
    public void onReActivated(@NotNull IHunterPlayer player) {
        if (ABILITY_DEBUG) {
            HunterPlayer hunter = (HunterPlayer) player;
            LOGGER.info("[VAMPIRISM ABILITY DEBUG] awareness_reactivate active={} progress={}",
                    isAwarenessActive(player), hunter.getSpecialAttributes().getVampireNearbyProgress());
        }
        logActionState(player, "onReActivated");
        onUpdate(player);
    }

    @Override
    public boolean onUpdate(@NotNull IHunterPlayer player) {
        boolean clientSide = player.getRepresentingEntity().getCommandSenderWorld().isClientSide();
        if (!isAwarenessActive(player)) {
            if (ABILITY_DEBUG) {
                LOGGER.info("[VAMPIRISM ABILITY DEBUG] awareness_scan_skip reason=action_inactive");
            }
            clearNearbyState(player, "action_inactive");
            return false;
        }
        boolean shouldScan = clientSide && player.getRepresentingEntity().tickCount % 8 == 0;
        if (ABILITY_DEBUG) {
            LOGGER.info("[VAMPIRISM ABILITY DEBUG] awareness_on_update side={} tick={} shouldScan={}",
                    clientSide ? "client" : "server", player.getRepresentingEntity().tickCount, shouldScan);
        }
        logActionState(player, "onUpdate");
        if (shouldScan) {
            double dist = nearbyVampire(player);
            double p = 0;
            if (dist != Double.MAX_VALUE) {
                p = 1f - (dist / (float) VampirismConfig.BALANCE.haAwarenessRadius.get());
            } else {
                clearNearbyState(player, "no_target");
            }
            ((HunterPlayer) player).getSpecialAttributes().nearbyVampire(p);
            logSpecialAttribute(player);
        }
        return false;
    }

    @Override
    protected boolean activate(IHunterPlayer player, ActivationContext context) {
        return true;
    }

    private double nearbyVampire(@NotNull IHunterPlayer player) {
        int r = VampirismConfig.BALANCE.haAwarenessRadius.get();
        AABB scanBox = new AABB(player.getRepresentingEntity().getX() - r, player.getRepresentingEntity().getY()
                - r + 1, player.getRepresentingEntity().getZ()
                - r, player.getRepresentingEntity().getX() + r, player.getRepresentingEntity().getY() + r + 1, player.getRepresentingEntity().getZ() + r);
        if (ABILITY_DEBUG) {
            LOGGER.info("[VAMPIRISM ABILITY DEBUG] awareness_scan_box min={},{},{} max={},{},{} range={}",
                    scanBox.minX, scanBox.minY, scanBox.minZ, scanBox.maxX, scanBox.maxY, scanBox.maxZ, r);
        }
        LivingEntity closestVampire = player.getRepresentingEntity().getCommandSenderWorld().getNearestEntity(LivingEntity.class, vampirePredicate, null, player.getRepresentingEntity().getX(), player.getRepresentingEntity().getY(), player.getRepresentingEntity().getZ(), scanBox);
        List<LivingEntity> candidates = player.getRepresentingEntity().getCommandSenderWorld().getNearbyEntities(LivingEntity.class, vampirePredicate, player.getRepresentingEntity(), scanBox);
        List<LivingEntity> nearbyLiving = player.getRepresentingEntity().getCommandSenderWorld().getNearbyEntities(LivingEntity.class, TargetingConditions.forNonCombat(), player.getRepresentingEntity(), scanBox);
        int count = candidates.size();
        if (ABILITY_DEBUG) {
            LOGGER.info("[VAMPIRISM ABILITY DEBUG] awareness_scan_entities count={}", count);
            for (LivingEntity entity : nearbyLiving) {
                boolean accepted = candidates.contains(entity);
                IFaction<?> faction = VampirismAPI.factionRegistry().getFaction(entity);
                LOGGER.info("[VAMPIRISM ABILITY DEBUG] awareness_scan_candidate entity={} type={} faction={} distance={} accepted={} reason={}",
                        entity.getStringUUID(),
                        entity.getType().builtInRegistryHolder().key().location(),
                        faction == null ? "null" : faction.getID(),
                        entity.distanceTo(player.getRepresentingEntity()),
                        accepted,
                        accepted ? "faction_predicate_vampire" : "not_vampire_or_filtered");
            }
        }
        if (closestVampire != null) {
            double distance = closestVampire.distanceTo(player.getRepresentingEntity());
            if (ABILITY_DEBUG) {
                LOGGER.info("[VAMPIRISM ABILITY DEBUG] vampire_awareness_target_scan count={} nearest={} distance={} accepted={} reason={}",
                        count, closestVampire.getStringUUID(), distance, true, "nearest_vampire_in_radius");
            }
            return distance;
        }
        if (ABILITY_DEBUG) {
            LOGGER.info("[VAMPIRISM ABILITY DEBUG] vampire_awareness_target_scan count={} nearest={} distance={} accepted={} reason={}",
                    count, "null", -1, false, "no_target_in_radius");
        }
        return Double.MAX_VALUE;
    }

    @Override
    public boolean showHudCooldown(Player player) {
        return true;
    }

    @Override
    public boolean showHudDuration(Player player) {
        return true;
    }

    private void logActionState(@NotNull IHunterPlayer player, @NotNull String event) {
        if (!ABILITY_DEBUG) {
            return;
        }
        boolean active = HunterActions.AWARENESS_HUNTER != null && player.getActionHandler().isActionActive(HunterActions.AWARENESS_HUNTER);
        LOGGER.info("[VAMPIRISM ABILITY DEBUG] awareness_action_state side={} event={} active={} duration={}",
                player.isRemote() ? "client" : "server", event, active, getDuration(player));
    }

    private void logSpecialAttribute(@NotNull IHunterPlayer player) {
        if (!ABILITY_DEBUG) {
            return;
        }
        HunterPlayer hunter = (HunterPlayer) player;
        LOGGER.info("[VAMPIRISM ABILITY DEBUG] awareness_special_attr_update side={} nearby={} progress={}",
                player.isRemote() ? "client" : "server",
                hunter.getSpecialAttributes().isVampireNearby(),
                hunter.getSpecialAttributes().getVampireNearbyProgress());
    }

    private boolean isAwarenessActive(@NotNull IHunterPlayer player) {
        return HunterActions.AWARENESS_HUNTER != null && player.getActionHandler().isActionActive(HunterActions.AWARENESS_HUNTER);
    }

    private void clearNearbyState(@NotNull IHunterPlayer player, @NotNull String reason) {
        HunterPlayer hunter = (HunterPlayer) player;
        boolean oldNearby = hunter.getSpecialAttributes().isVampireNearby();
        float oldProgress = hunter.getSpecialAttributes().getVampireNearbyProgress();
        hunter.getSpecialAttributes().clearVampireNearby();
        if (ABILITY_DEBUG) {
            LOGGER.info("[VAMPIRISM ABILITY DEBUG] awareness_deactivate_clear side={} oldNearby={} oldProgress={} newNearby=false newProgress=0",
                    player.isRemote() ? "client" : "server", oldNearby, oldProgress);
            LOGGER.info("[VAMPIRISM ABILITY DEBUG] awareness_overlay_clear reason={}", reason);
        }
    }
}
