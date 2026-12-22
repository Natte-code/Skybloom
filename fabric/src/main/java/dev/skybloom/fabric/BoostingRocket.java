package dev.skybloom.fabric;

/** What a mixin adds to every firework rocket. */
public interface BoostingRocket {
    /** Whether it was used to fly faster with an elytra and follows the player instead of flying itself. */
    boolean skybloom$boosting();

    /** Ticks it has flown, also before its chunk was last saved. */
    int skybloom$life();
}
