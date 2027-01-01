package dev.horizon.android;

/** The engine's installer, run without opening the engine's own screen. */
public final class DeadspyEngine {
    static { System.loadLibrary("horizon_android"); }

    private DeadspyEngine() {}

    /** Blocks until the game is downloaded; 0 on success. Reads DEADSPY_HOME and DEADSPY_CACHE. */
    public static native int install();
}
