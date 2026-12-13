package de.teamlapen.vampirism.entity.factions;

import de.teamlapen.vampirism.api.entity.CaptureEntityEntry;
import de.teamlapen.vampirism.api.entity.ITaskMasterEntity;
import de.teamlapen.vampirism.api.entity.factions.IFactionVillage;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;

/**
 * No-op IFactionVillage used for Phase 5C.
 * Village/raid data is Phase 6+.
 */
class EmptyFactionVillage implements IFactionVillage {
    static final EmptyFactionVillage INSTANCE = new EmptyFactionVillage();

    private EmptyFactionVillage() {}

    @Override public @Nullable MobEffect getBadOmenEffect() { return null; }
    @Override public @NotNull ItemStack getBanner() { return ItemStack.EMPTY; }
    @Override public List<CaptureEntityEntry<?>> getCaptureEntries() { return Collections.emptyList(); }
    @Override public @NotNull VillagerProfession getFactionVillageProfession() { return VillagerProfession.NONE; }
    @Override public @NotNull Class<? extends Mob> getGuardSuperClass() { return Mob.class; }
    @Override public @Nullable EntityType<? extends ITaskMasterEntity> getTaskMasterEntity() { return null; }
    @Override public @NotNull Block getTotemTopBlock(boolean crafted) { return Blocks.AIR; }
    @Override public boolean isBanner(@NotNull ItemStack stack) { return false; }
}
