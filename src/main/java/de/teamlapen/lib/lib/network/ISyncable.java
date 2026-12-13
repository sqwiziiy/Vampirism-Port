package de.teamlapen.lib.lib.network;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.fabricmc.api.Environment;
import net.fabricmc.api.EnvType;

/**
 * Provides an interface to sync entities (Subclasses of EntityLiving)
 */
public interface ISyncable {
    /**
     * This method should load all included information. It might contain some or all syncable information.
     **/
    @Environment(EnvType.CLIENT)
    void loadUpdateFromNBT(CompoundTag nbt);

    /**
     * This method is called to get update information which should be sent to the client
     */
    void writeFullUpdateToNBT(CompoundTag nbt);

    /**
     * Interface for component implementations which should be syncable
     */
    interface ISyncableEntityCapabilityInst extends ISyncable {

        /**
         * @return A unique location for this capability. Probably best to use the one it is registered with.
         */
        ResourceLocation getCapKey();

        /**
         * @return the entity id of the representing entity
         */
        int getTheEntityID();
    }
}
