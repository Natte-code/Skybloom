package dev.skybloom;

/**
 * A spherical dandelion clock holds on twenty thin rays before its clustered seed tufts drift upward.
 *
 * <p>Ray {@code r} follows a Fibonacci-sphere unit direction {@code d}; its three tips use a
 * perpendicular basis {@code u,v}, growth {@code G = min(t / 14, 1)}, and late drift
 * {@code S = max(0, (t - 39) / 11)}:
 * <pre>
 *   p = 7.6 G d + 1.25 S d + (0, 1.15 S, 0) + 0.30 S q
 *       + 0.22 G (cos(2 pi m / 3) u + sin(2 pi m / 3) v)
 * </pre>
 * where {@code q = cos(r * goldenAngle + 0.371) u + sin(r * goldenAngle + 0.371) v}.
 */
public record Dandelion(double x, double y, double z) {
    public static final int TIPS = 60;
    public static final int TICKS = 50;

    private static final int MEMBERS_PER_TUFT = 3;
    private static final int RAY_COUNT = TIPS / MEMBERS_PER_TUFT;
    private static final int EXPANSION_TICKS = 14;
    private static final int HOLD_END_TICK = 39;
    private static final double RAY_LENGTH = 7.6;
    private static final double TUFT_RADIUS = 0.22;
    private static final double RADIAL_DRIFT = 1.25;
    private static final double UPWARD_DRIFT = 1.15;
    private static final double TANGENTIAL_DRIFT = 0.30;
    private static final double GOLDEN_ANGLE = StrictMath.PI * (3.0 - StrictMath.sqrt(5.0));

    /**
     * Position of one tuft tip relative to the burst origin.
     *
     * @throws IllegalArgumentException if the index or tick is outside its valid range
     */
    public static Dandelion tip(int index, int tick) {
        checkRange(index, tick);

        int ray = index / MEMBERS_PER_TUFT;
        int member = index % MEMBERS_PER_TUFT;
        double directionY = 1.0 - 2.0 * (ray + 0.5) / RAY_COUNT;
        double horizontal = StrictMath.sqrt(1.0 - directionY * directionY);
        double rayAngle = ray * GOLDEN_ANGLE;
        double directionX = horizontal * StrictMath.cos(rayAngle);
        double directionZ = horizontal * StrictMath.sin(rayAngle);

        double referenceX = StrictMath.abs(directionY) < 0.9 ? 0.0 : 1.0;
        double referenceY = StrictMath.abs(directionY) < 0.9 ? 1.0 : 0.0;
        double basisUX = directionY * 0.0 - directionZ * referenceY;
        double basisUY = directionZ * referenceX - directionX * 0.0;
        double basisUZ = directionX * referenceY - directionY * referenceX;
        double basisLength = StrictMath.sqrt(
            basisUX * basisUX + basisUY * basisUY + basisUZ * basisUZ);
        basisUX /= basisLength;
        basisUY /= basisLength;
        basisUZ /= basisLength;
        double basisVX = directionY * basisUZ - directionZ * basisUY;
        double basisVY = directionZ * basisUX - directionX * basisUZ;
        double basisVZ = directionX * basisUY - directionY * basisUX;

        double growth = StrictMath.min(1.0, tick / (double) EXPANSION_TICKS);
        double scatter = tick <= HOLD_END_TICK
            ? 0.0
            : (tick - HOLD_END_TICK) / (double) (TICKS - HOLD_END_TICK);
        double tuftAngle = 2.0 * StrictMath.PI * member / MEMBERS_PER_TUFT;
        double tuftU = TUFT_RADIUS * growth * StrictMath.cos(tuftAngle);
        double tuftV = TUFT_RADIUS * growth * StrictMath.sin(tuftAngle);
        double scatterAngle = ray * GOLDEN_ANGLE + 0.371;
        double scatterU = TANGENTIAL_DRIFT * scatter * StrictMath.cos(scatterAngle);
        double scatterV = TANGENTIAL_DRIFT * scatter * StrictMath.sin(scatterAngle);
        double radius = RAY_LENGTH * growth + RADIAL_DRIFT * scatter;
        double tuftAndDriftU = tuftU + scatterU;
        double tuftAndDriftV = tuftV + scatterV;

        double x = directionX * radius
            + basisUX * tuftAndDriftU + basisVX * tuftAndDriftV;
        double y = directionY * radius + UPWARD_DRIFT * scatter
            + basisUY * tuftAndDriftU + basisVY * tuftAndDriftV;
        double z = directionZ * radius
            + basisUZ * tuftAndDriftU + basisVZ * tuftAndDriftV;
        return new Dandelion(x + 0.0, y + 0.0, z + 0.0);
    }

    private static void checkRange(int index, int tick) {
        if (index < 0 || index >= TIPS) {
            throw new IllegalArgumentException("index must be in 0.." + (TIPS - 1) + " but was " + index);
        }
        if (tick < 0 || tick > TICKS) {
            throw new IllegalArgumentException("tick must be in 0.." + TICKS + " but was " + tick);
        }
    }
}
