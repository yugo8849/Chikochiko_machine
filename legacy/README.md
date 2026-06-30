# Legacy — ImageJ macro version

This folder contains the original **ImageJ macro** version of ChikoChikoMachine
(`ChikoChikoMachine.ijm`), kept for reference and reproducibility.

> ⚠️ The macro is no longer actively developed. For new work, please use the
> Fiji **plugin** version (see the [main README](../README.md)). The plugin adds
> a graphical control panel, multi-cell tracking, multichannel support and live
> parameter adjustment.

## Running the macro

1. In Fiji: `Plugins > Macros > Run...` and select `ChikoChikoMachine.ijm`.
2. Or paste it into the Script Editor (`File > New > Script`, language: ImageJ Macro) and Run.

## Modes (macro)

- New tracking (Auto / Semi-auto / Manual)
- Review & Fix existing ROIs
- Measure & Export (shape + intensity)
- Re-crop from existing ROIs (change size only)

ROI naming used by the macro: `S0001_C123_456` or `T0001_C123_456`
(`frame_centroidX_centroidY`). The plugin can still load these names.

---

これは旧**マクロ版**です（参照・再現性のために保存）。新しい解析にはプラグイン版の
使用を推奨します。詳細はリポジトリ直下の [README](../README.md) を参照してください。
