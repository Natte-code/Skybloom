package dev.skybloom;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Shows as readable data, the same in worlds, exported files and data packs:
 * {@code {"version":1,"events":[{"tick":20,"at":[0,25,30],"star":{...}},{"tick":60,"at":[0,0,30],"rocket":{...},"velocity":[0,1,0]}]}}.
 * A rocket with {@code "shell":"eight_inch"} is a mortar shell, which can have a {@code "lean"} in degrees.
 * Whatever cannot be read is reported and left out, so that one bad event never costs the rest.
 */
public final class ShowCodecs {
    /** Far more than the largest show needs, and little enough to read at once. */
    static final long MAX_FILE_BYTES = 8_000_000;

    private static final Codec<List<Double>> TRIPLE = Codec.DOUBLE.listOf(3, 3);

    private record Parts(int tick, List<Double> at, Optional<Star> star, Optional<Rocket> rocket, Optional<List<Double>> velocity,
                         Optional<String> shell, int lean) {}

    static final Codec<ShowPlan.Event> EVENT = RecordCodecBuilder.<Parts>create(i -> i.group(
        Codec.INT.fieldOf("tick").forGetter(Parts::tick),
        TRIPLE.fieldOf("at").forGetter(Parts::at),
        DesignCodecs.STAR.optionalFieldOf("star").forGetter(Parts::star),
        DesignCodecs.ROCKET.optionalFieldOf("rocket").forGetter(Parts::rocket),
        TRIPLE.optionalFieldOf("velocity").forGetter(Parts::velocity),
        Codec.STRING.optionalFieldOf("shell").forGetter(Parts::shell),
        Codec.INT.optionalFieldOf("lean", 0).forGetter(Parts::lean)
    ).apply(i, Parts::new)).flatXmap(ShowCodecs::event, event -> DataResult.success(parts(event)));

    static final Codec<ShowPlace> PLACE = checked(RecordCodecBuilder.<Object[]>create(i -> i.group(
        Codec.STRING.fieldOf("dimension").forGetter(p -> (String) p[0]),
        TRIPLE.fieldOf("at").forGetter(ShowCodecs::triple),
        Codec.DOUBLE.optionalFieldOf("yaw", 0.0).forGetter(p -> (Double) p[2])
    ).apply(i, (dimension, at, yaw) -> new Object[] {dimension, at, yaw})),
        p -> new ShowPlace((String) p[0], triple(p).get(0), triple(p).get(1), triple(p).get(2), (Double) p[2]),
        p -> new Object[] {p.dimension(), List.of(p.x(), p.y(), p.z()), p.yaw()});

    private ShowCodecs() {}

    @SuppressWarnings("unchecked")
    private static List<Double> triple(Object[] place) {
        return (List<Double>) place[1];
    }

    private static <A, B> Codec<B> checked(Codec<A> codec, Function<A, B> read, Function<B, A> write) {
        return codec.flatXmap(a -> attempt(() -> read.apply(a)), b -> DataResult.success(write.apply(b)));
    }

    private static <T> DataResult<T> attempt(java.util.function.Supplier<T> make) {
        try {
            return DataResult.success(make.get());
        } catch (IllegalArgumentException e) {
            return DataResult.error(e::getMessage);
        }
    }

    private static DataResult<ShowPlan.Event> event(Parts p) {
        if (p.star().isPresent() == p.rocket().isPresent()) return DataResult.error(() -> "an event needs either a star or a rocket");
        if (p.shell().isPresent()) {
            if (p.rocket().isEmpty() || p.velocity().isPresent()) return DataResult.error(() -> "a shell needs a rocket and no velocity");
            Optional<Caliber> caliber = Caliber.SHELLS.stream().filter(c -> name(c).equals(p.shell().get())).findFirst();
            if (caliber.isEmpty()) return DataResult.error(() -> "there is no shell " + p.shell().get());
            return attempt(() -> new ShowPlan.Event(p.tick(), p.at().get(0), p.at().get(1), p.at().get(2),
                new ShowPlan.Shell(caliber.get(), p.rocket().get(), p.lean())));
        }
        List<Double> v = p.velocity().orElse(List.of(0.0, 0.0, 0.0));
        return attempt(() -> new ShowPlan.Event(p.tick(), p.at().get(0), p.at().get(1), p.at().get(2), p.star().isPresent()
            ? new ShowPlan.Burst(p.star().get()) : new ShowPlan.Launch(p.rocket().get(), v.get(0), v.get(1), v.get(2))));
    }

    private static Parts parts(ShowPlan.Event e) {
        List<Double> at = List.of(e.right(), e.up(), e.forward());
        if (e.act() instanceof ShowPlan.Shell shell) {
            return new Parts(e.tick(), at, Optional.empty(), Optional.of(shell.rocket()), Optional.empty(), Optional.of(name(shell.caliber())), shell.lean());
        }
        ShowPlan.Launch launch = e.act() instanceof ShowPlan.Launch l ? l : null;
        return new Parts(e.tick(), at, launch == null ? Optional.of(e.face()) : Optional.empty(),
            launch == null ? Optional.empty() : Optional.of(launch.rocket()),
            launch == null || launch.straightUp() ? Optional.empty() : Optional.of(List.of(launch.right(), launch.up(), launch.forward())),
            Optional.empty(), 0);
    }

