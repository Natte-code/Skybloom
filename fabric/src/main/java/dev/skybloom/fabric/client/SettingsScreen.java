package dev.skybloom.fabric.client;

import com.mojang.serialization.Codec;
import dev.skybloom.ClientSettings;
import dev.skybloom.ParticleBudget;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.GameOptionsScreen;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.function.IntFunction;

/** {@link ClientSettings} as one of the game's own option screens. Every change applies at once. */
final class SettingsScreen extends GameOptionsScreen {
    private static final String KEY = "settings.skybloom.";

    SettingsScreen(Screen parent) {
        super(parent, MinecraftClient.getInstance().options, Text.translatable(KEY + "title"));
    }

    /** Reads the settings and adds the ways to this screen. */
    static void register() {
        List<String> problems = ClientSettings.load(file());
        if (!problems.isEmpty()) log("Skybloom: wrong values in " + file() + ": " + problems, null);
        KeyBinding key = KeyBindingHelper.registerKeyBinding(
            new KeyBinding("key.skybloom.settings", InputUtil.UNKNOWN_KEY.getCode(), "key.categories.skybloom"));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (key.wasPressed()) if (client.currentScreen == null) client.setScreen(new SettingsScreen(null));
        });
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registries) -> dispatcher.register(
            ClientCommandManager.literal("skybloomclient").then(ClientCommandManager.literal("settings").executes(context -> {
                MinecraftClient client = context.getSource().getClient();
                // The chat closes after its command and would take the screen with it.
                client.send(() -> client.setScreen(new SettingsScreen(null)));
                return 1;
            }))));
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve(ClientSettings.FILE);
    }

    private static void log(String message, Exception e) {
        System.getLogger("Skybloom").log(System.Logger.Level.WARNING, message, e);
    }

    @Override protected void addOptions() {
        ClientSettings now = ClientSettings.current();
        body.addSingleOptionEntry(SimpleOption.ofBoolean(KEY + "flashes", hint("flashes"), now.reducedFlashes(),
            on -> ClientSettings.use(ClientSettings.current().withReducedFlashes(on))));
        body.addAll(
            new SimpleOption<>(KEY + "particles", hint("particles"), (caption, amount) -> Text.translatable(KEY + "particles." + amount.key()),
                new SimpleOption.PotentialValuesBasedCallbacks<>(List.of(ParticleBudget.Amount.values()),
                    Codec.INT.xmap(id -> ParticleBudget.Amount.values()[id], ParticleBudget.Amount::ordinal)),
                now.particles(), amount -> ClientSettings.use(ClientSettings.current().withParticles(amount))),
            slider("distance", ClientSettings.MIN_DISTANCE / ClientSettings.DISTANCE_STEP, ClientSettings.MAX_DISTANCE / ClientSettings.DISTANCE_STEP,
                now.distance() / ClientSettings.DISTANCE_STEP, step -> Text.translatable(KEY + "distance.blocks", step * ClientSettings.DISTANCE_STEP),
                step -> ClientSettings.current().withDistance(step * ClientSettings.DISTANCE_STEP)),
            slider("volume", 0, 100, now.volume(), percent -> Text.translatable(KEY + "volume.percent", percent),
                percent -> ClientSettings.current().withVolume(percent)),
            SimpleOption.ofBoolean(KEY + "delay", hint("delay"), now.soundDelay(),
                on -> ClientSettings.use(ClientSettings.current().withSoundDelay(on))));
    }

    private static SimpleOption<Integer> slider(String name, int min, int max, int value, IntFunction<Text> label,
                                                IntFunction<ClientSettings> changed) {
        return new SimpleOption<>(KEY + name, hint(name), (caption, at) -> GameOptions.getGenericValueText(caption, label.apply(at)),
            new SimpleOption.ValidatingIntSliderCallbacks(min, max), value, at -> ClientSettings.use(changed.apply(at)));
    }

    private static <T> SimpleOption.TooltipFactory<T> hint(String name) {
        return SimpleOption.constantTooltip(Text.translatable(KEY + name + ".hint"));
    }

    @Override public void removed() {
        super.removed();
        try {
            ClientSettings.current().save(file());
        } catch (IOException e) {
            log("Skybloom: cannot save " + file(), e);
        }
    }
}
