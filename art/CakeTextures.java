import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.StringJoiner;
import javax.imageio.ImageIO;

/** Placeholder textures and the models of the cakes, the mortar and its shell. Run from the repository root. */
final class CakeTextures {
    /** Name, height in pixels, tubes along one side and three shades of the wrapping. */
    private record Box(String name, int height, int tubes, int light, int color, int dark) {}

    private static final Box[] BOXES = {
        new Box("small_cake", 6, 3, 0xFFE27661, 0xFFB8423B, 0xFF8F302F),
        new Box("medium_cake", 8, 4, 0xFFE8B45A, 0xFFC78530, 0xFF8F5A22),
        new Box("large_cake", 10, 5, 0xFF6FA8DC, 0xFF3F74B0, 0xFF284E7E),
        new Box("grand_cake", 12, 5, 0xFFB07CD8, 0xFF7C48A8, 0xFF533078),
    };
    private static final int CARD = 0xFFC9B48C, CARD_DARK = 0xFF8D7850, HOLE = 0xFF2A2622, GOLD = 0xFFFFD879;
    private static final int METAL = 0xFF6B6F73, METAL_LIGHT = 0xFF90959A, METAL_DARK = 0xFF45484C, COPPER = 0xFFB36C43, COPPER_LIGHT = 0xFFD49A67;

    public static void main(String[] args) throws Exception {
        for (Box box : BOXES) {
            write("block/" + box.name + "_top", top(box));
            write("block/" + box.name + "_side", side(box));
            int h = box.height;
            // A box, and the fuse sticking out of the front.
            String faces = side("north", 2, 16 - h, 14, 16) + "," + side("south", 2, 16 - h, 14, 16) + "," + side("west", 2, 16 - h, 14, 16) + ","
                + side("east", 2, 16 - h, 14, 16) + ",\"up\":{\"uv\":[2,2,14,14],\"texture\":\"#top\"},\"down\":{\"uv\":[2,2,14,14],\"texture\":\"#top\"}";
            model("block/" + box.name, "{\"parent\":\"minecraft:block/block\",\"textures\":{\"particle\":\"skybloom:block/" + box.name + "_side\",\"side\":\"skybloom:block/"
                + box.name + "_side\",\"top\":\"skybloom:block/" + box.name + "_top\",\"fuse\":\"skybloom:block/cake_fuse\"},\"elements\":["
                + "{\"from\":[2,0,2],\"to\":[14," + h + ",14],\"faces\":{" + faces + "}},"
                + "{\"from\":[7," + (h - 3) + ",1],\"to\":[8," + h + ",2],\"faces\":{" + all("fuse") + "}}]}");
            model("item/" + box.name, "{\"parent\":\"skybloom:block/" + box.name + "\"}");
        }
        BufferedImage fuse = filled(0xFFB9B2A4);
        for (int i = 0; i < 16; i++) for (int j = i % 4; j < 16; j += 4) fuse.setRGB(j, i, 0xFF7C7568);
        write("block/cake_fuse", fuse);

        BufferedImage metal = filled(METAL);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++)
            metal.setRGB(x, y, y == 3 || y == 11 ? COPPER : y == 2 || y == 10 ? COPPER_LIGHT : x % 5 == 0 ? METAL_LIGHT : x % 5 == 4 ? METAL_DARK : METAL);
        write("block/mortar", metal);
        BufferedImage shellTop = filled(0xFF7A5A3A);
        for (int i = 3; i < 13; i++) {
            shellTop.setRGB(i, 8, GOLD);
            shellTop.setRGB(8, i, GOLD);
        }
        write("block/mortar_shell", shellTop);
        String tube = "{\"from\":[3,0,3],\"to\":[13,2,13],\"faces\":{" + all("metal") + "}},"
            + "{\"from\":[3,2,3],\"to\":[13,14,5],\"faces\":{" + all("metal") + "}},{\"from\":[3,2,11],\"to\":[13,14,13],\"faces\":{" + all("metal") + "}},"
            + "{\"from\":[3,2,5],\"to\":[5,14,11],\"faces\":{" + all("metal") + "}},{\"from\":[11,2,5],\"to\":[13,14,11],\"faces\":{" + all("metal") + "}}";
        String textures = "{\"parent\":\"minecraft:block/block\",\"textures\":{\"particle\":\"skybloom:block/mortar\",\"metal\":\"skybloom:block/mortar\",\"shell\":\"skybloom:block/mortar_shell\"},\"elements\":[";
        model("block/mortar", textures + tube + "]}");
        model("block/mortar_loaded", textures + tube + ",{\"from\":[5,2,5],\"to\":[11,10,11],\"faces\":{\"up\":{\"uv\":[2,2,14,14],\"texture\":\"#shell\"}}}]}");
        model("item/mortar", "{\"parent\":\"skybloom:block/mortar\"}");

