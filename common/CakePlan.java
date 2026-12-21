package dev.skybloom;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * The show inside a cake: a calm start, a rising tempo, a short pause and then the finale. The
 * same box, design and seed always give the same shots, so a show interrupted by saving the
 * world continues exactly where it was.
 */
public final class CakePlan {
    /** Ticks the fuse burns before the first shot. */
    public static final int FUSE_TICKS = 60;
    /** The silence before a finale. */
    static final int PAUSE_TICKS = 30;
    /** Most tubes fired in the same tick. */
    static final int MAX_AT_ONCE = 7;

    /** @param tick ticks after the fuse was lit; @param tilt see {@link ShellEvent#fire} */
    public record Shot(int tick, Star star, double tilt, double height, int rise, Caliber caliber) {
        public ShellEvent fire(double x, double y, double z, double yaw, long now) {
            return ShellEvent.fire(caliber, star, x, y, z, yaw, tilt, height, now, rise);
        }
    }

    private final List<Shot> shots;

    private CakePlan(List<Shot> shots) {
        this.shots = shots;
    }

    public static CakePlan of(Cake.Size size, Cake cake, long seed) {
        Random random = new Random(seed);
        List<Shot> shots = new ArrayList<>();
        int closing = switch (cake.finale()) {
            case NONE -> 0;
            case BURST -> size.shots / 4;
            case GRAND -> size.shots * 2 / 5;
        };
        int main = size.shots - closing;
        List<int[]> finale = finale(cake.finale(), closing);
        int finaleLength = finale.isEmpty() ? 0 : finale.getLast()[0] + PAUSE_TICKS;
        int mainLength = size.length - finaleLength;
        // One effect per row, or fewer tubes each if the box is too small to show them all.
        int each = Math.max(1, Math.min(size.row, main / cake.stars().size()));
        for (int i = 0; i < main; i++) {
            double part = main == 1 ? 0 : (double) i / (main - 1);
            int tick = FUSE_TICKS + (int) Math.round(mainLength * Math.pow(part, 0.75));
            Star star = cake.stars().get(i / each % cake.stars().size());
            shots.add(shot(tick, star, tilt(cake.aim(), i, size.row), Caliber.CAKE, random));
        }
        int start = FUSE_TICKS + mainLength + PAUSE_TICKS;
        int n = 0;
        for (int[] volley : finale) {
            for (int k = 0; k < volley[1]; k++, n++) {
                double across = volley[1] == 1 ? 0 : 2.0 * k / (volley[1] - 1) - 1;
                double lean = volley[1] == 1 ? tilt(cake.aim(), n, size.row) : across * (cake.aim() == Cake.Aim.UP ? 14 : 32);
                boolean last = cake.finale() == Cake.Finale.GRAND && volley == finale.getLast();
                shots.add(shot(start + volley[0], cake.stars().get(n % cake.stars().size()), lean,
                    last ? Caliber.ROCKET : Caliber.CAKE, random));
            }
        }
        shots.sort(Comparator.comparingInt(Shot::tick));
        return new CakePlan(List.copyOf(shots));
    }

    /** Ticks after the pause and how many tubes go then; the counts add up to {@code shots}. */
    private static List<int[]> finale(Cake.Finale kind, int shots) {
        List<int[]> volleys = new ArrayList<>();
        if (kind == Cake.Finale.BURST) {
            for (int i = 0; i < shots; i++) volleys.add(new int[] {i * 5, 1});
        } else if (kind == Cake.Finale.GRAND) {
            int last = Math.min(MAX_AT_ONCE, Math.max(2, shots / 3));
            int left = shots - last, tick = 0;
            while (left > 0) {
                int now = Math.min(left, 1 + volleys.size() % 3);
                volleys.add(new int[] {tick, now});
                left -= now;
                tick += 8;
            }
            volleys.add(new int[] {tick + 12, last});
        }
        return volleys;
    }

    private static double tilt(Cake.Aim aim, int shot, int row) {
        int at = shot % row;
        double across = 2.0 * at / (row - 1) - 1;
        return switch (aim) {
            case UP -> 0;
            case FAN -> across * 30;
            case ZIGZAG -> (shot / row % 2 == 0 ? across : -across) * 24;
            case V -> shot % 2 == 0 ? -22 : 22;
        };
    }

    private static Shot shot(int tick, Star star, double tilt, Caliber caliber, Random random) {
        double height = (caliber == Caliber.ROCKET ? 30 : 23) + 5 * random.nextDouble();
        return new Shot(tick, star, tilt + 5 * (random.nextDouble() - 0.5), height, 22 + (int) (height - 23), caliber);
    }

    /** The tubes that fire this many ticks after the fuse was lit. */
    public List<Shot> at(int age) {
        return shots.stream().filter(shot -> shot.tick() == age).toList();
    }

    public List<Shot> shots() {
        return shots;
    }

    /** Whether the last tube has fired; the box is then used up. */
    public boolean done(int age) {
        return age >= shots.getLast().tick();
    }
}
