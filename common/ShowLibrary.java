package dev.skybloom;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Everything one world knows about shows: its own shows, named points, what is playing and who is
 * editing. Commands, editors and the server's tick all go through here. A method that cannot do what
 * it was asked throws {@link IllegalArgumentException} with a sentence for the player, and has then
 * changed nothing. Use it from the server thread.
 */
public final class ShowLibrary {
    public static final int MAX_SHOWS = 64, MAX_POINTS = 128, MAX_PLAYING = 4;
    /**
     * Stars one show may send in {@value #WINDOW_TICKS} ticks. Each has its own, so that a show never
     * loses stars to one that others watch far away. Even {@value #MAX_PLAYING} side by side are fewer
     * than a client's {@link LaunchSchedule} holds and {@link SendLimits} lets through.
     */
    public static final int MAX_STARS = 48, WINDOW_TICKS = 20;
    /** An event held back by that limit for longer than this no longer fits the show and is left out. */
    static final int MAX_WAIT = 10;

    /** What a loader does for shows. */
    public interface Stage {
        /** The server's own tick count, which never stands still. */
        long tick();

        /** The world's clock, or -1 if there is no such world. */
        long time(String dimension);

        void burst(String dimension, LaunchEvent event);

        /** @param velocity in the world, or null for a rocket that climbs by itself */
        void launch(String dimension, ShowPlan.Launch launch, double[] at, double[] velocity);

        /** A shot from a mortar that is not there. */
        void shell(String dimension, ShellEvent event);

        void send(UUID player, ShowMessage message);
    }

    /** One of the world's own shows. */
    public record Entry(ShowDraft draft, ShowPlace home) {}

    private record Waiting(ShowPlace place, ShowPlan.Event event, long since) {}

    /** What one show still has to send, and how much it may. */
    private static final class Lane {
        final Deque<Waiting> waiting = new ArrayDeque<>();
        private final LaunchLimiter limiter = new LaunchLimiter(MAX_STARS, WINDOW_TICKS);
        /** Stars the limiter has let through for an event that needs more. */
        private int credit;

        boolean allows(int stars, long now) {
            while (credit < stars && limiter.tryAcquire(now)) credit++;
            if (credit < stars) return false;
            credit -= stars;
            return true;
        }

        void send(Stage stage, long now) {
            while (!waiting.isEmpty()) {
                Waiting next = waiting.peek();
                if (now - next.since() <= MAX_WAIT) {
                    if (!allows(next.event().act().stars(), now)) return;
                    perform(next.place(), next.event(), stage);
                }
                waiting.remove();
            }
        }
    }

    private final Supplier<Map<String, ShowPlan>> packs;
    private final Map<String, Entry> shows = new TreeMap<>();
    private final Map<String, ShowPlace> points = new TreeMap<>();
    private final Map<String, ShowPlayer> playing = new LinkedHashMap<>();
    /** Whoever has an editor open, and for which show. */
    private final Map<UUID, String> editors = new HashMap<>();
    private final List<VillageParty.Bell> bells = new ArrayList<>();
    /** By show. They stay when it stops, or starting it over would be a way around the limit. */
    private final Map<String, Lane> lanes = new LinkedHashMap<>();
    /** For {@link #explode}. */
    private final Lane single = new Lane();
    private boolean changed;

    /** @param packs shows from data packs, by {@code namespace:name}; asked for every time, since packs reload */
    public ShowLibrary(Supplier<Map<String, ShowPlan>> packs) {
        this.packs = packs;
    }

    // Looking things up.

    public Map<String, Entry> shows() {
        return Collections.unmodifiableMap(shows);
    }

    public Map<String, ShowPlace> points() {
        return Collections.unmodifiableMap(points);
    }

    public Map<String, ShowPlayer> playing() {
        return Collections.unmodifiableMap(playing);
    }

    public List<String> names() {
        List<String> names = new ArrayList<>(shows.keySet());
        packs.get().keySet().stream().sorted().forEach(names::add);
        return names;
    }

    /** The game reads a name without a colon as {@code minecraft:name}. */
    public String key(String typed) {
        String bare = typed.startsWith("minecraft:") ? typed.substring("minecraft:".length()) : typed;
        return shows.containsKey(bare) || !packs.get().containsKey(typed) ? bare : typed;
    }

