package dev.skybloom;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * The rules of the Launch Rack: in which order its nine tubes fire, how fast, and where the rockets
 * go. Tubes are numbered 0 to 8 in reading order, seen by someone behind the rack who looks the way
 * it aims: tube 0 is far left and tube 8 near right. A set of tubes is a number with one bit each.
 * {@link RackRun} plays the order.
 */
public final class Rack {
    /** Id of the block, its item, its recipe and its menu. */
    public static final String ID = "launch_rack";
    public static final int TUBES = 9;
    /** All nine tubes. */
    public static final int ALL = (1 << TUBES) - 1;
    /** The signal of a rack that is lit by hand or by a burning arrow. */
    public static final int NO_SIGNAL = 0;
    /** How long a finished rack powers its right side, as an observer does. */
    public static final int PULSE_TICKS = 2;

    // Buttons, sent as the menu's button number.
    public static final int BUTTON_MODE = 0;
    public static final int BUTTON_FUSE = 10;
    public static final int BUTTON_ANGLE = 20;

    /** The order of the constants is what the menu sends; worlds store the names. */
    public enum Mode {
        /** One tube at a time in number order. */
        SEQUENTIAL,
        /** All at once. */
        SIMULTANEOUS,
        /** One tube at a time in a new order each time. */
        RANDOM,
        /** Row by row across the rack: the left three together, then the middle, then the right. */
        WAVE,
        /** The middle tube, then the tubes opposite each other two by two, from the middle outwards. */
        MIRROR,
        /** Only the tube that the signal strength points out: 1 is tube 0, 9 is tube 8. */
        SIGNAL
    }

    public enum Fuse {
        SLOW(20), STANDARD(10), FAST(4);

        /** Ticks before the first shot and between two shots. */
        public final int gap;

        Fuse(int gap) {
            this.gap = gap;
        }
    }

    public enum Angle {
        STRAIGHT(0), SLIGHT(15), WIDE(35);

        /** From straight up, towards the front of the rack. */
        public final int degrees;

        Angle(int degrees) {
            this.degrees = degrees;
        }
    }

    /** What the player has chosen on the rack's screen. */
    public record Settings(Mode mode, Fuse fuse, Angle angle) {
        public static final Settings DEFAULT = new Settings(Mode.SEQUENTIAL, Fuse.STANDARD, Angle.STRAIGHT);

        /** The settings after this button, or null if there is no such button. */
        public Settings press(int button) {
            for (Mode m : Mode.values()) if (button == BUTTON_MODE + m.ordinal()) return new Settings(m, fuse, angle);
            for (Fuse f : Fuse.values()) if (button == BUTTON_FUSE + f.ordinal()) return new Settings(mode, f, angle);
            for (Angle a : Angle.values()) if (button == BUTTON_ANGLE + a.ordinal()) return new Settings(mode, fuse, a);
            return null;
        }

        /** As one number below 128, for the menu's synced data. */
        public int pack() {
            return mode.ordinal() | fuse.ordinal() << 3 | angle.ordinal() << 5;
        }

        /** Never throws: anything unknown becomes the default. */
        public static Settings unpack(int data) {
            return new Settings(pick(Mode.values(), data & 7, DEFAULT.mode), pick(Fuse.values(), data >> 3 & 3, DEFAULT.fuse),
                pick(Angle.values(), data >> 5 & 3, DEFAULT.angle));
        }

        /** From the names saved in the world. Never throws: anything unknown becomes the default. */
        public static Settings named(String mode, String fuse, String angle) {
            return new Settings(named(Mode.values(), mode, DEFAULT.mode), named(Fuse.values(), fuse, DEFAULT.fuse),
                named(Angle.values(), angle, DEFAULT.angle));
        }

        private static <T> T pick(T[] values, int index, T otherwise) {
            return index < values.length ? values[index] : otherwise;
        }

        private static <T extends Enum<T>> T named(T[] values, String name, T otherwise) {
            for (T value : values) if (name(value).equals(name)) return value;
            return otherwise;
        }
    }

    private Rack() {}

    /** How a setting is saved and translated. */
    public static String name(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    /** Translation key of a mode, a fuse or an angle. */
    public static String key(Enum<?> value) {
        return "rack.skybloom." + value.getDeclaringClass().getSimpleName().toLowerCase(Locale.ROOT) + "." + name(value);
    }

    /**
     * The sets of tubes that fire together, in order. Every loaded tube fires once, except with
     * {@link Mode#SIGNAL}, where at most one does. Empty tubes take no time.
     *
     * @param loaded the tubes with a rocket in them
     * @param signal redstone strength 1 to 15, or {@link #NO_SIGNAL}; only {@link Mode#SIGNAL} uses it.
     *               1 to 9 choose a tube, even an empty one; 10 to 15 choose nothing. Without a signal
     *               the first loaded tube fires.
     */
    static List<Integer> steps(Mode mode, int loaded, int signal, long seed) {
        int full = loaded & ALL;
        List<Integer> steps = new ArrayList<>();
        switch (mode) {
            case SEQUENTIAL, RANDOM -> {
                for (int tube = 0; tube < TUBES; tube++) steps.add(1 << tube);
                if (mode == Mode.RANDOM) Collections.shuffle(steps, new Random(seed));
            }
            case SIMULTANEOUS -> steps.add(ALL);
            case WAVE -> {
                for (int column = 0; column < 3; column++) steps.add(0b001001001 << column);
            }
            case MIRROR -> {
                for (int out = 0; out <= 4; out++) steps.add(1 << 4 - out | 1 << 4 + out);
            }
            case SIGNAL -> {
                if (signal == NO_SIGNAL) steps.add(Integer.lowestOneBit(full));
                else if (signal > 0 && signal <= TUBES) steps.add(1 << signal - 1);
            }
        }
        steps.replaceAll(step -> step & full);
        steps.removeIf(step -> step == 0);
        return steps;
    }

    /** What one tube holds, for {@link #spreads}: nothing, more of the same rocket, or something else. */
    public static final int OTHER = -1;

    /**
     * Whether a hopper may add a rocket to this tube: only to one with the fewest, so a hopper fills
     * all nine evenly, as with vanilla's crafter.
     *
     * @param same for each tube how many of the same rocket it holds, 0 if empty, or {@link #OTHER}
     */
    public static boolean spreads(int[] same, int tube) {
        if (same[tube] == OTHER) return false;
        for (int count : same) if (count != OTHER && count < same[tube]) return false;
        return true;
    }

    /**
     * Where a tube is, in blocks from the middle of the rack.
     *
     * @param fx the direction the rack aims, as a step east; {@code fz} is the step south
     * @return east and south
     */
    public static double[] tube(int tube, int fx, int fz) {
        double right = (tube % 3 - 1) * 5 / 16.0, front = (1 - tube / 3) * 5 / 16.0;
        return new double[] {fx * front - fz * right, fz * front + fx * right};
    }

    /**
     * Speed of a leaning rocket in blocks per tick. A vanilla rocket only speeds up while it goes
     * straight up; this constant speed takes a leaning one about as far.
     *
     * @param flight the rocket's gunpowder, any number
     */
    public static double speed(int flight) {
        double ticks = 10 * (1 + Math.clamp(flight, 0, Rocket.MAX_FLIGHT)) + 5.5;
        return 0.05 + 0.02 * ticks;
    }

    /** The direction rockets leave in: a vector of length 1 as east, up and south. */
    public static double[] direction(Angle angle, int fx, int fz) {
        double lean = Math.toRadians(angle.degrees);
        return new double[] {fx * Math.sin(lean), Math.cos(lean), fz * Math.sin(lean)};
    }
}
