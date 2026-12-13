package de.teamlapen.vampirism.util;

import de.teamlapen.vampirism.api.entity.player.vampire.IDrinkBloodContext;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.api.entity.vampire.IVampire;
import de.teamlapen.vampirism.api.event.BloodDrinkEvent;
import de.teamlapen.vampirism.api.event.VampirismVillageEvent;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.api.world.ITotem;
import org.jetbrains.annotations.NotNull;

public final class VampirismEventFactory {

    private VampirismEventFactory() {
    }

    public static @NotNull BloodDrinkEvent.PlayerDrinkBloodEvent fireVampirePlayerDrinkBloodEvent(@NotNull IVampirePlayer vampirePlayer,
                                                                                                  int amount,
                                                                                                  float saturationAmount,
                                                                                                  boolean useRemaining,
                                                                                                  @NotNull IDrinkBloodContext bloodSource) {
        BloodDrinkEvent.PlayerDrinkBloodEvent event = new BloodDrinkEvent.PlayerDrinkBloodEvent(vampirePlayer, amount, saturationAmount, useRemaining, bloodSource);
        BloodDrinkEvent.PlayerDrinkCallback.EVENT.invoker().onDrinkBlood(event);
        return event;
    }

    public static @NotNull BloodDrinkEvent.EntityDrinkBloodEvent fireVampireDrinkBlood(@NotNull IVampire vampire,
                                                                                      int amount,
                                                                                      float saturationAmount,
                                                                                      boolean useRemaining,
                                                                                      @NotNull IDrinkBloodContext bloodSource) {
        BloodDrinkEvent.EntityDrinkBloodEvent event = new BloodDrinkEvent.EntityDrinkBloodEvent(vampire, amount, saturationAmount, useRemaining, bloodSource);
        BloodDrinkEvent.EntityDrinkCallback.EVENT.invoker().onDrinkBlood(event);
        return event;
    }

    public static @NotNull VampirismVillageEvent.InitiateCapture fireInitiateCaptureEvent(
            @NotNull ITotem totem, @NotNull IFaction<?> capturingFaction) {
        VampirismVillageEvent.InitiateCapture event =
                new VampirismVillageEvent.InitiateCapture(totem, capturingFaction);
        VampirismVillageEvent.InitiateCapture.Callback.EVENT.invoker().onInitiateCapture(event);
        return event;
    }

    public static @NotNull VampirismVillageEvent.DefineRaidStrength fireDefineRaidStrengthEvent(
            @NotNull ITotem totem, int badOmenLevel, float defendStrength, float attackStrength) {
        VampirismVillageEvent.DefineRaidStrength event = new VampirismVillageEvent.DefineRaidStrength(
                totem, badOmenLevel, defendStrength, attackStrength);
        VampirismVillageEvent.DefineRaidStrength.Callback.EVENT.invoker().onDefineRaidStrength(event);
        return event;
    }
}
