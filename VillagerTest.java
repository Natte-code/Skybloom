import dev.skybloom.*;
import dev.skybloom.Pyrotechnician.*;
import java.io.*;
import java.util.*;
import java.util.jar.JarFile;
import java.util.zip.GZIPInputStream;

/** The pyrotechnician's prices against what things really cost to make, and the workshop's building. */
class VillagerTest {
    /** Emeralds a villager pays for one of these, vanilla's and ours. Everything else cannot be sold. */
    private static final Map<String, Double> WORTH = new HashMap<>(Map.of("minecraft:string", 1 / 14.0, "minecraft:feather", 1 / 24.0,
        "minecraft:flint", 1 / 26.0, "minecraft:diamond", 1.0, "minecraft:gold_ingot", 1 / 3.0, "minecraft:gold_nugget", 1 / 27.0,
        "minecraft:iron_ingot", 1 / 4.0, "minecraft:golden_helmet", 5 / 3.0));

    static {
        for (Offer offer : Pyrotechnician.OFFERS) for (Trade trade : offer.choices())
            if (!sells(trade)) WORTH.put(trade.pays().item(), (double) trade.gets().count() / trade.pays().count());
    }

    private static boolean sells(Trade trade) {
        return trade.pays().item().equals(Pyrotechnician.EMERALD);
    }

    public static void main(String[] args) throws Exception {
        table();
        recipes();
        loops();
        for (String village : Workshop.VILLAGES) building(village);
        assert Workshop.PLACES.size() == 10 && Workshop.PLACES.stream().map(Workshop.Place::pool).distinct().count() == 10;
        System.out.println("PASS villager");
    }

    /** What each level is about, and numbers a vanilla villager could have. */
    private static void table() {
        Map<Integer, Set<String>> sold = new HashMap<>(), bought = new HashMap<>();
        // Vanilla's experience for selling to a villager and for buying from one, by level.
        int[] buyXp = {0, 2, 10, 20, 30, 30}, sellXp = {0, 1, 5, 10, 15, 30};
        for (Offer offer : Pyrotechnician.OFFERS) {
            assert offer.level() >= 1 && offer.level() <= Pyrotechnician.LEVELS && !offer.choices().isEmpty() : offer;
            boolean sells = sells(offer.choices().getFirst());
            assert offer.xp() == (sells ? sellXp : buyXp)[offer.level()] : offer;
            assert sells ? offer.uses() == 12 || offer.uses() == 3 : offer.uses() == 16 : offer;
            Set<Trade> picked = new HashSet<>();
            for (int i = 0; i < offer.choices().size(); i++) {
                int at = i;
                picked.add(offer.pick(size -> at % size));
            }
            assert picked.size() == offer.choices().size() : "the same twice in " + offer;
            for (Trade trade : offer.choices()) {
                assert sells(trade) == sells && (sells || trade.gets().item().equals(Pyrotechnician.EMERALD)) : trade;
                for (Goods goods : List.of(trade.pays(), trade.gets())) {
                    int stack = goods.item().endsWith("_pattern") ? 1 : goods.item().endsWith("_cake") ? 16 : 64;
                    assert goods.count() >= 1 && goods.count() <= stack : goods;
                    assert !(goods.design() instanceof Cake cake) || cake.rarity() != Cake.Rarity.LEGENDARY : "only found: " + goods;
                    assert goods.design() != null == List.of("star", "rocket", "eight_inch_shell", "small_cake", "medium_cake", "large_cake", "grand_cake")
                        .contains(goods.item().replace("skybloom:", "")) : "a design on the right items: " + goods;
                }
                (sells ? sold : bought).computeIfAbsent(offer.level(), level -> new TreeSet<>()).add(sells ? trade.gets().item() : trade.pays().item());
            }
        }
        for (int level = 1; level <= Pyrotechnician.LEVELS; level++) assert Pyrotechnician.offers(level).size() >= 2 : level;
        assert bought.get(1).equals(Set.of(Crafting.PAPER, Crafting.GUNPOWDER)) && bought.get(2).size() == Dyes.COUNT && bought.size() == 2 : bought;
        assert sold.get(1).equals(Set.of(Crafting.STAR_ITEM)) && sold.get(2).equals(Set.of(Crafting.ROCKET_ITEM, "skybloom:small_cake")) : sold;
        assert sold.get(3).containsAll(Set.of(Crafting.STAR_ITEM, "skybloom:medium_cake", "skybloom:palm_pattern")) && sold.get(3).size()
            == 2 + Patterns.COUNT - PatternJournal.TREASURES.size() - PatternJournal.TRADES.size() : sold;
        for (String table : List.of("end_city_treasure", "shipwreck_treasure", "ancient_city", "stronghold_library", "nether_bridge", "desert_pyramid"))
            assert PatternJournal.TREASURES.contains(PatternJournal.treasure("minecraft:chests/" + table)) : table;
        assert sold.get(4).equals(Set.of("skybloom:mortar", "skybloom:eight_inch_shell")) : sold;
        assert sold.get(5).equals(Set.of("skybloom:grand_cake", Crafting.ROCKET_ITEM)) : sold;
        for (Star star : Pyrotechnician.SIMPLE_STARS) assert star.modifiers().isEmpty() && star.colors().size() == 1 : star;
        assert Pyrotechnician.offers(3).stream().flatMap(o -> o.choices().stream()).map(t -> t.gets().design())
            .allMatch(design -> !(design instanceof Star star) || star.modifiers().size() == 1);
    }

