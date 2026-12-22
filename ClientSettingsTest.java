import dev.skybloom.*;

import java.nio.file.*;
import java.util.*;

/** The settings file: what a player may write in it, and that nothing in it can stop the game. */
class ClientSettingsTest {
    public static void main(String[] args) throws Exception {
        ClientSettings usual = ClientSettings.DEFAULT;
        assert !usual.reducedFlashes() && usual.particles() == ParticleBudget.Amount.MINECRAFT && usual.distance() == 256
            && usual.volume() == 100 && usual.soundDelay();
        Path folder = Files.createTempDirectory("skybloom"), file = folder.resolve("config").resolve(ClientSettings.FILE);
        try {
            // The first start writes a file that means the defaults.
            assert ClientSettings.load(file).isEmpty() && ClientSettings.current().equals(usual);
            String first = Files.readString(file);
            assert ClientSettings.load(file).isEmpty() && ClientSettings.current().equals(usual);

            for (var amount : ParticleBudget.Amount.values()) for (boolean on : new boolean[] {true, false}) {
                ClientSettings mine = new ClientSettings(on, amount, on ? 32 : 144, on ? 0 : 37, !on);
                mine.save(file);
                ClientSettings.use(usual);
                assert ClientSettings.load(file).isEmpty() && ClientSettings.current().equals(mine) : Files.readString(file);
            }
            try (var left = Files.list(file.getParent())) {
                assert left.count() == 1 : "nothing else is left in the folder";
            }

            // One wrong value costs only itself, and the player's file is not touched.
            String broken = "reduced_flashes = TRUE\nparticles=lots\ndraw_distance=1e9\nburst_volume=-1\nsound_delay=maybe\nunknown=5\n";
            Files.writeString(file, broken);
            List<String> problems = ClientSettings.load(file);
            assert problems.size() == 4 : problems;
            assert ClientSettings.current().equals(usual.withReducedFlashes(true)) && Files.readString(file).equals(broken);
            Files.writeString(file, "particles=" + "\\" + "u12");
            assert ClientSettings.load(file).size() == 1 && ClientSettings.current().equals(usual) : "a broken escape";
            Files.write(file, new byte[] {(byte) 0xff, (byte) 0xfe, 0, 'a'});
            ClientSettings.load(file);
            assert ClientSettings.current().equals(usual) : "not text at all";
            Files.writeString(file, "");
            assert ClientSettings.load(file).isEmpty() && ClientSettings.current().equals(usual);
            Files.delete(file);
            Files.createDirectory(file);
            assert !ClientSettings.load(file).isEmpty() && ClientSettings.current().equals(usual) : "a folder in its place";
            Files.delete(file);
            ClientSettings.load(file);
            assert Files.readString(file).equals(first);
        } finally {
            ClientSettings.use(usual);
            try (var all = Files.walk(folder)) {
                for (Path path : all.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
            }
        }

        assert usual.withDistance(9999).distance() == 256 && usual.withDistance(-5).distance() == 32;
        assert usual.withVolume(500).volume() == 100 && usual.withVolume(-1).volume() == 0;

        // The game's setting counts only when asked to.
        double before = 2;
        for (int game = 0; game < 3; game++) {
            double share = ParticleBudget.Amount.MINECRAFT.share(game);
            assert share > 0 && share < before && ParticleBudget.Amount.HIGH.share(game) == 1
                && ParticleBudget.Amount.LOW.share(game) < ParticleBudget.Amount.MEDIUM.share(game);
            before = share;
        }

        // Turned down, a sound fades with distance exactly as the game's own would, only quieter.
        BurstSound blast = new BurstSound("minecraft:x", 4, 1), chime = new BurstSound("minecraft:y", 0.5f, 1);
        ClientSettings half = usual.withVolume(50);
        assert half.gain(blast, 0) == 0.5f && half.gain(blast, 32) == 0.25f && half.gain(blast, 64) == 0 && half.gain(blast, 500) == 0;
        assert half.gain(chime, 0) == 0.25f && half.gain(chime, 16) == 0 && usual.withVolume(0).gain(blast, 0) == 0;
    }
}
