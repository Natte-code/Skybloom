package dev.skybloom;

import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * A show: what happens when, and where seen from the audience. Commands, the editor, saved worlds,
 * files and data packs all use this one form. Always in time order and within the limits below.
 *
 * <p>Places are blocks from the show's {@link ShowPlace}: to the audience's right, up and forward.
 */
public record ShowPlan(List<Event> events) {
    /** Of the readable form in worlds and files. */
    public static final int VERSION = 1;
    public static final int MAX_EVENTS = 1000;
    /** Last tick anything may happen on: ten minutes. */
    public static final int MAX_TICK = 12_000;
    /** Furthest from the show's place, along each axis. Bursts are not seen from much further away. */
    public static final double MAX_DISTANCE = 128;
    /** Blocks per tick, along each axis. */
    public static final double MAX_SPEED = 2;
    /** All events together on the wire, so that a show with many drawings still fits one message. */
    public static final int MAX_BYTES = 250_000;
    /** Time after an event for its sparks to go out, before a show ends or starts over. */
    public static final int REST_TICKS = 60;
    /** The same after the largest shell, which also has to climb first. */
    static final int MAX_REST_TICKS = 400;
    /** Degrees a rocket or a shell may lean in the editor. */
    public static final int MAX_LEAN = 60;
    /** Places are kept to a hundredth of a block and velocities to a thousandth, so that files stay readable. */
    private static final int COARSE = 100, FINE = 1000;
    public static final ShowPlan EMPTY = new ShowPlan(List.of());

    /** What an event does. */
    public sealed interface Act permits Burst, Launch, Shell {
        /** Every star in it; all of them are sent to clients, now or a little later. */
        List<Star> all();

        default int stars() {
            return all().size();
        }

        /** Ticks from the event until its last sparks are out. */
        default int rest() {
            return REST_TICKS;
        }
    }

    /** One star going off right there. Words and drawings are stars too. */
    public record Burst(Star star) implements Act {
        public Burst {
            new LaunchEvent(star.shape(), 0, 0, 0, 0, 0, star); // can be drawn
        }

        @Override public List<Star> all() {
            return List.of(star);
        }
    }

    /**
     * A rocket taking off. With a velocity it flies straight, like one from a crossbow; without, it
     * climbs like one lit by hand.
     */
    public record Launch(Rocket rocket, double right, double up, double forward) implements Act {
        static final int HIGHEST = 24;

        public Launch {
            if (rocket.stages().isEmpty()) throw new IllegalArgumentException("a rocket without stars");
            rocket.stages().forEach(stage -> stage.forEach(Burst::new));
            right = tidy("velocity", right, MAX_SPEED, FINE);
            up = tidy("velocity", up, MAX_SPEED, FINE);
            forward = tidy("velocity", forward, MAX_SPEED, FINE);
        }

        public Launch(Rocket rocket) {
            this(rocket, 0, 0, 0);
        }

        /** Leaning this many degrees to the audience's right, reaching about as far as a straight one. */
        public static Launch leaning(Rocket rocket, double degrees) {
            if (degrees == 0) return new Launch(rocket);
            double speed = climb(lifetime(rocket)) / lifetime(rocket), angle = Math.toRadians(degrees);
            return new Launch(rocket, Math.sin(angle) * speed, Math.cos(angle) * speed, 0);
        }

        public boolean straightUp() {
            return right == 0 && up == 0 && forward == 0;
        }

        /**
         * Shows are made on flat ground. On a hill or among trees a rocket would burst where it starts,
         * so one that goes up rather than to the side starts above them. Under anything higher than
         * {@value #HIGHEST}, such as the roof of the Nether, it stays where it is.
         *
         * @param y   where it was planned
         * @param top the first free block under the sky there
         */
        public double start(double y, int top) {
            boolean climbs = straightUp() || up > Math.hypot(right, forward);
            return climbs && top > y && top - y <= HIGHEST ? top : y;
        }

        public int lean() {
            return straightUp() ? 0 : (int) Math.round(Math.toDegrees(Math.atan2(right, up)));
        }

        /** Ticks it flies. Vanilla adds up to eleven at random; a show needs to be the same every time. */
        public int lifetime() {
            return lifetime(rocket);
        }

        private static int lifetime(Rocket rocket) {
            return 10 * (rocket.flight() + 1) + 5;
        }

        /** Blocks above the ground after so many ticks, for a rocket that climbs by itself. */
        static double climb(double ticks) {
            return 0.05 * ticks + 0.02 * ticks * (ticks + 1);
        }

        @Override public List<Star> all() {
            return rocket.stages().stream().flatMap(List::stream).toList();
        }
    }

    /**
     * A shell thrown as by a mortar, which the show does not need to have standing there.
     *
     * @param lean degrees from straight up, to the audience's right
     */
    public record Shell(Caliber caliber, Rocket rocket, int lean) implements Act {
        public Shell {
            if (!caliber.isShell()) throw new IllegalArgumentException(caliber + " is no shell");
            if (rocket.stages().isEmpty()) throw new IllegalArgumentException("a shell without stars");
            rocket.stages().forEach(stage -> stage.forEach(Burst::new));
            if (Math.abs(lean) > MAX_LEAN) throw new IllegalArgumentException("lean must be within " + MAX_LEAN + " but was " + lean);
        }

        @Override public List<Star> all() {
            return rocket.stages().stream().flatMap(List::stream).toList();
        }

