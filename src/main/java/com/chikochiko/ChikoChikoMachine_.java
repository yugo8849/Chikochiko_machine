package com.chikochiko;

import com.chikochiko.ui.ControlPanel;

import ij.IJ;
import ij.plugin.PlugIn;

import javax.swing.SwingUtilities;

/**
 * ChikoChikoMachine v3 — cell-centered tracking, review, measurement and crop.
 *
 * Opens a non-modal control panel that serves as the hub for all operations.
 * Works on plain stacks and multichannel hyperstacks; the tracking channel
 * is user-selectable.
 */
public class ChikoChikoMachine_ implements PlugIn {

    @Override
    public void run(String arg) {
        SwingUtilities.invokeLater(() -> {
            try {
                ControlPanel panel = new ControlPanel();
                panel.setVisible(true);
            } catch (Throwable t) {
                IJ.handleException(t);
            }
        });
    }

    /** Allow running from an IDE for quick testing. */
    public static void main(String[] args) {
        new ij.ImageJ();
        new ChikoChikoMachine_().run("");
    }
}
