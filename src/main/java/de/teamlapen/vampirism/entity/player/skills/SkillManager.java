package de.teamlapen.vampirism.entity.player.skills;

import de.teamlapen.vampirism.api.VampirismRegistries;
import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.api.entity.player.skills.ISkillManager;
import de.teamlapen.vampirism.api.entity.player.skills.ISkillType;
import de.teamlapen.vampirism.util.RegUtil;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Fabric port of Forge {@code SkillManager}.
 *
 * <p>Skills are looked up from the real Fabric registry at
 * {@link VampirismRegistries#SKILLS}. Skill types are stored in a local map
 * populated via {@link #registerSkillType} (called in
 * {@link de.teamlapen.vampirism.VampirismModFabric#prepareAPI}).
 *
 * <p>Since no skills are registered until Phase 6, {@link #getSkillsForFaction}
 * returns an empty list — which is the correct Forge behaviour for an empty registry.
 */
public class SkillManager implements ISkillManager {
    private static final Logger LOGGER = LogManager.getLogger();

    private final Map<ResourceLocation, ISkillType> skillTypes = new HashMap<>();

    @SuppressWarnings("unchecked")
    @Override
    public <T extends IFactionPlayer<T>> @NotNull List<ISkill<T>> getSkillsForFaction(IPlayableFaction<T> faction) {
        List<ISkill<T>> result = new ArrayList<>();
        for (Map.Entry<ResourceKey<ISkill<?>>, ISkill<?>> entry : VampirismRegistries.SKILLS.get().entrySet()) {
            ISkill<?> skill = entry.getValue();
            if (skill.getFaction().map(f -> f == faction).orElse(true)) {
                result.add((ISkill<T>) skill);
            }
        }
        return result;
    }

    @NotNull
    public <T extends IFactionPlayer<T>> ISkill<T> getRootSkill(@NotNull IPlayableFaction<T> faction, @NotNull ISkillType type) {
        if (!type.isForFaction(faction)) throw new IllegalStateException("The skilltype " + type + " is not applicable for the faction " + faction.getID());
        ISkill skill = RegUtil.getSkill(type.createIdForFaction(faction.getID()));
        if (skill == null) {
            LOGGER.warn("No root skill exists for faction {}", faction.getID());
            throw new IllegalStateException("You need to register a root skill for your faction " + faction.getID());
        }
        return skill;
    }

    @Override
    public @NotNull Collection<ISkillType> getSkillTypes() {
        return skillTypes.values();
    }

    @Override
    public @Nullable ISkillType getSkillType(@NotNull ResourceLocation id) {
        return skillTypes.get(id);
    }

    @Override
    public @NotNull ISkillType registerSkillType(@NotNull ISkillType type) {
        if (skillTypes.containsKey(type.getRegistryName())) {
            throw new IllegalStateException("A skill type with the id " + type.getRegistryName() + " has already been registered");
        }
        skillTypes.put(type.getRegistryName(), type);
        return type;
    }
}
