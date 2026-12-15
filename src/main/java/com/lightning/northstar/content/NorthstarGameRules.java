package com.lightning.northstar.content;

import net.minecraft.world.level.GameRules;

/**
 * Northstar's custom game rules. Call {@link #register()} from the mod constructor so the rules
 * exist before any world (and its {@link GameRules}) is created.
 */
public final class NorthstarGameRules {

    /**
     * How often night-sky events (comets, shooting stars and meteors) appear in Northstar skies.
     * 0 disables them, 1 is the normal rate and values up to 10 multiply how many appear.
     */
    public static final GameRules.Key<GameRules.IntegerValue> SKY_EVENT_FREQUENCY = GameRules.register(
            "northstarSkyEventFrequency", GameRules.Category.MISC, GameRules.IntegerValue.create(1));

    public static final int SKY_EVENT_FREQUENCY_MIN = 0;
    public static final int SKY_EVENT_FREQUENCY_MAX = 10;

    private NorthstarGameRules() {
    }

    public static void register() {
        // Class initialisation performs the registration above.
    }

}