    /** Everything sold can really be made from {@link #cost}, and is never cheaper than its ingredients would sell for. */
    private static void recipes() {
        for (Offer offer : Pyrotechnician.OFFERS) for (Trade trade : offer.choices()) {
            if (!sells(trade)) continue;
            Goods goods = trade.gets();
            Map<String, Double> cost = cost(goods);
            double worth = cost.entrySet().stream().mapToDouble(e -> e.getValue() * WORTH.getOrDefault(e.getKey(), 0.0)).sum();
            assert worth < trade.pays().count() : goods + " is sold for " + trade.pays().count() + " but its ingredients for " + worth;
            assert !cost.isEmpty() && cost.keySet().stream().noneMatch(item -> item.startsWith("skybloom:")) : cost;
        }
    }

    /** What goes into these goods according to the rules of the crafting table and the Pyrotechnic Table. Patterns are kept, so they are free. */
    private static Map<String, Double> cost(Goods goods) {
        Map<String, Double> cost = new HashMap<>();
        String item = goods.item();
        if (goods.design() instanceof Star star) {
            addStar(cost, star, goods.count());
        } else if (goods.design() instanceof Rocket rocket && item.equals(Crafting.ROCKET_ITEM)) {
            List<Table.Item> table = empty();
            table.set(Table.PAPER, Table.Item.of(Crafting.PAPER, 1));
            table.set(Table.GUNPOWDER, Table.Item.of(Crafting.GUNPOWDER, rocket.flight()));
            double part = (double) goods.count() / Crafting.ROCKETS_PER_CRAFT;
            for (int row = 0; row < rocket.stages().size(); row++) for (int i = 0; i < rocket.stages().get(row).size(); i++) {
                Star star = rocket.stages().get(row).get(i);
                table.set(Table.STARS + row * Rocket.MAX_STARS_PER_STAGE + i, new Table.Item(Crafting.STAR_ITEM, 1, star, null));
                addStar(cost, star, part);
            }
            made(rocket, table, new Table.Settings(Table.Tab.ROCKETS, Distribution.MIXED, rocket.flight()));
            cost.merge(Crafting.PAPER, part, Double::sum);
            cost.merge(Crafting.GUNPOWDER, rocket.flight() * part, Double::sum);
        } else if (goods.design() instanceof Rocket shell) {
            List<Crafting.Slot> grid = grid(Crafting.PAPER, CakeCrafting.FUSE, CakeCrafting.CHARGE);
            double part = (double) goods.count() / CakeCrafting.SHELLS_PER_CRAFT;
            // TNT is five gunpowder and four sand.
            for (var need : Map.of(Crafting.PAPER, 1, CakeCrafting.FUSE, 1, Crafting.GUNPOWDER, 5, "minecraft:sand", 4).entrySet())
                cost.merge(need.getKey(), need.getValue() * part, Double::sum);
            for (Star star : shell.stages().getFirst()) {
                grid.add(Crafting.Slot.star(star));
                addStar(cost, star, part);
            }
            assert CakeCrafting.shell(grid).orElseThrow().equals(new CakeCrafting.Shell(Caliber.EIGHT_INCH, shell)) : shell;
        } else if (goods.design() instanceof Cake cake) {
            List<String> parts = new ArrayList<>(List.of(CakeCrafting.FUSE));
            CakeCrafting.BOXES.forEach((box, size) -> { if (item.equals("skybloom:" + size.id())) parts.add(box); });
            CakeCrafting.AIMS.forEach((aim, way) -> { if (way == cake.aim()) parts.add(aim); });
            for (int i = 0; i < cake.finale().ordinal(); i++) parts.add(CakeCrafting.POWDER);
            List<Crafting.Slot> grid = grid(parts.toArray(String[]::new));
            for (String part : parts) cost.merge(part, (double) goods.count(), Double::sum);
            for (Star star : cake.stars()) {
                grid.add(Crafting.Slot.star(star));
                addStar(cost, star, goods.count());
            }
            var made = CakeCrafting.cake(grid).orElseThrow();
            // The name of the show is all that crafting does not give.
            assert item.equals("skybloom:" + made.size().id()) && made.cake().stars().equals(cake.stars())
                && made.cake().aim() == cake.aim() && made.cake().finale() == cake.finale() : cake;
        } else if (item.equals("skybloom:mortar")) {
            cost.putAll(Map.of("minecraft:copper_ingot", 4.0, "minecraft:iron_ingot", 2.0, "minecraft:smooth_stone", 1.0));
        } else {
            Patterns.Pattern pattern = Patterns.byItemId(item).orElseThrow();
            assert Patterns.ALL.contains(pattern) && !PatternJournal.TRADES.contains(pattern.id()) : pattern;
            for (String treasure : List.of("end_city_treasure", "shipwreck_treasure", "ancient_city"))
                assert PatternJournal.treasure("minecraft:chests/" + treasure) != pattern.id() : pattern + " is treasure";
            for (String part : List.of(Crafting.PAPER, Crafting.GUNPOWDER, pattern.clueItemId())) cost.merge(part, 1.0, Double::sum);
        }
        return cost;
    }

