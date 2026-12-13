package de.teamlapen.vampirism.command;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import de.teamlapen.lib.lib.util.BasicCommand;
import de.teamlapen.vampirism.api.VampirismRegistries;
import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.api.entity.player.skills.ISkillHandler;
import de.teamlapen.vampirism.command.arguments.SkillArgument;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

/**
 * Phase 21T: Ported from Forge - Skills command for server-side skill manipulation
 * Allows admins to enable/disable skills for testing purposes
 */
public class SkillCommand extends BasicCommand {

    private static final SimpleCommandExceptionType NO_FACTION = new SimpleCommandExceptionType(Component.translatable("command.vampirism.base.no_faction"));

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return create(Commands.literal("skills"));
    }

    private static ArgumentBuilder<CommandSourceStack, ?> create(@NotNull ArgumentBuilder<CommandSourceStack, ?> builder) {
        return builder
                .requires(ctx -> ctx.hasPermission(PERMISSION_LEVEL_ADMIN))
                .then(Commands.literal("disableall")
                        .executes(ctx -> disableall(ctx.getSource(), ctx.getSource().getPlayerOrException())))
                .then(Commands.literal("enableall")
                        .executes(ctx -> enableAll(ctx.getSource(), ctx.getSource().getPlayerOrException())))
                .then(Commands.argument("skill", SkillArgument.skills())
                        .executes(ctx -> skill(ctx.getSource(), ctx.getSource().getPlayerOrException(), SkillArgument.getSkill(ctx, "skill"), false))
                        .then(Commands.argument("force", BoolArgumentType.bool())
                                .executes(ctx -> skill(ctx.getSource(), ctx.getSource().getPlayerOrException(), SkillArgument.getSkill(ctx, "skill"), BoolArgumentType.getBool(ctx, "force")))));
    }

    private static int disableall(@NotNull CommandSourceStack commandSource, @NotNull ServerPlayer asPlayer) throws CommandSyntaxException {
        FactionPlayerHandler playerHandler = FactionPlayerHandler.getOpt(asPlayer).orElseThrow(NO_FACTION::create);
        IFactionPlayer<?> factionPlayer = playerHandler.getCurrentFactionPlayer().orElseThrow(NO_FACTION::create);
        ISkillHandler<?> skillHandler = factionPlayer.getSkillHandler();
        skillHandler.resetSkills();
        FactionPlayerHandler.syncFactionPlayerComponent(factionPlayer);
        commandSource.sendSuccess(() -> Component.translatable("command.vampirism.test.skill.all_disabled"), false);
        return 0;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static int enableAll(@NotNull CommandSourceStack commandSource, @NotNull ServerPlayer asPlayer) throws CommandSyntaxException {
        FactionPlayerHandler playerHandler = FactionPlayerHandler.getOpt(asPlayer).orElseThrow(NO_FACTION::create);
        IFactionPlayer factionPlayer = playerHandler.getCurrentFactionPlayer().orElseThrow(NO_FACTION::create);
        ISkillHandler skillHandler = factionPlayer.getSkillHandler();
        
        // Enable all skills that are unlocked for the player's faction
        for (ISkill<?> skill : VampirismRegistries.SKILLS.get()) {
            if (skill.getType().isUnlocked(playerHandler) && !skill.getFaction().map(f -> f != factionPlayer.getFaction()).orElse(false)) {
                skillHandler.enableSkill((ISkill) skill);
            }
        }
        FactionPlayerHandler.syncFactionPlayerComponent(factionPlayer);
        
        commandSource.sendSuccess(() -> Component.translatable("command.vampirism.test.skill.all_unlocked"), false);
        return 0;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static int skill(@NotNull CommandSourceStack commandSource, @NotNull ServerPlayer asPlayer, @NotNull ISkill skill, boolean force) throws CommandSyntaxException {
        FactionPlayerHandler playerHandler = FactionPlayerHandler.getOpt(asPlayer).orElseThrow(NO_FACTION::create);
        IFactionPlayer factionPlayer = playerHandler.getCurrentFactionPlayer().orElseThrow(NO_FACTION::create);
        ISkillHandler skillHandler = factionPlayer.getSkillHandler();
        
        // Check if skill belongs to player's faction
        IPlayableFaction<?> playerFaction = factionPlayer.getFaction();
        if (skill.getFaction().isPresent() && skill.getFaction().get() != playerFaction) {
            commandSource.sendFailure(Component.translatable("command.vampirism.test.skill.wrong_faction"));
            return 0;
        }
        
        // Toggle skill
        if (skillHandler.isSkillEnabled(skill)) {
            skillHandler.disableSkill(skill);
            FactionPlayerHandler.syncFactionPlayerComponent(factionPlayer);
            commandSource.sendSuccess(() -> Component.translatable("command.vampirism.test.skill.disabled", Component.translatable(skill.getTranslationKey())), false);
        } else {
            ISkillHandler.Result result = skillHandler.canSkillBeEnabled(skill);
            if (result == ISkillHandler.Result.OK || force) {
                skillHandler.enableSkill(skill);
                FactionPlayerHandler.syncFactionPlayerComponent(factionPlayer);
                commandSource.sendSuccess(() -> Component.translatable("command.vampirism.test.skill.enabled", Component.translatable(skill.getTranslationKey())), false);
            } else {
                commandSource.sendFailure(Component.translatable("command.vampirism.test.skill.cannot_enable", Component.translatable(skill.getTranslationKey()), result.name()));
            }
        }
        
        return 0;
    }
}