        BufferedImage iron = filled(METAL_DARK);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++)
            iron.setRGB(x, y, y % 8 == 7 ? 0xFF2C2E31 : x % 8 == 1 && y % 8 == 3 ? METAL_LIGHT : x % 8 == 0 ? 0xFF54585C : x % 8 == 7 ? 0xFF3A3D41 : METAL_DARK);
        write("block/large_mortar", iron);
        BufferedImage band = filled(COPPER);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++)
            if (y % 3 == 0) band.setRGB(x, y, COPPER_LIGHT); else if (y % 3 == 2) band.setRGB(x, y, 0xFF8A4F30);
        write("block/large_mortar_band", band);
        // One and a half blocks tall, in pieces no taller than a picture.
        StringJoiner parts = new StringJoiner(",");
        parts.add(part("metal", 0, 0, 0, 16, 3, 16));
        for (int[] y : new int[][] {{3, 12}, {12, 24}}) ring(parts, "metal", 1, 3, y[0], y[1]);
        for (int[] y : new int[][] {{9, 12}, {21, 24}}) ring(parts, "band", 0, 1, y[0], y[1]);
        String large = "{\"parent\":\"minecraft:block/block\",\"textures\":{\"particle\":\"skybloom:block/large_mortar\",\"metal\":\"skybloom:block/large_mortar\",\"band\":\"skybloom:block/large_mortar_band\",\"shell\":\"skybloom:block/mortar_shell\"},"
            + "\"display\":{\"gui\":{\"rotation\":[30,225,0],\"translation\":[0,-2,0],\"scale\":[0.48,0.48,0.48]}},\"elements\":[" + parts;
        model("block/large_mortar", large + "]}");
        model("block/large_mortar_loaded", large + ",{\"from\":[4,3,4],\"to\":[12,19,12],\"faces\":{\"up\":{\"uv\":[1,1,15,15],\"texture\":\"#shell\"}}}]}");
        model("item/large_mortar", "{\"parent\":\"skybloom:block/large_mortar\"}");

        shell("three_inch_shell", 3.7);
        shell("five_inch_shell", 4.9);
        shell("eight_inch_shell", 6.2);
        shell("sixteen_inch_shell", 6.8, 0xFFD96A5A, 0xFFB03A34, 0xFF74242A);
        shell("thirty_two_inch_shell", 7.4, 0xFF6E63B8, 0xFF433A86, 0xFF2A2458);
    }

    /** Four walls around the middle, this far in from the block's edge. */
    private static void ring(StringJoiner parts, String texture, int in, int thick, int bottom, int top) {
        int out = 16 - in;
        parts.add(part(texture, in, bottom, in, out, top, in + thick)).add(part(texture, in, bottom, out - thick, out, top, out));
        parts.add(part(texture, in, bottom, in + thick, in + thick, top, out - thick)).add(part(texture, out - thick, bottom, in + thick, out, top, out - thick));
    }

    /** With its own places in the picture, since what is above the block would fall outside it. */
    private static String part(String texture, int x0, int y0, int z0, int x1, int y1, int z1) {
        StringJoiner faces = new StringJoiner(",");
        for (String face : new String[] {"north", "south", "west", "east", "up", "down"}) {
            boolean flat = face.equals("up") || face.equals("down"), across = face.equals("west") || face.equals("east");
            faces.add("\"" + face + "\":{\"uv\":[" + (across ? z0 : x0) + "," + (flat ? z0 : 0) + "," + (across ? z1 : x1) + "," + (flat ? z1 : y1 - y0) + "],\"texture\":\"#" + texture + "\"}");
        }
        return "{\"from\":[" + x0 + "," + y0 + "," + z0 + "],\"to\":[" + x1 + "," + y1 + "," + z1 + "],\"faces\":{" + faces + "}}";
    }

    private static void shell(String name, double radius) throws Exception {
        shell(name, radius, 0xFFA9825A, 0xFF7A5A3A, 0xFF5E4329);
    }

    private static void shell(String name, double radius, int light, int color, int dark) throws Exception {
        int middle = Math.max(9, (int) Math.round(15.2 - radius));
        BufferedImage shell = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            double d = Math.hypot(x - 7.5, y - middle);
            if (d < radius) shell.setRGB(x, y, d > radius - 1 ? 0xFF39383A : y == middle || x == 7 ? GOLD : x + y < middle + 4 ? light : x + y > middle + 11 ? dark : color);
        }
        for (int i = 0; i < 4; i++) if ((int) Math.round(middle - radius) >= i) shell.setRGB(8 + i, (int) Math.round(middle - radius) - i, i == 3 ? GOLD : 0xFFB9B2A4);
        write("item/" + name, shell);
        model("item/" + name, "{\"parent\":\"minecraft:item/generated\",\"textures\":{\"layer0\":\"skybloom:item/" + name + "\"}}");
    }

    private static BufferedImage top(Box box) {
        BufferedImage image = filled(CARD);
        for (int i = 2; i < 14; i++) for (int edge : new int[] {2, 13}) {
            image.setRGB(i, edge, box.dark);
            image.setRGB(edge, i, box.dark);
        }
        int wide = box.tubes == 3 ? 2 : box.tubes == 4 ? 1 : 1, step = box.tubes == 3 ? 3 : 2, start = box.tubes == 3 ? 4 : box.tubes == 4 ? 4 : 3;
        for (int a = 0; a < box.tubes; a++) for (int b = 0; b < box.tubes; b++)
            for (int x = 0; x < wide; x++) for (int y = 0; y < wide; y++) image.setRGB(start + a * step + x, start + b * step + y, HOLE);
        return image;
    }

    private static BufferedImage side(Box box) {
        BufferedImage image = filled(box.color);
        int top = 16 - box.height;
        for (int x = 0; x < 16; x++) {
            image.setRGB(x, top, CARD);
            image.setRGB(x, top + 1, box.light);
            image.setRGB(x, 15, box.dark);
        }
        // A small burst on the wrapping.
        int middle = top + box.height / 2;
        for (int d = -1; d <= 1; d++) {
            image.setRGB(8 + d, middle, GOLD);
            image.setRGB(8, middle + d, GOLD);
        }
        for (int[] at : new int[][] {{4, 0}, {12, 0}, {5, 1}, {11, -1}}) image.setRGB(at[0], middle + at[1], box.light);
        return image;
    }

    private static String side(String face, int x0, int y0, int x1, int y1) {
        return "\"" + face + "\":{\"uv\":[" + x0 + "," + y0 + "," + x1 + "," + y1 + "],\"texture\":\"#side\"}";
    }

    /** All six faces, with the part of the picture the game picks by position. */
    private static String all(String texture) {
        StringJoiner faces = new StringJoiner(",");
        for (String face : new String[] {"north", "south", "west", "east", "up", "down"}) faces.add("\"" + face + "\":{\"texture\":\"#" + texture + "\"}");
        return faces.toString();
    }

    private static BufferedImage filled(int color) {
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) image.setRGB(x, y, color);
        return image;
    }

    private static void write(String name, BufferedImage image) throws Exception {
        Path file = Path.of("build/art/textures", name + ".png");
        Files.createDirectories(file.getParent());
        ImageIO.write(image, "png", file.toFile());
    }

    private static void model(String name, String json) throws Exception {
        Path output = Path.of("build/art/models", name + ".json");
        Files.createDirectories(output.getParent());
        Files.writeString(output, json + "\n");
    }
}
