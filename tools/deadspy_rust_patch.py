#!/usr/bin/env python3
"""Deadspy's changes to the Starling / Horizon Android engine (MIT), applied before it is built.

1. When Deadspy writes `deadspy-autoplay`, PLAY goes straight into the game
   instead of stopping at the engine's own launcher screen.
2. Quitting that game returns to Deadspy.

Usage: python3 deadspy_rust_patch.py <starling checkout>
"""
import pathlib
import sys

path = pathlib.Path(sys.argv[1]) / "crates/horizon-client/src/android/launcher.rs"
source = path.read_text()


def insert_before(anchor: str, code: str, after: str = "") -> None:
    """Inserts `code` before `anchor`, which must directly follow `after` and be unique with it."""
    global source
    count = source.count(after + anchor)
    if count != 1:
        sys.exit(f"deadspy patch: expected one match, found {count}: {anchor!r}")
    source = source.replace(after + anchor, after + code + anchor)


insert_before(
    "        if self.launch_pending_tick {\n            self.launch_pending_tick = false;\n            if let Err(error)",
    """        let autoplay = self.home.join("deadspy-autoplay");
        if self.window.is_some() && autoplay.exists() {
            if self.error.is_some() {
                // Leave the engine's screen up so the player can read what went wrong.
                let _ = std::fs::remove_file(&autoplay);
            } else if self.worker.is_none()
                && self.session_worker.is_none()
                && !self.launching
                && !self.launch_pending_tick
                && !self.login.pending()
            {
                if let Err(error) = self.action(events) {
                    self.fail(error);
                }
                if self.game.is_some() {
                    return;
                }
            }
        }
""",
)

insert_before(
    "        if let Err(error) = self.open(events) {\n            self.fail(error);\n            events.exit();",
    """        let autoplay = self.home.join("deadspy-autoplay");
        if autoplay.exists() {
            let _ = std::fs::remove_file(&autoplay);
            if self.error.is_none() {
                events.exit();
                return;
            }
        }
""",
    after="            self.error = Some(message);\n        }\n",
)

path.write_text(source)
print("deadspy patch applied")


def patch(relative: str, old: str, new: str) -> None:
    file = pathlib.Path(sys.argv[1]) / "crates/horizon-client/src" / relative
    text = file.read_text()
    if text.count(old) != 1:
        sys.exit(f"deadspy patch: expected one match in {relative}: {old!r}")
    file.write_text(text.replace(old, new))


# 3. While starting straight into the game, don't paint the engine's launcher.
patch(
    "android/launcher_pages.rs",
    "    pub(super) fn draw_pages(&mut self) -> Result<()> {\n",
    """    pub(super) fn draw_pages(&mut self) -> Result<()> {
        if self.error.is_none()
            && self.worker.is_none()
            && self.home.join("deadspy-autoplay").is_file()
        {
            return Ok(());
        }
""",
)

# 4. The game download, callable from Deadspy's own screen (dev.horizon.android.DeadspyEngine).
installer = pathlib.Path(sys.argv[1]) / "crates/horizon-client/src/android_main.rs"
installer.write_text(installer.read_text() + """
#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_horizon_android_DeadspyEngine_install(
    _env: *mut core::ffi::c_void,
    _class: *mut core::ffi::c_void,
) -> i32 {
    let (Some(home), Some(cache)) = (
        std::env::var_os("DEADSPY_HOME").map(std::path::PathBuf::from),
        std::env::var_os("DEADSPY_CACHE").map(std::path::PathBuf::from),
    ) else {
        return 1;
    };
    let outcome = std::panic::catch_unwind(|| {
        horizon_client::official_install::configure_download_cache_dir(cache);
        let progress = home.join("deadspy-install.txt");
        horizon_client::official_install::install_with_progress(&home, |update| {
            let line = format!("{}\\t{}\\t{}", update.stage.label(), update.done, update.total);
            let part = home.join("deadspy-install.part");
            if std::fs::write(&part, line).is_ok() {
                let _ = std::fs::rename(&part, &progress);
            }
        })
        .map_err(|error| error.to_string())
    });
    let message = match outcome {
        Ok(Ok(())) => return 0,
        Ok(Err(message)) => message,
        Err(_) => "The installer stopped unexpectedly".to_string(),
    };
    let _ = std::fs::write(home.join("deadspy-install-error.txt"), message);
    1
}
""")
print("deadspy installer added")


# 5. Deadspy's own controls over the running game (DeadspyRustHud): input in, state out.
game_root = pathlib.Path(sys.argv[1]) / "crates/horizon-client/src"

patch(
    "game/control.rs",
    "    pub(super) fn poll_control(&mut self, event_loop: &dyn EventLoopCtl) {\n",
    """    #[cfg(target_os = "android")]
    fn deadspy_frame(&mut self, event_loop: &dyn EventLoopCtl) {
        let playing = self.title.is_none() && self.screen == Screen::Playing && !self.dialog_open();
        crate::deadspy_hud::frame(playing, self.frames as u64);
        for (kind, a, x, y) in crate::deadspy_hud::drain() {
            if kind == 4 {
                self.selected = (self.selected as i32 + a).rem_euclid(9) as usize;
                continue;
            }
            if kind == 5 {
                self.selected = a.clamp(0, 8) as usize;
                continue;
            }
            let Some(line) = crate::deadspy_hud::line(kind, a, x, y) else {
                continue;
            };
            let (reply, _answer) = std::sync::mpsc::channel();
            if let Err(error) = self.control_command(&line, &reply, event_loop) {
                log::debug!("Deadspy controls: {error}");
            }
        }
    }

    pub(super) fn poll_control(&mut self, event_loop: &dyn EventLoopCtl) {
        #[cfg(target_os = "android")]
        self.deadspy_frame(event_loop);
""",
)

