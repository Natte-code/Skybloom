package dev.skybloom.neoforge.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import dev.skybloom.ClientSettings;
import dev.skybloom.ParticleBudget;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.function.IntFunction;

/** {@link ClientSettings} as one of the game's own option screens. Every change applies at once. */
final class SettingsScreen extends OptionsSubScreen {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String KEY = "settings.skybloom.";

    SettingsScreen(Screen parent) {
        super(parent, Minecraft.getInstance().options, Component.translatable(KEY + "title"));
    }

    /** Reads the settings and adds the ways to this screen. */
    static void register(IEventBus modEventBus, ModContainer mod) {
        List<String> problems = ClientSettings.load(file());
        if (!problems.isEmpty()) LOGGER.warn("Skybloom: wrong values in {}: {}", file(), problems);
        mod.registerExtensionPoint(IConfigScreenFactory.class, (container, parent) -> new SettingsScreen(parent));
        KeyMapping key = new KeyMapping("key.skybloom.settings", InputConstants.UNKNOWN.getValue(), "key.categories.skybloom");
        modEventBus.addListener(RegisterKeyMappingsEvent.class, event -> event.register(key));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> {
            Minecraft client = Minecraft.getInstance();
            while (key.consumeClick()) if (client.screen == null) client.setScreen(new SettingsScreen(null));
        });
        NeoForge.EVENT_BUS.addListener(RegisterClientCommandsEvent.class, event -> event.getDispatcher().register(
                Commands.literal("skybloomclient").then(Commands.literal("settings").executes(context -> {
                    Minecraft client = Minecraft.getInstance();
                    // The chat closes after its command and would take the screen with it.
                    client.tell(() -> client.setScreen(new SettingsScreen(null)));
                    return 1;
                }))));
    }

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve(ClientSettings.FILE);
    }

    @Override
    protected void addOptions() {
        ClientSettings now = ClientSettings.current();
        list.addBig(OptionInstance.createBoolean(KEY + "flashes", hint("flashes"), now.reducedFlashes(),
                on -> ClientSettings.use(ClientSettings.current().withReducedFlashes(on))));
        list.addSmall(
                new OptionInstance<>(KEY + "particles", hint("particles"), (caption, amount) -> Component.translatable(KEY + "particles." + amount.key()),
                        new OptionInstance.Enum<>(List.of(ParticleBudget.Amount.values()),
                                Codec.INT.xmap(id -> ParticleBudget.Amount.values()[id], ParticleBudget.Amount::ordinal)),
                        now.particles(), amount -> ClientSettings.use(ClientSettings.current().withParticles(amount))),
                slider("distance", ClientSettings.MIN_DISTANCE / ClientSettings.DISTANCE_STEP, ClientSettings.MAX_DISTANCE / ClientSettings.DISTANCE_STEP,
                        now.distance() / ClientSettings.DISTANCE_STEP, step -> Component.translatable(KEY + "distance.blocks", step * ClientSettings.DISTANCE_STEP),
                        step -> ClientSettings.current().withDistance(step * ClientSettings.DISTANCE_STEP)),
                slider("volume", 0, 100, now.volume(), percent -> Component.translatable(KEY + "volume.percent", percent),
                        percent -> ClientSettings.current().withVolume(percent)),
                OptionInstance.createBoolean(KEY + "delay", hint("delay"), now.soundDelay(),
                        on -> ClientSettings.use(ClientSettings.current().withSoundDelay(on))));
    }

    private static OptionInstance<Integer> slider(String name, int min, int max, int value, IntFunction<Component> label,
                                                  IntFunction<ClientSettings> changed) {
        return new OptionInstance<>(KEY + name, hint(name), (caption, at) -> Options.genericValueLabel(caption, label.apply(at)),
                new OptionInstance.IntRange(min, max), value, at -> ClientSettings.use(changed.apply(at)));
    }

    private static <T> OptionInstance.TooltipSupplier<T> hint(String name) {
        return OptionInstance.cachedConstantTooltip(Component.translatable(KEY + name + ".hint"));
    }

    @Override
    public void removed() {
        super.removed();
        try {
            ClientSettings.current().save(file());
        } catch (IOException e) {
            LOGGER.warn("Skybloom: cannot save {}", file(), e);
        }
    }
}
