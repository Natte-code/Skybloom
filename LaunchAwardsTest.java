import dev.skybloom.*;
import java.time.*;
import java.util.*;

class LaunchAwardsTest {
    public static void main(String[] args) {
        var a = new LaunchAwards();
        var p = new UUID(0, 1);
        var other = new UUID(0, 2);
        var zone = ZoneId.of("Europe/Stockholm");
        var june = Instant.parse("2026-06-06T19:00:00Z");
        var plain = Instant.parse("2026-02-02T09:00:00Z");
        var results = new ArrayList<String>();
        var four = new Star(Shapes.HEART, List.of(1,2,3,4), List.of(), Distribution.MIXED, Set.of());
        var rocket = new Rocket(2, List.of(List.of(four), List.of(Showcase.star(Shapes.WILLOW))));
        a.launch(p, rocket, 0, june, zone, results::add);
        assert results.size() == 5 && results.containsAll(List.of("first_light", "true_colors",
            "going_up", "weeping_willow", "a_reason_to_celebrate"));
        assert LaunchAwards.swedishBonus(Showcase.rocket(Shapes.RING), june, zone);
        assert !LaunchAwards.swedishBonus(Showcase.rocket(Shapes.RING), plain, zone);
        assert !LaunchAwards.swedishBonus(rocket, june, zone);
        assert LaunchAwards.swedishStar().stages().getFirst().getFirst().shape() == Shapes.STAR;
        results.clear();
        for (int i = 1; i < 24; i++) a.launch(p, rocket, i, plain, zone, results::add);
        var fuses = new ArrayList<String>();
        Ignition.listen(lit -> LaunchAwards.ignition(lit, (owner, key) -> {
            assert owner.equals(p);
            fuses.add(key);
        }));
        for (var kind : Ignition.Kind.values()) {
            new Ignition(kind, Ignition.Cause.HAND, p, 1, 24).tell();
            new Ignition(kind, Ignition.Cause.PROJECTILE, p, 1, 24).tell();
            new Ignition(kind, Ignition.Cause.REDSTONE, null, 1, 24).tell();
            new Ignition(kind, Ignition.Cause.REDSTONE, p, kind == Ignition.Kind.CAKE ? Cake.Size.GRAND.shots : 1, 24).tell();
        }
        assert fuses.equals(Collections.nCopies(Ignition.Kind.values().length, "light_the_fuse"));
        assert !results.contains("grand_finale");
        a.launch(other, rocket, 24, plain, zone, results::add);
        assert !results.contains("grand_finale") && !results.contains("a_reason_to_celebrate");
        a.launch(p, rocket, 199, plain, zone, results::add);
        assert Collections.frequency(results, "grand_finale") == 1;
        a.disconnect(p);
        results.clear();
        for (int i = 0; i < 24; i++) a.launch(p, rocket, 200, plain, zone, results::add);
        a.launch(p, rocket, 400, plain, zone, results::add);
        assert !results.contains("grand_finale");
        assert AdvancementResources.ALL.size() == 12;
        System.out.println("LaunchAwardsTest passed");
    }
}