# The engine's own touch buttons are not drawn while Deadspy's cover the game.
patch(
    "game.rs",
    "                self.pad.touch.draw(&mut hud, &self.gui.atlas);\n",
    """                if !crate::deadspy_hud::covering() {
                    self.pad.touch.draw(&mut hud, &self.gui.atlas);
                }
""",
)
patch(
    "game.rs",
    "            if !self.settings.keypad.enabled && (in_menu || !self.ui.hide_gui) {\n",
    """            if !crate::deadspy_hud::covering()
                && !self.settings.keypad.enabled
                && (in_menu || !self.ui.hide_gui)
            {
""",
)
patch(
    "game.rs",
    "            if self.pad.touch.editor.is_none() {\n                self.pad.touch_ui.goy_mode",
    "            if self.pad.touch.editor.is_none() && !crate::deadspy_hud::covering() {\n                self.pad.touch_ui.goy_mode",
)

main = game_root / "android_main.rs"
main.write_text(main.read_text() + """
pub(crate) mod deadspy_hud {
    use std::sync::Mutex;
    use std::sync::atomic::{AtomicBool, AtomicU32, Ordering};
    use std::time::Instant;

    static QUEUE: Mutex<Vec<(i32, i32, f32, f32)>> = Mutex::new(Vec::new());
    static ACTIVE: AtomicBool = AtomicBool::new(false);
    static PLAYING: AtomicBool = AtomicBool::new(false);
    static FPS: AtomicU32 = AtomicU32::new(0);
    static SAMPLE: Mutex<Option<(Instant, u64)>> = Mutex::new(None);

    /// Same order as DeadspyRustHud's list.
    const KEYS: [&str; 61] = [
        "a", "b", "c", "d", "e", "f", "g", "h", "i", "j", "k", "l", "m", "n", "o", "p", "q", "r",
        "s", "t", "u", "v", "w", "x", "y", "z", "0", "1", "2", "3", "4", "5", "6", "7", "8", "9",
        "space", "shift", "ctrl", "esc", "tab", "enter", "f1", "f2", "f3", "f4", "f5", "f6",
        "f11", "slash", "backspace", "pageup", "pagedown", "left", "right", "up", "down",
        "super", "meta", "cmd", "return",
    ];

    pub(crate) fn covering() -> bool {
        ACTIVE.load(Ordering::Relaxed) && PLAYING.load(Ordering::Relaxed)
    }

    pub(crate) fn frame(playing: bool, frames: u64) {
        PLAYING.store(playing, Ordering::Relaxed);
        let Ok(mut sample) = SAMPLE.lock() else { return };
        let now = Instant::now();
        match *sample {
            Some((since, first)) => {
                let seconds = now.duration_since(since).as_secs_f32();
                if seconds >= 1.0 {
                    FPS.store((frames.saturating_sub(first) as f32 / seconds) as u32, Ordering::Relaxed);
                    *sample = Some((now, frames));
                }
            }
            None => *sample = Some((now, frames)),
        }
    }

    pub(crate) fn drain() -> Vec<(i32, i32, f32, f32)> {
        QUEUE.lock().map(|mut q| std::mem::take(&mut *q)).unwrap_or_default()
    }

    /// The control socket's command for one input.
    pub(crate) fn line(kind: i32, a: i32, x: f32, y: f32) -> Option<String> {
        let down = if x > 0.5 { "down" } else { "up" };
        Some(match kind {
            0 => format!("key {} {down}", KEYS.get(usize::try_from(a).ok()?)?),
            1 => {
                let button = match a {
                    0 => "left",
                    1 => "right",
                    _ => "middle",
                };
                let action = if x > 1.5 { "click" } else { down };
                format!("mouse {button} {action}")
            }
            2 => format!("turn {x} {y}"),
            3 => "release".to_string(),
            _ => return None,
        })
    }

    pub(crate) fn push(kind: i32, a: i32, x: f32, y: f32) {
        if let Ok(mut queue) = QUEUE.lock() {
            // Nothing drains while no world is loaded: don't grow without end.
            if queue.len() < 256 {
                queue.push((kind, a, x, y));
            }
        }
    }

    pub(crate) fn activate(active: bool) {
        ACTIVE.store(active, Ordering::Relaxed);
        if !active {
            PLAYING.store(false, Ordering::Relaxed);
        }
    }

    pub(crate) fn state() -> i32 {
        ((FPS.load(Ordering::Relaxed).min(100_000) as i32) << 1) | i32::from(PLAYING.load(Ordering::Relaxed))
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_horizon_android_DeadspyEngine_send(
    _env: *mut core::ffi::c_void,
    _class: *mut core::ffi::c_void,
    kind: i32,
    a: i32,
    x: f32,
    y: f32,
) {
    deadspy_hud::push(kind, a, x, y);
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_horizon_android_DeadspyEngine_overlay(
    _env: *mut core::ffi::c_void,
    _class: *mut core::ffi::c_void,
    active: u8,
) {
    deadspy_hud::activate(active != 0);
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_horizon_android_DeadspyEngine_state(
    _env: *mut core::ffi::c_void,
    _class: *mut core::ffi::c_void,
) -> i32 {
    deadspy_hud::state()
}
""")
print("deadspy controls added")
