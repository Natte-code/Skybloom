package dev.skybloom;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Everything under {@code /skybloom} except {@code launch}, once for both loaders: the library that
 * reads commands is the same on both, and {@link Host} answers what is not.
 *
 * @param <S> the game's command source
 */
public final class ShowCommands<S> {
    /** The show {@code /skybloom show} plays, and how far in front of whoever asks. */
    private static final String GALLERY = "skybloom:gallery";
    private static final int PAGE = 10;
    private static final String HAND = "hand", AIMED = "aimed";

    /** What the game calls differently on each loader. */
    public interface Host<S> extends ShowLibrary.Stage {
        /** The game's argument for {@code ~ ~ ~}. */
        ArgumentType<?> position();

        double[] position(CommandContext<S> context, String argument);

        /** The game's argument for {@code namespace:name}. */
        ArgumentType<?> id();

        /** The game's argument for {@code 2s} or {@code 40t}. */
        ArgumentType<Integer> time();

        /** Where the command runs and which way it looks. */
        ShowPlace place(S source);

        /** Degrees it looks down. */
        double pitch(S source);

        /** The {@link Star}, {@link Rocket} or {@link ShowPlan.Shell} whoever runs the command holds, or null. */
        Object held(S source);

        /** The player, if it is one who may use the editor. */
        UUID editor(S source);

        void reply(S source, String text, boolean failed);

        ShowLibrary library();

        /** Where shows are exported to: {@code skybloom/shows} in the world. */
        Path folder();
    }

    private interface Action<S> {
        /** @return the command's result; throws IllegalArgumentException with a sentence for the player */
        int run(CommandContext<S> context) throws CommandSyntaxException, IOException;
    }

    private interface Where<S> {
        ShowPlace of(CommandContext<S> context);
    }

    private interface WhereAction<S> {
        int run(CommandContext<S> context, ShowPlace where) throws CommandSyntaxException, IOException;
    }

    private final Host<S> host;

    private ShowCommands(Host<S> host) {
        this.host = host;
    }

    public static <S> void addTo(LiteralArgumentBuilder<S> root, Host<S> host) {
        ShowCommands<S> commands = new ShowCommands<>(host);
        root.then(commands.point()).then(commands.explode()).then(commands.text()).then(commands.show());
    }

    // Building blocks.

    private LiteralArgumentBuilder<S> literal(String name) {
        return LiteralArgumentBuilder.literal(name);
    }

    private <T> RequiredArgumentBuilder<S, T> argument(String name, ArgumentType<T> type) {
        return RequiredArgumentBuilder.argument(name, type);
    }

    private SuggestionProvider<S> suggest(Supplier<? extends Collection<String>> names) {
        return (context, builder) -> {
            String typed = builder.getRemainingLowerCase();
            // The part after the colon too, as the game does for its own ids.
            for (String name : names.get()) {
                if (name.startsWith(typed) || name.substring(name.indexOf(':') + 1).startsWith(typed)) builder.suggest(name);
            }
            return builder.buildFuture();
        };
    }

    private com.mojang.brigadier.Command<S> run(Action<S> action) {
        return context -> {
            try {
                return action.run(context);
            } catch (IllegalArgumentException | IOException e) {
                host.reply(context.getSource(), "Skybloom: " + e.getMessage(), true);
                return 0;
            }
        };
    }

    private int say(CommandContext<S> context, int result, String text) {
        host.reply(context.getSource(), "Skybloom: " + text, false);
        return result;
    }

    /** The command where it stands, and with a position or {@code at <point>} after it. */
    private <B extends ArgumentBuilder<S, B>> B where(B command, Where<S> otherwise, WhereAction<S> action) {
        return command.executes(run(c -> action.run(c, otherwise.of(c))))
            .then(argument("position", host.position()).executes(run(c -> {
                double[] at = host.position(c, "position");
                return action.run(c, here(c).at(at[0], at[1], at[2]));
            })))
            .then(literal("at").then(argument("point", StringArgumentType.word()).suggests(suggest(() -> library().points().keySet()))
                .executes(run(c -> action.run(c, library().point(StringArgumentType.getString(c, "point")))))));
    }

    private ShowPlace here(CommandContext<S> context) {
        return host.place(context.getSource());
    }

    private ShowLibrary library() {
        return host.library();
    }

    private RequiredArgumentBuilder<S, ?> name(String argument, Supplier<? extends Collection<String>> names) {
        return argument(argument, host.id()).suggests(suggest(names));
    }

    private RequiredArgumentBuilder<S, ?> own() {
        return name("show", () -> library().shows().keySet());
    }

