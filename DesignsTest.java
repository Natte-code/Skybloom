import dev.skybloom.*;

import java.util.*;

/** Names other mods write must mean what the item components mean. */
class DesignsTest {
    public static void main(String[] args) {
        for (int id = 0; id < Shapes.COUNT; id++) assert Designs.shape(Shapes.key(id)) == id && Designs.star(Shapes.key(id), "red").shape() == id;
        for (var own : Patterns.OWN) assert Designs.shape(own.key()) == own.id();
        for (int dye = 0; dye < Dyes.COUNT; dye++) assert Designs.star("peony", Dyes.name(dye)).colors().equals(List.of(dye));
        Star star = Designs.star("letters", List.of("red", "light_blue"), List.of("white"), "gradient", List.of("twinkle", "trail"), "HI");
        assert star.equals(new Star(Shapes.LETTERS, List.of(14, 3), List.of(0), Distribution.GRADIENT, Set.of(Modifier.TRAIL, Modifier.TWINKLE), "HI"));
        assert Star.decode(java.nio.ByteBuffer.wrap(encoded(star))).equals(star);
        List<Runnable> wrong = List.of(() -> Designs.star("Heart", "red"), () -> Designs.star("heart"), () -> Designs.star("heart", "crimson"),
            () -> Designs.star("letters", "red"), () -> Designs.star("heart", "red", "red", "red", "red", "red"),
            () -> Designs.star("heart", List.of("red"), List.of(), "MIXED", List.of(), ""),
            () -> Designs.star("heart", List.of("red"), List.of(), "mixed", List.of("sparkle"), ""),
            () -> Designs.star("heart", List.of("red"), List.of(), "mixed", List.of(), "HI"));
        for (int i = 0; i < wrong.size(); i++) {
            try {
                wrong.get(i).run();
            } catch (IllegalArgumentException expected) {
                continue;
            }
            throw new AssertionError("accepted number " + i);
        }
    }

    private static byte[] encoded(Star star) {
        var out = java.nio.ByteBuffer.allocate(star.encodedSize());
        star.encode(out);
        return out.array();
    }
}
