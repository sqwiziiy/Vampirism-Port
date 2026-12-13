package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.command.*;
import de.teamlapen.vampirism.command.arguments.ActionArgument;
import de.teamlapen.vampirism.command.arguments.FactionArgument;
import de.teamlapen.vampirism.command.arguments.SkillArgument;
import de.teamlapen.vampirism.command.test.BiomeCommand;
import de.teamlapen.vampirism.command.test.EntityCommand;
import de.teamlapen.vampirism.command.test.ForcePlayerSyncCommand;
import de.teamlapen.vampirism.command.test.GarlicCheckCommand;
import de.teamlapen.vampirism.command.test.GiveAccessoriesCommand;
import de.teamlapen.vampirism.command.test.GiveBannerCommand;
import de.teamlapen.vampirism.command.test.HealCommand;
import de.teamlapen.vampirism.command.test.InfoEntitiesCommand;
import de.teamlapen.vampirism.command.test.InfoEntityCommand;
import de.teamlapen.vampirism.command.test.MakeVillagerAggressiveCommand;
import de.teamlapen.vampirism.command.test.MarkerCommand;
import de.teamlapen.vampirism.command.test.MinionTestCommand;
import de.teamlapen.vampirism.command.test.ResetActionsCommand;
import de.teamlapen.vampirism.command.test.SetSwordChargedCommand;
import de.teamlapen.vampirism.command.test.SetSwordTrainedCommand;
import de.teamlapen.vampirism.command.test.SpawnTestAnimalCommand;
import de.teamlapen.vampirism.command.test.SummonDummy;
import de.teamlapen.vampirism.command.test.TaskCommand;
import de.teamlapen.vampirism.command.test.TentCommand;
import de.teamlapen.vampirism.command.test.VampireBookCommand;
import de.teamlapen.vampirism.command.test.VillageInspectCommand;
import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.fabric.api.command.v2.ArgumentTypeRegistry;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.commands.synchronization.SingletonArgumentInfo;
import net.minecraft.resources.ResourceLocation;

public final class ModCommands {

    public static void register() {
        // Register custom argument types so ClientboundCommandsPacket can serialize them
        ArgumentTypeRegistry.registerArgumentType(
                new ResourceLocation("vampirism_port", "action"),
                ActionArgument.class,
                SingletonArgumentInfo.contextFree(ActionArgument::new)
        );
        ArgumentTypeRegistry.registerArgumentType(
                new ResourceLocation("vampirism_port", "faction"),
                FactionArgument.class,
                FactionArgument.Info.INSTANCE
        );
        // Phase 21T: Register SkillArgument for Tab-completion
        ArgumentTypeRegistry.registerArgumentType(
                new ResourceLocation("vampirism_port", "skill"),
                SkillArgument.class,
                SingletonArgumentInfo.contextFree(SkillArgument::new)
        );

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                {
                    dispatcher.register(
                            Commands.literal("vampirism")
                                .then(BindActionCommand.register())
                                .then(CurrentDimensionCommand.register())
                                .then(EyeCommand.register())
                                .then(FangCommand.register())
                                .then(GlowingEyeCommand.register())
                                .then(GenderCommand.register())
                                .then(LevelCommand.register())
                                .then(LevelUpCommand.register())
                                .then(LordCommand.register())
                                .then(BloodBarCommand.register())
                                .then(SkillCommand.register())
                                .then(MinionDebugCommand.register())
                    );
                    registerTestRoot(dispatcher, "vampirism-test");
                    String launchTarget = System.getProperty("vampirism_target");
                    if (launchTarget != null && launchTarget.contains("dev")) {
                        registerTestRoot(dispatcher, "vtest");
                    }
                });
    }

    private static void registerTestRoot(CommandDispatcher<net.minecraft.commands.CommandSourceStack> dispatcher,
                                         String root) {
        dispatcher.register(Commands.literal(root)
                .then(InfoEntitiesCommand.register())
                .then(MarkerCommand.register())
                .then(EntityCommand.register())
                .then(InfoEntityCommand.register())
                .then(BiomeCommand.register())
                .then(MakeVillagerAggressiveCommand.register())
                .then(ResetActionsCommand.register())
                .then(TentCommand.register())
                .then(VampireBookCommand.register())
                .then(GarlicCheckCommand.register())
                .then(SetSwordChargedCommand.register())
                .then(SetSwordTrainedCommand.register())
                .then(SpawnTestAnimalCommand.register())
                .then(HealCommand.register())
                .then(VillageInspectCommand.register())
                .then(TaskCommand.register())
                .then(ForcePlayerSyncCommand.register())
                .then(GiveAccessoriesCommand.register())
                .then(SummonDummy.register())
                .then(GiveBannerCommand.register())
                .then(MinionTestCommand.register()));
    }

    private ModCommands() {}
}
