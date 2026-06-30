# Changelog

All notable changes to ChikoChikoMachine are documented here.

## [3.0.0] - 2026 — Fiji plugin rewrite

Complete rewrite from an ImageJ macro into a Java Fiji plugin.

### Added
- Graphical, non-modal **control panel** — switch modes and adjust parameters
  without restarting.
- **Multi-cell tracking** — track several cells, each with its own colored track and ID.
- **Multichannel support** — selectable tracking channel; intensity measurable on all channels.
- **Track-path overlay** and live centroid markers.
- **Undo last point** during tracking.
- **Settings persistence** between sessions (via ImageJ Prefs).
- **ROI Manager sync** — push tracks to / load tracks from the ROI Manager.

### Changed
- Detection runs entirely on `ImageProcessor`s (no temporary on-screen images),
  removing the fast-clicking interference issues of the macro.
- Measurement and crop preserve all channels of multichannel hyperstacks.

### Notes
- The original macro is preserved under [`legacy/`](legacy/) for reference and
  reproducibility. It remains usable but is no longer actively developed.

## Legacy (macro) — pre-3.0.0

The ImageJ macro version provided:
- Auto / Semi-auto / Manual tracking
- Review & Fix
- Measure & Export (shape + intensity)
- Re-crop from existing ROIs

See [`legacy/ChikoChikoMachine.ijm`](legacy/ChikoChikoMachine.ijm).
