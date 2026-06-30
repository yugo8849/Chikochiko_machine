package com.chikochiko.core;

import ij.ImagePlus;
import ij.gui.Line;
import ij.gui.OvalRoi;
import ij.gui.Overlay;
import ij.gui.Roi;
import ij.gui.TextRoi;

import java.awt.Color;
import java.awt.Font;

/** Renders track paths, centroid markers and the current crop ROI as an overlay. */
public class OverlayRenderer {

    private final ImagePlus imp;
    private final Settings s;

    private static final Font LABEL_FONT = new Font("SansSerif", Font.BOLD, 12);

    public OverlayRenderer(ImagePlus imp, Settings s) {
        this.imp = imp;
        this.s = s;
    }

    /**
     * Rebuild the overlay for the model.
     *
     * @param model        all tracks
     * @param currentFrame frame currently displayed (for emphasis), or -1
     */
    public void render(TrackModel model, int currentFrame) {
        Overlay ov = new Overlay();
        int half = s.half();
        int mark = Math.max(4, s.cellDiameter / 6);

        for (Track t : model.tracks) {
            Color c = t.color;

            // Track path
            if (s.showTrackPath && t.size() > 1) {
                for (int i = 1; i < t.size(); i++) {
                    TrackPoint a = t.points.get(i - 1);
                    TrackPoint b = t.points.get(i);
                    Line ln = new Line(a.cx, a.cy, b.cx, b.cy);
                    ln.setStrokeColor(c);
                    ln.setStrokeWidth(1.0);
                    ov.add(ln);
                }
            }

            // Centroid markers + current-frame crop box
            for (TrackPoint p : t.points) {
                boolean current = (p.frame == currentFrame);

                if (s.showCentroidMarker) {
                    Line h = new Line(p.cx - mark, p.cy, p.cx + mark, p.cy);
                    Line v = new Line(p.cx, p.cy - mark, p.cx, p.cy + mark);
                    h.setStrokeColor(c);
                    v.setStrokeColor(c);
                    ov.add(h);
                    ov.add(v);
                }

                if (current) {
                    Roi box = new Roi((int) Math.round(p.cx) - half,
                            (int) Math.round(p.cy) - half, s.roiSize, s.roiSize);
                    box.setStrokeColor(c);
                    box.setStrokeWidth(1.5);
                    ov.add(box);

                    TextRoi label = new TextRoi(p.cx + half * 0.5, p.cy - half * 0.6,
                            "Cell " + t.id, LABEL_FONT);
                    label.setStrokeColor(c);
                    ov.add(label);
                }
            }
        }
        imp.setOverlay(ov);
    }

    /** Draw a single highlighted ROI (used in Review mode). */
    public void renderReview(TrackModel model, Track track, TrackPoint pt, boolean fixed) {
        Overlay ov = new Overlay();
        int half = s.half();
        int d = s.cellDiameter;
        Color c = fixed ? new Color(0x00C853) : new Color(0xFFD600);

        Roi box = new Roi((int) Math.round(pt.cx) - half,
                (int) Math.round(pt.cy) - half, s.roiSize, s.roiSize);
        box.setStrokeColor(c);
        box.setStrokeWidth(1.5);
        ov.add(box);

        OvalRoi circle = new OvalRoi(pt.cx - d / 2.0, pt.cy - d / 2.0, d, d);
        circle.setStrokeColor(c);
        ov.add(circle);

        Line h = new Line(pt.cx - 10, pt.cy, pt.cx + 10, pt.cy);
        Line v = new Line(pt.cx, pt.cy - 10, pt.cx, pt.cy + 10);
        h.setStrokeColor(c);
        v.setStrokeColor(c);
        ov.add(h);
        ov.add(v);

        TextRoi label = new TextRoi(pt.cx + 12, pt.cy - 24,
                "Cell " + track.id + "  T" + pt.frame, LABEL_FONT);
        label.setStrokeColor(c);
        ov.add(label);

        imp.setOverlay(ov);
    }

    public void clear() {
        imp.setOverlay(null);
    }
}
