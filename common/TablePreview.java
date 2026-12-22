package dev.skybloom;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The burst in the table's dark window: the same {@link Sparks} as in the world, flown by the same
 * rules, but drawn as squares on the screen. It repeats for as long as the design stays.
 */
public final class TablePreview {
    /** Sparks the window simulates at once; large rockets are thinned to stay under it. */
    private static final int MAX_SPARKS = 900;
    private static final int MAX_LEFT_BEHIND = 1500;
    private static final int PAUSE_TICKS = 15;
    private static final double[] FACING = {1, 0, 0, 0, 1, 0, 0, 0, 1};
    /** Looking up from the ground, so that rings show as ellipses. */
    private static final double TILT = Math.toRadians(22);
    private static final double BLOCKS_HIGH = 19;
    /** Words are wider than other bursts, so the window shows more sky for them. */
    private static final double WORDS_WIDE = 35;
    /** Blocks a rocket climbs between two stages. */
    private static final double CLIMB = 4;

    private static final class Flying {
        final Sparks.Spark spark;
        final int lifetime;
        double x, y, z, oldX, oldY, oldZ, vx, vy, vz;
        float gravity;
        int age;
        int delay;
        int swim;
        final Flight flight;
        /** Which part of the sparks it belongs to when only some are drawn, 0 to 1. */
        final double rank = Math.random();
        boolean hidden;
        boolean spinning;
        int color;

        Flying(Sparks.Spark spark, double x, double y, double z, boolean left) {
            this.spark = spark;
            this.x = oldX = x;
            this.y = oldY = y;
            this.z = oldZ = z;
            lifetime = spark.lifetime();
            color = spark.color();
            gravity = spark.gravity();
            if (left) age = lifetime / 2;
            delay = spark.delay();
            spinning = spark.spinning();
            swim = spark.swim();
            flight = Flight.of(spark);
            vx = spark.vx();
            vy = spark.vy();
            vz = spark.vz();
        }
    }

    private final Random random = new Random();
    private List<Flying> sparks = new ArrayList<>();
    private Object design;
    private double[] lifts;
    private double blocksHigh, blocksWide;
    private int tick;
    private int quiet;

    /** Shows a {@link Star}, a {@link Rocket} or nothing (null). Starts over only if it changed. */
    public void show(Object design) {
        if (java.util.Objects.equals(design, this.design)) return;
        this.design = design;
        List<Star> stars = design instanceof Star star ? List.of(star)
            : design instanceof Rocket rocket ? rocket.stages().stream().flatMap(List::stream).toList() : List.of();
        lifts = design instanceof Rocket rocket ? Volley.lifts(rocket) : new double[1];
        double highest = java.util.Arrays.stream(lifts).max().orElse(0);
        for (int i = 0; i < lifts.length; i++) if (highest > 0 && Shapes.isWord(stars.get(i).shape())) lifts[i] -= highest / 2;
        double tallest = stars.stream().mapToDouble(Volley::half).max().orElse(0);
        double widest = stars.stream().filter(star -> !Shapes.isWord(star.shape())).mapToDouble(Effects::size).max().orElse(1);
        blocksHigh = Math.max(BLOCKS_HIGH * Math.max(1, widest), 2 * tallest + 6) + highest;
        blocksWide = stars.stream().mapToDouble(star -> star.shape() == Shapes.DRAWING ? (Drawing.width(star.text()) + 5) * Effects.size(star)
            : Shapes.isWord(star.shape()) ? WORDS_WIDE * Effects.size(star) : 0).max().orElse(0);
        restart();
    }

    private void restart() {
        sparks.clear();
        tick = 0;
        quiet = 0;
    }

    public void tick() {
        if (design == null) return;
        List<List<Star>> stages = design instanceof Star star ? List.of(List.of(star)) : ((Rocket) design).stages();
        if (tick % Rocket.STAGE_GAP_TICKS == 0 && tick / Rocket.STAGE_GAP_TICKS < stages.size()) {
            int stage = tick / Rocket.STAGE_GAP_TICKS;
            int first = stages.subList(0, stage).stream().mapToInt(List::size).sum();
            burst(stages.get(stage), first, (stage - (stages.size() - 1) / 2.0) * CLIMB, lifts.length);
        }
        tick++;
        List<Flying> next = new ArrayList<>(sparks.size());
        for (Flying f : sparks) step(f, next);
        sparks = next;
        if (sparks.isEmpty() && ++quiet > PAUSE_TICKS) restart();
    }

    private void burst(List<Star> stage, int first, double height, int stars) {
        List<Sparks.Spark> all = new ArrayList<>();
        for (int i = 0; i < stage.size(); i++) {
            Star star = stage.get(i);
            List<Sparks.Spark> burst = Sparks.of(star.shape(), star, FACING, random.nextLong(), 2 * MAX_SPARKS / stars);
            int wait = Effects.wait(star);
            if (Effects.has(star, Modifier.DOUBLE_BURST)) {
                List<Sparks.Spark> second = Sparks.of(star.shape(), star, FACING, random.nextLong());
                boolean breaks = second.getFirst().split() > 0;
                for (int k = 0; k < second.size(); k += breaks ? 1 : (int) (1 / Effects.SECOND_SHARE)) {
                    all.add(late(second.get(k).intoFewer(breaks ? Effects.SECOND_SHARE : 1), Effects.SECOND_SIZE, wait + Effects.SECOND));
                }
            }
            if (wait > 0) burst = burst.stream().map(spark -> late(spark, 1, wait)).toList();
            if (Shapes.isWord(star.shape())) {
                // Whole, or it could not be read; several words are rows, wherever the stage is.
                double y = lifts[first + i] == 0 ? height : lifts[first + i];
                for (Sparks.Spark spark : burst) sparks.add(new Flying(spark, 0, y, 0, false));
            } else {
                all.addAll(burst);
            }
        }
        int step = Math.max(1, (int) Math.ceil(all.size() / (double) stage.size() * stars / MAX_SPARKS));
        for (Sparks.Spark spark : all) {
            // At random: every fourth spark could be the same color all over.
            if (random.nextInt(step) == 0) sparks.add(new Flying(spark, 0, height, 0, false));
        }
    }

