package de.teamlapen.vampirism.blockentity;

/** Preserves whole-mB amounts accepted by Forge and Fabric fluid handlers. */
public final class BloodContainerAmountPolicy {

    private BloodContainerAmountPolicy() {
    }

    public static int clampToCapacity(int amountMb, int capacityMb) {
        return Math.max(0, Math.min(amountMb, capacityMb));
    }
}