    private RequiredArgumentBuilder<S, ?> playing() {
        return name("show", () -> library().playing().keySet());
    }

    private String show(CommandContext<S> context) {
        return library().key(context.getArgument("show", Object.class).toString());
    }

    private RequiredArgumentBuilder<S, String> newName(String argument) {
        return argument(argument, StringArgumentType.word());
    }

    private static List<String> designs() {
        List<String> names = new ArrayList<>(List.of(HAND));
        for (int id = 0; id < Shapes.COUNT; id++) names.add(Shapes.key(id));
        for (Patterns.Pattern own : Patterns.OWN) names.add(own.key());
        return names;
    }

    /** @return a {@link Star}, a {@link Rocket} or a {@link ShowPlan.Shell} */
    private Object design(CommandContext<S> context) {
        String name = StringArgumentType.getString(context, "design");
        if (name.equals(HAND)) return held(context);
        for (int id = 0; id < Shapes.COUNT; id++) if (Shapes.key(id).equals(name)) return Showcase.star(id);
        for (Patterns.Pattern own : Patterns.OWN) if (own.key().equals(name)) return Showcase.star(own.id());
        throw new IllegalArgumentException("there is no shape called " + name);
    }

    private Object held(CommandContext<S> context) {
        Object held = host.held(context.getSource());
        if (ShowBoard.act(held) == null) throw new IllegalArgumentException("hold a Skybloom star, or a rocket or shell with stars");
        return held;
    }

    // point, explode and text.

    private LiteralArgumentBuilder<S> point() {
        SuggestionProvider<S> known = suggest(() -> library().points().keySet());
        return literal("point")
            .then(literal("set").then(where(newName("name").suggests(known), this::here, (c, where) -> {
                String name = StringArgumentType.getString(c, "name");
                library().setPoint(name, where);
                return say(c, 1, "point " + name + " is at " + text(where));
            })))
            .then(literal("remove").then(argument("name", StringArgumentType.word()).suggests(known).executes(run(c -> {
                String name = StringArgumentType.getString(c, "name");
                library().removePoint(name);
                return say(c, 1, "removed point " + name);
            }))))
            .then(literal("list").executes(run(c -> {
                StringBuilder lines = new StringBuilder(library().points().isEmpty() ? "there are no points" : "points");
                library().points().forEach((name, place) -> lines.append("\n- ").append(name).append(": ").append(text(place)));
                return say(c, library().points().size(), lines.toString());
            })));
    }

    private LiteralArgumentBuilder<S> explode() {
        return literal("explode").then(where(argument("design", StringArgumentType.word()).suggests(suggest(ShowCommands::designs)), this::here, (c, where) -> {
            library().explode(where, design(c), host);
            return say(c, 1, "burst at " + text(where));
        }));
    }

    private LiteralArgumentBuilder<S> text() {
        return literal("text").then(words().executes(run(c -> {
            Star star = SkyText.parse(StringArgumentType.getString(c, "words"));
            ShowPlace here = here(c);
            // As high as launch puts its bursts.
            library().explode(here.at(here.x(), here.y() + 12, here.z()), star, host);
            return say(c, 1, "wrote " + star.text());
        })));
    }

    private RequiredArgumentBuilder<S, String> words() {
        return argument("words", StringArgumentType.greedyString()).suggests((context, builder) -> {
            String typed = builder.getRemaining();
            if (typed.indexOf(' ') >= 0) return builder.buildFuture();
            int comma = typed.lastIndexOf(',') + 1;
            for (int id = 0; id < Dyes.COUNT; id++) {
                if (Dyes.name(id).startsWith(typed.substring(comma))) builder.suggest(typed.substring(0, comma) + Dyes.name(id));
            }
            if (typed.isEmpty()) builder.suggest("#ff8800");
            return builder.buildFuture();
        });
    }

    private static String text(ShowPlace place) {
        return String.format(Locale.ROOT, "%.1f %.1f %.1f in %s", place.x(), place.y(), place.z(), place.dimension());
    }

    // show.

