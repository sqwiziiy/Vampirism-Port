package de.teamlapen.vampirism.modcompat.guide;

import de.maxanier.guideapi.api.impl.abstraction.CategoryAbstract;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;

import java.util.List;

/** Mutable category extension hook invoked after the eight built-in categories are created. */
public final class VampirismGuideBookCategoriesEvent {
    @FunctionalInterface
    public interface Listener {
        void onBuild(List<CategoryAbstract> categories);
    }

    public static final Event<Listener> EVENT = EventFactory.createArrayBacked(Listener.class,
            listeners -> categories -> {
                for (Listener listener : listeners) listener.onBuild(categories);
            });

    private VampirismGuideBookCategoriesEvent() {}
}
