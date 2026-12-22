package dev.skybloom;

import com.mojang.serialization.Codec;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * One world's {@link ShowLibrary} as saved data: {@code {version, points, shows, playing}}. An entry
 * that cannot be read is reported and skipped, and written back as it was, so that nothing is lost by
 * opening a world with an older version. A show with unreadable events is too, until it is changed.
 */
public final class ShowSave {
    public static final int VERSION = 1;

    private record Point(String name, ShowPlace place) {}

    private static final Codec<Point> POINT = RecordCodecBuilder.create(i -> i.group(
        Codec.STRING.fieldOf("name").forGetter(Point::name), ShowCodecs.PLACE.fieldOf("place").forGetter(Point::place)).apply(i, Point::new));

    private record Playing(String name, ShowPlace place, int position, boolean paused, boolean loop) {}

    private static final Codec<Playing> PLAYING = RecordCodecBuilder.create(i -> i.group(
        Codec.STRING.fieldOf("name").forGetter(Playing::name), ShowCodecs.PLACE.fieldOf("place").forGetter(Playing::place),
        Codec.INT.fieldOf("position").forGetter(Playing::position), Codec.BOOL.optionalFieldOf("paused", false).forGetter(Playing::paused),
        Codec.BOOL.optionalFieldOf("loop", false).forGetter(Playing::loop)).apply(i, Playing::new));

    private static final Codec<VillageParty.Bell> BELL = RecordCodecBuilder.create(i -> i.group(
        Codec.STRING.fieldOf("dimension").forGetter(VillageParty.Bell::dimension), Codec.INT.fieldOf("x").forGetter(VillageParty.Bell::x),
        Codec.INT.fieldOf("y").forGetter(VillageParty.Bell::y), Codec.INT.fieldOf("z").forGetter(VillageParty.Bell::z),
        Codec.LONG.fieldOf("day").forGetter(VillageParty.Bell::day)).apply(i, VillageParty.Bell::new));

    private static final ShowLibrary.Stage NOBODY = new ShowLibrary.Stage() {
        @Override public long tick() {
            return 0;
        }

        @Override public long time(String dimension) {
            return 0;
        }

        @Override public void burst(String dimension, LaunchEvent event) {}

        @Override public void launch(String dimension, ShowPlan.Launch launch, double[] at, double[] velocity) {}

        @Override public void shell(String dimension, ShellEvent event) {}

        @Override public void send(java.util.UUID player, ShowMessage message) {}
    };

    private final ShowLibrary library;
    private final Consumer<String> log;
    /** A whole file from a newer version, or null. */
    private Dynamic<?> newer;
    private final List<Dynamic<?>> brokenPoints = new ArrayList<>(), brokenShows = new ArrayList<>();
    private final ShowOriginals<Dynamic<?>> originals = new ShowOriginals<>();

    public ShowSave(ShowLibrary library, Consumer<String> log) {
        this.library = library;
        this.log = log;
    }

    public ShowLibrary library() {
        return library;
    }

    public void read(Dynamic<?> data) {
        int version = data.get("version").asInt(0);
        if (version != VERSION) {
            log.accept("Skybloom shows of version " + version + " cannot be read; they are kept as they are until something new is saved");
            newer = data;
            return;
        }
        each(data, "points", brokenPoints, one -> {
            Point point = one.read(POINT).getOrThrow(IllegalArgumentException::new);
            library.setPoint(point.name(), point.place());
        });
        each(data, "shows", brokenShows, one -> {
            String name = one.get("name").asString("");
            ShowPlace home = one.get("home").read(ShowCodecs.PLACE).getOrThrow(IllegalArgumentException::new);
            List<String> problems = new ArrayList<>();
            ShowPlan plan = ShowCodecs.read(one, problems::add);
            library.put(name, plan, home, false, NOBODY);
            problems.forEach(problem -> log.accept("Skybloom show " + name + ", " + problem));
            if (!problems.isEmpty()) originals.keep(name, one, plan);
        });
        each(data, "playing", new ArrayList<>(), one -> {
            Playing p = one.read(PLAYING).getOrThrow(IllegalArgumentException::new);
            library.restore(p.name(), new ShowPlayer(p.place(), p.position(), p.paused(), p.loop()));
        });
        each(data, "parties", new ArrayList<>(), one -> library.restore(one.read(BELL).getOrThrow(IllegalArgumentException::new)));
        library.saved();
    }

    private void each(Dynamic<?> data, String key, List<Dynamic<?>> broken, Consumer<Dynamic<?>> read) {
        data.get(key).asStream().forEach(one -> {
            try {
                read.accept(one);
            } catch (IllegalArgumentException e) {
                log.accept("Skipped one of the Skybloom " + key + " in this world: " + e.getMessage());
                broken.add(one);
            }
        });
    }

    public <T> T write(DynamicOps<T> ops) {
        library.saved();
        Dynamic<T> empty = new Dynamic<>(ops, ops.emptyMap());
        if (newer != null && library.shows().isEmpty() && library.points().isEmpty()) return newer.convert(ops).getValue();
        Stream<T> points = library.points().entrySet().stream().map(e -> POINT.encodeStart(ops, new Point(e.getKey(), e.getValue())).getOrThrow());
        Stream<T> shows = library.shows().entrySet().stream().map(e -> show(ops, e.getKey(), e.getValue()));
        Stream<T> playing = library.playing().entrySet().stream().map(e -> PLAYING.encodeStart(ops, new Playing(e.getKey(), e.getValue().place(),
            e.getValue().position(), e.getValue().paused(), e.getValue().loop())).getOrThrow());
        return empty.set("version", empty.createInt(VERSION))
            .set("points", list(ops, points, brokenPoints)).set("shows", list(ops, shows, brokenShows)).set("playing", list(ops, playing, List.of()))
            .set("parties", list(ops, library.bells().stream().map(bell -> BELL.encodeStart(ops, bell).getOrThrow()), List.of())).getValue();
    }

    private <T> T show(DynamicOps<T> ops, String name, ShowLibrary.Entry show) {
        ShowPlan plan = show.draft().plan();
        Dynamic<?> original = originals.of(name, plan);
        if (original != null) return original.convert(ops).getValue();
        Dynamic<T> data = ShowCodecs.write(ops, plan);
        return data.set("name", data.createString(name))
            .set("home", new Dynamic<>(ops, ShowCodecs.PLACE.encodeStart(ops, show.home()).getOrThrow())).getValue();
    }

    private static <T> Dynamic<T> list(DynamicOps<T> ops, Stream<T> entries, List<Dynamic<?>> broken) {
        return new Dynamic<>(ops, ops.createList(Stream.concat(entries, broken.stream().map(one -> one.convert(ops).getValue()))));
    }
}