    private LiteralArgumentBuilder<S> show() {
        LiteralArgumentBuilder<S> show = literal("show").executes(run(c -> {
            library().play(GALLERY, here(c), 0);
            return say(c, 1, "enjoy the show");
        }));
        show.then(literal("create").then(where(newName("name"), this::here, (c, where) -> {
            String name = StringArgumentType.getString(c, "name");
            library().put(name, ShowPlan.EMPTY, where.squared(), false, host);
            return say(c, 1, "created " + name + " at " + text(where) + "; add to it with /skybloom show add or show edit");
        })));
        show.then(literal("add").then(own().then(add(argument("time", host.time())))));
        show.then(literal("remove").then(own().then(argument("number", IntegerArgumentType.integer(1, ShowPlan.MAX_EVENTS)).executes(run(c -> {
            String name = show(c);
            ShowPlan.Event gone = library().remove(name, IntegerArgumentType.getInteger(c, "number"), host);
            return say(c, 1, "removed " + ShowLibrary.describe(gone) + " from " + name);
        })))));
        show.then(literal("list").executes(run(this::list)));
        show.then(literal("info").then(name("show", () -> library().names()).executes(run(c -> info(c, 1)))
            .then(argument("page", IntegerArgumentType.integer(1)).executes(run(c -> info(c, IntegerArgumentType.getInteger(c, "page")))))));
        // The world's own shows play where they were made, so that what was placed around a square stays there.
        show.then(literal("play").then(where(name("show", () -> library().names()), this::home, this::play)
            .then(literal("here").executes(run(c -> play(c, here(c)))))));
        show.then(literal("pause").then(playing().executes(run(c -> {
            library().player(show(c)).pause(true);
            return say(c, 1, "paused " + show(c) + " at " + ShowLibrary.seconds(library().player(show(c)).position()));
        }))));
        show.then(literal("resume").then(playing().executes(run(c -> {
            library().player(show(c)).pause(false);
            return say(c, 1, "resumed " + show(c));
        }))));
        show.then(literal("seek").then(playing().then(argument("time", host.time()).executes(run(c -> {
            int tick = c.getArgument("time", Integer.class);
            library().player(show(c)).seek(tick);
            return say(c, 1, show(c) + " goes on from " + ShowLibrary.seconds(library().player(show(c)).position()));
        })))));
        show.then(literal("loop").then(playing().executes(run(c -> loop(c, true)))
            .then(argument("again", BoolArgumentType.bool()).executes(run(c -> loop(c, BoolArgumentType.getBool(c, "again")))))));
        show.then(literal("stop").executes(run(c -> {
            int count = library().stopAll();
            return say(c, count, "stopped " + count + (count == 1 ? " show" : " shows"));
        })).then(playing().executes(run(c -> {
            library().stop(show(c));
            return say(c, 1, "stopped " + show(c));
        }))));
        show.then(literal("delete").then(own().executes(run(c -> {
            library().delete(show(c), host);
            return say(c, 1, "deleted " + show(c));
        }))));
        show.then(literal("copy").then(name("show", () -> library().names()).then(where(newName("name"), this::home, (c, where) -> {
            String name = StringArgumentType.getString(c, "name");
            library().put(name, library().plan(show(c)), where.squared(), false, host);
            return say(c, 1, "copied " + show(c) + " to " + name);
        }))));
        show.then(literal("export").then(own().executes(run(c -> export(c, false))).then(literal("overwrite").executes(run(c -> export(c, true))))));
        show.then(literal("import").then(argument("file", StringArgumentType.word()).suggests(suggest(() -> ShowCodecs.files(host.folder())))
            .executes(run(c -> load(c, false))).then(literal("overwrite").executes(run(c -> load(c, true))))));
        show.then(literal("edit").then(own().executes(run(c -> {
            UUID player = host.editor(c.getSource());
            if (player == null) throw new IllegalArgumentException("the editor is for operators in Creative who have the mod");
            library().edit(show(c), player, host);
            return 1;
        }))));
        return show;
    }

    /** What to add: a design at a place, a held rocket aimed the way the player looks, or words. */
    private <T> RequiredArgumentBuilder<S, T> add(RequiredArgumentBuilder<S, T> time) {
        return time
            .then(literal("text").then(words().executes(run(c ->
                add(c, here(c), new ShowPlan.Burst(SkyText.parse(StringArgumentType.getString(c, "words"))))))))
            .then(where(literal(AIMED), this::here, (c, where) -> {
                if (!(held(c) instanceof Rocket rocket)) throw new IllegalArgumentException("hold a Skybloom rocket");
                double yaw = Math.toRadians(here(c).yaw()), pitch = Math.toRadians(host.pitch(c.getSource()));
                ShowPlace home = library().own(show(c)).home();
                double[] way = home.local(home.x() - Math.sin(yaw) * Math.cos(pitch), home.y() - Math.sin(pitch), home.z() + Math.cos(yaw) * Math.cos(pitch));
                return add(c, where, new ShowPlan.Launch(rocket, way[0], way[1], way[2]));
            }))
            .then(where(argument("design", StringArgumentType.word()).suggests(suggest(ShowCommands::designs)), this::here,
                (c, where) -> add(c, where, ShowBoard.act(design(c)))));
    }

