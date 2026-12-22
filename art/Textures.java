import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

public final class Textures {
    private static final int SIZE = 16;
    private static final int CLEAR = 0x00000000;
    private static final int OUTLINE = 0xFF39383A;
    private static final int WOOD = 0xFF493326;
    private static final int WOOD_LIGHT = 0xFF624631;
    private static final int WOOD_DARK = 0xFF35261F;
    private static final int COPPER = 0xFFB36C43;
    private static final int COPPER_LIGHT = 0xFFD49A67;
    private static final int COPPER_DARK = 0xFF75452F;

    public static void main(String[] args) throws IOException {
        Path art = Path.of("build/art");
        BufferedImage star = star();
        BufferedImage starOverlay = starOverlay();
        BufferedImage rocket = rocket();
        BufferedImage tableTop = tableTop();
        BufferedImage tableSide = tableSide();
        BufferedImage tableFront = tableFront();
        BufferedImage tableBottom = tableBottom();

        write(art.resolve("textures/item/star.png"), star);
        write(art.resolve("textures/item/star_overlay.png"), starOverlay);
        write(art.resolve("textures/item/rocket.png"), rocket);
        write(art.resolve("textures/block/pyrotechnic_table_top.png"), tableTop);
        write(art.resolve("textures/block/pyrotechnic_table_side.png"), tableSide);
        write(art.resolve("textures/block/pyrotechnic_table_front.png"), tableFront);
        write(art.resolve("textures/block/pyrotechnic_table_bottom.png"), tableBottom);
        writeText(art.resolve("models/item/star.json"),
            "{\"parent\":\"minecraft:item/generated\",\"textures\":{\"layer0\":\"skybloom:item/star\",\"layer1\":\"skybloom:item/star_overlay\"}}\n");
        write(art.resolve("textures/item/blueprint.png"), blueprint());
        writeText(art.resolve("models/item/blueprint.json"),
            "{\"parent\":\"minecraft:item/generated\",\"textures\":{\"layer0\":\"skybloom:item/blueprint\"}}\n");
        // Front on two sides and rack on the other two, like the vanilla crafting table.
        String texture = "\"skybloom:block/pyrotechnic_table_";
        writeText(art.resolve("models/block/pyrotechnic_table.json"),
            "{\"parent\":\"minecraft:block/cube\",\"textures\":{\"particle\":" + texture + "front\",\"down\":" + texture
                + "bottom\",\"up\":" + texture + "top\",\"north\":" + texture + "front\",\"west\":" + texture
                + "front\",\"south\":" + texture + "side\",\"east\":" + texture + "side\"}}\n");
        writeText(art.resolve("models/item/pyrotechnic_table.json"),
            "{\"parent\":\"skybloom:block/pyrotechnic_table\"}\n");
        writeText(art.resolve("models/item/rocket.json"),
            "{\"parent\":\"minecraft:item/generated\",\"textures\":{\"layer0\":\"skybloom:item/rocket\"}}\n");
        write(art.resolve("preview/items-and-table.png"),
            preview(star, starOverlay, rocket, tableTop, tableSide, tableFront, tableBottom));
    }

