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

/**
 * Interactive, mouse-driven tracking. Detection runs on the user-selected
 * tracking channel. Supports auto-track (one click), semi-auto (click each
 * frame, auto-detect centroid) and manual (click = centroid).
 */
public class TrackingEngine extends MouseAdapter {

    public interface Listener {
        void onPointAdded(Track track, TrackPoint pt);
        void onCellFinished(Track track);
        void onTrackingStopped();
        void onStatus(String msg);
    }

    private final ImagePlus imp;
    private final ImageAccess access;
    private final Settings s;
    private final TrackModel model;
    private final CellDetector detector;
    private final OverlayRenderer overlay;
    private Listener listener;

    private boolean active = false;
    private int currentFrame;
    private int endFrame;
    private ImageCanvas canvas;

    public TrackingEngine(ImagePlus imp, Settings s, TrackModel model, OverlayRenderer overlay) {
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

    /** Begin a new cell track and listen for clicks. */
    public void startNewCell() {
        if (imp.getCanvas() == null) {
            IJ.error("ChikoChikoMachine", "No image canvas available.");
            return;
        }
        endFrame = s.endFrame > 0 ? s.endFrame : access.frameCount();
        currentFrame = Math.max(1, s.startFrame);

        model.newTrack();
        access.setPosition(s.trackingChannel, currentFrame);
        attach();
        active = true;
        status("Cell " + model.active().id + ": click the cell on frame " + currentFrame
                + "  (right-click = finish)");
    }

    /** Continue tracking an additional cell using the same settings. */
    public void addAnotherCell() {
        startNewCell();
    }

    public void stop() {
        active = false;
        detach();
        if (listener != null) listener.onTrackingStopped();
        status("Tracking stopped.");
    }

    public void undoLastPoint() {
        Track t = model.active();
        if (t != null && !t.isEmpty()) {
            t.removeLast();
            TrackPoint last = t.last();
            currentFrame = last != null ? last.frame + 1 : Math.max(1, s.startFrame);
            if (currentFrame > endFrame) currentFrame = endFrame;
            access.setPosition(s.trackingChannel, currentFrame);
            overlay.render(model, currentFrame);
            status("Undid last point. Now on frame " + currentFrame);
        }
    }

    private void attach() {
        canvas = imp.getCanvas();
        if (canvas != null) {
            removeOtherListeners();
            canvas.addMouseListener(this);
        }
    }

    private void detach() {
        if (canvas != null) canvas.removeMouseListener(this);
    }

    /** Avoid duplicate registration. */
    private void removeOtherListeners() {
        try {
            canvas.removeMouseListener(this);
        } catch (Exception ignored) {
        }
    }

    @Override
    public void mousePressed(MouseEvent e) {
        if (!active) return;
        int x = canvas.offScreenX(e.getX());
        int y = canvas.offScreenY(e.getY());

        boolean rightClick = (e.getButton() == MouseEvent.BUTTON3)
                || e.isPopupTrigger() || e.isMetaDown() || e.isControlDown();

        if (rightClick) {
            finishCurrentCell();
            e.consume();
            return;
        }

        // Left-click behavior depends on mode
        switch (s.trackMode) {
            case AUTO:
                seedAndAutoTrack(x, y);
                break;
            case SEMI_AUTO:
                detectAndAdvance(x, y);
                break;
            case MANUAL:
                manualAdvance(x, y);
                break;
        }
        e.consume();
    }

    // --- Mode implementations ---

    private void seedAndAutoTrack(int clickX, int clickY) {
        // First detect on the seed frame
        ImageProcessor ip = access.getProcessor(s.trackingChannel, currentFrame);
        DetectionResult det = detector.detect(ip, clickX, clickY, s.firstClickSearchRadius());
        if (!det.found) {
            status("No cell found at click. Try again or adjust parameters.");
            return;
        }
        addPoint(det.cx, det.cy, det.contour);

        // Auto-loop remaining frames in a background thread
        final double[] prev = {det.cx, det.cy};
        Thread worker = new Thread(() -> {
            int frame = currentFrame + 1;
            int stopped = endFrame;
            for (; frame <= endFrame; frame++) {
                ImageProcessor fip = access.getProcessor(s.trackingChannel, frame);
                int sr = s.autoSearchRadius();
                DetectionResult d = detector.detect(fip,
                        (int) Math.round(prev[0]), (int) Math.round(prev[1]), sr);
                if (!d.found) {
                    stopped = frame - 1;
                    break;
                }
                double disp = Math.hypot(d.cx - prev[0], d.cy - prev[1]);
                double useX, useY;
                if (disp <= s.maxDisplacement) {
                    useX = d.cx;
                    useY = d.cy;
                    prev[0] = d.cx;
                    prev[1] = d.cy;
                } else {
                    // movement too large: keep previous position (likely wrong cell)
                    useX = prev[0];
                    useY = prev[1];
                }
                final int f = frame;
                final double fx = useX, fy = useY;
                final Track tk = model.active();
                tk.add(new TrackPoint(f, fx, fy, d.contour));
                final int progressFrame = frame;
                IJ.showProgress(progressFrame - currentFrame, endFrame - currentFrame);
            }
            final int lastFrame = Math.min(stopped, endFrame);
            javax.swing.SwingUtilities.invokeLater(() -> {
                IJ.showProgress(1.0);
                access.setPosition(s.trackingChannel, Math.max(1, lastFrame));
                overlay.render(model, lastFrame);
                Track tk = model.active();
                status("Cell " + tk.id + ": auto-tracked " + tk.size() + " frames"
                        + (lastFrame < endFrame ? " (stopped at frame " + lastFrame + ")" : ""));
                if (listener != null) listener.onCellFinished(tk);
            });
        }, "ChikoChiko-AutoTrack");
        worker.start();
    }

    private void detectAndAdvance(int clickX, int clickY) {
        ImageProcessor ip = access.getProcessor(s.trackingChannel, currentFrame);
        DetectionResult det = detector.detect(ip, clickX, clickY, s.firstClickSearchRadius());
        if (!det.found) {
            status("No cell found at click on frame " + currentFrame + ". Try again.");
            return;
        }
        addPoint(det.cx, det.cy, det.contour);
        advance();
    }

    private void manualAdvance(int clickX, int clickY) {
        addPoint(clickX, clickY, null);
        advance();
    }

    private void addPoint(double cx, double cy, ij.gui.Roi contour) {
        Track t = model.ensureActive();
        TrackPoint pt = new TrackPoint(currentFrame, cx, cy, contour);
        t.add(pt);
        overlay.render(model, currentFrame);
        if (listener != null) listener.onPointAdded(t, pt);
    }

    private void advance() {
        if (currentFrame >= endFrame) {
            finishCurrentCell();
            return;
        }
        currentFrame++;
        access.setPosition(s.trackingChannel, currentFrame);
        status("Cell " + model.active().id + ": click on frame " + currentFrame
                + "  (right-click = finish)");
    }

    private void finishCurrentCell() {
        detach();
        active = false;
        Track t = model.active();
        overlay.render(model, currentFrame);
        if (t != null) {
            status("Cell " + t.id + " finished (" + t.size() + " frames).");
            if (listener != null) listener.onCellFinished(t);
        }
    }

    private void status(String msg) {
        IJ.showStatus(msg);
        if (listener != null) listener.onStatus(msg);
    }
}
