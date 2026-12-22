import dev.skybloom.*;
import java.util.*;

/** The texts about modifiers and the newer color layouts. The table's own are in Generate. */
class EffectResources {
    static final List<String[]> TEXTS = new ArrayList<>(List.of(
        new String[] {"modifier.skybloom.trail.hint", "Sparks leave a trail"},
        new String[] {"modifier.skybloom.twinkle.hint", "Sparks blink as they fade"},
        new String[] {"table.skybloom.pair", "%s: %s"},
        new String[] {"table.skybloom.pairs", "%s, %s"},
        new String[] {"table.skybloom.modifier", "Star modifier: %s"},
        new String[] {"table.skybloom.shapes_only", "Not for letters or drawings"},
        new String[] {"table.skybloom.words_only", "Only for letters and drawings"},
        new String[] {"table.skybloom.not_with", "Not with %s"},
        new String[] {"table.skybloom.not_with.two", "Not with %s or %s"},
        new String[] {"table.skybloom.problem.modifiers_clash", "These modifiers don't mix"},
        new String[] {"table.skybloom.problem.shapes_only", "A modifier can't be on words"},
        new String[] {"table.skybloom.problem.words_only", "A modifier needs letters"},
        new String[] {"distribution.skybloom.split", "Side by Side"},
        new String[] {"distribution.skybloom.split.hint", "The colors stand next to each other"},
        new String[] {"distribution.skybloom.spiral", "Swirl"},
        new String[] {"distribution.skybloom.spiral.hint", "The colors wind around the burst"}));

    static {
        for (var spec : ModifierCatalog.entries()) {
            TEXTS.add(new String[] {"modifier.skybloom." + spec.key(), spec.label()});
            TEXTS.add(new String[] {"modifier.skybloom." + spec.key() + ".hint", spec.effect()});
        }
    }

    static void texts(StringJoiner lang) {
        for (String[] text : TEXTS) lang.add("  " + Generate.quote(text[0]) + ": " + Generate.quote(text[1]));
    }
}
