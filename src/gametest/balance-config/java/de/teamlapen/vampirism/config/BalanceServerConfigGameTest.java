package de.teamlapen.vampirism.config;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.entity.player.actions.IAction;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.api.entity.player.skills.ISkillHandler;
import de.teamlapen.vampirism.api.items.IRefinementItem;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.hunter.skills.HunterSkills;
import de.teamlapen.vampirism.entity.player.skills.SkillNode;
import de.teamlapen.vampirism.entity.player.skills.SkillTreeManager;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.entity.player.vampire.actions.VampireActions;
import de.teamlapen.vampirism.entity.player.vampire.skills.VampireSkills;
import de.teamlapen.vampirism.items.VampirismVampireSwordItem;
import de.teamlapen.vampirism.util.RegUtil;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.UUID;
import java.util.stream.Stream;

/** Exercises the production per-world settings loader against isolated temporary files. */
public final class BalanceServerConfigGameTest {
    private static final UUID HUNTER_SMALL_SPEED = UUID.fromString("8dd2f8cc-6ae1-4db1-9e14-96b4c74d7bf2");

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void perWorldBalancePropertiesPersistFallbackAndReachProductionConsumers(GameTestHelper helper) {
        Path root = null;
        try {
            root = Files.createTempDirectory("vampirism-balance-server-config-");
            Path defaultRoot = root.resolve("new-world");
            VampirismConfig.loadServerSettings(defaultRoot);
            Path defaultFile = configFile(defaultRoot);
            helper.assertTrue(Files.isRegularFile(defaultFile), "production loader creates config only for a new world");
            byte[] generatedBytes = Files.readAllBytes(defaultFile);
            String generatedText = new String(generatedBytes, StandardCharsets.UTF_8);
            helper.assertTrue(generatedText.contains("balance.hsSmallAttackSpeedModifier=0.2")
                            && generatedText.contains("balance.vaJumpBoostDurationSeconds=2147483647")
                            && generatedText.contains("balance.vrSwordFinisherThresholdMod=1.25"),
                    "new world's generated server config documents selected Forge defaults and stable balance keys");
            helper.assertTrue(VampirismConfig.BALANCE.hsSmallAttackSpeedModifier.get() == 0.2D
                            && VampirismConfig.BALANCE.vaJumpBoostDuration.get() == Integer.MAX_VALUE,
                    "new-world defaults load from the real production file");
            VampirismConfig.loadServerSettings(defaultRoot);
            helper.assertTrue(java.util.Arrays.equals(generatedBytes, Files.readAllBytes(defaultFile)),
                    "reopening existing settings must not rewrite owner edits or normalize the file");

            Path overrideRoot = root.resolve("override-world");
            Path overrideFile = configFile(overrideRoot);
            Files.createDirectories(overrideFile.getParent());
            String override = "usePermissions=true\n"
                    + "adminNote=keep-this-line\n"
                    + "balance.hsSmallAttackSpeedModifier=1.25\n"
                    + "balance.hsMajorAttackSpeedModifier=NaN\n"
                    + "balance.vaDarkBloodProjectileCooldownSeconds=2\n"
                    + "balance.vaHissingCooldownSeconds=1\n"
                    + "balance.vaJumpBoostCooldownSeconds=0\n"
                    + "balance.vaJumpBoostDurationSeconds=10\n"
                    + "balance.vsJumpBoost=3\n"
                    + "balance.vsBloodThirstReduction1=-0.75\n"
                    + "balance.vsSwordFinisherMaxHealth=0.4\n"
                    + "balance.vsSmallAttackSpeedModifier=0.25\n"
                    + "balance.hsInstantKill1FromBehind=true\n"
                    + "balance.hsInstantKill1MaxHealth=1.2\n"
                    + "balance.hsInstantKill2MaxHealth=2147483648\n"
                    + "balance.hsInstantKill2OnlyNPC=not-a-boolean\n"
                    + "balance.vaFreezeCooldownSeconds=0\n"
                    + "balance.vaFreezeDurationSeconds=5\n"
                    + "balance.vrFreezeDurationMod=Infinity\n"
                    + "balance.vrDarkBloodProjectileDamageMod=2.5\n"
                    + "balance.vrDarkBloodProjectileAOECooldownMod=3.0\n"
                    + "balance.vrDarkBloodProjectileAOERangeSquared=13\n"
                    + "balance.vrTeleportDistanceMod=2.5\n"
                    + "balance.vrSwordFinisherThresholdMod=2.0\n";
            Files.writeString(overrideFile, override, StandardCharsets.UTF_8);
            byte[] overrideBytes = Files.readAllBytes(overrideFile);
            VampirismConfig.loadServerSettings(overrideRoot);
            byte[] loadedOverrideBytes = Files.readAllBytes(overrideFile);

            helper.assertTrue(VampirismConfig.SERVER.usePermissions.get(),
                    "existing non-balance server option continues to load alongside balance settings");
            helper.assertTrue(VampirismConfig.BALANCE.hsSmallAttackSpeedModifier.get() == 1.25D
                            && VampirismConfig.BALANCE.hsMajorAttackSpeedModifier.get() == 0.4D,
                    "valid override loads while malformed NaN falls back only its own Forge default");
            helper.assertTrue(VampirismConfig.BALANCE.vaJumpBoostDuration.get() == 10
                            && VampirismConfig.BALANCE.vaJumpBoostCooldown.get() == 0
                            && VampirismConfig.BALANCE.vsJumpBoost.get() == 3,
                    "valid integer and zero-cooldown overrides load without overflow");
            helper.assertTrue(VampirismConfig.BALANCE.vsBloodThirstReduction1.get() == -0.75D
                            && VampirismConfig.BALANCE.vsSwordFinisherMaxHealth.get() == 0.4D
                            && VampirismConfig.BALANCE.vsSmallAttackSpeedModifier.get() == 0.25D,
                    "valid vampire skill thresholds and modifiers load independently");
            helper.assertTrue(VampirismConfig.BALANCE.hsInstantKill1FromBehind.get()
                            && VampirismConfig.BALANCE.hsInstantKill1MaxHealth.get() == 0.35D
                            && VampirismConfig.BALANCE.hsInstantKill2MaxHealth.get() == 200
                            && VampirismConfig.BALANCE.hsInstantKill2OnlyNPC.get(),
                    "valid Stake override loads while out-of-range, overflow and malformed bool use individual defaults");
            helper.assertTrue(VampirismConfig.BALANCE.vaFreezeDuration.get() == 5
                            && VampirismConfig.BALANCE.vaFreezeCooldown.get() == 60
                            && VampirismConfig.BALANCE.vrFreezeDurationMod.get() == 1.4D,
                    "Freeze values validate independently; duration override survives invalid cooldown and multiplier");
            helper.assertTrue(VampirismConfig.BALANCE.vrDarkBloodProjectileDamageMod.get() == 2.5D
                            && VampirismConfig.BALANCE.vrDarkBloodProjectileAOECooldownMod.get() == 3.0D
                            && VampirismConfig.BALANCE.vrDarkBloodProjectileAOERange.get() == 13
                            && VampirismConfig.BALANCE.vrTeleportDistanceMod.get() == 2.5D
                            && VampirismConfig.BALANCE.vrSwordFinisherThresholdMod.get() == 2.0D,
                    "selected registered refinement values load from the per-world file");

            ServerPlayer hunter = makeFactionPlayer(helper, VReference.HUNTER_FACTION);
            ISkillHandler<?> hunterSkills = VampirismComponentKeys.HUNTER_PLAYER.get(hunter).getSkillHandler();
            unlockThroughRegisteredTree(helper, hunterSkills, HunterSkills.HUNTER_ATTACK_SPEED);
            AttributeModifier speed = hunter.getAttribute(Attributes.ATTACK_SPEED).getModifier(HUNTER_SMALL_SPEED);
            helper.assertTrue(speed != null && speed.getAmount() == 1.25D,
                    "persisted Hunter override reaches the registered skill's live attribute modifier");

            ServerPlayer vampireOwner = makeFactionPlayer(helper, VReference.VAMPIRE_FACTION);
            VampirePlayer vampire = (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(vampireOwner);
            helper.assertTrue(VampireActions.DARK_BLOOD_PROJECTILE.getCooldown(vampire) == 40
                            && VampireActions.HISSING.getCooldown(vampire) == 20,
                    "persisted action overrides reach production cooldown conversion in ticks");
            helper.assertTrue(VampireActions.FREEZE.getCooldown(vampire) == 1200,
                    "invalid zero Freeze cooldown falls back to the Forge sixty-second default");
            unlockThroughRegisteredTree(helper, vampire.getSkillHandler(), VampireSkills.VAMPIRE_JUMP);
            helper.assertTrue(vampire.getActionHandler().toggleAction(VampireActions.JUMP_BOOST,
                            new de.teamlapen.vampirism.entity.player.actions.ActionHandler.ActivationContext()) == IAction.PERM.ALLOWED,
                    "configured Jump Boost can be activated through the registered skill and handler");
            helper.assertTrue(vampireOwner.getEffect(MobEffects.JUMP) != null
                            && vampireOwner.getEffect(MobEffects.JUMP).getAmplifier() == 3
                            && vampire.getSpecialAttributes().getJumpBoost() == 4,
                    "persisted strength override reaches the actual effect and Forge-equivalent jump state");
            CompoundTag activeTimers = new CompoundTag();
            ((de.teamlapen.vampirism.entity.player.actions.ActionHandler<?>) vampire.getActionHandler())
                    .saveToNbt(activeTimers);
            helper.assertTrue(activeTimers.getCompound("actions_active").getInt("vampirism:jump_boost") == 200,
                    "persisted ten-second Jump Boost duration reaches the real lasting-action timer");
            vampire.getActionHandler().toggleAction(VampireActions.JUMP_BOOST,
                    new de.teamlapen.vampirism.entity.player.actions.ActionHandler.ActivationContext());

            ServerPlayer swordOwner = makeFactionPlayer(helper, VReference.VAMPIRE_FACTION);
            VampirePlayer swordVampire = (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(swordOwner);
            ISkillHandler<?> swordSkills = swordVampire.getSkillHandler();
            unlockThroughRegisteredTree(helper, swordSkills, VampireSkills.SWORD_FINISHER);
            helper.assertTrue(swordSkills.equipRefinementItem(createRefinement(ModItems.AMULET, "sword_finisher")),
                    "Sword Finisher refinement equips through production accessory storage");
            LivingEntity refinedFinisherTarget = EntityType.ZOMBIE.create(helper.getLevel());
            refinedFinisherTarget.moveTo(swordOwner.getX() + 3.0D, swordOwner.getY(), swordOwner.getZ(), 0.0F, 0.0F);
            helper.assertTrue(helper.getLevel().addFreshEntity(refinedFinisherTarget), "finisher target enters the test level");
            refinedFinisherTarget.setHealth(15.0F);
            ((VampirismVampireSwordItem) ModItems.HEART_SEEKER_NORMAL).hurtEnemy(
                    new ItemStack(ModItems.HEART_SEEKER_NORMAL), refinedFinisherTarget, swordOwner);
            helper.assertTrue(!refinedFinisherTarget.isAlive() || refinedFinisherTarget.getHealth() <= 0.0F,
                    "persisted .4 base and x2 refinement threshold reaches the actual sword execution consumer");

            Path teleportRoot = root.resolve("teleport-consumer-world");
            Path teleportFile = configFile(teleportRoot);
            Files.createDirectories(teleportFile.getParent());
            Files.writeString(teleportFile, "balance.vrTeleportDistanceMod=2.5\n", StandardCharsets.UTF_8);
            VampirismConfig.BALANCE.vaTeleportMaxDistance.set(5.0D);
            VampirismConfig.loadServerSettings(teleportRoot);
            ServerPlayer teleportOwner = makeFactionPlayer(helper, VReference.VAMPIRE_FACTION);
            BlockPos source = helper.absolutePos(new BlockPos(2, 1, 2));
            helper.getLevel().setBlock(source.below(), Blocks.STONE.defaultBlockState(), 3);
            helper.getLevel().setBlock(source.offset(0, 1, 7), Blocks.STONE.defaultBlockState(), 3);
            teleportOwner.setPos(source.getX() + 0.5D, source.getY(), source.getZ() + 0.5D);
            teleportOwner.setYRot(0.0F);
            teleportOwner.setXRot(0.0F);
            teleportOwner.yRotO = 0.0F;
            teleportOwner.xRotO = 0.0F;
            teleportOwner.xo = teleportOwner.getX();
            teleportOwner.yo = teleportOwner.getY();
            teleportOwner.zo = teleportOwner.getZ();
            VampirePlayer teleportVampire = (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(teleportOwner);
            unlockThroughRegisteredTree(helper, teleportVampire.getSkillHandler(), VampireSkills.TELEPORT);
            helper.assertTrue(teleportVampire.getSkillHandler().equipRefinementItem(createRefinement(ModItems.AMULET, "teleport_distance")),
                    "Teleport refinement equips in its registered amulet slot");
            net.minecraft.world.phys.Vec3 teleportStart = teleportOwner.position();
            helper.assertTrue(teleportVampire.getActionHandler().toggleAction(VampireActions.TELEPORT,
                            new de.teamlapen.vampirism.entity.player.actions.ActionHandler.ActivationContext()) == IAction.PERM.ALLOWED,
                    "Teleport action activates through its registered skill and handler");
            double teleportTravel = teleportOwner.position().distanceTo(teleportStart);
            helper.assertTrue(teleportTravel > 6.0D,
                    "persisted Teleport Distance multiplier extends the production ray beyond its five-block base");

            VampirismConfig.loadServerSettings(defaultRoot);
            helper.assertTrue(!VampirismConfig.SERVER.usePermissions.get()
                            && VampirismConfig.BALANCE.hsSmallAttackSpeedModifier.get() == 0.2D
                            && VampirismConfig.BALANCE.vaHissingCooldown.get() == 60
                            && VampirismConfig.BALANCE.vsJumpBoost.get() == 1,
                    "loading world B resets every selected override before applying B's file");
            helper.assertTrue(!java.util.Arrays.equals(overrideBytes, loadedOverrideBytes)
                            && java.util.Arrays.equals(loadedOverrideBytes, Files.readAllBytes(overrideFile)),
                    "loading another world does not rewrite the prior world's config after its own missing-key migration");

            Path legacyRoot = root.resolve("legacy-world");
            Path legacyFile = configFile(legacyRoot);
            Files.createDirectories(legacyFile.getParent());
            byte[] legacyBytes = "usePermissions=true\nadminNote=legacy-owner-setting\n".getBytes(StandardCharsets.UTF_8);
            Files.write(legacyFile, legacyBytes);
            VampirismConfig.loadServerSettings(legacyRoot);
            String migratedLegacyText = Files.readString(legacyFile, StandardCharsets.UTF_8);
            helper.assertTrue(VampirismConfig.SERVER.usePermissions.get()
                            && VampirismConfig.BALANCE.hsSmallAttackSpeedModifier.get() == 0.2D,
                    "an old file retains its explicit value and missing settings use Forge defaults");
            helper.assertTrue(migratedLegacyText.startsWith(new String(legacyBytes, StandardCharsets.UTF_8)),
                    "migration preserves all original bytes at the start of the legacy file");
            helper.assertTrue(migratedLegacyText.contains("balance.canCancelSanguinare=true"),
                    "migration appends a representative new canonical key with its Forge default");

            Path unreadableRoot = root.resolve("unreadable-world");
            Files.createDirectories(unreadableRoot);
            Files.writeString(unreadableRoot.resolve("serverconfig"), "block-parent-create");
            VampirismConfig.loadServerSettings(unreadableRoot);
            helper.assertTrue(VampirismConfig.BALANCE.hsSmallAttackSpeedModifier.get() == 0.2D
                            && VampirismConfig.BALANCE.vaDarkBloodProjectileCooldown.get() == 4
                            && VampirismConfig.SERVER.usePermissions.get() == false,
                    "file-level load failure resets all server settings to safe defaults");
            System.out.println("[BALANCE-CONFIG] generated=new-world old=byte-identical override=1.25/2s/1s/10s amp3 A->B=reset legacy=preserved invalid=per-key-default");
        } catch (IOException exception) {
            throw new AssertionError("could not exercise the production balance config loader using disposable files", exception);
        } finally {
            VampirismConfig.resetServerSettings();
            if (root != null) deleteTree(root);
        }
        helper.succeed();
    }

    private static Path configFile(Path worldRoot) {
        return worldRoot.resolve("serverconfig").resolve("vampirism-server.properties");
    }

    private static void deleteTree(Path path) {
        try (Stream<Path> paths = Files.walk(path)) {
            paths.sorted(Collections.reverseOrder()).forEach(entry -> {
                try {
                    Files.deleteIfExists(entry);
                } catch (IOException exception) {
                    throw new java.io.UncheckedIOException(exception);
                }
            });
        } catch (IOException | java.io.UncheckedIOException exception) {
            throw new AssertionError("failed to remove disposable test config root " + path, exception);
        }
    }

    private static ServerPlayer makeFactionPlayer(GameTestHelper helper,
                                                   de.teamlapen.vampirism.api.entity.factions.IPlayableFaction<?> faction) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        player.setPos(origin.getX() + 1.5D, origin.getY() + 2.0D, origin.getZ() + 1.5D);
        player.getAbilities().instabuild = false;
        FactionPlayerHandler handler = FactionPlayerHandler.getOpt(player).orElseThrow();
        helper.assertTrue(handler.setFactionAndLevel(faction, faction.getHighestReachableLevel()),
                "config consumer fixture receives its legitimate max-level faction state");
        if (faction.getHighestLordLevel() > 0) {
            helper.assertTrue(handler.setLordLevel(faction.getHighestLordLevel()),
                    "config consumer fixture reaches valid Lord cap");
        }
        return player;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static ItemStack createRefinement(net.minecraft.world.item.Item item, String setPath) {
        ItemStack stack = new ItemStack(item);
        IRefinementItem refinement = (IRefinementItem) item;
        var set = RegUtil.getRefinementSet(new ResourceLocation("vampirism", setPath));
        if (set == null || !refinement.applyRefinementSet(stack, set)) {
            throw new AssertionError("registered set vampirism:" + setPath + " must apply to " + item);
        }
        return stack;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void unlockThroughRegisteredTree(GameTestHelper helper, ISkillHandler skills, ISkill<?> target) {
        SkillNode targetNode = SkillTreeManager.getInstance().getSkillTree().getNodeForSkill(target);
        helper.assertTrue(targetNode != null, "registered skill resolves in loaded production tree: " + target);
        ArrayList<SkillNode> path = new ArrayList<>();
        for (SkillNode node = targetNode; node != null; node = node.getParent()) path.add(node);
        Collections.reverse(path);
        skills.addSkillPoints(1000);
        for (SkillNode node : path) {
            ISkill<?> chosen = node.containsSkill(target) ? target : node.getElements()[0];
            if (skills.isSkillEnabled(chosen)) continue;
            ISkillHandler.Result result = skills.canSkillBeEnabled(chosen);
            helper.assertTrue(result == ISkillHandler.Result.OK,
                    "registered skill acquisition must pass production tree checks: skill=" + chosen + " result=" + result);
            skills.enableSkill(chosen);
            helper.assertTrue(skills.isSkillEnabled(chosen), "production handler acquired " + chosen);
        }
    }
}
