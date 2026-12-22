import dev.skybloom.*;
import java.awt.Color;
import java.awt.Font;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import javax.imageio.ImageIO;

public class PatternIcons {
    record Pixel(double x, double y, boolean trail) {}
    record Point(double x, double y, double z) {}
    interface Shape { Point tip(int i, int t); }
    record Icon(String key, int count, int start, int end, int pitch, int roll, Shape shape) {}

    /** A face: column and ten times the row. */
    static final int[] SMILE = {12, 13, 14, 15, 16, 21, 27, 30, 38, 40, 43, 45, 48, 50, 58, 60, 62, 66, 68, 70, 73, 74, 75, 78, 81, 87, 92, 93, 94, 95, 96};
    static final java.util.List<Letters.Dot> LETTER = Letters.dots("A", 400), OUTLINE = Letters.dots("L", true, 400);

    static final java.util.Set<String> HAND_DRAWN = java.util.Set.of("cube", "spruce", "moon", "lightning", "dragon", "cluster", "volcano", "bees");

    static final Icon[] ICONS = {
        new Icon("willow", Willow.BRANCHES, 0, 43, 8, 0, (i,t) -> {
            var v = Willow.tip(i,t);
            return new Point(v.x(), v.y(), v.z());
        }),
        new Icon("ring", Ring.TIPS, 25, 25, 90, 0, (i,t) -> {
            var v = Ring.tip(i,t);
            return new Point(v.x(), v.y(), v.z());
        }),
        new Icon("palm", Palm.TIPS, 0, 25, -58, 0, (i,t) -> {
            var v = Palm.tip(i,t);
            return new Point(v.x(), v.y(), v.z());
        }),
        new Icon("peony", Peony.TIPS, 26, 26, 0, 0, (i,t) -> {
            var v = Peony.tip(i,t);
            return new Point(v.x(), v.y(), v.z());
        }),
        new Icon("spiral", Spiral.TIPS, 27, 27, 37, 0, (i,t) -> {
            var v = Spiral.tip(i,t);
            return new Point(v.x(), v.y(), v.z());
        }),
        new Icon("saturn", Saturn.TIPS, 30, 30, -22, 25, (i,t) -> {
            var v = Saturn.tip(i,t);
            return new Point(v.x(), v.y(), v.z());
        }),
        new Icon("double_ring", DoubleRing.TIPS, 30, 30, 0, -12, (i,t) -> {
            var v = DoubleRing.tip(i,t);
            // Oblique view keeps the two ring planes distinct.
            return new Point(.5*v.x() + StrictMath.sqrt(.75)*v.z(), v.y(), 0);
        }),
        new Icon("helix", Helix.TIPS, 26, 26, 0, 0, (i,t) -> {
            var v = Helix.tip(i,t);
            return new Point(v.x(), v.y(), v.z());
        }),
        new Icon("comet", Comet.TIPS, 38, 38, 0, 0, (i,t) -> {
            var v = Comet.tip(i,t);
            return new Point(v.x(), v.y(), v.z());
        }),
        new Icon("crossette", Crossette.TIPS, 20, 20, 37, 0, (i,t) -> {
            var v = Crossette.tip(i,t);
            return new Point(v.x(), v.y(), v.z());
        }),
        new Icon("star", StarShape.TIPS, 30, 30, 0, 0, (i,t) -> {
            var v = StarShape.tip(i,t);
            return new Point(v.x(), v.y(), v.z());
        }),
        new Icon("flower", Flower.TIPS, 30, 30, 0, 0, (i,t) -> {
            var v = Flower.tip(i,t);
            return new Point(v.x(), v.y(), v.z());
        }),
        new Icon("rain", Rain.TIPS, 30, 30, 0, -18, (i,t) -> {
            var v = Rain.tip(i,t);
            return new Point(v.x(), v.y(), v.z());
        }),
        new Icon("snowflake", Snowflake.TIPS, 30, 30, 0, 30, (i,t) -> {
            var v = Snowflake.tip(i,t);
            return new Point(v.x(), v.y(), v.z());
        }),
        new Icon("dandelion", Dandelion.TIPS, 45, 45, 0, 0, (i,t) -> {
            var v = Dandelion.tip(i,t);
            return new Point(v.x(), v.y(), v.z());
        }),
        new Icon("heart", Heart.TIPS, 32, 32, 0, 0, (i,t) -> {
            var v = Heart.tip(i,t);
            return new Point(v.x(), v.y(), v.z());
        }),
        new Icon("brocade", Brocade.TIPS, 42, 42, 15, 0, (i,t) -> {
            var v = Brocade.tip(i,t);
            return new Point(v.x(), v.y(), v.z());
        }),
        new Icon("jellyfish", Jellyfish.TIPS, 40, 40, 0, 0, (i,t) -> {
            var v = Jellyfish.tip(i,t);
            return new Point(v.x(), v.y(), v.z());
        }),
        new Icon("waterfall", Waterfall.TIPS, 44, 44, 0, 0, (i,t) -> {
            var v = Waterfall.tip(i,t);
            return new Point(v.x(), v.y(), v.z());
        }),
        new Icon("chrysanthemum", Chrysanthemum.TIPS, 32, 32, 10, 0, (i,t) -> {
            var v = Chrysanthemum.tip(i,t);
            return new Point(v.x(), v.y(), v.z());
        }),
        new Icon("echo", Echo.TIPS, 44, 44, 0, 0, (i,t) -> {
            var v = Echo.tip(i,t);
            return new Point(v.x(), v.y(), v.z());
        }),
        new Icon("butterfly", Butterfly.TIPS, 34, 34, 0, 0, (i,t) -> {
            var v = Butterfly.tip(i,t);
            return new Point(v.x(), v.y(), v.z());
        }),
        new Icon("crown", Crown.TIPS, 32, 32, 0, 0, (i,t) -> {
            var v = Crown.tip(i,t);
            return new Point(v.x(), v.y(), v.z());
        }),
        new Icon("vortex", Vortex.TIPS, 39, 39, 45, 0, (i,t) -> {
            var v = Vortex.tip(i,t);
            return new Point(v.x(), v.y(), v.z());
        }),
        pixels("cube",
            "...#######.", "..#.....##.", ".#.....#.#.", "#######..#.",
            "#.....#..#.", "#.....#..#.", "#.....#..#.", "#.....#.#..",
            "#.....##...", "#######...."),
        pixels("spruce",
            "....#....", "...###...", "..#.#.#..", "....#....",
            "...###...", "..#.#.#..", ".#..#..#.", "...###...",
            "..#.#.#..", ".#..#..#.", "....#...."),
        pixels("moon",
            "...####..", ".###.....", ".##......", "###......",
            "###......", "###......", "###.....#", ".###...##",
            ".########", "...#####."),
        pixels("lightning",
            "...####", "..####.", "..###..", ".###...",
            ".######", "...###.", "...##..", "..##...",
            "..#....", ".#.....", "#......"),
        pixels("dragon",
            "....#.#....", "#...###...#", "##...#...##", "###..#..###",
            "####.#.####", "###########", "#.#.###.#.#", "....###....",
            ".....#.....", "....#......", "....##....."),
        pixels("cluster",
            ".#......#..", "###....###.", ".#......#..", "....#......",
            "...###.....", "....#....#.", "........###", ".#.......#.",
            "###..#.....", ".#..###....", ".....#....."),
        pixels("volcano",
            "..#.#..#..", ".#..#.#..#", "#..#.#.#..", "..#.##..#.",
            "#...##...#", "....##....", ".#.####.#.", "...####...",
            "..######..", ".########."),
        pixels("bees",
            "##........", "..##...##.", "....#.#...", "..........",
            "#......##.", ".##...#...", "...#......", ".......##.",
            "..##.....#", ".#........"),
        new Icon("letters", LETTER.size(), 0, 0, 0, 0, (i,t) -> new Point(LETTER.get(i).x(), LETTER.get(i).y(), 0)),
        new Icon("outline_letters", OUTLINE.size(), 0, 0, 0, 0, (i,t) -> new Point(OUTLINE.get(i).x(), OUTLINE.get(i).y(), 0)),
        new Icon("drawing", SMILE.length, 0, 0, 0, 0, (i,t) -> new Point(SMILE[i] % 10, -SMILE[i] / 10, 0))
    };