    private static void addStar(Map<String, Double> cost, Star star, double count) {
        List<Table.Item> table = empty();
        table.set(Table.PATTERN, Table.Item.of(Patterns.byId(star.shape()).itemId(), 1));
        table.set(Table.GUNPOWDER, Table.Item.of(Crafting.GUNPOWDER, 1));
        int color = Table.COLORS, fade = Table.FADES, modifier = Table.MODIFIERS;
        for (int dye : star.colors()) table.set(color++, Table.Item.of(Crafting.dyeItem(dye), 1));
        for (int dye : star.fades()) table.set(fade++, Table.Item.of(Crafting.dyeItem(dye), 1));
        for (var entry : Crafting.MODIFIER_ITEMS.entrySet())
            if (star.modifiers().contains(entry.getValue())) table.set(modifier++, Table.Item.of(entry.getKey(), 1));
        List<Integer> used = made(star, table, new Table.Settings(Table.Tab.STARS, star.distribution(), 1));
        for (int slot = 0; slot < used.size(); slot++) if (used.get(slot) > 0) cost.merge(table.get(slot).id(), used.get(slot) * count, Double::sum);
    }

    private static List<Integer> made(Object design, List<Table.Item> table, Table.Settings settings) {
        Table.Outcome outcome = Table.outcome(table, settings);
        assert outcome.ready() && outcome.design().equals(design) : design + " cannot be made: " + outcome;
        return outcome.cost();
    }

    private static List<Table.Item> empty() {
        return new ArrayList<>(Collections.nCopies(Table.INPUTS, Table.Item.EMPTY));
    }

    private static List<Crafting.Slot> grid(String... items) {
        return new ArrayList<>(Arrays.stream(items).map(Crafting.Slot::of).toList());
    }

    private record Step(Map<String, Double> in, String out, double count) {}

