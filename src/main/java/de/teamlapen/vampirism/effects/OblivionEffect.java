package de.teamlapen.vampirism.effects;

import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.api.entity.player.skills.ISkillHandler;
import de.teamlapen.vampirism.api.entity.player.skills.ISkillType;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.core.ModStats;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.skills.SkillHandler;
import de.teamlapen.vampirism.entity.player.skills.SkillNode;
import de.teamlapen.vampirism.entity.player.skills.SkillTree;
import de.teamlapen.vampirism.entity.player.skills.SkillTreeManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/**
 * Oblivion effect — progressively disables skills until all are reset.
 * Fabric port of Forge OblivionEffect.
 *
 * <p>The effect is fully registered with correct category and color.
 * isDurationEffectTick uses the same interval formula as Forge.
 */
public class OblivionEffect extends VampirismEffect {

    public OblivionEffect() {
        super(MobEffectCategory.NEUTRAL, 0x4E9331);
    }

    @Override
    public void applyEffectTick(@NotNull LivingEntity entity, int amplifier) {
        if (!(entity instanceof Player player) || player.level().isClientSide) {
            return;
        }

        int tickDuration = getTickDuration(amplifier);
        player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, tickDuration, 5, false, false, false));
        FactionPlayerHandler.getOpt(player)
                .flatMap(FactionPlayerHandler::getCurrentFactionPlayer)
                .ifPresent(factionPlayer -> {
                    if (!hasCompleteFactionRoots(factionPlayer)) {
                        return;
                    }

                    ISkillHandler<?> skillHandler = factionPlayer.getSkillHandler();
                    Optional<SkillNode> node = ((SkillHandler<?>) skillHandler).anyLastNode();
                    if (node.isPresent()) {
                        disableNodeSkills(skillHandler, node.get());
                    } else {
                        player.removeEffect(ModEffects.OBLIVION.get());
                        player.displayClientMessage(Component.translatable("text.vampirism.skill.skills_reset"), true);
                        player.awardStat(ModStats.skills_reset);
                    }
                });
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        return duration % getTickDuration(amplifier) == 0;
    }

    private int getTickDuration(int amplifier) {
        if (amplifier < 0) {
            return 1000;
        }
        return Math.max(1, 1000 / (amplifier + 1));
    }

    private static boolean hasCompleteFactionRoots(@NotNull IFactionPlayer<?> factionPlayer) {
        SkillTree skillTree = SkillTreeManager.getInstance().getSkillTree();
        Set<ResourceLocation> rootIds = new HashSet<>();
        for (SkillNode root : skillTree.getRootNodes()) {
            rootIds.add(root.getId());
        }
        for (ISkillType skillType : VampirismAPI.skillManager().getSkillTypes()) {
            if (skillType.isForFaction(factionPlayer.getFaction())
                    && !rootIds.contains(skillType.createIdForFaction(factionPlayer.getFaction().getID()))) {
                return false;
            }
        }
        return true;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void disableNodeSkills(@NotNull ISkillHandler<?> skillHandler, @NotNull SkillNode node) {
        ISkillHandler rawHandler = skillHandler;
        for (ISkill skill : node.getElements()) {
            rawHandler.disableSkill(skill);
        }
    }
}
