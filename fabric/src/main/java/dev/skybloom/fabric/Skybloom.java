package dev.skybloom.fabric;

public final class Skybloom implements net.fabricmc.api.ModInitializer {
    @Override public void onInitialize() {
        System.getLogger("Skybloom").log(System.Logger.Level.INFO, "Skybloom | First Light");
    }
}
