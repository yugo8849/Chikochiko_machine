package com.chikochiko.engine;

import com.chikochiko.core.CellDetector;
import com.chikochiko.core.DetectionResult;
import com.chikochiko.core.ImageAccess;
import com.chikochiko.core.OverlayRenderer;
import com.chikochiko.core.Settings;
import com.chikochiko.core.Track;
import com.chikochiko.core.TrackModel;
import com.chikochiko.core.TrackPoint;

import ij.IJ;
import ij.ImagePlus;
import ij.gui.ImageCanvas;
import ij.process.ImageProcessor;

import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * Steps through all track points in order. Right-click accepts and advances,
 * left-click re-detects at the clicked position (fix), Shift+right-click ends.
 */
public class ReviewEngine extends MouseAdapter {

    public interface Listener {
        void onReviewProgress(int index, int total, Track track, TrackPoint pt);
        void onReviewFinished(int fixedCount);
        void onStatus(String msg);
    }

    private final ImagePlus imp;
    private final ImageAccess access;
    private final Settings s;
    private final TrackModel model;
    private final CellDetector detector;
    private final OverlayRenderer overlay;
    private Listener listener;

    private final List<TrackPoint> flat = new ArrayList<>();
    private final List<Track> flatOwner = new ArrayList<>();
    private int index = 0;
    private int fixedCount = 0;
    private boolean active = false;
    private ImageCanvas canvas;

    public ReviewEngine(ImagePlus imp, Settings s, TrackModel model, OverlayRenderer overlay) {
        this.imp = imp;
        this.access = new ImageAccess(imp);
        this.s = s;
        this.model = model;
        this.detector = new CellDetector(s);
        this.overlay = overlay;
    }

    public void setListener(Listener l) {
        this.listener = l;
    }

    public boolean isActive() {
        return active;
    }

    public void start() {
        flat.clear();
        flatOwner.clear();
        for (Track t : model.tracks) {
            for (TrackPoint p : t.points) {
                flat.add(p);
                flatOwner.add(t);
            }
        }
        if (flat.isEmpty()) {
            IJ.error("ChikoChikoMachine", "No track points to review.");
            return;
        }
        index = Math.max(0, Math.min(flat.size() - 1, s.reviewStartIndex - 1));
        fixedCount = 0;
        canvas = imp.getCanvas();
        if (canvas == null) {
            IJ.error("ChikoChikoMachine", "No image canvas available.");
            return;
        }
        canvas.addMouseListener(this);
        active = true;
        showCurrent(false);
    }

    public void stop() {
        active = false;
        if (canvas != null) canvas.removeMouseListener(this);
        overlay.render(model, -1);
        if (listener != null) listener.onReviewFinished(fixedCount);
    }

    private void showCurrent(boolean fixed) {
        TrackPoint p = flat.get(index);
        Track t = flatOwner.get(index);
        access.setPosition(s.trackingChannel, p.frame);
        overlay.renderReview(model, t, p, fixed);
        String msg = "Review " + (index + 1) + "/" + flat.size()
                + "  Cell " + t.id + " T" + p.frame
                + "  (right=OK, left=fix, Shift+right=end)";
        IJ.showStatus(msg);
        if (listener != null) listener.onReviewProgress(index + 1, flat.size(), t, p);
    }

    @Override
    public void mousePressed(MouseEvent e) {
        if (!active) return;
        boolean rightClick = (e.getButton() == MouseEvent.BUTTON3)
                || e.isPopupTrigger() || e.isMetaDown();

        if (rightClick && e.isShiftDown()) {
            stop();
            e.consume();
            return;
        }

        if (rightClick) {
            advance();
            e.consume();
            return;
        }

        // Left-click: fix at clicked position
        int x = canvas.offScreenX(e.getX());
        int y = canvas.offScreenY(e.getY());
        fixAt(x, y);
        e.consume();
    }

    private void fixAt(int clickX, int clickY) {
        TrackPoint p = flat.get(index);
        ImageProcessor ip = access.getProcessor(s.trackingChannel, p.frame);
        DetectionResult det = detector.detect(ip, clickX, clickY, s.firstClickSearchRadius());
        if (det.found) {
            p.cx = det.cx;
            p.cy = det.cy;
            p.contour = det.contour;
        } else {
            // fall back to raw click position
            p.cx = clickX;
            p.cy = clickY;
            p.contour = null;
        }
        fixedCount++;
        showCurrent(true);
    }

    private void advance() {
        if (index >= flat.size() - 1) {
            stop();
            return;
        }
        index++;
        showCurrent(false);
    }
}
