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

