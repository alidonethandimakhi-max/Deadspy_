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
