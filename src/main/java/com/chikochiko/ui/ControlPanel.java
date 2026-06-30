package com.chikochiko.ui;

import com.chikochiko.core.ImageAccess;
import com.chikochiko.core.OverlayRenderer;
import com.chikochiko.core.Settings;
import com.chikochiko.core.Track;
import com.chikochiko.core.TrackModel;
import com.chikochiko.core.TrackPoint;
import com.chikochiko.engine.CropEngine;
import com.chikochiko.engine.MeasureEngine;
import com.chikochiko.engine.ReviewEngine;
import com.chikochiko.engine.TrackingEngine;

import ij.IJ;
import ij.ImagePlus;
import ij.WindowManager;
import ij.process.AutoThresholder;
import ij.plugin.frame.RoiManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.TitledBorder;
import java.awt.*;

/**
 * Non-modal control panel: the hub for all ChikoChikoMachine operations.
 * Parameters can be adjusted live without restarting the plugin.
 */
public class ControlPanel extends JFrame
        implements TrackingEngine.Listener, ReviewEngine.Listener {

    private final Settings settings = new Settings();

    private ImagePlus imp;
    private ImageAccess access;
    private TrackModel model = new TrackModel();
    private OverlayRenderer overlay;
    private TrackingEngine tracker;
    private ReviewEngine reviewer;

    // --- UI fields ---
    private JComboBox<String> imageCombo;
    private JComboBox<String> channelCombo;
    private JRadioButton modeAuto, modeSemi, modeManual;
    private JSpinner roiSizeSpin, cellDiamSpin, maxDispSpin;
    private JComboBox<String> appearanceCombo;
    private JComboBox<AutoThresholder.Method> threshCombo;
    private JCheckBox morphOpenCheck, measureAllChCheck;
    private JCheckBox showMarkerCheck, showPathCheck, autoCropCheck, saveContourCheck;
    private JLabel statusLabel, cellCountLabel;
    private JButton startBtn, addCellBtn, undoBtn, stopBtn;

    public ControlPanel() {
        super("ChikoChikoMachine v3");
        buildUI();
        refreshImageList();
        bindImage();
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        pack();
        setLocationRelativeTo(null);
    }

    // ============================================================
    //  UI construction
    // ============================================================
    private void buildUI() {
        JPanel root = new JPanel();
        root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));
        root.setBorder(new EmptyBorder(12, 8, 8, 8));

        root.add(buildImagePanel());
        root.add(Box.createVerticalStrut(6));
        root.add(buildModePanel());
        root.add(Box.createVerticalStrut(6));
        root.add(buildParamPanel());
        root.add(Box.createVerticalStrut(6));
        root.add(buildDetectionPanel());
        root.add(Box.createVerticalStrut(6));
        root.add(buildDisplayPanel());
        root.add(Box.createVerticalStrut(6));
        root.add(buildActionPanel());
        root.add(Box.createVerticalStrut(6));
        root.add(buildPostPanel());
        root.add(Box.createVerticalStrut(6));
        root.add(buildStatusPanel());

        setContentPane(new JScrollPane(root,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER));
    }

    private JPanel titled(String title) {
        JPanel p = new JPanel();
        p.setBorder(new TitledBorder(title));
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        return p;
    }

    private JPanel buildImagePanel() {
        JPanel p = titled("Image & Channel");
        p.setLayout(new GridBagLayout());
        GridBagConstraints g = gbc();

        g.gridx = 0; g.gridy = 0;
        p.add(new JLabel("Image:"), g);
        imageCombo = new JComboBox<>();
        imageCombo.addActionListener(e -> bindImage());
        g.gridx = 1; g.weightx = 1;
        p.add(imageCombo, g);
        JButton refresh = new JButton("\u21BB");
        refresh.setMargin(new Insets(0, 4, 0, 4));
        refresh.addActionListener(e -> { refreshImageList(); bindImage(); });
        g.gridx = 2; g.weightx = 0;
        p.add(refresh, g);

        g.gridx = 0; g.gridy = 1; g.weightx = 0;
        p.add(new JLabel("Tracking channel:"), g);
        channelCombo = new JComboBox<>();
        channelCombo.addActionListener(e -> {
            int idx = channelCombo.getSelectedIndex();
            if (idx >= 0) settings.trackingChannel = idx + 1;
            previewChannel();
        });
        g.gridx = 1; g.weightx = 1;
        p.add(channelCombo, g);
        return p;
    }

    private JPanel buildModePanel() {
        JPanel p = titled("Tracking Mode");
        p.setLayout(new GridLayout(1, 3));
        modeAuto = new JRadioButton("Auto-track");
        modeSemi = new JRadioButton("Semi-auto");
        modeManual = new JRadioButton("Manual");
        ButtonGroup bg = new ButtonGroup();
        bg.add(modeAuto); bg.add(modeSemi); bg.add(modeManual);
        switch (settings.trackMode) {
            case AUTO: modeAuto.setSelected(true); break;
            case SEMI_AUTO: modeSemi.setSelected(true); break;
            case MANUAL: modeManual.setSelected(true); break;
        }
        modeAuto.addActionListener(e -> settings.trackMode = Settings.TrackMode.AUTO);
        modeSemi.addActionListener(e -> settings.trackMode = Settings.TrackMode.SEMI_AUTO);
        modeManual.addActionListener(e -> settings.trackMode = Settings.TrackMode.MANUAL);
        p.add(modeAuto); p.add(modeSemi); p.add(modeManual);
        return p;
    }

    private JPanel buildParamPanel() {
        JPanel p = titled("Geometry");
        p.setLayout(new GridBagLayout());
        GridBagConstraints g = gbc();

        roiSizeSpin = spinner(settings.roiSize, 10, 4096, 2);
        cellDiamSpin = spinner(settings.cellDiameter, 3, 2048, 1);
        maxDispSpin = spinner(settings.maxDisplacement, 1, 2048, 1);

        addRow(p, g, 0, "Crop size (px):", roiSizeSpin,
                "Square output size, cell centered");
        addRow(p, g, 1, "Cell diameter (px):", cellDiamSpin,
                "Approx. cell size for detection");
        addRow(p, g, 2, "Max displacement (px):", maxDispSpin,
                "Max movement/frame for auto-track");
        return p;
    }

    private JPanel buildDetectionPanel() {
        JPanel p = titled("Detection");
        p.setLayout(new GridBagLayout());
        GridBagConstraints g = gbc();

        appearanceCombo = new JComboBox<>(new String[]{
                "Bright cells (fluorescence)", "Dark cells (brightfield)"});
        appearanceCombo.setSelectedIndex(settings.brightCells ? 0 : 1);
        appearanceCombo.addActionListener(e ->
                settings.brightCells = appearanceCombo.getSelectedIndex() == 0);

        threshCombo = new JComboBox<>(AutoThresholder.Method.values());
        threshCombo.setSelectedItem(settings.thresholdMethod);
        threshCombo.addActionListener(e ->
                settings.thresholdMethod = (AutoThresholder.Method) threshCombo.getSelectedItem());

        morphOpenCheck = new JCheckBox("Morphological open (noise removal)", settings.morphologicalOpen);
        morphOpenCheck.addActionListener(e -> settings.morphologicalOpen = morphOpenCheck.isSelected());

        g.gridx = 0; g.gridy = 0; p.add(new JLabel("Appearance:"), g);
        g.gridx = 1; g.weightx = 1; p.add(appearanceCombo, g);
        g.gridx = 0; g.gridy = 1; g.weightx = 0; p.add(new JLabel("Threshold:"), g);
        g.gridx = 1; g.weightx = 1; p.add(threshCombo, g);
        g.gridx = 0; g.gridy = 2; g.gridwidth = 2; p.add(morphOpenCheck, g);
        return p;
    }

    private JPanel buildDisplayPanel() {
        JPanel p = titled("Display");
        p.setLayout(new GridLayout(0, 2));
        showMarkerCheck = new JCheckBox("Centroid markers", settings.showCentroidMarker);
        showPathCheck = new JCheckBox("Track path", settings.showTrackPath);
        autoCropCheck = new JCheckBox("Auto-crop after track", settings.autoCropAfterTracking);
        showMarkerCheck.addActionListener(e -> {
            settings.showCentroidMarker = showMarkerCheck.isSelected(); refreshOverlay();
        });
        showPathCheck.addActionListener(e -> {
            settings.showTrackPath = showPathCheck.isSelected(); refreshOverlay();
        });
        autoCropCheck.addActionListener(e ->
                settings.autoCropAfterTracking = autoCropCheck.isSelected());
        p.add(showMarkerCheck); p.add(showPathCheck); p.add(autoCropCheck);
        return p;
    }

    private JPanel buildActionPanel() {
        JPanel p = titled("Tracking");
        p.setLayout(new GridLayout(0, 2, 4, 4));
        startBtn = new JButton("Start / New cell");
        addCellBtn = new JButton("Add another cell");
        undoBtn = new JButton("Undo last point");
        stopBtn = new JButton("Stop");
        startBtn.addActionListener(e -> startTracking());
        addCellBtn.addActionListener(e -> startTracking());
        undoBtn.addActionListener(e -> { if (tracker != null) tracker.undoLastPoint(); });
        stopBtn.addActionListener(e -> { if (tracker != null) tracker.stop(); });
        p.add(startBtn); p.add(addCellBtn); p.add(undoBtn); p.add(stopBtn);
        return p;
    }

    private JPanel buildPostPanel() {
        JPanel p = titled("Review / Measure / Crop");
        p.setLayout(new GridLayout(0, 2, 4, 4));

        measureAllChCheck = new JCheckBox("Measure all channels", settings.measureAllChannels);
        measureAllChCheck.addActionListener(e ->
                settings.measureAllChannels = measureAllChCheck.isSelected());
        saveContourCheck = new JCheckBox("Save contour ROIs", settings.saveContourRois);
        saveContourCheck.addActionListener(e ->
                settings.saveContourRois = saveContourCheck.isSelected());

        JButton reviewBtn = new JButton("Review & Fix");
        JButton measureBtn = new JButton("Measure & Export");
        JButton cropBtn = new JButton("Crop movie");
        JButton loadRoiBtn = new JButton("Load from ROI Mgr");
        JButton saveRoiBtn = new JButton("Push to ROI Mgr");
        JButton clearBtn = new JButton("Clear tracks");

        reviewBtn.addActionListener(e -> startReview());
        measureBtn.addActionListener(e -> runMeasure());
        cropBtn.addActionListener(e -> runCrop());
        loadRoiBtn.addActionListener(e -> loadFromRoiManager());
        saveRoiBtn.addActionListener(e -> pushToRoiManager());
        clearBtn.addActionListener(e -> clearTracks());

        p.add(measureAllChCheck); p.add(saveContourCheck);
        p.add(reviewBtn); p.add(measureBtn);
        p.add(cropBtn); p.add(clearBtn);
        p.add(loadRoiBtn); p.add(saveRoiBtn);
        return p;
    }

    private JPanel buildStatusPanel() {
        JPanel p = titled("Status");
        p.setLayout(new BorderLayout());
        cellCountLabel = new JLabel("Cells: 0   Points: 0");
        statusLabel = new JLabel("Ready.");
        statusLabel.setBorder(new EmptyBorder(4, 0, 0, 0));
        p.add(cellCountLabel, BorderLayout.NORTH);
        p.add(statusLabel, BorderLayout.CENTER);
        return p;
    }

    // ============================================================
    //  Helpers
    // ============================================================
    private GridBagConstraints gbc() {
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(2, 4, 2, 4);
        g.fill = GridBagConstraints.HORIZONTAL;
        g.anchor = GridBagConstraints.WEST;
        return g;
    }

    private JSpinner spinner(int val, int min, int max, int step) {
        JSpinner sp = new JSpinner(new SpinnerNumberModel(val, min, max, step));
        return sp;
    }

    private void addRow(JPanel p, GridBagConstraints g, int row, String label,
                        JComponent field, String hint) {
        g.gridx = 0; g.gridy = row; g.weightx = 0;
        p.add(new JLabel(label), g);
        g.gridx = 1; g.weightx = 1;
        p.add(field, g);
        g.gridx = 2; g.weightx = 0;
        JLabel h = new JLabel(hint);
        h.setFont(h.getFont().deriveFont(Font.ITALIC, 10f));
        h.setForeground(Color.GRAY);
        p.add(h, g);
    }

    private void pullSettingsFromUI() {
        settings.roiSize = (Integer) roiSizeSpin.getValue();
        settings.cellDiameter = (Integer) cellDiamSpin.getValue();
        settings.maxDisplacement = (Integer) maxDispSpin.getValue();
        settings.save();
    }

    // ============================================================
    //  Image binding & channel
    // ============================================================
    private void refreshImageList() {
        imageCombo.removeAllItems();
        int[] ids = WindowManager.getIDList();
        if (ids != null) {
            for (int id : ids) {
                ImagePlus i = WindowManager.getImage(id);
                if (i != null) imageCombo.addItem(i.getTitle());
            }
        }
        ImagePlus cur = WindowManager.getCurrentImage();
        if (cur != null) imageCombo.setSelectedItem(cur.getTitle());
    }

    private void bindImage() {
        String title = (String) imageCombo.getSelectedItem();
        if (title == null) { imp = null; return; }
        imp = WindowManager.getImage(title);
        if (imp == null) return;
        access = new ImageAccess(imp);
        overlay = new OverlayRenderer(imp, settings);
        rebuildChannelCombo();
        setStatus("Bound to: " + title + "  (" + access.channelCount() + " channel(s), "
                + access.frameCount() + " frames)");
    }

    private void rebuildChannelCombo() {
        channelCombo.removeAllItems();
        int n = access.channelCount();
        for (int c = 1; c <= n; c++) channelCombo.addItem("Channel " + c);
        if (settings.trackingChannel > n) settings.trackingChannel = 1;
        channelCombo.setSelectedIndex(settings.trackingChannel - 1);
        channelCombo.setEnabled(n > 1);
        measureAllChCheck.setEnabled(n > 1);
    }

    private void previewChannel() {
        if (imp != null && access != null) {
            access.setPosition(settings.trackingChannel, Math.max(imp.getT(), 1));
        }
    }

    private void refreshOverlay() {
        if (overlay != null) overlay.render(model, imp != null ? imp.getT() : -1);
    }

    // ============================================================
    //  Actions
    // ============================================================
    private void startTracking() {
        if (!ensureImage()) return;
        pullSettingsFromUI();
        if (reviewer != null && reviewer.isActive()) reviewer.stop();
        tracker = new TrackingEngine(imp, settings, model, overlay);
        tracker.setListener(this);
        tracker.startNewCell();
        updateCounts();
    }

    private void startReview() {
        if (!ensureImage()) return;
        if (model.totalPoints() == 0) {
            // try loading from ROI manager
            loadFromRoiManager();
        }
        if (model.totalPoints() == 0) {
            IJ.error("ChikoChikoMachine", "No tracks to review. Track cells first.");
            return;
        }
        pullSettingsFromUI();
        if (tracker != null && tracker.isActive()) tracker.stop();
        reviewer = new ReviewEngine(imp, settings, model, overlay);
        reviewer.setListener(this);
        reviewer.start();
    }

    private void runMeasure() {
        if (!ensureImage()) return;
        if (model.totalPoints() == 0) loadFromRoiManager();
        if (model.totalPoints() == 0) {
            IJ.error("ChikoChikoMachine", "No tracks to measure.");
            return;
        }
        pullSettingsFromUI();
        new MeasureEngine(imp, settings).measure(model);
        setStatus("Measurement complete. See Results window.");
    }

    private void runCrop() {
        if (!ensureImage()) return;
        if (model.totalPoints() == 0) loadFromRoiManager();
        if (model.totalPoints() == 0) {
            IJ.error("ChikoChikoMachine", "No tracks to crop.");
            return;
        }
        pullSettingsFromUI();
        new CropEngine(imp, settings).cropAll(model);
        setStatus("Crop complete.");
    }

    private void loadFromRoiManager() {
        RoiManager rm = RoiManager.getInstance();
        if (rm == null || rm.getCount() == 0) {
            setStatus("ROI Manager is empty.");
            return;
        }
        model = TrackModel.fromRoiManager(rm);
        refreshOverlay();
        updateCounts();
        setStatus("Loaded " + model.tracks.size() + " cell(s) from ROI Manager.");
    }

    private void pushToRoiManager() {
        if (model.totalPoints() == 0) {
            setStatus("No tracks to push.");
            return;
        }
        pullSettingsFromUI();
        RoiManager rm = RoiManager.getRoiManager();
        model.exportToRoiManager(rm, settings.roiSize);
        setStatus("Pushed " + model.totalPoints() + " ROIs to ROI Manager.");
    }

    private void clearTracks() {
        model.clear();
        if (overlay != null) overlay.clear();
        updateCounts();
        setStatus("Tracks cleared.");
    }

    private boolean ensureImage() {
        if (imp == null) bindImage();
        if (imp == null) {
            IJ.error("ChikoChikoMachine", "Open an image and select it first.");
            return false;
        }
        if (WindowManager.getImage(imp.getTitle()) == null) {
            refreshImageList();
            bindImage();
        }
        return imp != null;
    }

    private void updateCounts() {
        cellCountLabel.setText("Cells: " + model.tracks.size()
                + "   Points: " + model.totalPoints());
    }

    private void setStatus(String msg) {
        statusLabel.setText(msg);
    }

    // ============================================================
    //  Listener callbacks
    // ============================================================
    @Override
    public void onPointAdded(Track track, TrackPoint pt) {
        updateCounts();
    }

    @Override
    public void onCellFinished(Track track) {
        updateCounts();
        pushToRoiManager();
        if (settings.autoCropAfterTracking) {
            ImagePlus out = new CropEngine(imp, settings).cropTrack(track);
            if (out != null) out.show();
        }
    }

    @Override
    public void onTrackingStopped() {
        setStatus("Tracking stopped.");
    }

    @Override
    public void onReviewProgress(int index, int total, Track track, TrackPoint pt) {
        setStatus("Reviewing " + index + "/" + total + " (Cell " + track.id
                + ", T" + pt.frame + ")");
    }

    @Override
    public void onReviewFinished(int fixedCount) {
        updateCounts();
        pushToRoiManager();
        setStatus("Review finished. Fixed " + fixedCount + " point(s).");
    }

    @Override
    public void onStatus(String msg) {
        setStatus(msg);
    }

    @Override
    public void dispose() {
        if (tracker != null) tracker.stop();
        if (reviewer != null) reviewer.stop();
        settings.save();
        super.dispose();
    }
}
