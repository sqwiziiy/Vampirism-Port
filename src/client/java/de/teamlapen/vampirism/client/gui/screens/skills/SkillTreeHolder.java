package de.teamlapen.vampirism.client.gui.screens.skills;

import de.teamlapen.vampirism.entity.player.skills.SkillTree;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Client-side singleton holder for the skill tree.
 * Replaces the Forge proxy pattern (VampirismMod.proxy.getSkillTree()).
 */
@Environment(EnvType.CLIENT)
public class SkillTreeHolder {
    
    @Nullable
    private static SkillTree clientTree;
    
    /**
     * Get the client-side skill tree instance.
     * Creates and initializes it if it doesn't exist.
     */
    @NotNull
    public static SkillTree getClientTree() {
        if (clientTree == null) {
            clientTree = new SkillTree();
            clientTree.initRootSkills();
        }
        return clientTree;
    }
    
    /**
     * Set the client-side skill tree instance.
     * Called when receiving skill tree data from the server.
     */
    public static void setClientTree(@Nullable SkillTree tree) {
        clientTree = tree;
        if (tree != null) {
            tree.updateRenderInfo();
        }
    }
    
    /**
     * Clear the client-side skill tree.
     * Called on disconnect or world unload.
     */
    public static void clear() {
        clientTree = null;
    }
}