    /** The cheapest way to everything a villager buys, over every trade and recipe that leads there, costs more than it pays. */
    private static void loops() {
        List<Step> steps = new ArrayList<>();
        for (Offer offer : Pyrotechnician.OFFERS) for (Trade trade : offer.choices()) if (sells(trade)) {
            steps.add(new Step(Map.of(Pyrotechnician.EMERALD, (double) trade.pays().count()), trade.gets().item(), trade.gets().count()));
            steps.add(new Step(cost(trade.gets()), trade.gets().item(), trade.gets().count()));
        }
        // What vanilla sells that could become paper, gunpowder, dye or anything else worth emeralds.
        for (Object[] vanilla : new Object[][] {{1, Crafting.GUNPOWDER, 1}, {1, "minecraft:sugar_cane", 1}, {1, "minecraft:lapis_lazuli", 1},
                {1, "minecraft:cactus", 1.0 / 3}, {4, "minecraft:glowstone_dust", 1}, {1, "minecraft:redstone", 2}, {5, "minecraft:slime_ball", 1}, {5, "minecraft:ender_pearl", 1},
                {1, "minecraft:dandelion", 1}, {1, "minecraft:poppy", 1}, {1, "minecraft:lily_of_the_valley", 1}, {1, "minecraft:cornflower", 1}})
            steps.add(new Step(Map.of(Pyrotechnician.EMERALD, ((Number) vanilla[0]).doubleValue()), (String) vanilla[1], ((Number) vanilla[2]).doubleValue()));
        for (int dye = 0; dye < Dyes.COUNT; dye++) steps.add(new Step(Map.of(Pyrotechnician.EMERALD, 1.0), Crafting.dyeItem(dye), 3));
        for (String[] craft : new String[][] {{"sugar_cane", "paper"}, {"lapis_lazuli", "blue_dye"}, {"cactus", "green_dye"}, {"dandelion", "yellow_dye"},
                {"poppy", "red_dye"}, {"lily_of_the_valley", "white_dye"}, {"cornflower", "blue_dye"}})
            steps.add(new Step(Map.of("minecraft:" + craft[0], 1.0), "minecraft:" + craft[1], 1));

        Map<String, Double> cheapest = new HashMap<>(Map.of(Pyrotechnician.EMERALD, 1.0));
        for (boolean better = true; better; ) {
            better = false;
            for (Step step : steps) {
                double price = 0;
                for (var need : step.in.entrySet()) price += need.getValue() * cheapest.getOrDefault(need.getKey(), Double.POSITIVE_INFINITY);
                price /= step.count;
                if (price < cheapest.getOrDefault(step.out, Double.POSITIVE_INFINITY) - 1e-9) {
                    cheapest.put(step.out, price);
                    better = true;
                    assert price > 1e-6 : "free " + step.out;
                }
            }
        }
        assert cheapest.containsKey(Crafting.PAPER) && cheapest.containsKey(Crafting.GUNPOWDER) && cheapest.containsKey("skybloom:grand_cake");
        WORTH.forEach((item, pays) -> {
            assert cheapest.getOrDefault(item, Double.POSITIVE_INFINITY) > pays : item + " costs " + cheapest.get(item) + " and sells for " + pays;
        });
        // Whatever the discount: nothing sold is wanted by a villager, here or in vanilla.
        for (Offer offer : Pyrotechnician.OFFERS) for (Trade trade : offer.choices())
            assert !sells(trade) || !WORTH.containsKey(trade.gets().item()) : trade;
    }

    /** Reads the finished file back and walks through the house. */
    private static void building(String village) throws IOException {
        Map<?, ?> file = read(WorkshopTemplates.encode(WorkshopTemplates.build(village)));
        List<?> size = (List<?>) file.get("size"), palette = (List<?>) file.get("palette");
        Map<List<?>, String> blocks = new HashMap<>();
        // Desert houses have no eaves, so everything there is one block further to the side.
        int side = village.equals("desert") ? 1 : 0;
        int jigsaws = 0, chests = 0, tables = 0;
        for (Object entry : (List<?>) file.get("blocks")) {
            Map<?, ?> block = (Map<?, ?>) entry, state = (Map<?, ?>) palette.get((int) block.get("state"));
            List<?> pos = (List<?>) block.get("pos");
            for (int i = 0; i < 3; i++) assert (int) pos.get(i) >= 0 && (int) pos.get(i) < (int) size.get(i) : village + " " + pos;
            String name = (String) state.get("Name");
            assert blocks.put(pos, name) == null : pos;
            Map<?, ?> data = (Map<?, ?>) block.get("nbt");
            assert (data != null) == (name.endsWith("jigsaw") || name.endsWith("chest")) : name;
            if (name.endsWith("jigsaw")) {
                jigsaws++;
                assert pos.equals(List.of(4 - side, 1, 0)) && ((Map<?, ?>) state.get("Properties")).get("orientation").equals("north_up") : pos;
                assert data.get("name").equals("minecraft:building_entrance") && data.get("target").equals("minecraft:building_entrance")
                    && data.get("final_state").equals("minecraft:structure_void") && data.get("joint").equals("aligned") : data;
            }
            if (name.endsWith("chest")) {
                chests++;
                assert data.get("LootTable").equals(Workshop.CHEST) : data;
            }
            if (name.equals("skybloom:pyrotechnic_table")) tables++;
            for (String other : List.of("barrel", "smoker", "furnace", "cartography_table", "brewing_stand", "composter", "cauldron", "fletching_table", "lectern", "stonecutter", "loom", "smithing_table", "grindstone", "bed"))
                assert !name.endsWith(":" + other) && !name.endsWith("_" + other) : "another villager's job site: " + name;
        }
        assert jigsaws == 1 && chests == 1 && tables == 1 : village;
        assert size.equals(side == 0 ? List.of(9, 8, 9) : List.of(7, 6, 8)) : size;
        // From the door every free place inside can be reached, also the ones before the table and the chest, and none is outside.
        Deque<List<Integer>> open = new ArrayDeque<>(List.of(List.of(4 - side, 1, 1)));
        Set<List<Integer>> seen = new HashSet<>(open);
        while (!open.isEmpty()) {
            List<Integer> at = open.pop();
            for (int[] step : new int[][] {{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}, {0, -1, 0}}) {
                List<Integer> next = List.of(at.get(0) + step[0], at.get(1) + step[1], at.get(2) + step[2]);
                if (next.equals(List.of(4 - side, 1, 0)) || next.equals(List.of(4 - side, 2, 0))) continue;
                String block = blocks.get(next);
                assert block != null : village + " has a hole at " + next;
                if (block.matches(".*:(air|.*_door|wall_torch|red_carpet)") && seen.add(next)) open.add(next);
            }
        }
        assert seen.containsAll(List.of(List.of(4 - side, 1, 5), List.of(6 - side, 1, 5), List.of(6 - side, 2, 6), List.of(4 - side, 2, 5))) : village;
        assert blocks.values().stream().filter(name -> name.endsWith("_door")).count() == 2;
    }

