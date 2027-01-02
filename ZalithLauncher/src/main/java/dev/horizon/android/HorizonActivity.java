// From Starling / Horizon Android (MIT, Copyright (c) 2026 Ludovic Marie and the Horizon contributors).
package dev.horizon.android;

/** SAF result callback only. The native activity, UI and file operations stay Rust. */
public final class HorizonActivity extends android.app.NativeActivity {
    static { System.loadLibrary("horizon_android"); }
    private native void nativeDocumentResult(int request, int result, String uri);

    private com.movtery.zalithlauncher.ui.screens.game.DeadspyRustHud hud;

    // Deadspy: the launcher's own controls sit over the game
    @Override public void onAttachedToWindow() {
        super.onAttachedToWindow();
        getWindow().getDecorView().post(() -> {
            if (isFinishing() || isDestroyed() || hud != null) return;
            hud = new com.movtery.zalithlauncher.ui.screens.game.DeadspyRustHud(this);
            hud.show();
        });
    }

    @Override protected void onResume() {
        super.onResume();
        if (hud != null) hud.resume();
    }

    @Override protected void onPause() {
        if (hud != null) hud.pause();
        super.onPause();
    }

    @Override public void onDetachedFromWindow() {
        if (hud != null) hud.close();
        hud = null;
        super.onDetachedFromWindow();
    }

    @Override protected void onActivityResult(int request, int result, android.content.Intent data) {
        super.onActivityResult(request, result, data);
        if (request != 4101) return;
        nativeDocumentResult(request, result,
                data == null || data.getData() == null ? null : data.getData().toString());
    }
}
