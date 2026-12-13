package de.teamlapen.vampirism.network;

import de.teamlapen.lib.HelperLib;
import de.teamlapen.lib.lib.network.ISyncable;
import de.teamlapen.lib.network.IMessage;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.api.entity.player.skills.ISkillHandler;
import de.teamlapen.vampirism.api.entity.player.skills.ISkillType;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.skills.SkillHandler;
import de.teamlapen.vampirism.util.RegUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.apache.commons.lang3.Validate;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;


public record ServerboundUnlockSkillPacket(ResourceLocation skillId) implements IMessage.IServerBoundMessage {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final boolean LORD_DEBUG = Boolean.getBoolean("vampirism.lordDebug");

    static void encode(@NotNull ServerboundUnlockSkillPacket msg, @NotNull FriendlyByteBuf buf) {
        buf.writeResourceLocation(msg.skillId);
    }

    static @NotNull ServerboundUnlockSkillPacket decode(@NotNull FriendlyByteBuf buf) {
        return new ServerboundUnlockSkillPacket(buf.readResourceLocation());
    }

    static void handle(@NotNull ServerboundUnlockSkillPacket msg, @NotNull ServerPlayer player) {
        Validate.notNull(player);
        
        debug("skill purchase packet received player={} skill={}", player.getName().getString(), msg.skillId);
        
        Optional<? extends IFactionPlayer<?>> factionPlayerOpt = FactionPlayerHandler.getOpt(player)
            .map(FactionPlayerHandler::getCurrentFactionPlayer)
            .orElseGet(Optional::empty);
        
        if (factionPlayerOpt.isEmpty()) {
            LOGGER.warn("Player {} has no faction player capability for skill purchase", player.getName().getString());
            return;
        }
        
        factionPlayerOpt.ifPresent(factionPlayer -> {
            ISkill skill = RegUtil.getSkill(msg.skillId);
            if (skill == null) {
                LOGGER.warn("Skill {} was not found in registry for player {}",
                    msg.skillId, player.getName().getString());
                return;
            }
            
            ISkillHandler<?> skillHandler = factionPlayer.getSkillHandler();
            ISkillHandler.Result result = skillHandler.canSkillBeEnabled(skill);
            int lordLevel = FactionPlayerHandler.getOpt(player).map(FactionPlayerHandler::getLordLevel).orElse(0);
            ISkillType effectiveType = skill.getType();
            ResourceLocation nodeId = null;
            boolean rootSkill = false;
            int rootCost = -1;
            int nonRootCost = -1;
            if (skillHandler instanceof SkillHandler<?> concreteSkillHandler) {
                effectiveType = concreteSkillHandler.getEffectiveSkillType(skill);
                nodeId = concreteSkillHandler.getSkillNodeId(skill);
                rootSkill = concreteSkillHandler.isRootSkill(skill);
                rootCost = concreteSkillHandler.getRootSkillPointCost();
                nonRootCost = concreteSkillHandler.getNonRootSkillPointCost();
            }
            
            debug("skill purchase validation player={} skill={} declaredType={} effectiveType={} node={} rootSkill={} faction={} level={} lordLevel={} cost={} leftPoints={} maxPoints={} rootCost={} nonRootCost={} result={} rejection reason={}",
                    player.getName().getString(), msg.skillId, skill.getType().getRegistryName(), effectiveType.getRegistryName(), nodeId, rootSkill,
                    factionPlayer.getFaction().getID(), factionPlayer.getLevel(), lordLevel, skill.getSkillPointCost(),
                    skillHandler.getLeftSkillPoints(), skillHandler.getMaxSkillPoints(), rootCost, nonRootCost, result,
                    result == ISkillHandler.Result.OK ? "none" : result.name());
            
            if (result == ISkillHandler.Result.OK) {
                skillHandler.enableSkill(skill);
                debug("skill purchase accepted player={} skill={} leftPointsAfter={} maxPoints={}",
                        player.getName().getString(), msg.skillId, skillHandler.getLeftSkillPoints(), skillHandler.getMaxSkillPoints());
                
                // Sync to client
                if (factionPlayer instanceof ISyncable.ISyncableEntityCapabilityInst && skillHandler instanceof SkillHandler) {
                    CompoundTag sync = new CompoundTag();
                    ((SkillHandler<?>) skillHandler).writeUpdateForClient(sync);
                    HelperLib.sync((ISyncable.ISyncableEntityCapabilityInst) factionPlayer, sync,
                        factionPlayer.getRepresentingPlayer(), true);
                    debug("skill purchase sync sent player={} skill={} nbt={}", player.getName().getString(), msg.skillId, sync);
                }
            } else {
                LOGGER.warn("Skill {} cannot be activated for {} - Reason: {}",
                    msg.skillId, player.getName().getString(), result);
            }
        });
    }

    private static void debug(@NotNull String message, Object... args) {
        if (LORD_DEBUG) {
            LOGGER.info("[VAMPIRISM LORD DEBUG] " + message, args);
        }
    }
}
