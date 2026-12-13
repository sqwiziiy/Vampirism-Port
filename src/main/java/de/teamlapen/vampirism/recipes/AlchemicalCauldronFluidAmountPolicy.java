package de.teamlapen.vampirism.recipes;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonParseException;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;

/** Shared parsing and unit conversion for Forge-style fluid recipe requirements. */
public final class AlchemicalCauldronFluidAmountPolicy {
    private static final long DROPLETS_PER_MILLIBUCKET = FluidConstants.BUCKET / 1_000L;

    private AlchemicalCauldronFluidAmountPolicy() {
    }

    public static int parseMillibuckets(JsonObject fluidJson) {
        final int amount;
        try {
            if (!fluidJson.has("amount")) {
                amount = 1;
            } else {
                JsonPrimitive amountValue = fluidJson.getAsJsonPrimitive("amount");
                if (!amountValue.isNumber()) {
                    throw new JsonParseException("Fluid amount must be an integer number of millibuckets");
                }
                amount = amountValue.getAsBigDecimal().intValueExact();
            }
        } catch (RuntimeException exception) {
            if (exception instanceof JsonParseException parseException) {
                throw parseException;
            }
            throw new JsonParseException("Fluid amount must be an integer number of millibuckets", exception);
        }
        if (amount <= 0) {
            throw new JsonParseException("Fluid amount must be greater than zero millibuckets");
        }
        return amount;
    }

    public static long toDroplets(int millibuckets) {
        if (millibuckets <= 0) {
            throw new IllegalArgumentException("millibuckets must be greater than zero");
        }
        return Math.multiplyExact((long) millibuckets, DROPLETS_PER_MILLIBUCKET);
    }

    public static boolean hasEnough(long availableDroplets, long requiredDroplets) {
        return requiredDroplets > 0 && availableDroplets >= requiredDroplets;
    }

    /**
     * Forge first asks the item handler for the recipe amount. If that exact
     * request is not extractable, it falls back to one bucket-sized extraction.
     * A non-positive fallback is rejected to avoid consuming the recipe inputs
     * while leaving the fluid untouched.
     */
    public static long acceptedDrain(long requiredDroplets, long exactDrain, long bucketFallbackDrain) {
        if (requiredDroplets <= 0) {
            return 0;
        }
        if (exactDrain == requiredDroplets) {
            return exactDrain;
        }
        return Math.max(0, bucketFallbackDrain);
    }
}
