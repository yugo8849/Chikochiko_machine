# ChikoChikoMachine

A Fiji/ImageJ tool for **cell-centered tracking, review, measurement and cropping**
of time-lapse images.

Track a moving cell across frames and generate a cropped movie where the cell of
interest is always centered — then measure its shape and intensity over time.

The current release is a **Fiji plugin** with a graphical control panel
(multi-cell tracking, multichannel support, live parameter adjustment). The
original ImageJ **macro** version is preserved under [`legacy/`](legacy/).

![Control panel](docs/control_panel.png)

---

## Features

- **Non-modal control panel** — adjust parameters and switch operations without restarting.
- **Tracking channel selection** — for multichannel hyperstacks, pick which channel drives detection; intensity can be measured on all channels.
- **Three tracking modes**
  - *Auto-track*: click the cell once on the first frame → all frames tracked.
  - *Semi-auto*: click each frame → nearest cell centroid auto-detected.
  - *Manual*: click position = ROI center (no detection).
- **Multi-cell tracking** — several cells, each with its own colored track and ID.
- **Track-path overlay**, **Undo last point**, **settings persistence**.
- **Review & Fix** — step through points; right = OK, left = fix at click, Shift+right = end.
- **Measure & Export** — per-frame cell outline → shape (Area, Perimeter, Circularity, AspectRatio, Roundness, Solidity, Feret, MinFeret) and intensity (Mean, StdDev, Min, Max, IntDen) into a Results table.
- **Crop movie** — cell-centered output, all channels preserved.
- **ROI Manager sync** — push tracks to / load tracks from the ROI Manager.

---

## Install

**From a release jar.** Download `ChikoChikoMachine_v3.jar` from the
[Releases](https://github.com/yugo8849/Chikochiko_machine/releases) page, drop it into
`Fiji.app/plugins/`, and restart Fiji. The commands appear under
`Plugins > Tracking > ChikoChikoMachine v3`.

> Built for Java 8 bytecode, compatible with the Java 8 runtime that Fiji ships with.

---

## Quick start

1. Open a time-lapse stack or hyperstack.
2. Launch the plugin; select the **Image** and (for multichannel) the **Tracking channel**.
3. Choose a tracking mode and click **Start / New cell**.
4. Click the cell on the image (right-click finishes a cell).
5. Use **Add another cell** for more cells, **Review & Fix** to correct errors,
   then **Measure & Export** and/or **Crop movie**.

### 日本語クイックスタート

1. 時間経過スタック／ハイパースタックを開く
2. プラグイン起動 → **Image** と（マルチチャンネルなら）**Tracking channel** を選択
3. モードを選んで **Start / New cell** をクリック
4. 画像上で細胞をクリック（右クリックで1細胞の追跡終了）
5. 複数細胞は **Add another cell**、誤検出は **Review & Fix** で修正、
   その後 **Measure & Export** や **Crop movie** を実行

パラメータの目安：
- **Crop size** … 出力動画のサイズ
- **Cell diameter** … 細胞のおよその直径
- **Max displacement** … 1フレームの最大移動量（速い細胞は大きめ、密なら小さめ）
- **Appearance** … 蛍光は Bright、明視野は Dark

詳細は [`docs/manual_ja.docx`](docs/manual_ja.docx) を参照。

---

## Build from source

### Maven (recommended)

```bash
mvn clean package
# -> target/ChikoChikoMachine_v3-3.0.0.jar
```

### Plain javac (no Maven)

```bash
./build.sh /path/to/Fiji.app/jars/ij-1.54x.jar
# -> ChikoChikoMachine_v3.jar
```

---

## Project layout

```
.
├── src/main/java/com/chikochiko/   plugin source
│   ├── core/      Settings, CellDetector, TrackModel, ImageAccess, OverlayRenderer
│   ├── engine/    Tracking / Review / Measure / Crop engines
│   └── ui/        ControlPanel (the GUI hub)
├── dist/          prebuilt JAR (ready to drop into Fiji)
├── docs/          screenshot + Japanese manual
├── legacy/        original ImageJ macro version
├── pom.xml        Maven build
└── build.sh       Maven-free build
```

---

## ROI naming

ROIs pushed to the ROI Manager are named:

```
C01_T0001_X0123_Y0456
 │    │     │     └ centroid Y
 │    │     └ centroid X
 │    └ frame (time index)
 └ cell id
```

Legacy macro names (`S0001_C123_456` / `T0001_C123_456`) are also recognized when loading.

---

## License

MIT — see [LICENSE](LICENSE).

## Author

Yuhei Goto ([@yugo8849](https://github.com/yugo8849)), Kyoto University.
