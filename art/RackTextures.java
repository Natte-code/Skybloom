import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.StringJoiner;
import javax.imageio.ImageIO;

/** Placeholder textures and models of the Launch Rack. Run from the repository root. */
final class RackTextures {
    private static final int WOOD = 0xFF7A5230, WOOD_LIGHT = 0xFF936742, WOOD_DARK = 0xFF56371F;
    private static final int COPPER = 0xFFB36C43, COPPER_LIGHT = 0xFFD49A67, REDSTONE = 0xFFC2201B, REDSTONE_LIGHT = 0xFFFF5A4A;
    private static final int PAPER = 0xFFD9CDB4, PAPER_DARK = 0xFFB3A587, STRIPE = 0xFF9C3B33, HOLE = 0xFF241F1C;
    private static final int BASE = 4, TOP = 11;

    public static void main(String[] args) throws Exception {
        // Only the lowest four rows are on the sides of the base.
        BufferedImage wood = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            boolean seam = y % 4 == 3, joint = x == (y / 4 % 2 == 0 ? 5 : 11);
            wood.setRGB(x, y, seam || joint ? WOOD_DARK : y % 4 == 0 || (x * 7 + y * 3) % 11 == 0 ? WOOD_LIGHT : WOOD);
        }
        write("launch_rack_base", wood);
        // An arrow that shows where the rack aims.
        BufferedImage front = copy(wood);
        for (int i = 0; i < 3; i++) for (int x = 7 - i; x <= 8 + i; x++) front.setRGB(x, 12 + i, i == 0 ? COPPER_LIGHT : COPPER);
        write("launch_rack_front", front);
        // The contact that gives the pulse.
        BufferedImage output = copy(wood);
        for (int y = 12; y < 16; y++) for (int x = 5; x < 11; x++)
            output.setRGB(x, y, x == 5 || x == 10 ? COPPER : y == 13 && (x == 7 || x == 8) ? REDSTONE_LIGHT : y == 12 || y == 15 ? COPPER_LIGHT : REDSTONE);
        write("launch_rack_output", output);
        // Left: the side of a tube. Right: its opening.
        BufferedImage tube = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) tube.setRGB(x, y, x % 4 == 3 ? PAPER_DARK : y == 1 || y == 5 ? STRIPE : PAPER);
        for (int y = 0; y < 4; y++) for (int x = 8; x < 12; x++) tube.setRGB(x, y, x == 8 || x == 11 || y == 0 || y == 3 ? PAPER_DARK : HOLE);
        write("launch_rack_tube", tube);
        BufferedImage rocket = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) rocket.setRGB(x, y, y % 4 == 0 ? REDSTONE_LIGHT : x % 2 == 0 ? REDSTONE : 0xFF9A1713);
        write("launch_rack_rocket", rocket);

        StringJoiner parts = new StringJoiner(","), rockets = new StringJoiner(",");
        parts.add(box(0, 0, 0, 16, BASE, 16, "\"north\":" + face(0, 12, 16, 16, "front") + ",\"east\":" + face(0, 12, 16, 16, "output")
            + ",\"south\":" + face(0, 12, 16, 16, "base") + ",\"west\":" + face(0, 12, 16, 16, "base")
            + ",\"up\":" + face(0, 0, 16, 16, "base") + ",\"down\":" + face(0, 0, 16, 16, "base")));
        for (int x = 1; x < 16; x += 5) for (int z = 1; z < 16; z += 5) {
            parts.add(box(x, BASE, z, x + 4, TOP, z + 4, sides(4, TOP - BASE, "tube") + ",\"up\":" + face(8, 0, 12, 4, "tube")));
            rockets.add(box(x + 1, TOP - 1, z + 1, x + 3, TOP + 3, z + 3, sides(2, 4, "rocket") + ",\"up\":" + face(0, 0, 2, 2, "rocket")));
        }
        String start = "{\"parent\":\"minecraft:block/block\",\"textures\":{\"particle\":\"skybloom:block/launch_rack_base\"";
        for (String name : new String[] {"base", "front", "output", "tube"}) start += texture(name);
        model("block/launch_rack", start + "},\"elements\":[" + parts + "]}");
        model("block/launch_rack_loaded", start + texture("rocket") + "},\"elements\":[" + parts + "," + rockets + "]}");
        model("item/launch_rack", "{\"parent\":\"skybloom:block/launch_rack\"}");
    }

    private static String texture(String name) {
        return ",\"" + name + "\":\"skybloom:block/launch_rack_" + name + "\"";
    }

    private static String box(int x0, int y0, int z0, int x1, int y1, int z1, String faces) {
        return "{\"from\":[" + x0 + "," + y0 + "," + z0 + "],\"to\":[" + x1 + "," + y1 + "," + z1 + "],\"faces\":{" + faces + "}}";
    }

    private static String sides(int width, int height, String texture) {
        StringJoiner faces = new StringJoiner(",");
        for (String side : new String[] {"north", "south", "west", "east"}) faces.add("\"" + side + "\":" + face(0, 0, width, height, texture));
        return faces.toString();
    }

    private static String face(int x0, int y0, int x1, int y1, String texture) {
        return "{\"uv\":[" + x0 + "," + y0 + "," + x1 + "," + y1 + "],\"texture\":\"#" + texture + "\"}";
    }

    private static BufferedImage copy(BufferedImage from) {
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) image.setRGB(x, y, from.getRGB(x, y));
        return image;
    }

    private static void write(String name, BufferedImage image) throws Exception {
        Path output = Path.of("build/art/textures/block", name + ".png");
        Files.createDirectories(output.getParent());
        ImageIO.write(image, "png", output.toFile());
    }

    private static void model(String name, String json) throws Exception {
        Path output = Path.of("build/art/models", name + ".json");
        Files.createDirectories(output.getParent());
        Files.writeString(output, json + "\n");
    }
}