        @Override public int rest() {
            return caliber.rise + (rocket.stages().size() - 1) * Rocket.STAGE_GAP_TICKS + (int) Math.ceil(REST_TICKS * caliber.life);
        }
    }

    /** One thing in a show. */
    public record Event(int tick, double right, double up, double forward, Act act) {
        private static final int BURST = 0, LAUNCH = 1, SHELL = 2;
        private static final int FIXED_SIZE = 1 + Integer.BYTES + 3 * Short.BYTES;

        public Event {
            if (tick < 0 || tick > MAX_TICK) throw new IllegalArgumentException("tick must be 0.." + MAX_TICK + " but was " + tick);
            right = tidy("place", right, MAX_DISTANCE, COARSE);
            up = tidy("place", up, MAX_DISTANCE, COARSE);
            forward = tidy("place", forward, MAX_DISTANCE, COARSE);
            if (act == null) throw new NullPointerException("act");
        }

        public Event at(int newTick) {
            return new Event(newTick, right, up, forward, act);
        }

        public Event at(double newRight, double newUp, double newForward) {
            return new Event(tick, newRight, newUp, newForward, act);
        }

        public Event with(Act other) {
            return new Event(tick, right, up, forward, other);
        }

        /** The star that says best what it is. */
        public Star face() {
            return act.all().getFirst();
        }

        int encodedSize() {
            if (act instanceof Burst burst) return FIXED_SIZE + burst.star().encodedSize();
            Rocket rocket = act instanceof Shell shell ? shell.rocket() : ((Launch) act).rocket();
            int size = FIXED_SIZE + (act instanceof Shell ? 2 : 3 * Short.BYTES) + Short.BYTES + 3;
            for (List<Star> stage : rocket.stages()) size += 1 + stage.stream().mapToInt(Star::encodedSize).sum();
            return size;
        }

        /**
         * Kind (1), tick (4), place (3 x 2, hundredths), then a star, or a velocity
         * (3 x 2, thousandths), a length (2) and a rocket, or a caliber (1), a lean (1), a length (2) and a rocket.
         */
        void encode(ByteBuffer out) {
            out.put((byte) (act instanceof Burst ? BURST : act instanceof Launch ? LAUNCH : SHELL)).putInt(tick);
            put(out, COARSE, right, up, forward);
            if (act instanceof Launch launch) {
                put(out, FINE, launch.right(), launch.up(), launch.forward());
                put(out, launch.rocket());
            } else if (act instanceof Shell shell) {
                out.put((byte) shell.caliber().ordinal()).put((byte) shell.lean());
                put(out, shell.rocket());
            } else {
                ((Burst) act).star().encode(out);
            }
        }

        /** @throws IllegalArgumentException for anything {@link #encode} would not write */
        static Event decode(ByteBuffer in) {
            try {
                int kind = in.get(), tick = in.getInt();
                double[] place = get(in, COARSE);
                if (kind == BURST) return new Event(tick, place[0], place[1], place[2], new Burst(Star.decode(in)));
                if (kind == SHELL) {
                    int caliber = in.get(), lean = in.get();
                    if (caliber < 0 || caliber >= Caliber.values().length) throw new IllegalArgumentException("unknown caliber " + caliber);
                    return new Event(tick, place[0], place[1], place[2], new Shell(Caliber.values()[caliber], rocket(in), lean));
                }
                if (kind != LAUNCH) throw new IllegalArgumentException("unknown kind of event " + kind);
                double[] speed = get(in, FINE);
                return new Event(tick, place[0], place[1], place[2], new Launch(rocket(in), speed[0], speed[1], speed[2]));
            } catch (BufferUnderflowException e) {
                throw new IllegalArgumentException("truncated event", e);
            }
        }

        private static void put(ByteBuffer out, Rocket rocket) {
            byte[] data = rocket.encode();
            out.putShort((short) data.length).put(data);
        }

        private static Rocket rocket(ByteBuffer in) {
            int length = in.getShort();
            if (length < 0 || length > in.remaining()) throw new IllegalArgumentException("rocket of " + length + " bytes");
            byte[] data = new byte[length];
            in.get(data);
            return Rocket.decode(data);
        }

        private static void put(ByteBuffer out, int parts, double... values) {
            for (double value : values) out.putShort((short) Math.round(value * parts));
        }

        private static double[] get(ByteBuffer in, double parts) {
            return new double[] {in.getShort() / parts, in.getShort() / parts, in.getShort() / parts};
        }
    }

    /** @throws IllegalArgumentException if it is too long or too large */
    public ShowPlan {
        List<Event> sorted = new ArrayList<>(events);
        if (sorted.size() > MAX_EVENTS) throw new IllegalArgumentException("a show has room for " + MAX_EVENTS + " events");
        if (sorted.stream().mapToInt(Event::encodedSize).sum() > MAX_BYTES) throw new IllegalArgumentException("too many large designs in one show");
        sorted.sort(Comparator.comparingInt(Event::tick));
        events = List.copyOf(sorted);
    }

    /** Ticks from the start until it is over; 0 for an empty show. */
    public int length() {
        return events.stream().mapToInt(event -> event.tick() + event.act().rest()).max().orElse(0);
    }

    private static double tidy(String what, double value, double most, int parts) {
        if (!(Math.abs(value) <= most)) { // also rejects NaN
            throw new IllegalArgumentException(what + " must be within " + (int) most + " but was " + value);
        }
        return Math.round(value * parts) / (double) parts;
    }
}
