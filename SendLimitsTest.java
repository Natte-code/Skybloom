import dev.skybloom.*;

import java.util.*;

/** What a server sends when someone lights everything at once, and that ordinary shows never notice. */
class SendLimitsTest {
    public static void main(String[] args) {
        SendLimits limits = new SendLimits();
        int fired = 0, sent = 0;
        for (int i = 0; i < 5000; i++) {
            if (limits.world("overworld", 10 + i % 10)) fired++;
            if (limits.player("a", 50, 10 + i % 10)) sent++;
        }
        assert fired == 1000 && sent == 400 : fired + " " + sent;
        assert limits.world("nether", 19) && limits.player("b", 50, 19) : "everyone has their own";
        assert !limits.world("overworld", 29) && !limits.player("a", 50, 29) && limits.world("overworld", 30) && limits.player("a", 50, 30);
        assert limits.world("overworld", 3) && limits.player("a", 50, 3) : "another server starts over";

        // Drawings are heavy, so they are counted by weight.
        int bytes = 0;
        while (limits.player("c", 695, 100)) bytes += 695;
        assert bytes <= 128 * 1024 && bytes > 120 * 1024 && limits.player("c", 40, 100) : "small ones may still fit";
        for (int i = 0; i < 1000; i++) limits.player("visitor" + i, 1, 100);
        for (int i = 0; i < 1000; i++) limits.forget("visitor" + i);
        limits.forget("nobody");
        limits.clear();
        assert limits.world("overworld", 0);

        // Two of the largest cakes and a rocket of nine drawings every half second reach everyone.
        SendLimits evening = new SendLimits();
        StringBuilder noise = new StringBuilder();
        for (int i = 0; i < 1024; i++) noise.append("0123456789abcdef".charAt(i * 7 % 16));
        Star art = new Star(Shapes.DRAWING, List.of(1), List.of(), Distribution.MIXED, Set.of(), noise.toString());
        Rocket nine = new Rocket(3, Collections.nCopies(3, Collections.nCopies(3, art)));
        assert nine.encode().length <= Rocket.MAX_ENCODED_SIZE;
        CakePlan plan = CakePlan.of(Cake.Size.GRAND, new Cake(List.of(art), Cake.Aim.FAN, Cake.Finale.GRAND, Cake.Rarity.EPIC, ""), 1);
        long total = 0;
        for (int t = 0; t < 1000; t++) {
            List<byte[]> packets = new ArrayList<>();
            for (var shot : plan.at(t)) for (int box = 0; box < 2; box++) packets.add(shot.fire(0, 64, 0, 0, t).encode());
            if (t % 10 == 0) for (var event : Volley.of(nine, 0, 100, 0, 0, 1, 0, t)) packets.add(event.encode());
            for (byte[] packet : packets) {
                assert evening.world("overworld", t) && evening.player("a", packet.length, t) : "dropped at " + t;
                total += packet.length;
            }
        }
        System.out.printf("Nine drawings twice a second and two grand cakes: %.1f kB a second to each player%n", total / 1024.0 / 50);
    }
}