    private static BufferedImage star() {
        BufferedImage image = transparent();
        double[] shape = {
            7.5, 1.0, 9.0, 5.2, 14.5, 4.0, 10.3, 8.0, 12.3, 14.0,
            7.5, 10.8, 2.7, 14.0, 4.7, 8.0, 0.5, 4.0, 6.0, 5.2
        };
        boolean[][] mask = new boolean[SIZE][SIZE];
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                mask[y][x] = inside(x + 0.5, y + 0.5, shape);
            }
        }
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                if (!mask[y][x]) {
                    continue;
                }
                boolean edge = false;
                for (int dy = -1; dy <= 1 && !edge; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int nx = x + dx;
                        int ny = y + dy;
                        if (nx < 0 || nx >= SIZE || ny < 0 || ny >= SIZE || !mask[ny][nx]) {
                            edge = true;
                            break;
                        }
                    }
                }
                int color;
                if (edge) {
                    color = OUTLINE;
                } else if (y <= 5 && x <= 8 || y < 8 && x < 6) {
                    color = 0xFFF4F4F1;
                } else if (y >= 10 || x >= 10) {
                    color = 0xFF9FA3A5;
                } else {
                    color = 0xFFD0D3D3;
                }
                image.setRGB(x, y, color);
            }
        }
        return image;
    }

    private static BufferedImage starOverlay() {
        BufferedImage image = transparent();
        int dark = 0xFF59402D;
        int copper = 0xFFC17A43;
        int light = 0xFFFFD879;
        line(image, 9, 5, 12, 2, dark);
        pixel(image, 10, 4, copper);
        pixel(image, 11, 3, 0xFFE6A956);
        pixel(image, 12, 2, light);
        pixel(image, 13, 1, dark);
        pixel(image, 13, 2, light);
        pixel(image, 13, 3, dark);
        pixel(image, 12, 3, dark);
        pixel(image, 14, 2, dark);
        return image;
    }

    private static BufferedImage rocket() {
        BufferedImage image = transparent();
        fillRect(image, 7, 1, 2, 1, OUTLINE);
        fillRect(image, 6, 2, 4, 1, OUTLINE);
        fillRect(image, 5, 3, 6, 2, OUTLINE);
        fillRect(image, 5, 5, 6, 7, OUTLINE);
        fillRect(image, 5, 12, 6, 1, OUTLINE);
        fillRect(image, 4, 13, 3, 2, OUTLINE);
        fillRect(image, 9, 13, 3, 2, OUTLINE);

        fillRect(image, 7, 2, 2, 1, 0xFFB94D43);
        fillRect(image, 6, 3, 4, 2, 0xFFD86A58);
        fillRect(image, 6, 5, 4, 6, 0xFFB8423B);
        fillRect(image, 6, 5, 1, 6, 0xFFE27661);
        fillRect(image, 9, 6, 1, 5, 0xFF8F302F);
        fillRect(image, 6, 11, 4, 2, COPPER_DARK);
        fillRect(image, 6, 11, 1, 2, COPPER_LIGHT);
        fillRect(image, 7, 11, 2, 1, COPPER);
        fillRect(image, 5, 13, 2, 1, 0xFFB8423B);
        fillRect(image, 9, 13, 2, 1, 0xFFB8423B);
        pixel(image, 5, 14, 0xFFFFC45B);
        pixel(image, 10, 14, 0xFFFFC45B);
        return image;
    }

    /** A sheet of blue paper with a burst drawn on it. */
    private static BufferedImage blueprint() {
        BufferedImage image = transparent();
        int edge = 0xFF1D3557, paper = 0xFF2F5F9E, light = 0xFF4A7FC1, ink = 0xFFE8F1FA, faint = 0xFF9DBFE3;
        fillRect(image, 1, 2, 14, 12, edge);
        fillRect(image, 2, 3, 12, 10, paper);
        fillRect(image, 2, 3, 12, 1, light);
        fillRect(image, 2, 3, 1, 10, light);
        // The curled corner.
        fillRect(image, 12, 11, 3, 3, CLEAR);
        fillRect(image, 11, 11, 1, 3, edge);
        fillRect(image, 12, 11, 2, 1, faint);
        pixel(image, 12, 12, faint);
        pixel(image, 14, 11, edge);
        pixel(image, 13, 12, edge);
        pixel(image, 12, 13, edge);
        for (int i = 1; i <= 3; i++) {
            int color = i == 2 ? faint : ink;
            pixel(image, 7 - i, 8, color);
            pixel(image, 7 + i, 8, color);
            pixel(image, 7, 8 - i, color);
            pixel(image, 7, 8 + i, color);
        }
        for (int dx = -2; dx <= 2; dx += 4) {
            for (int dy = -2; dy <= 2; dy += 4) pixel(image, 7 + dx, 8 + dy, ink);
        }
        pixel(image, 7, 8, 0xFFFFD879);
        return image;
    }

    private static BufferedImage tableTop() {
        BufferedImage image = woodPlanks(0xFF493326);
        fillRect(image, 1, 1, 3, 1, COPPER_DARK);
        fillRect(image, 1, 2, 1, 2, COPPER);
        pixel(image, 2, 2, COPPER_LIGHT);
        fillRect(image, 12, 1, 3, 1, COPPER_DARK);
        fillRect(image, 14, 2, 1, 2, COPPER);
        pixel(image, 13, 2, COPPER_LIGHT);
        fillRect(image, 1, 13, 3, 1, COPPER_DARK);
        fillRect(image, 1, 12, 1, 2, COPPER);
        pixel(image, 2, 13, COPPER_LIGHT);
        fillRect(image, 12, 13, 3, 1, COPPER_DARK);
        fillRect(image, 14, 12, 1, 2, COPPER);
        pixel(image, 13, 13, COPPER_LIGHT);

        fillRect(image, 4, 3, 8, 10, 0xFF272B2B);
        fillRect(image, 5, 4, 6, 8, 0xFF527A78);
        fillRect(image, 6, 5, 4, 6, 0xFF6D9690);
        fillRect(image, 5, 4, 6, 1, 0xFF8AB1A7);
        fillRect(image, 5, 11, 6, 1, 0xFF315C5B);
        pixel(image, 6, 6, 0xFFE2D6B0);
        fillRect(image, 7, 6, 3, 1, 0xFFDEE1D2);
        fillRect(image, 6, 7, 1, 3, 0xFFDEE1D2);
        fillRect(image, 7, 9, 4, 1, 0xFFDEE1D2);
        fillRect(image, 9, 7, 1, 2, 0xFFC88756);
        fillRect(image, 8, 8, 1, 1, 0xFFE0A26A);
        pixel(image, 10, 10, 0xFFE2D6B0);
        return image;
    }

    private static BufferedImage tableSide() {
        BufferedImage image = woodPlanks(0xFF493326);
        fillRect(image, 1, 3, 14, 11, WOOD_DARK);
        fillRect(image, 2, 4, 12, 9, 0xFF241E1A);
        fillRect(image, 2, 4, 12, 1, WOOD_LIGHT);
        fillRect(image, 2, 12, 12, 1, WOOD_LIGHT);
        fillRect(image, 2, 5, 1, 7, WOOD);
        fillRect(image, 13, 5, 1, 7, WOOD);
        tinyRocket(image, 4, 6);
        tinyRocket(image, 8, 5);
        tinyRocket(image, 11, 7);
        pixel(image, 2, 3, COPPER_DARK);
        pixel(image, 13, 3, COPPER_DARK);
        return image;
    }

    private static BufferedImage tableFront() {
        BufferedImage image = woodPlanks(0xFF493326);
        fillRect(image, 1, 4, 14, 10, WOOD_DARK);
        fillRect(image, 2, 5, 12, 8, 0xFF241E1A);
        fillRect(image, 2, 5, 12, 1, WOOD_LIGHT);
        fillRect(image, 2, 12, 12, 1, WOOD_LIGHT);
        roll(image, 4, 7);
        roll(image, 9, 9);
        pixel(image, 2, 4, COPPER_DARK);
        pixel(image, 13, 4, COPPER_DARK);
        return image;
    }

    private static BufferedImage tableBottom() {
        return woodPlanks(0xFF493326);
    }

    private static void tinyRocket(BufferedImage image, int x, int y) {
        fillRect(image, x + 1, y, 1, 1, OUTLINE);
        fillRect(image, x, y + 1, 3, 1, OUTLINE);
        fillRect(image, x, y + 2, 3, 3, OUTLINE);
        pixel(image, x + 1, y + 1, 0xFFD86A58);
        pixel(image, x + 1, y + 2, 0xFFB8423B);
        pixel(image, x + 1, y + 3, COPPER);
        pixel(image, x, y + 4, 0xFFB8423B);
        pixel(image, x + 2, y + 4, 0xFFB8423B);
        pixel(image, x + 1, y + 5, 0xFFFFC45B);
    }

    private static void roll(BufferedImage image, int x, int y) {
        fillRect(image, x, y, 4, 3, OUTLINE);
        fillRect(image, x + 1, y, 2, 1, 0xFFB7C7B6);
        fillRect(image, x, y + 1, 4, 1, 0xFFD8D0B4);
        fillRect(image, x + 1, y + 2, 2, 1, 0xFFB7C7B6);
        pixel(image, x, y + 1, COPPER_LIGHT);
        pixel(image, x + 3, y + 1, COPPER);
    }

    private static BufferedImage woodPlanks(int base) {
        BufferedImage image = opaque(base);
        fillRect(image, 0, 0, 16, 1, WOOD_DARK);
        fillRect(image, 0, 7, 16, 1, WOOD_DARK);
        fillRect(image, 0, 15, 16, 1, WOOD_DARK);
        fillRect(image, 0, 1, 16, 6, base);
        fillRect(image, 0, 8, 16, 7, base);
        fillRect(image, 3, 3, 4, 1, WOOD_LIGHT);
        fillRect(image, 10, 5, 3, 1, 0xFF3D2B21);
        fillRect(image, 8, 10, 5, 1, WOOD_LIGHT);
        fillRect(image, 2, 13, 3, 1, 0xFF3D2B21);
        pixel(image, 14, 2, 0xFF74533B);
        pixel(image, 6, 11, 0xFF74533B);
        pixel(image, 1, 5, 0xFF3D2B21);
        pixel(image, 12, 13, 0xFF3D2B21);
        return image;
    }

    private static BufferedImage preview(
        BufferedImage star,
        BufferedImage starOverlay,
        BufferedImage rocket,
        BufferedImage tableTop,
        BufferedImage tableSide,
        BufferedImage tableFront,
        BufferedImage tableBottom
    ) {
        BufferedImage preview = new BufferedImage(1300, 250, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = preview.createGraphics();
        g.setColor(new Color(0xF5F1E8));
        g.fillRect(0, 0, preview.getWidth(), preview.getHeight());
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.setColor(new Color(0x332D28));
        g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 14));
        g.drawString("SKYBLOOM - ITEM AND TABLE TEXTURE PREVIEW", 20, 24);

        BufferedImage[] textures = {star, starOverlay, rocket, tableTop, tableSide, tableFront, tableBottom};
        String[] names = {
            "star.png", "star_overlay.png", "rocket.png", "pyrotechnic_\ntable_top.png",
            "pyrotechnic_\ntable_side.png", "pyrotechnic_\ntable_front.png", "pyrotechnic_\ntable_bottom.png"
        };
        for (int i = 0; i < textures.length; i++) {
            int x = 18 + i * 130;
            g.setColor(Color.WHITE);
            g.fillRect(x - 2, 34, 132, 132);
            g.drawImage(textures[i], x, 36, 128, 128, null);
            g.setColor(new Color(0x332D28));
            g.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 9));
            String[] labelLines = names[i].split("\n");
            for (int line = 0; line < labelLines.length; line++) {
                int labelX = x + (128 - g.getFontMetrics().stringWidth(labelLines[line])) / 2;
                g.drawString(labelLines[line], labelX, 178 + line * 11);
            }
        }

        g.setColor(new Color(0x332D28));
        g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 12));
        g.drawString("TABLE - ISOMETRIC", 1008, 52);
        drawFace(g, tableTop, 936, 122, 1002, 155, 1002, 89);
        drawFace(g, tableFront, 936, 122, 1002, 155, 936, 204);
        drawFace(g, tableSide, 1002, 155, 1068, 122, 1002, 237);
        g.setColor(new Color(0x35261F));
        g.setStroke(new BasicStroke(2.0f));
        Path2D outline = new Path2D.Double();
        outline.moveTo(936, 122);
        outline.lineTo(1002, 89);
        outline.lineTo(1068, 122);
        outline.lineTo(1068, 204);
        outline.lineTo(1002, 237);
        outline.lineTo(936, 204);
        outline.closePath();
        outline.moveTo(936, 122);
        outline.lineTo(1002, 155);
        outline.lineTo(1068, 122);
        outline.moveTo(1002, 155);
        outline.lineTo(1002, 237);
        g.draw(outline);
        g.dispose();
        return preview;
    }

    private static void drawFace(
        Graphics2D g,
        BufferedImage texture,
        int x0,
        int y0,
        int x1,
        int y1,
        int x2,
        int y2
    ) {
        AffineTransform transform = new AffineTransform(
            (x1 - x0) / 16.0, (y1 - y0) / 16.0,
            (x2 - x0) / 16.0, (y2 - y0) / 16.0,
            x0, y0
        );
        g.drawImage(texture, transform, null);
    }

    private static boolean inside(double x, double y, double[] polygon) {
        boolean inside = false;
        int count = polygon.length / 2;
        for (int i = 0, j = count - 1; i < count; j = i++) {
            double xi = polygon[i * 2];
            double yi = polygon[i * 2 + 1];
            double xj = polygon[j * 2];
            double yj = polygon[j * 2 + 1];
            if ((yi > y) != (yj > y)
                && x < (xj - xi) * (y - yi) / (yj - yi) + xi) {
                inside = !inside;
            }
        }
        return inside;
    }

    private static BufferedImage transparent() {
        BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        fillRect(image, 0, 0, SIZE, SIZE, CLEAR);
        return image;
    }

    private static BufferedImage opaque(int color) {
        BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        fillRect(image, 0, 0, SIZE, SIZE, color);
        return image;
    }

    private static void fillRect(BufferedImage image, int x, int y, int width, int height, int color) {
        for (int py = y; py < y + height; py++) {
            for (int px = x; px < x + width; px++) {
                pixel(image, px, py, color);
            }
        }
    }

    private static void line(BufferedImage image, int x0, int y0, int x1, int y1, int color) {
        int dx = StrictMath.abs(x1 - x0);
        int sx = x0 < x1 ? 1 : -1;
        int dy = -StrictMath.abs(y1 - y0);
        int sy = y0 < y1 ? 1 : -1;
        int error = dx + dy;
        while (true) {
            pixel(image, x0, y0, color);
            if (x0 == x1 && y0 == y1) {
                break;
            }
            int twiceError = 2 * error;
            if (twiceError >= dy) {
                error += dy;
                x0 += sx;
            }
            if (twiceError <= dx) {
                error += dx;
                y0 += sy;
            }
        }
    }

    private static void pixel(BufferedImage image, int x, int y, int color) {
        if (x >= 0 && x < image.getWidth() && y >= 0 && y < image.getHeight()) {
            image.setRGB(x, y, color);
        }
    }

    private static void write(Path path, BufferedImage image) throws IOException {
        Files.createDirectories(path.getParent());
        if (!ImageIO.write(image, "PNG", path.toFile())) {
            throw new IOException("No PNG writer available for " + path);
        }
    }

    private static void writeText(Path path, String text) throws IOException {
        Files.createDirectories(path.getParent());
        Files.writeString(path, text, StandardCharsets.UTF_8);
    }

    private Textures() {
    }
}