    /** The show of that name, or null. */
    private ShowPlan find(String name) {
        Entry own = shows.get(name);
        if (own != null) return own.draft().plan();
        ShowPlan pack = packs.get().get(name);
        return pack != null ? pack : packs.get().get(VillageParty.show(name));
    }

    public ShowPlan plan(String name) {
        ShowPlan plan = find(name);
        if (plan == null) throw new IllegalArgumentException("there is no show called " + name);
        return plan;
    }

    /** One that can be changed. */
    public Entry own(String name) {
        Entry own = shows.get(name);
        if (own != null) return own;
        plan(name);
        throw new IllegalArgumentException(name + " belongs to a data pack; make your own with /skybloom show copy " + name + " <name>");
    }

    public ShowPlace point(String name) {
        ShowPlace point = points.get(name);
        if (point == null) throw new IllegalArgumentException("there is no point called " + name);
        return point;
    }

    /** Whether there is something to save since the last {@link #saved}. */
    public boolean changed() {
        return changed;
    }

    public void saved() {
        changed = false;
    }

    // Points and shows.

    public void setPoint(String name, ShowPlace place) {
        requireName(name);
        if (!points.containsKey(name) && points.size() >= MAX_POINTS) throw new IllegalArgumentException("there are already " + MAX_POINTS + " points");
        points.put(name, place);
        changed = true;
    }

    public void removePoint(String name) {
        point(name);
        points.remove(name);
        changed = true;
    }

    /** @param replace whether a show of that name may be replaced */
    public void put(String name, ShowPlan plan, ShowPlace home, boolean replace, Stage stage) {
        requireName(name);
        if (shows.containsKey(name) && !replace) throw new IllegalArgumentException("there already is a show called " + name);
        if (!shows.containsKey(name) && shows.size() >= MAX_SHOWS) throw new IllegalArgumentException("there are already " + MAX_SHOWS + " shows");
        ShowDraft draft = new ShowDraft(plan);
        shows.put(name, new Entry(draft, home));
        changed = true;
        tell(name, new ShowMessage(ShowMessage.Kind.RESET, name, 0, draft.all()), stage);
    }

    public void delete(String name, Stage stage) {
        own(name);
        shows.remove(name);
        if (playing.containsKey(name)) stop(name);
        lanes.remove(name);
        changed = true;
        tell(name, new ShowMessage(ShowMessage.Kind.CLOSE, name), stage);
        editors.values().removeIf(name::equals);
    }

    /** @return the number the new event has in the show */
    public int add(String name, ShowPlan.Event event, Stage stage) {
        ShowDraft draft = own(name).draft();
        ShowDraft.Change change = new ShowDraft.Change(ShowDraft.Kind.ADD, draft.newId(), event);
        if (!change(name, List.of(change), stage)) throw new IllegalArgumentException("the show is full");
        return draft.ids().indexOf(change.id()) + 1;
    }

    /** @param number as counted by {@link ShowDraft#ids}, from one */
    public ShowPlan.Event remove(String name, int number, Stage stage) {
        ShowDraft draft = own(name).draft();
        List<Integer> ids = draft.ids();
        if (number < 1 || number > ids.size()) throw new IllegalArgumentException(name + " has no event " + number);
        ShowPlan.Event event = draft.get(ids.get(number - 1));
        change(name, List.of(new ShowDraft.Change(ShowDraft.Kind.REMOVE, ids.get(number - 1), null)), stage);
        return event;
    }

    /** Makes the changes that are still possible and tells every editor. @return whether all were */
    private boolean change(String name, List<ShowDraft.Change> changes, Stage stage) {
        ShowDraft draft = own(name).draft();
        List<ShowDraft.Change> done = changes.stream().filter(draft::apply).toList();
        if (!done.isEmpty()) {
            changed = true;
            tell(name, new ShowMessage(ShowMessage.Kind.CHANGE, name, 0, done), stage);
        }
        return done.size() == changes.size();
    }

    // Playing.

