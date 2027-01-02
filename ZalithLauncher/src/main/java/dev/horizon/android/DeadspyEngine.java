package dev.horizon.android;

/** Deadspy's door into the Rust engine; the natives are added by tools/deadspy_rust_patch.py. */
public final class DeadspyEngine {
    static { System.loadLibrary("horizon_android"); }

    private DeadspyEngine() {}

    /** Downloads the game. Blocks; returns 0 on success. */
    public static native int install();

    /** Queues one input for the running game. */
    public static native void send(int kind, int a, float x, float y);

    /** Tells the engine Deadspy's controls are on screen, so it hides its own. */
    public static native void overlay(boolean active);

    /** Bit 0: a world is being played. The rest: frames per second. */
    public static native int state();
}
