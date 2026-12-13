package de.teamlapen.vampirism.gametest;

import de.teamlapen.vampirism.particle.GenericParticleOptions;
import net.minecraft.core.particles.ParticleOptions;

import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;

/** Test-only, non-cancelling observer for production particle dispatch calls. */
public final class ParticleDispatchProbe {
    private static final ConcurrentLinkedQueue<ServerCall> SERVER_CALLS = new ConcurrentLinkedQueue<>();
    private static final ConcurrentLinkedQueue<LocalCall> LOCAL_CALLS = new ConcurrentLinkedQueue<>();

    private ParticleDispatchProbe() { }

    public static void server(ParticleOptions options, double x, double y, double z, int count,
                              double xOffset, double yOffset, double zOffset, double speed) {
        if (options instanceof GenericParticleOptions generic) {
            SERVER_CALLS.add(new ServerCall(generic, x, y, z, count, xOffset, yOffset, zOffset, speed));
        }
    }

    public static void local(ParticleOptions options, double x, double y, double z,
                             double xSpeed, double ySpeed, double zSpeed) {
        if (options instanceof GenericParticleOptions generic) {
            LOCAL_CALLS.add(new LocalCall(generic, x, y, z, xSpeed, ySpeed, zSpeed));
        }
    }

    public static List<ServerCall> serverCalls() { return List.copyOf(SERVER_CALLS); }
    public static List<LocalCall> localCalls() { return List.copyOf(LOCAL_CALLS); }
    public static int localCallCount() { return LOCAL_CALLS.size(); }
    public static List<LocalCall> localCallsSince(int index) {
        List<LocalCall> calls = localCalls();
        return index >= calls.size() ? List.of() : calls.subList(index, calls.size());
    }

    public record ServerCall(GenericParticleOptions options, double x, double y, double z, int count,
                             double xOffset, double yOffset, double zOffset, double speed) { }
    public record LocalCall(GenericParticleOptions options, double x, double y, double z,
                            double xSpeed, double ySpeed, double zSpeed) { }
}
