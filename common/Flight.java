package dev.skybloom;

/**
 * Steers one spark the way its {@link Style} says. The game still does the flying: before each of
 * its steps {@link #step} changes the velocity, and afterwards the spark is moved by {@link #dx},
 * {@link #dy} and {@link #dz} on top.
 */
public final class Flight {
    /** Steepness of a wave in time; it passes in 28 ticks. */
    private static final double WAVE_SPEED = 0.225;
    /** Ticks a spark flies straight before it starts to swim. */
    private static final int OPENING = 7;
    private static final double SCATTER = 0.34;

    /** The velocity to go on with. */
    public double vx, vy, vz;
    /** How far to move the spark after its own step. */
    public double dx, dy, dz;
    private final Style style;
    private double x, z;
    private int age;

    private Flight(Style style) {
        this.style = style;
        x = style.axisX();
        z = style.axisZ();
        age = style.began();
    }

    /** Null for a spark that needs no steering, which is most of them. */
    public static Flight of(Sparks.Spark spark) {
        return spark.style().steers() ? new Flight(spark.style()) : null;
    }

    /** Call once per tick with the current velocity, not while the spark still waits. */
    public void step(double fromX, double fromY, double fromZ) {
        vx = fromX;
        vy = fromY;
        vz = fromZ;
        dx = dy = dz = 0;
        if (style.spin() != 0) {
            double cos = StrictMath.cos(style.spin()), sin = StrictMath.sin(style.spin());
            vx = fromX * cos - fromZ * sin;
            vz = fromX * sin + fromZ * cos;
            dx = x * cos - z * sin - x;
            dz = x * sin + z * cos - z;
        }
        vx -= style.wind();
        if (style.swim() != 0 && age >= OPENING) {
            vx += style.swim() * StrictMath.sin(0.45 * age + phase(0));
            vz += style.swim() * StrictMath.cos((0.35 + 0.02 * phase(10)) * age + phase(5));
            vy += 0.6 * style.swim() * StrictMath.sin(0.38 * age + phase(15));
        }
        double lift = wave(age + 1) - wave(age);
        dx += lift * style.waveX();
        dy += lift * style.waveY();
        dz += lift * style.waveZ();
        if (style.scatter() > 0 && age == style.scatter()) {
            vx += SCATTER * (phase(0) / Math.PI - 1);
            vy += SCATTER * (phase(10) / Math.PI - 0.8);
            vz += SCATTER * (phase(20) / Math.PI - 1);
        }
        x += vx + dx;
        z += vz + dz;
        age++;
    }

    /** Height of the wave here, growing while the burst opens. */
    private double wave(int at) {
        return Math.min(1, at / 15.0) * StrictMath.sin(style.phase() - WAVE_SPEED * at);
    }

    /** An angle from ten bits of the salt. */
    private double phase(int shift) {
        return (style.salt() >> shift & 1023) / 1024.0 * 2 * Math.PI;
    }

    /** The style to go on with after this many steps. */
    Style rest(Style style, int ticks) {
        return style.after(ticks, x, z);
    }
}
