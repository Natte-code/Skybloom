import dev.skybloom.*;
import java.util.*;

/** When a village celebrates and when it does not, and what it then sees. */
class VillagePartyTest {
    static final String WORLD = "minecraft:overworld";
    static final long DUSK = 12_500, DAY = 24_000;

    static void check(boolean condition, Object what) {
        if (!condition) throw new AssertionError(what);
    }

    static ShowTest.World world() {
        ShowTest.World w = new ShowTest.World();
        ShowResources.SHOWS.forEach((name, plan) -> w.packs.put("skybloom:" + name, plan));
        return w;
    }

    static VillageParty.Reply ring(ShowTest.World w, int x, long time, int level) {
        return w.library.ringBell(WORLD, x, 64, 0, time, level, 75, 100);
    }

    static void expect(VillageParty.Reply reply, VillageParty.Answer answer, int days, String what) {
        check(reply.answer() == answer && reply.days() == days, what + ": " + reply);
    }

    static void rules() {
        ShowTest.World w = world();
        expect(ring(w, 0, DUSK, 0), VillageParty.Answer.SILENT, 0, "nobody who can make fireworks");
        for (long early : new long[] {0, 6000, 11_999, 21_000, 23_999, DAY}) expect(ring(w, 0, early, 3), VillageParty.Answer.TOO_EARLY, 0, "at " + early);
        check(w.library.playing().isEmpty() && w.library.bells().isEmpty(), "nothing yet");
        expect(ring(w, 0, DUSK, 3), VillageParty.Answer.STARTED, 0, "in the evening");
        ShowPlace place = w.library.playing().get("skybloom:village_party_3").place();
        check(place.x() == 0.5 && place.y() == 75 && place.z() == 0.5 && place.yaw() == 90, "over the roofs around the bell: " + place);
        check(w.library.celebrating().size() == 1 && w.library.celebrating().get(0).y() == 64, "they gather at the bell");
        w.library.player("skybloom:village_party_3").pause(true);
        check(w.library.celebrating().isEmpty(), "nobody is kept awake by a paused show");
        w.library.player("skybloom:village_party_3").pause(false);
        check(w.library.celebrating().size() == 1, "and then it goes on");
        expect(ring(w, 20, DUSK + 10, 3), VillageParty.Answer.SILENT, 0, "another bell of the same village, meanwhile");
        // A village far away has a pyrotechnician of the same level.
        expect(ring(w, 500, DUSK, 3), VillageParty.Answer.STARTED, 0, "the same show elsewhere");
        check(w.library.playing().size() == 2 && w.library.celebrating().size() == 2, "side by side: " + w.library.playing().keySet());
        w.library.stop("skybloom:village_party_3");
        check(w.library.celebrating().size() == 1 && w.library.celebrating().get(0).x() == 500, "each ends by itself");
        expect(ring(w, 1000, DUSK, 3), VillageParty.Answer.STARTED, 0, "in the place of the first");
        w.run(2000);
        check(w.library.playing().isEmpty() && w.library.celebrating().isEmpty() && w.library.bells().size() == 3, "over");
        expect(ring(w, 0, DUSK + 2000, 3), VillageParty.Answer.RESTING, 3, "again the same evening");
        expect(ring(w, 48, DUSK + 2 * DAY, 5), VillageParty.Answer.RESTING, 1, "two days later, by another bell");
        expect(ring(w, 0, 3 * DAY, 3), VillageParty.Answer.TOO_EARLY, 0, "in the morning of the third day");
        expect(ring(w, 0, 3 * DAY + 12_000, 5), VillageParty.Answer.STARTED, 0, "in its evening");
        check(w.library.bells().size() == 1, "those rested are forgotten: " + w.library.bells());
        w.library.stopAll();
        check(w.library.celebrating().isEmpty(), "stopped by command");
        expect(ring(w, 0, DUSK, 1), VillageParty.Answer.STARTED, 0, "after the time was turned back");

        // Four villages of one level see everything, at the same time.
        ShowTest.World four = world();
        for (int i = 0; i < 4; i++) expect(ring(four, 5000 * i, DUSK, 5), VillageParty.Answer.STARTED, 0, "village " + i);
        expect(ring(four, 20_000, DUSK, 5), VillageParty.Answer.BUSY, 0, "a fifth");
        four.run(2000);
        int events = ShowResources.SHOWS.get("village_party_5").events().size();
        check(four.bursts.size() + four.launches.size() + four.shells.size() == 4 * events, "all of all four");
        check(!four.library.names().contains("skybloom:village_party_5/2"), "not a show of its own");

        ShowTest.World without = new ShowTest.World();
        expect(ring(without, 0, DUSK, 1), VillageParty.Answer.SILENT, 0, "a data pack took the show away");
        ShowTest.World full = world();
        for (String show : List.of("gallery", "opening_night", "winter_sky", "grand_finale")) full.library.play("skybloom:" + show, ShowTest.HOME, 0);
        expect(ring(full, 0, DUSK, 1), VillageParty.Answer.BUSY, 0, "too much is playing");
        check(full.library.bells().isEmpty(), "and may be tried again");
    }

    /** About a minute, more for every level, and everything from above the bell's own houses. */
    static void shows() {
        int before = 0;
        for (int level = 1; level <= Pyrotechnician.LEVELS; level++) {
            ShowPlan plan = ShowResources.SHOWS.get("village_party_" + level);
            check(plan.length() >= 50 * 20 && plan.length() <= 72 * 20, level + " takes " + plan.length() / 20.0);
            int stars = plan.events().stream().mapToInt(e -> e.act().stars()).sum();
            check(stars > before, level + " is more than the one before: " + stars);
            before = stars;
            for (ShowPlan.Event e : plan.events()) check(Math.abs(e.right()) <= VillageParty.STAGE && Math.abs(e.forward()) <= VillageParty.STAGE && e.up() >= 0, "where the roofs were looked at: " + e);
            var largest = plan.events().stream().filter(e -> e.act() instanceof ShowPlan.Shell).map(e -> ((ShowPlan.Shell) e.act()).caliber()).max(Comparator.comparing(Caliber::inches));
            check(level < 4 ? largest.isEmpty() : largest.get() == (level == 4 ? Caliber.FIVE_INCH : Caliber.SIXTEEN_INCH), level + " ends with " + largest);
        }
    }

    static void victory() {
        Random random = new Random(5);
        for (int level = 1; level <= Pyrotechnician.LEVELS; level++) for (int i = 0; i < 200; i++) {
            Rocket rocket = VillageParty.victory(level, random::nextInt);
            check(rocket.totalStars() == 1 && rocket.flight() <= 2 && VillageParty.stars(level).contains(rocket.stages().get(0).get(0)), rocket);
        }
    }

    public static void main(String[] args) {
        rules();
        shows();
        victory();
        System.out.println("VillagePartyTest passed");
    }
}
