package dev.skybloom;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/** Server-thread launch history. Vanilla player advancements persist the actual awards. */
public final class LaunchAwards {
    private final Map<UUID, ArrayDeque<Long>> recent = new HashMap<>();

    /** Fuse ownership is independent of the rocket counter, even for a full cake. */
    public static void ignition(Ignition lit, java.util.function.BiConsumer<UUID, String> grant) {
        if (lit.cause() == Ignition.Cause.REDSTONE && lit.player() != null) {
            grant.accept(lit.player(), "light_the_fuse");
        }
    }

    /** One call per player-owned rocket, never per star or per viewer. */
    public void launch(UUID player, Rocket rocket, long tick, Instant now, ZoneId zone, Consumer<String> earn) {
        earn.accept("first_light");
        if (rocket.stages().size() > 1) earn.accept("going_up");
        var earned = new HashSet<String>();
        for (var stage : rocket.stages()) {
            for (var star : stage) {
                if (star.shape() == Shapes.WILLOW) earned.add("weeping_willow");
                if (Shapes.isWord(star.shape()) && star.shape() != Shapes.DRAWING) earned.add("written_in_the_sky");
                if (new HashSet<>(star.colors()).size() == 4) earned.add("true_colors");
                if (star.modifiers().size() == 3) earned.add("a_little_extra");
            }
        }
        earned.forEach(earn);
        if (Celebrations.near(now, zone).isPresent()) earn.accept("a_reason_to_celebrate");

        var times = recent.computeIfAbsent(player, ignored -> new ArrayDeque<>());
        if (!times.isEmpty() && tick < times.getLast()) times.clear();
        while (!times.isEmpty() && tick - times.getFirst() >= 200) times.removeFirst();
        times.addLast(tick);
        if (times.size() == 25) {
            earn.accept("grand_finale");
            times.removeFirst();
        }
    }

    public static boolean swedishBonus(Rocket rocket, Instant now, ZoneId zone) {
        if (!Celebrations.near(now, zone).filter("june_6"::equals).isPresent()) return false;
        boolean blue = false, yellow = false;
        for (var stage : rocket.stages()) {
            for (var star : stage) {
                blue |= star.colors().contains(11);
                yellow |= star.colors().contains(4);
            }
        }
        return blue && yellow;
    }

    public static Rocket swedishStar() {
        var star = new Star(Shapes.STAR, java.util.List.of(11, 4), java.util.List.of(),
                Distribution.ALTERNATING, java.util.Set.of());
        return Rocket.single(1, java.util.List.of(star));
    }

    public void disconnect(UUID player) { recent.remove(player); }
    public void clear() { recent.clear(); }
}