    /** An icon that is drawn by hand, because its shape is too fine or too deep for so few pixels. */
    static Icon pixels(String key, String... rows) {
        var points = new ArrayList<Point>();
        for (int y = 0; y < rows.length; y++)
            for (int x = 0; x < rows[y].length(); x++) if (rows[y].charAt(x) == '#') points.add(new Point(x, -y, 0));
        return new Icon(key, points.size(), 0, 0, 0, 0, (i,t) -> points.get(i));
    }

    static BufferedImage paper() {
        var image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                if (x+y < 2 || x+y > 26 || x-y > 14 || y-x > 14) continue;
                int color = 0xff49382e;
                if (x > 0 && x < 15 && y > 0 && y < 15 && x+y >= 3 && x+y < 26) {
                    color = 0xfffff1cf;
                    if (x == 1 || y == 1) color = 0xfffffae6;
                    if (x == 14 || y == 14) color = 0xffc49c71;
                    if (x >= 11 && y >= 11) color = x == 11 || y == 11 ? 0xff996f50 : 0xffe6bc84;
                }
                image.setRGB(x,y,color);
            }
        }
        return image;
    }

    static BufferedImage draw(Icon icon) {
        var image = paper();
        double pitch = StrictMath.toRadians(icon.pitch), roll = StrictMath.toRadians(icon.roll);
        var points = new ArrayList<Pixel>();
        double left = 1e9, right = -1e9, bottom = 1e9, top = -1e9;
        for (int t = icon.start; t <= icon.end; t++) {
            for (int i = 0; i < icon.count; i++) {
                // Keep only a few trails at inventory resolution.
                if (t != icon.end && (icon.key.equals("willow") ? i % 4 != 1 : i % 2 != 0)) continue;
                Point p = icon.shape.tip(i,t);
                // Keep three distinct strands at icon resolution.
                if (icon.key.equals("jellyfish") && i >= 12 && (i - 12) / 6 % 2 == 1) continue;
                if (icon.key.equals("rain")) {
                    // Stagger falling drops by column; a single tick is a flat disk.
                    int column = (int) Math.round(p.x);
                    p = icon.shape.tip(i, 10 + Math.floorMod(12 * column + i%8, 34));
                }
                double v = p.y * StrictMath.cos(pitch) + p.z * StrictMath.sin(pitch);
                double x = p.x * StrictMath.cos(roll) - v * StrictMath.sin(roll);
                double y = p.x * StrictMath.sin(roll) + v * StrictMath.cos(roll);
                points.add(new Pixel(x,y,t != icon.end));
                left = Math.min(left,x);
                right = Math.max(right,x);
                bottom = Math.min(bottom,y);
                top = Math.max(top,y);
            }
        }
        double scale = (icon.key.equals("star") ? 10.5 : 10) / Math.max(right-left,top-bottom);
        if (HAND_DRAWN.contains(icon.key)) scale = 1;
        for (Pixel p : points) {
            int x = 7 + (int) Math.round((p.x - (left+right)/2)*scale);
            int y = 7 - (int) Math.round((p.y - (top+bottom)/2)*scale);
            if (icon.key.equals("crown") && y == 11) {
                for (int base = 2; base <= 12; base++) image.setRGB(base,y,0xff293443);
            }
            image.setRGB(x,y,!p.trail ? 0xff293443 : 0xff727680);
        }
        return image;
    }

    public static void main(String[] args) throws Exception {
        Path textures = Files.createDirectories(Path.of("build/art/textures/item"));
        Path models = Files.createDirectories(Path.of("build/art/models/item"));
        Path preview = Files.createDirectories(Path.of("build/art/preview"));
        var sheet = new BufferedImage(1056, 1104, BufferedImage.TYPE_INT_RGB);
        var g = sheet.createGraphics();
        g.setColor(new Color(0x192331));
        g.fillRect(0,0,1056,1104);
        g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 16));
        for (int i = 0; i < ICONS.length; i++) {
            Icon icon = ICONS[i];
            String name = icon.key + "_pattern";
            var image = draw(icon);
            ImageIO.write(image,"png",textures.resolve(name+".png").toFile());
            Files.writeString(models.resolve(name+".json"),
                "{\"parent\":\"minecraft:item/generated\",\"textures\":{\"layer0\":\"skybloom:item/"+name+"\"}}\n");
            int x = i%6*176, y = i/6*184;
            g.setColor(new Color(0x263344));
            g.fillRoundRect(x+5,y+5,166,174,16,16);
            g.drawImage(image,x+24,y+16,128,128,null);
            g.setColor(new Color(0xffefd1));
            g.drawString(icon.key,x+88-g.getFontMetrics().stringWidth(icon.key)/2,y+165);
        }
        g.dispose();
        ImageIO.write(sheet,"png",preview.resolve("patterns.png").toFile());
    }
}
