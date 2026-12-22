import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/**
 * Placeholder clothes for the pyrotechnician, in the layout of vanilla's profession layers: only what
 * the job adds, over the clothes of the village. Run from the repository root.
 */
final class VillagerTextures {
    private static final int CLOTH = 0xFF2B3A67, LIGHT = 0xFF3C4F88, DARK = 0xFF1D2848, STRAP = 0xFF5A3B22, STRAP_LIGHT = 0xFF7A5331,
        GOLD = 0xFFFFD34E, GOLD_DARK = 0xFFC98F1E, RED = 0xFFC2342D, RED_DARK = 0xFF8E211F, PAPER = 0xFFE8DEC4, GLASS = 0xFF8FD3E8, SOOT = 0xFF2A2622;

    /** One letter per pixel, in the order of the colors above; a space is left empty. */
    private static final String KEY = "clbsSgGrRpLo";
    private static final int[] COLORS = {CLOTH, LIGHT, DARK, STRAP, STRAP_LIGHT, GOLD, GOLD_DARK, RED, RED_DARK, PAPER, GLASS, SOOT};

    // The front of the coat, 8 pixels wide: a bib with a star, a belt, and a pocket of rockets.
    private static final String[] APRON = {
        "s      s", "s      s", "S      S", "sllllllb", "lcccGccb", "lccGgGcb", "lcGgggGb", "lccGgGcb", "lcccGccb",
        "sSsSSsSs", "lrcpcrcb", "lRcrcRcb", "lpcRcpcb", "lbbbbbbb", "lccccccb", "lccccccb", "lcccoccb", "bccocccb", " bbbbbb "};

    public static void main(String[] args) throws Exception {
        write("villager", false);
        write("zombie_villager", true);
    }

    private static void write(String who, boolean torn) throws Exception {
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        // Coat: right side at 0, front at 6, left side at 14 and back at 20, all from 44 down.
        draw(image, 6, 44, APRON);
        for (int x = 0; x < 28; x++) if (x < 6 || x > 13) image.setRGB(x, 53, x % 4 == 1 ? STRAP_LIGHT : STRAP);
        for (int y = 44; y < 53; y++) for (int x : new int[] {21, 26}) image.setRGB(x, y, y % 3 == 0 ? STRAP_LIGHT : STRAP);
        for (int x : new int[] {6, 13}) for (int y = 38; y < 44; y++) image.setRGB(x, y, STRAP);
        // A rocket hangs at the right side of the belt.
        draw(image, 2, 52, new String[] {" r ", "rRr", "pRp", "rRr", "pRp", " s ", " S "});
        // Goggles on the forehead, on the hat layer: right side at 32, front at 40, left at 48, back at 56.
        for (int x = 32; x < 64; x++) image.setRGB(x, 10, x % 5 == 0 ? STRAP_LIGHT : STRAP);
        draw(image, 40, 9, new String[] {" GG  GG ", "GLLGGLLG", " GG  GG "});
        // Tears and burns in the clothes of a zombie.
        if (torn) for (int[] hole : new int[][] {{7, 58}, {8, 58}, {8, 59}, {12, 55}, {11, 61}, {12, 61}, {12, 62}, {9, 47}, {21, 49}, {46, 10}, {24, 53}})
            image.setRGB(hole[0], hole[1], (hole[0] + hole[1]) % 3 == 0 ? SOOT : 0);
        Path path = Path.of("build/art/textures/entity", who, "profession/pyrotechnician.png");
        Files.createDirectories(path.getParent());
        ImageIO.write(image, "png", path.toFile());
    }

    private static void draw(BufferedImage image, int left, int top, String[] rows) {
        for (int y = 0; y < rows.length; y++) for (int x = 0; x < rows[y].length(); x++) {
            char c = rows[y].charAt(x);
            if (c != ' ') image.setRGB(left + x, top + y, COLORS[KEY.indexOf(c)]);
        }
    }
}