    /** Starts a show, or starts it over if it already plays. */
    public void play(String name, ShowPlace place, int from) {
        if (plan(name).length() == 0) throw new IllegalArgumentException(name + " is empty");
        if (!playing.containsKey(name) && playing.size() >= MAX_PLAYING) throw new IllegalArgumentException("too many shows are playing");
        ShowPlayer before = playing.get(name);
        playing.put(name, new ShowPlayer(place, from, false, before != null && before.loop()));
        changed = true;
    }

    public ShowPlayer player(String name) {
        ShowPlayer player = playing.get(name);
        if (player == null) throw new IllegalArgumentException(name + " is not playing");
        changed = true;
        return player;
    }

    public void stop(String name) {
        player(name);
        playing.remove(name);
        Lane lane = lanes.get(name);
        if (lane != null) lane.waiting.clear();
    }

    public int stopAll() {
        int count = playing.size();
        playing.clear();
        lanes.values().forEach(lane -> lane.waiting.clear());
        changed |= count > 0;
        return count;
    }

    /** For a saved world: carries on where it was. */
    public void restore(String name, ShowPlayer player) {
        if (playing.size() < MAX_PLAYING) playing.put(name, player);
    }

    /** Once per server tick. */
    public void tick(Stage stage) {
        long now = stage.tick();
        for (Map.Entry<String, ShowPlayer> entry : playing.entrySet()) {
            ShowPlan plan = find(entry.getKey());
            long time = stage.time(entry.getValue().place().dimension());
            if (plan == null || time < 0) continue;
            Lane lane = lanes.computeIfAbsent(entry.getKey(), show -> new Lane());
            for (ShowPlan.Event event : entry.getValue().advance(plan, time)) lane.waiting.add(new Waiting(entry.getValue().place(), event, now));
        }
        changed |= !playing.isEmpty();
        playing.entrySet().removeIf(entry -> find(entry.getKey()) == null || stage.time(entry.getValue().place().dimension()) < 0
            || entry.getValue().done(find(entry.getKey())));
        lanes.values().forEach(lane -> lane.send(stage, now));
    }

    private static void perform(ShowPlace place, ShowPlan.Event event, Stage stage) {
        double[] at = place.world(event.right(), event.up(), event.forward());
        if (event.act() instanceof ShowPlan.Launch launch) {
            stage.launch(place.dimension(), launch, at, launch.straightUp() ? null : place.direction(launch.right(), launch.up(), launch.forward()));
            return;
        }
        if (event.act() instanceof ShowPlan.Shell shell) {
            ShellEvent.salvo(shell.caliber(), shell.rocket(), at[0], at[1], at[2], place.yaw(), shell.lean(), stage.time(place.dimension()))
                .forEach(shot -> stage.shell(place.dimension(), shot));
            return;
        }
        Star star = event.face();
        try {
            stage.burst(place.dimension(), new LaunchEvent(star.shape(), at[0], at[1], at[2], stage.time(place.dimension()) + 1, 0, star));
        } catch (IllegalArgumentException outsideTheWorld) {
            // The rest of the show still goes on.
        }
    }

    /** Sets off a star, or all of a rocket or shell, right there and now. */
    public void explode(ShowPlace place, Object design, Stage stage) {
        if (design instanceof ShowPlan.Shell shell) {
            List<ShellEvent> shots = new ArrayList<>();
            try {
                // Half a block below, so that it has a way to come from.
                for (Star star : shell.all()) shots.add(ShellEvent.fire(shell.caliber(), star, place.x(), place.y() - 0.5, place.z(), 0, 0, 0.5, stage.time(place.dimension()), 1));
            } catch (IllegalArgumentException outsideTheWorld) {
                throw new IllegalArgumentException("nothing of that can burst there");
            }
            if (!single.allows(shots.size(), stage.tick())) throw new IllegalArgumentException("too many bursts, try again in a second");
            shots.forEach(shot -> stage.shell(place.dimension(), shot));
            return;
        }
        Rocket rocket = design instanceof Star star ? Rocket.single(1, List.of(star)) : (Rocket) design;
        long time = stage.time(place.dimension());
        List<LaunchEvent> events = Volley.of(rocket, place.x(), place.y(), place.z(), 0, 0, 0, time + 1);
        if (events.isEmpty()) throw new IllegalArgumentException("nothing of that can burst there");
        if (!single.allows(events.size(), stage.tick())) throw new IllegalArgumentException("too many bursts, try again in a second");
        events.forEach(event -> stage.burst(place.dimension(), event));
    }