    private static String name(Caliber caliber) {
        return caliber.name().toLowerCase(java.util.Locale.ROOT);
    }

    /**
     * @param problems hears of every event that is left out
     * @throws IllegalArgumentException if it is no show at all, or made by a newer version
     */
    public static ShowPlan read(Dynamic<?> data, Consumer<String> problems) {
        int version = data.get("version").asInt(0);
        if (version != ShowPlan.VERSION) throw new IllegalArgumentException("shows of version " + version + " cannot be read, only " + ShowPlan.VERSION);
        List<? extends Dynamic<?>> all = data.get("events").asStreamOpt().result().map(stream -> stream.<Dynamic<?>>map(e -> e).toList())
            .orElseThrow(() -> new IllegalArgumentException("it has no list of events"));
        List<ShowPlan.Event> events = new ArrayList<>();
        int number = 0, bytes = 0;
        for (Dynamic<?> one : all) {
            number++;
            int at = number;
            // Whole or not at all: an event without its unknown modifier would be another one than its author made.
            DataResult<ShowPlan.Event> read = one.read(EVENT);
            read.error().ifPresent(problem -> problems.accept("event " + at + ": " + problem.message()));
            Optional<ShowPlan.Event> event = read.result();
            if (event.isEmpty()) continue;
            bytes += event.get().encodedSize();
            if (events.size() >= ShowPlan.MAX_EVENTS || bytes > ShowPlan.MAX_BYTES) {
                problems.accept("event " + at + " and all after it: the show is too long");
                break;
            }
            events.add(event.get());
        }
        return new ShowPlan(events);
    }

    public static <T> Dynamic<T> write(DynamicOps<T> ops, ShowPlan plan) {
        Dynamic<T> empty = new Dynamic<>(ops, ops.emptyMap());
        return empty.set("version", empty.createInt(ShowPlan.VERSION))
            .set("events", new Dynamic<>(ops, EVENT.listOf().encodeStart(ops, plan.events()).getOrThrow()));
    }

    /** @throws IOException if it is not readable text or no show */
    public static ShowPlan read(Reader reader, Consumer<String> problems) throws IOException {
        try {
            return read(new Dynamic<>(JsonOps.INSTANCE, JsonParser.parseReader(reader)), problems);
        } catch (JsonParseException | IllegalArgumentException | StackOverflowError e) {
            throw new IOException(e instanceof IllegalArgumentException ? e.getMessage() : "it is not valid JSON", e);
        }
    }

    /**
     * Shows from data packs, by the id the game gives their files.
     *
     * @param ids  {@code namespace:skybloom_show/name.json} for every file
     * @param open opens the file of an id
     */
    public static <I> Map<String, ShowPlan> packs(Iterable<I> ids, Opener<I> open, Consumer<String> problems) {
        Map<String, ShowPlan> plans = new java.util.HashMap<>();
        for (I id : ids) {
            String name = id.toString().replaceFirst(":" + FOLDER + "/", ":").replaceFirst("\\.json$", "");
            try (Reader reader = open.open(id)) {
                plans.put(name, read(reader, problem -> problems.accept("Skybloom show " + name + ", " + problem)));
            } catch (IOException e) {
                problems.accept("Skybloom show " + name + " cannot be read: " + e.getMessage());
            }
        }
        return Map.copyOf(plans);
    }

    public static final String FOLDER = "skybloom_show";

    public interface Opener<I> {
        Reader open(I id) throws IOException;
    }

    // Files in the world's folder.

    static boolean exists(Path folder, String name) {
        return Files.exists(ShowNames.file(folder, name), LinkOption.NOFOLLOW_LINKS);
    }

    static ShowPlan load(Path folder, String name, Consumer<String> problems) throws IOException {
        Path file = ShowNames.file(folder, name);
        // Not through a link either: that could be any file on the computer.
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) throw new IOException("there is no file " + file.getFileName() + " in skybloom/shows");
        if (Files.size(file) > MAX_FILE_BYTES) throw new IOException("the file is too large");
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return read(reader, problems);
        }
    }

    static void save(Path folder, String name, ShowPlan plan) throws IOException {
        Path file = ShowNames.file(folder, name), part = folder.resolve(name + ".json.part");
        Files.createDirectories(folder);
        JsonElement json = write(JsonOps.INSTANCE, plan).getValue();
        Files.deleteIfExists(part);
        Files.writeString(part, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(json), StandardCharsets.UTF_8);
        // Whole or not at all, even if the game stops right now.
        Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
    }

    /** Names of the files that can be imported. */
    static List<String> files(Path folder) {
        if (!Files.isDirectory(folder)) return List.of();
        try (var files = Files.list(folder)) {
            return files.map(file -> file.getFileName().toString()).filter(name -> name.endsWith(".json"))
                .map(name -> name.substring(0, name.length() - 5)).filter(ShowNames::isName).sorted().limit(200).toList();
        } catch (IOException e) {
            return List.of();
        }
    }
}
