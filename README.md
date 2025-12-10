# ChikoChikoMachine v2

An enhanced ImageJ macro for manual cell tracking in timelapse images.

## Features

- **Shape Detection Mode**: Automatically detects object contours at click position using the Wand tool
- **Oval ROI Mode**: Classic mode that creates circular ROIs centered at click position
- **Auto Bit-Depth Handling**: Automatically adjusts Wand tolerance for 8-bit, 16-bit, and 32-bit images
- **Centroid Calculation**: Calculates and displays the centroid of detected objects
- **Auto Slice Advancement**: Automatically moves to the next slice after each click

## Installation

1. Download `ChikoChikoMachine_v2.ijm`
2. Place it in your ImageJ/Fiji plugins folder, or
3. Open it directly via `Plugins > Macros > Run...`

## Usage

1. Open a timelapse image stack in ImageJ/Fiji
   - For multi-channel images, use `Image > Color > Split Channels` first
2. Run the macro
3. Configure settings in the dialog:
   - **Detection mode**: Shape detection or Oval ROI
   - **Wand tolerance**: Sensitivity for object detection (0-100%)
   - **Oval ROI radius**: Size of circular ROI in classic mode
   - **Auto-advance**: Automatically move to next slice
   - **Mark position**: Draw marker at click/centroid position
4. **Left-click** on objects to create ROIs
5. **Right-click** to exit the macro

## Settings

| Parameter | Description | Default |
|-----------|-------------|---------|
| Wand tolerance | Object detection sensitivity (% of intensity range) | 10% |
| Oval ROI radius | Radius for circular ROI mode (pixels) | 40 |
| Auto-advance | Move to next slice after click | On |
| Mark position | Draw marker at detected position | On |

## Tips

### For Shape Detection Mode
- Adjust **Wand tolerance** based on your image contrast:
  - Lower values (5-10%): For high-contrast images
  - Higher values (15-25%): For low-contrast images
- Pre-processing can improve detection:
  - `Process > Enhance Contrast`
  - `Process > Filters > Gaussian Blur`
  - `Image > Adjust > Threshold` (for binary segmentation)

### Saving Results
- Save ROIs: `ROI Manager > More > Save`
- Measure ROIs: `ROI Manager > Measure`
- Export measurements as CSV for further analysis

## Requirements

- ImageJ 1.53+ or Fiji

## License

MIT License - see [LICENSE](LICENSE) file for details.

## Author

Yuhei Goto

## Changelog

### v2.0
- Added shape detection mode using Wand tool
- Added automatic bit-depth detection and tolerance scaling
- Added centroid calculation and display
- Added configuration dialog
- Added status bar feedback

### v1.0
- Initial release with basic oval ROI creation