    private int add(CommandContext<S> context, ShowPlace where, ShowPlan.Act act) {
        String name = show(context);
        ShowPlace home = library().own(name).home();
        if (!home.dimension().equals(where.dimension())) throw new IllegalArgumentException(name + " is in " + home.dimension());
        double[] at = home.local(where.x(), where.y(), where.z());
        ShowPlan.Event event = new ShowPlan.Event(context.getArgument("time", Integer.class), at[0], at[1], at[2], act);
        int number = library().add(name, event, host);
        return say(context, number, "added number " + number + " to " + name + ": " + ShowLibrary.describe(event));
    }

    /** Where a show belongs: the world's own have a place, others are played for whoever asks. */
    private ShowPlace home(CommandContext<S> context) {
        ShowLibrary.Entry own = library().shows().get(show(context));
        return own == null ? here(context) : own.home();
    }

    private int play(CommandContext<S> context, ShowPlace where) {
        String name = show(context);
        library().play(name, where, 0);
        return say(context, library().plan(name).length(), "playing " + name + ", " + ShowLibrary.seconds(library().plan(name).length()));
    }

    private int loop(CommandContext<S> context, boolean again) {
        library().player(show(context)).loop(again);
        return say(context, 1, show(context) + (again ? " starts over when it ends" : " ends after this time"));
    }

    private int list(CommandContext<S> context) {
        List<String> names = new ArrayList<>(library().names());
        library().playing().keySet().stream().filter(name -> !names.contains(name)).forEach(names::add);
        StringBuilder lines = new StringBuilder(names.isEmpty() ? "there are no shows" : "shows");
        for (String name : names) {
            ShowPlan plan = library().plan(name);
            lines.append("\n- ").append(name).append(": ").append(plan.events().size()).append(" events, ").append(ShowLibrary.seconds(plan.length())).append(state(name));
        }
        return say(context, names.size(), lines.toString());
    }

    private String state(String name) {
        ShowPlayer player = library().playing().get(name);
        if (player == null) return "";
        return (player.paused() ? ", paused at " : ", playing at ") + ShowLibrary.seconds(player.position()) + (player.loop() ? ", looping" : "");
    }

    private int info(CommandContext<S> context, int page) {
        String name = show(context);
        List<ShowPlan.Event> events = library().plan(name).events();
        int pages = Math.max(1, (events.size() + PAGE - 1) / PAGE), first = (Math.min(page, pages) - 1) * PAGE;
        StringBuilder lines = new StringBuilder(name).append(", ").append(events.size()).append(" events, ")
            .append(ShowLibrary.seconds(library().plan(name).length())).append(state(name));
        ShowLibrary.Entry own = library().shows().get(name);
        if (own != null) lines.append(", at ").append(text(own.home()));
        for (int i = first; i < Math.min(events.size(), first + PAGE); i++) lines.append('\n').append(i + 1).append(". ").append(ShowLibrary.describe(events.get(i)));
        if (pages > 1) lines.append("\npage ").append(Math.min(page, pages)).append(" of ").append(pages).append("; places are right, up and forward");
        return say(context, events.size(), lines.toString());
    }

    private int export(CommandContext<S> context, boolean overwrite) throws IOException {
        String name = show(context);
        ShowPlan plan = library().own(name).draft().plan();
        if (!overwrite && ShowCodecs.exists(host.folder(), name)) {
            throw new IllegalArgumentException("skybloom/shows/" + name + ".json already exists; add overwrite to replace it");
        }
        ShowCodecs.save(host.folder(), name, plan);
        return say(context, 1, "saved skybloom/shows/" + name + ".json in the world's folder");
    }

    private int load(CommandContext<S> context, boolean overwrite) throws IOException {
        String name = StringArgumentType.getString(context, "file");
        ShowLibrary.Entry old = library().shows().get(name);
        if (old != null && !overwrite) throw new IllegalArgumentException("there already is a show called " + name + "; add overwrite to replace it");
        List<String> problems = new ArrayList<>();
        ShowPlan plan = ShowCodecs.load(host.folder(), name, problems::add);
        library().put(name, plan, old == null ? here(context).squared() : old.home(), overwrite, host);
        for (String problem : problems.subList(0, Math.min(5, problems.size()))) host.reply(context.getSource(), "Skybloom: left out " + problem, true);
        return say(context, plan.events().size(), "imported " + name + ": " + plan.events().size() + " events" + (problems.isEmpty() ? "" : ", " + problems.size() + (problems.size() == 1 ? " problem" : " problems")));
    }
}
