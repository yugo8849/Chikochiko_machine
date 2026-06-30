package com.chikochiko.core;

import ij.gui.PolygonRoi;
import ij.gui.Roi;
import ij.gui.Wand;
import ij.measure.Measurements;
import ij.process.ByteProcessor;
import ij.process.ImageProcessor;
import ij.process.ImageStatistics;

/**
 * Detects a single cell near a seed point using local thresholding
 * and boundary tracing (Wand). Mirrors the macro's detection logic
 * but runs entirely on ImageProcessors (no temporary on-screen images).
 */
public class CellDetector {

    private final Settings s;

    public CellDetector(Settings settings) {
        this.s = settings;
    }

    /**
     * Detect a cell near (seedX, seedY) in global image coordinates.
     *
     * @param ip           processor of the tracking channel/frame (full image)
     * @param seedX        global x to search around
     * @param seedY        global y to search around
     * @param searchRadius half-size of the local search window
     */
    public DetectionResult detect(ImageProcessor ip, int seedX, int seedY, int searchRadius) {
        int imgW = ip.getWidth();
        int imgH = ip.getHeight();

        int x0 = seedX - searchRadius;
        int y0 = seedY - searchRadius;
        int w = searchRadius * 2;
        int h = searchRadius * 2;
        if (x0 < 0) { w += x0; x0 = 0; }
        if (y0 < 0) { h += y0; y0 = 0; }
        if (x0 + w > imgW) w = imgW - x0;
        if (y0 + h > imgH) h = imgH - y0;
        if (w <= 2 || h <= 2) return DetectionResult.notFound();

        // --- Crop local region ---
        ip.setRoi(x0, y0, w, h);
        ImageProcessor local = ip.crop();
        ip.resetRoi();

        // --- Threshold -> binary mask (foreground = 255) ---
        ByteProcessor mask = makeMask(local);

        // --- Seed in local coordinates ---
        int lsx = seedX - x0;
        int lsy = seedY - y0;
        lsx = Math.max(0, Math.min(w - 1, lsx));
        lsy = Math.max(0, Math.min(h - 1, lsy));

        // --- Find a foreground seed pixel (spiral out if needed) ---
        int[] seed = findForegroundSeed(mask, lsx, lsy);
        if (seed == null) return DetectionResult.notFound();

        // --- Trace outline with Wand ---
        Wand wand = new Wand(mask);
        wand.autoOutline(seed[0], seed[1], 128.0, 255.0, Wand.EIGHT_CONNECTED);
        if (wand.npoints < 3) return DetectionResult.notFound();

        // Build polygon in GLOBAL coordinates
        int[] gx = new int[wand.npoints];
        int[] gy = new int[wand.npoints];
        for (int i = 0; i < wand.npoints; i++) {
            gx[i] = wand.xpoints[i] + x0;
            gy[i] = wand.ypoints[i] + y0;
        }
        PolygonRoi contour = new PolygonRoi(gx, gy, wand.npoints, Roi.TRACED_ROI);

        // --- Geometric centroid + area via statistics on the mask ---
        PolygonRoi localContour = new PolygonRoi(wand.xpoints.clone(), wand.ypoints.clone(),
                wand.npoints, Roi.TRACED_ROI);
        mask.setRoi(localContour);
        ImageStatistics stats = ImageStatistics.getStatistics(
                mask, Measurements.AREA + Measurements.CENTROID, null);
        mask.resetRoi();

        double area = stats.pixelCount; // pixels
        double minArea = expectedArea() * 0.1;
        double maxArea = expectedArea() * 5.0;
        if (area < minArea || area > maxArea) {
            return DetectionResult.notFound();
        }

        double gcx = stats.xCentroid + x0;
        double gcy = stats.yCentroid + y0;
        return DetectionResult.of(gcx, gcy, contour, area);
    }

    private double expectedArea() {
        double r = s.cellDiameter / 2.0;
        return Math.PI * r * r;
    }

    /** Threshold the local region and return a binary mask (255 = cell). */
    private ByteProcessor makeMask(ImageProcessor local) {
        ImageProcessor t = local.duplicate();
        // darkBackground = true when cells are bright on dark background
        t.setAutoThreshold(s.thresholdMethod, s.brightCells, ImageProcessor.NO_LUT_UPDATE);
        ByteProcessor mask = (ByteProcessor) t.createMask(); // 255 inside threshold
        if (s.morphologicalOpen) {
            mask.erode(1, 0);
            mask.dilate(1, 0);
        }
        return mask;
    }

    /** Return [x,y] of nearest foreground pixel to (sx,sy), spiraling outward. */
    private int[] findForegroundSeed(ByteProcessor mask, int sx, int sy) {
        if (mask.get(sx, sy) >= 128) return new int[]{sx, sy};
        int w = mask.getWidth();
        int h = mask.getHeight();
        int maxR = Math.max(w, h);
        for (int r = 1; r < maxR; r++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dx = -r; dx <= r; dx++) {
                    if (Math.abs(dx) != r && Math.abs(dy) != r) continue; // ring only
                    int x = sx + dx;
                    int y = sy + dy;
                    if (x < 0 || x >= w || y < 0 || y >= h) continue;
                    if (mask.get(x, y) >= 128) return new int[]{x, y};
                }
            }
        }
        return null;
    }
}
