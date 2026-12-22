import dev.skybloom.*;
import java.util.*;

class ProgressionTest {
    public static void main(String[] args) {
        var all = Patterns.ALL.stream().map(Patterns.Pattern::key).toList();
        assert PatternJournal.read(List.of("unknown")).discovered().isEmpty();
        assert PatternJournal.read(all.subList(0, 4)).rank().equals("apprentice");
        assert PatternJournal.read(all.subList(0, 8)).rank().equals("artisan");
        // The first 24 were once all there were, and made one a master.
        assert PatternJournal.read(all.subList(0, 23)).rank().equals("artisan");
        assert PatternJournal.read(all.subList(0, 24)).rank().equals("master");
        assert PatternJournal.read(all.subList(0, 31)).rank().equals("master");
        assert PatternJournal.read(all).rank().equals("grand_master");
        assert PatternJournal.treasure("minecraft:chests/stronghold_library") == Shapes.DRAGON;
        assert PatternJournal.treasure("minecraft:chests/nether_bridge") == Shapes.VOLCANO;
        assert PatternJournal.treasure("minecraft:chests/desert_pyramid") == Shapes.MOON;
        assert PatternJournal.treasure("minecraft:chests/end_city_treasure") == Shapes.HELIX;
        assert PatternJournal.treasure("other:chests/end_city_treasure") == -1;
        var grid = new ArrayList<>(List.of(Crafting.Slot.of("skybloom:ring_pattern"),
            Crafting.Slot.of("minecraft:gunpowder"), Crafting.Slot.of("minecraft:red_dye")));
        var plain = Sparks.of(Shapes.RING, Crafting.star(grid).orElseThrow(), null, 123);
        for (var spec : ModifierCatalog.entries().subList(0, 4)) {
            grid.add(Crafting.Slot.of(spec.ingredient()));
            var star = Crafting.star(grid).orElseThrow();
            var event = new LaunchEvent(Shapes.RING, 1, 2, 3, 10, 123, star);
            assert LaunchEvent.decode(event.encode()).equals(event);
            var modified = Sparks.of(Shapes.RING, star, null, 123);
            assert modified.size() == plain.size();
            switch (star.modifiers().iterator().next()) {
                case GOLD_GLITTER -> {
                    assert modified.stream().anyMatch(s -> s.color() == 0xffd24a);
                    grid.add(Crafting.Slot.of("minecraft:diamond"));
                    assert Crafting.star(grid).isEmpty();
                    grid.removeLast();
                }
                case AMETHYST_CHIME -> {
                    var q = new BurstSound.Queue(9);
                    assert q.add(event, 1, 2, 3);
                    assert q.poll(9).isEmpty();
                    var sounds = q.poll(15);
                    assert sounds.stream().anyMatch(s -> s.sound().sound().equals(spec.soundId()));
                }
                case HONEYCOMB_PERSISTENCE -> { assert modified.getFirst().lifetime() > plain.getFirst().lifetime(); }
                case PHANTOM_SLOW_FALL -> { assert modified.getFirst().gravity() < plain.getFirst().gravity(); }
                default -> throw new AssertionError(spec);
            }
            grid.removeLast();
        }
        for (String id : List.of("amethyst_shard","phantom_membrane","gold_nugget"))
            grid.add(Crafting.Slot.of("minecraft:" + id));
        assert Crafting.star(grid).orElseThrow().modifiers().size() == 3;
        System.out.println("ProgressionTest passed");
    }
}
