package dev.qcl2.zh;

import java.lang.reflect.Field;

/**
 * rd-161348 only. Called once at the end of each human constructor, never from a
 * tick, a GL call or a render method. Keep the game's clock and its random phase.
 */
final class HumanMotion {
    private HumanMotion() {}

    // All angular frequencies in this client (1, .83, .6662, .2312, .2812)
    // complete an integral number of cycles in this interval.
    private static final double PERIOD = 5000.0 * (2.0 * Math.PI);

    static float offset(long nanos, float initial) {
        // The game computes the sum in double, then passes a float to the model.
        // Subtract whole periods BEFORE that narrowing, via the per-human offset.
        double phase = nanos / 1.0e9 * 10.0 + initial;
        return (float) (initial - Math.rint(phase / PERIOD) * PERIOD);
    }

    static void spawned(Object entity) {
        if (entity == null) return;
        Class<?> type = entity.getClass();
        if (!"com.mojang.minecraft.character.Zombie".equals(type.getName())) return;
        try {
            Field speed = type.getDeclaredField("speed");
            Field time = type.getDeclaredField("timeOffs");
            if (time.getType() != float.class || speed.getType() != float.class
                    || time.getModifiers() != java.lang.reflect.Modifier.PUBLIC
                    || speed.getModifiers() != java.lang.reflect.Modifier.PUBLIC
                    || speed.getFloat(entity) != 1.0f) return;
            float original = time.getFloat(entity);
            if (!(original >= 0 && original <= 1239813.0f)) return;
            float adjusted = offset(System.nanoTime(), original);
            if (adjusted != original) time.setFloat(entity, adjusted);
        } catch (ReflectiveOperationException | SecurityException mismatch) {
            // An incompatible or restricted class keeps the original phase.
        }
    }
}
