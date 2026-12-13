package de.teamlapen.vampirism.network;

import de.teamlapen.lib.lib.network.AbstractPacketDispatcher;

/**
 * Fabric packet dispatcher for Vampirism.
 *
 * <p>Only packets with real handlers are registered here. Pending Forge packets keep
 * their identifiers in {@link VampirismPacketIds}, but are not wired until their gameplay
 * dependencies are ported.
 */
public class VampirismPacketDispatcher extends AbstractPacketDispatcher {

    @Override
    public void registerPackets() {
        registerServerBound(
                ServerboundActionBindingPacket.class,
                VampirismPacketIds.ACTION_BINDING,
                ServerboundActionBindingPacket::encode,
                ServerboundActionBindingPacket::decode,
                ServerboundActionBindingPacket::handle
        );
        registerServerBound(
                ServerboundToggleActionPacket.class,
                VampirismPacketIds.TOGGLE_ACTION,
                ServerboundToggleActionPacket::encode,
                ServerboundToggleActionPacket::decode,
                ServerboundToggleActionPacket::handle
        );
        registerServerBound(
                ServerboundSelectActionPacket.class,
                VampirismPacketIds.SELECT_ACTION,
                ServerboundSelectActionPacket::encode,
                ServerboundSelectActionPacket::decode,
                ServerboundSelectActionPacket::handle
        );
        registerServerBound(
                ServerboundSelectMinionTaskPacket.class,
                VampirismPacketIds.SELECT_MINION_TASK,
                ServerboundSelectMinionTaskPacket::encode,
                ServerboundSelectMinionTaskPacket::decode,
                ServerboundSelectMinionTaskPacket::handle
        );
        registerServerBound(
                ServerboundSelectAmmoTypePacket.class,
                VampirismPacketIds.SELECT_AMMO_TYPE,
                ServerboundSelectAmmoTypePacket::encode,
                ServerboundSelectAmmoTypePacket::decode,
                ServerboundSelectAmmoTypePacket::handle
        );
        registerServerBound(
                ServerboundCallSingleMinionPacket.class,
                VampirismPacketIds.CALL_SINGLE_MINION,
                ServerboundCallSingleMinionPacket::encode,
                ServerboundCallSingleMinionPacket::decode,
                ServerboundCallSingleMinionPacket::handle
        );
        registerServerBound(
                ServerboundUpgradeMinionStatPacket.class,
                VampirismPacketIds.UPGRADE_MINION_STAT,
                ServerboundUpgradeMinionStatPacket::encode,
                ServerboundUpgradeMinionStatPacket::decode,
                ServerboundUpgradeMinionStatPacket::handle
        );
        registerServerBound(
                ServerboundToggleMinionTaskLockPacket.class,
                VampirismPacketIds.TOGGLE_MINION_TASK_LOCK,
                ServerboundToggleMinionTaskLockPacket::encode,
                ServerboundToggleMinionTaskLockPacket::decode,
                ServerboundToggleMinionTaskLockPacket::handle
        );
        registerServerBound(
                ServerboundUnlockSkillPacket.class,
                VampirismPacketIds.UNLOCK_SKILL,
                ServerboundUnlockSkillPacket::encode,
                ServerboundUnlockSkillPacket::decode,
                ServerboundUnlockSkillPacket::handle
        );
        registerServerBound(
                ServerboundDeleteRefinementPacket.class,
                VampirismPacketIds.DELETE_REFINEMENT,
                ServerboundDeleteRefinementPacket::encode,
                ServerboundDeleteRefinementPacket::decode,
                ServerboundDeleteRefinementPacket::handle
        );
        registerServerBound(
                ServerboundStartFeedingPacket.class,
                VampirismPacketIds.START_FEEDING,
                ServerboundStartFeedingPacket::encode,
                ServerboundStartFeedingPacket::decode,
                ServerboundStartFeedingPacket::handle
        );
        registerServerBound(
                ServerboundSimpleInputPacket.class,
                VampirismPacketIds.SIMPLE_INPUT,
                ServerboundSimpleInputPacket::encode,
                ServerboundSimpleInputPacket::decode,
                ServerboundSimpleInputPacket::handle
        );
        registerServerBound(
                ServerboundAppearancePacket.class,
                VampirismPacketIds.APPEARANCE,
                ServerboundAppearancePacket::encode,
                ServerboundAppearancePacket::decode,
                ServerboundAppearancePacket::handle
        );
        registerServerBound(
                ServerboundTaskActionPacket.class,
                VampirismPacketIds.TASK_ACTION,
                ServerboundTaskActionPacket::write,
                ServerboundTaskActionPacket::new,
                ServerboundTaskActionPacket::handle
        );
        registerClientBound(
                ClientboundSundamagePacket.class,
                VampirismPacketIds.SUNDAMAGE,
                ClientboundSundamagePacket::encode,
                ClientboundSundamagePacket::decode,
                (msg, player) -> ClientboundSundamagePacket.handleOnClient(msg)
        );
        registerClientBound(
                ClientboundBiteParticlePacket.class,
                VampirismPacketIds.BITE_PARTICLE,
                ClientboundBiteParticlePacket::encode,
                ClientboundBiteParticlePacket::decode,
                (msg, player) -> ClientboundBiteParticlePacket.handleOnClient(msg)
        );
        registerClientBound(
                ClientboundOpenVampireBookPacket.class,
                VampirismPacketIds.OPEN_VAMPIRE_BOOK,
                ClientboundOpenVampireBookPacket::encode,
                ClientboundOpenVampireBookPacket::decode,
                (msg, player) -> ClientboundOpenVampireBookPacket.handleOnClient(msg)
        );
        // Phase 21V: Register skill tree synchronization packet
        registerClientBound(
                ClientboundSkillTreePacket.class,
                VampirismPacketIds.SKILL_TREE,
                ClientboundSkillTreePacket::encode,
                ClientboundSkillTreePacket::decode,
                (msg, player) -> ClientboundSkillTreePacket.handle(msg)
        );
        registerClientBound(
                ClientboundPresentationConfigPacket.class,
                VampirismPacketIds.PRESENTATION_CONFIG,
                ClientboundPresentationConfigPacket::encode,
                ClientboundPresentationConfigPacket::decode,
                (msg, player) -> ClientboundPresentationConfigPacket.handle(msg)
        );
        registerClientBound(
                ClientboundVisualConfigPacket.class,
                VampirismPacketIds.VISUAL_CONFIG,
                ClientboundVisualConfigPacket::encode,
                ClientboundVisualConfigPacket::decode,
                (msg, player) -> ClientboundVisualConfigPacket.handle(msg)
        );
    }
}