    private static Sparks.Spark late(Sparks.Spark s, double size, int wait) {
        return new Sparks.Spark(s.vx() * size, s.vy() * size, s.vz() * size, s.gravity(), s.lifetime(), s.color(), s.fade(), s.trail(), s.twinkle(),
            s.split(), s.delay() + wait, s.spinning(), s.swim(), s.style().scaled(size, 1));
    }

    private void step(Flying f, List<Flying> next) {
        if (f.delay > 0) {
            f.delay--;
            next.add(f);
            return;
        }
        if (f.spinning) {
            double vx = f.vx;
            f.vx = Sparks.Spark.turnX(vx, f.vz);
            f.vz = Sparks.Spark.turnZ(vx, f.vz);
        }
        if (f.swim != 0) {
            double[] v = Sparks.Spark.steer(f.swim++, f.vx, f.vy, f.vz);
            f.vx = v[0];
            f.vy = v[1];
            f.vz = v[2];
        }
        f.oldX = f.x;
        f.oldY = f.y;
        f.oldZ = f.z;
        if (f.age++ >= f.lifetime) return;
        if (f.flight != null) {
            f.flight.step(f.vx, f.vy, f.vz);
            f.vx = f.flight.vx;
            f.vy = f.flight.vy;
            f.vz = f.flight.vz;
            f.x += f.flight.dx;
            f.y += f.flight.dy;
            f.z += f.flight.dz;
        }
        f.vy -= 0.04 * f.gravity;
        f.x += f.vx;
        f.y += f.vy;
        f.z += f.vz;
        f.vx *= Sparks.DRAG;
        f.vy *= Sparks.DRAG;
        f.vz *= Sparks.DRAG;
        if (f.age > f.lifetime / 2) f.color = towards(f.color, f.spark.fade());
        int shifted = f.spark.colorAt(f.age);
        if (shifted >= 0) f.color = shifted;
        int pieces = f.spark.pieces(f.age);
        if (pieces > 0) {
            for (int i = 0; i < pieces; i++) {
                Sparks.Spark piece = Sparks.piece(f.spark, random, ClientSettings.DEFAULT);
                next.add(new Flying(piece, f.x, f.y, f.z, false));
            }
            return;
        }
        next.add(f);
        if (f.spark.sheds(f.age) && next.size() < MAX_LEFT_BEHIND) {
            Flying left = new Flying(f.spark.shed(48 + random.nextInt(12)), f.x, f.y, f.z, true);
            left.color = f.color;
            next.add(left);
        }
    }

    private static int towards(int from, int to) {
        int out = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = from >> shift & 255, b = to >> shift & 255;
            out |= (int) Math.round(a + (b - a) * 0.2) << shift;
        }
        return out;
    }

    /** Draws the window's contents, clipped to it. */
    public void paint(TableView.Canvas canvas, int left, int top, int width, int height, double partial) {
        double scale = height / blocksHigh;
        if (blocksWide > 0) scale = Math.min(scale, width / blocksWide);
        paint(canvas, width / 2.0, height * 0.45, scale, left, top, width, height, partial);
    }

    /** Draws the burst around a place in the window, at so many pixels per block, clipped to the window. */
    void paint(TableView.Canvas canvas, double middleX, double middleY, double scale, int left, int top, int width, int height, double partial) {
        double sin = Math.sin(TILT), cos = Math.cos(TILT);
        ClientSettings settings = ClientSettings.current();
        for (Flying f : sparks) {
            if (f.hidden || f.delay > 0 || !f.spark.visible(f.age, !settings.reducedFlashes())) continue;
            double x = f.oldX + (f.x - f.oldX) * partial;
            double y = f.oldY + (f.y - f.oldY) * partial;
            double z = f.oldZ + (f.z - f.oldZ) * partial;
            int px = (int) Math.floor(middleX + x * scale);
            int py = (int) Math.floor(middleY - (y * cos + z * sin) * scale);
            if (px < 0 || py < 0 || px >= width || py >= height) continue;
            double alpha = f.age <= f.lifetime / 2 ? 0.99 : 1 - (f.age - f.lifetime / 2) / (double) f.lifetime;
            canvas.fill(left + px, top + py, 1, 1, (int) (alpha * 255) << 24 | settings.color(f.color));
        }
    }

    /** Draws only this part of the sparks. One that is left out stays so, or it would blink. */
    void thin(double part) {
        for (Flying f : sparks) if (f.rank >= part) f.hidden = true;
    }

    /** Sparks in the air, drawn or not. */
    public int count() {
        return sparks.size();
    }
}