    // Villages.

    /** A player rings a village's bell, see {@link VillageParty#ring}. */
    public VillageParty.Reply ringBell(String dimension, int x, int y, int z, long timeOfDay, int level, double roof, double yaw) {
        return VillageParty.ring(this, bells, dimension, x, y, z, timeOfDay, level, roof, yaw);
    }

    /** Bells of the villages that celebrate right now. */
    public List<VillageParty.Bell> celebrating() {
        return playing.isEmpty() ? List.of() : VillageParty.celebrating(this, bells);
    }

    /** Bells of the villages that celebrated lately. */
    public List<VillageParty.Bell> bells() {
        return Collections.unmodifiableList(bells);
    }

    /** For a saved world. */
    public void restore(VillageParty.Bell bell) {
        bells.add(bell);
    }

    // Editors.

    /** Opens the editor for a player who may use it. */
    public void edit(String name, UUID player, Stage stage) {
        Entry own = own(name);
        editors.put(player, name);
        stage.send(player, new ShowMessage(ShowMessage.Kind.OPEN, name, 0, own.draft().all()));
    }

    /** @param allowed whether the player may edit shows at this very moment */
    public void receive(UUID player, boolean allowed, ShowMessage message, Stage stage) {
        String name = message.show();
        // Only what the server itself opened, so that nobody edits a show by guessing its name.
        if (!name.equals(editors.get(player))) return;
        if (!allowed || message.kind() == ShowMessage.Kind.CLOSE) {
            editors.remove(player);
            if (!allowed) stage.send(player, new ShowMessage(ShowMessage.Kind.CLOSE, name));
            return;
        }
        Entry own = shows.get(name);
        switch (message.kind()) {
            case CHANGE -> {
                // Everyone hears of every change in the same order, the sender too, so all end up with the same show.
                if (!change(name, message.changes(), stage)) stage.send(player, new ShowMessage(ShowMessage.Kind.RESET, name, 0, own.draft().all()));
            }
            case PERFORM -> {
                try {
                    play(name, own.home(), message.tick());
                } catch (IllegalArgumentException notNow) {
                    // Empty, or too much is playing: nothing happens.
                }
            }
            case STOP -> {
                if (playing.containsKey(name)) stop(name);
            }
            default -> { }
        }
    }

    public void left(UUID player) {
        editors.remove(player);
    }

    private void tell(String name, ShowMessage message, Stage stage) {
        editors.forEach((player, show) -> {
            if (show.equals(name)) stage.send(player, message);
        });
    }

    private static void requireName(String name) {
        if (!ShowNames.isName(name)) throw new IllegalArgumentException(ShowNames.RULE);
    }

    // Texts for commands.

    public static String seconds(int ticks) {
        return String.format(Locale.ROOT, ticks % 2 == 0 ? "%.1f s" : "%.2f s", ticks / 20.0);
    }

    public static String describe(ShowPlan.Event event) {
        StringBuilder text = new StringBuilder(seconds(event.tick())).append(switch (event.act()) {
            case ShowPlan.Launch launch -> ": rocket, ";
            case ShowPlan.Shell shell -> ": " + shell.caliber().inches() + "-inch shell, ";
            case ShowPlan.Burst burst -> ": ";
        });
        String separator = "";
        for (Star star : event.act().all()) {
            text.append(separator).append(Shapes.key(star.shape()));
            if (Shapes.isWord(star.shape()) && star.shape() != Shapes.DRAWING) text.append(" \"").append(star.text()).append('"');
            separator = " + ";
        }
        return text.append(" at ").append(number(event.right())).append(' ').append(number(event.up())).append(' ').append(number(event.forward())).toString();
    }

    /** Without decimals it does not need. */
    static String number(double value) {
        String text = String.format(Locale.ROOT, "%.2f", value);
        return text.replaceAll("\\.?0+$", "").replaceAll("^-0$", "0");
    }
}