    static Map<?, ?> read(byte[] packed) throws IOException {
        try (DataInputStream in = new DataInputStream(new GZIPInputStream(new ByteArrayInputStream(packed)))) {
            assert in.readByte() == 10 && in.readUTF().isEmpty();
            Map<?, ?> root = (Map<?, ?>) value(in, 10);
            assert in.read() < 0 : "more after the end";
            return root;
        }
    }

    private static Object value(DataInputStream in, int type) throws IOException {
        switch (type) {
            case 3: return in.readInt();
            case 8: return in.readUTF();
            case 9:
                int kind = in.readByte(), count = in.readInt();
                List<Object> list = new ArrayList<>();
                for (int i = 0; i < count; i++) list.add(value(in, kind));
                return list;
            case 10:
                Map<String, Object> map = new HashMap<>();
                for (int entry = in.readByte(); entry != 0; entry = in.readByte()) {
                    String name = in.readUTF();
                    map.put(name, value(in, entry));
                }
                return map;
            default: throw new IOException("type " + type);
        }
    }

    /** The files in a finished jar; called by PackTest. */
    static void pack(JarFile jar, Set<String> keys) throws Exception {
        for (String[] text : VillagerResources.TEXTS) assert keys.contains(text[0]) : text[0];
        String id = "\"skybloom:" + Pyrotechnician.ID + "\"";
        assert PackTest.text(jar, "data/minecraft/tags/point_of_interest_type/acquirable_job_site.json").contains(id);
        assert PackTest.text(jar, "data/neoforge/data_maps/villager_profession/raid_hero_gifts.json").contains(id + ":{\"loot_table\":\"" + Pyrotechnician.GIFT + "\"}");
        assert PackTest.text(jar, "data/skybloom/loot_table/gameplay/hero_of_the_village/pyrotechnician_gift.json").contains("skybloom:star");
        String chest = PackTest.text(jar, "data/skybloom/loot_table/chests/village/pyrotechnician.json");
        for (String item : List.of("minecraft:paper", "minecraft:gunpowder", "minecraft:string", "minecraft:red_dye", "minecraft:glowstone_dust",
                "minecraft:feather", "minecraft:fire_charge", "minecraft:blaze_powder", "minecraft:diamond", "skybloom:palm_pattern"))
            assert chest.contains("\"name\":\"" + item + "\"") : item;
        assert !chest.contains("_cake") : "cakes follow the settings";
        for (String village : Workshop.VILLAGES) {
            String path = "data/skybloom/structure/village/" + village + "/pyrotechnician.nbt";
            try (var in = jar.getInputStream(Objects.requireNonNull(jar.getEntry(path), path))) {
                assert Arrays.equals(in.readAllBytes(), WorkshopTemplates.encode(WorkshopTemplates.build(village))) : village;
            }
        }
        for (String who : List.of("villager", "zombie_villager")) {
            String path = "assets/skybloom/textures/entity/" + who + "/profession/pyrotechnician.png";
            try (var in = jar.getInputStream(Objects.requireNonNull(jar.getEntry(path), path))) {
                var image = javax.imageio.ImageIO.read(in);
                assert image.getWidth() == 64 && image.getHeight() == 64 && image.getRGB(0, 0) >>> 24 == 0 && image.getRGB(9, 50) >>> 24 == 255 : who;
            }
        }
    }
}
