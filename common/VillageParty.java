package dev.skybloom;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;

/**
 * When a village celebrates: a player rings its bell in the evening and a pyrotechnician lives
 * there. The fireworks are a show like any other, {@value #SHOW} and the level of the
 * pyrotechnician, so that a data pack can replace them and a saved world goes on with them.
 */
public final class VillageParty {
    public static final String SHOW = "skybloom:village_party_";
    /** Between the name of a show and a number, when several villages watch the same one. */
    private static final String COPY = "/";
    /** Blocks around the bell that belong to the village; as far as vanilla's bell is heard. */
    public static final int RANGE = 48;
    /** Blocks around the bell, along each axis, from which the show sends up its rockets. */
    public static final int STAGE = 16;
    /** Highest roof above the bell; under more than that the bell is not outside. */
    public static final int HIGHEST_ROOF = 24;
    /** Days from one party to the next. */
    public static final int REST_DAYS = 3;
    static final int DAY = 24_000, EVENING = 12_000, LATE = 21_000;

    /** What ringing the bell led to. */
    public enum Answer {
        /** Nothing worth telling. */
        SILENT, TOO_EARLY, RESTING, BUSY, STARTED;

        public String key() {
            return "party.skybloom." + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** @param days until the next party, when {@link Answer#RESTING} */
    public record Reply(Answer answer, int days) {}

    /** @param day the last one it called to a party, counted from the start of the world */
    public record Bell(String dimension, int x, int y, int z, long day) {
        boolean sameVillage(Bell other) {
            return dimension.equals(other.dimension) && Math.abs(x - other.x) <= RANGE && Math.abs(z - other.z) <= RANGE;
        }

        /** Days left to rest; none if someone turned the time back. */
        private int rest(long today) {
            return today < day ? 0 : (int) Math.max(0, day + REST_DAYS - today);
        }
    }

    private VillageParty() {}

    /** The show that plays under this name: the same, unless it is one more party with the same show. */
    static String show(String name) {
        int copy = name.lastIndexOf(COPY);
        return copy >= 0 && name.startsWith(SHOW) ? name.substring(0, copy) : name;
    }

    /** @param timeOfDay the world's own, which goes on counting past the first day */
    static boolean isEvening(long timeOfDay) {
        long time = Math.floorMod(timeOfDay, (long) DAY);
        return time >= EVENING && time < LATE;
    }

    /**
     * Rings the bell.
     *
     * @param level of the best pyrotechnician nearby, or 0 if there is none
     * @param roof  height over the rooftops, where the rockets start
     * @param yaw   the way whoever rings it looks
     */
    static Reply ring(ShowLibrary library, List<Bell> bells, String dimension, int x, int y, int z, long timeOfDay, int level, double roof, double yaw) {
        if (level < 1) return new Reply(Answer.SILENT, 0);
        Bell bell = new Bell(dimension, x, y, z, Math.floorDiv(timeOfDay, (long) DAY));
        // Nobody needs to hear about the next one while this one goes on.
        if (celebrating(library, bells).stream().anyMatch(bell::sameVillage)) return new Reply(Answer.SILENT, 0);
        int days = bells.stream().filter(bell::sameVillage).mapToInt(before -> before.rest(bell.day)).max().orElse(0);
        if (days > 0) return new Reply(Answer.RESTING, days);
        if (!isEvening(timeOfDay)) return new Reply(Answer.TOO_EARLY, 0);
        String show = SHOW + Math.min(level, Pyrotechnician.LEVELS);
        if (!library.names().contains(show)) return new Reply(Answer.SILENT, 0);
        if (library.playing().size() >= ShowLibrary.MAX_PLAYING) return new Reply(Answer.BUSY, 0);
        // Another village may be watching the same show.
        String own = show;
        for (int other = 2; library.playing().containsKey(own); other++) own = show + COPY + other;
        library.play(own, new ShowPlace(dimension, x + 0.5, roof, z + 0.5, yaw).squared(), 0);
        bells.removeIf(before -> before.dimension.equals(dimension) && before.rest(bell.day) == 0 || bell.sameVillage(before));
        bells.add(bell);
        return new Reply(Answer.STARTED, 0);
    }

    /** The bells of the parties going on right now. While its show is paused nobody celebrates. */
    static List<Bell> celebrating(ShowLibrary library, List<Bell> bells) {
        List<Bell> now = new ArrayList<>();
        library.playing().forEach((name, player) -> {
            ShowPlace place = player.place();
            if (name.startsWith(SHOW) && !player.paused()) bells.stream().filter(bell -> bell.dimension.equals(place.dimension())
                && bell.x + 0.5 == place.x() && bell.z + 0.5 == place.z()).forEach(now::add);
        });
        return now;
    }

    /** What the pyrotechnician of a village lets everyone throw after a raid is won. */
    public static Rocket victory(int level, IntUnaryOperator random) {
        List<Star> stars = stars(level);
        return Rocket.single(1 + random.applyAsInt(2), List.of(stars.get(random.applyAsInt(stars.size()))));
    }

    /** The best a pyrotechnician of this level makes. */
    public static List<Star> stars(int level) {
        return level <= 1 ? Pyrotechnician.SIMPLE_STARS : level == 2 ? Pyrotechnician.ROCKET_STARS : Pyrotechnician.FINE_STARS;
    }
}
