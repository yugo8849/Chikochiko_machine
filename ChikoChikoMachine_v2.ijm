// ChikoChikoMachine v2 - Enhanced Manual Tracking Macro
// 
// Usage:
//   1. Open a timelapse image (use Split Channels for multi-color images)
//   2. Run this macro
//   3. Left-click: Detect object and create ROI -> Advance to next slice
//   4. To exit: Right-click
//
// Mode selection:
//   - Shape detection mode: Auto-detect object shape at click position
//   - Oval ROI mode: Create circular ROI centered at click position
//
// Save ROIs: ROI Manager > More > Save

// === Settings ===
radius = 40;                    // Radius for oval ROI mode (pixels)
wandTolerancePercent = 10;      // Wand tool tolerance (0-100%, relative to image intensity range)
useShapeDetection = true;       // true: shape detection mode, false: oval ROI mode
autoAdvanceSlice = true;        // true: auto-advance to next slice after click
markClickPosition = true;       // true: mark click position

// === Initialization ===
setOption("DisablePopupMenu", true);
getPixelSize(unit, pixelWidth, pixelHeight);

// Detect bit depth and get max value
imgBitDepth = bitDepth();
if (imgBitDepth == 8) {
    maxValue = 255;
} else if (imgBitDepth == 16) {
    maxValue = 65535;
} else if (imgBitDepth == 32) {
    maxValue = 1.0;  // 32-bit float requires special handling
} else {
    maxValue = 255;  // Default
}

// Measurement settings (for centroid calculation)
run("Set Measurements...", "centroid redirect=None decimal=3");

leftButton = 16;
rightButton = 4;
height = 2 * pixelHeight * radius;
width = 2 * pixelWidth * radius;

x2 = -1; y2 = -1; z2 = -1; flags2 = -1;
getCursorLoc(x, y, z, flags);
wasLeftPressed = false;
running = true;

// === Mode selection dialog ===
Dialog.create("ChikoChikoMachine v2");
Dialog.addChoice("Detection mode:", newArray("Shape detection (object contour)", "Oval ROI (classic mode)"), "Shape detection (object contour)");
Dialog.addNumber("Wand tolerance (0-100%):", wandTolerancePercent);
Dialog.addMessage("  Image: " + imgBitDepth + "-bit (max value: " + maxValue + ")");
Dialog.addNumber("Oval ROI radius:", radius);
Dialog.addCheckbox("Auto-advance to next slice", autoAdvanceSlice);
Dialog.addCheckbox("Mark click position", markClickPosition);
Dialog.addMessage("--- To exit ---\nRight-click");
Dialog.show();

modeChoice = Dialog.getChoice();
useShapeDetection = (modeChoice == "Shape detection (object contour)");
wandTolerancePercent = Dialog.getNumber();
radius = Dialog.getNumber();
autoAdvanceSlice = Dialog.getCheckbox();
markClickPosition = Dialog.getCheckbox();

// Calculate actual tolerance from percentage
wandTolerance = maxValue * wandTolerancePercent / 100;

// Recalculate dimensions
height = 2 * pixelHeight * radius;
width = 2 * pixelWidth * radius;

// === Status display ===
if (useShapeDetection) {
    showStatus("Shape detection (tolerance=" + round(wandTolerance) + ") | Left-click: Add ROI | Right-click: Exit");
} else {
    showStatus("Oval ROI mode | Left-click: Add ROI | Right-click: Exit");
}

// === Main loop ===
while (running) {
    getCursorLoc(x, y, z, flags);
    
    // Right-click to exit
    if (flags & rightButton != 0) {
        running = false;
        showStatus("Macro terminated");
        break;
    }
    
    // Left-click processing
    if (flags & leftButton != 0) {
        wasLeftPressed = true;
    } else if (wasLeftPressed) {
        wasLeftPressed = false;
        
        if (x != x2 || y != y2 || z != z2) {
            x2 = x; y2 = y; z2 = z;
            
            if (useShapeDetection) {
                // === Shape detection mode ===
                // Detect object using Wand tool
                doWand(x, y, wandTolerance, "8-connected");
                
                // Check if ROI was created
                if (selectionType() != -1) {
                    // Calculate centroid
                    run("Measure");
                    centroidX = getResult("X", nResults - 1);
                    centroidY = getResult("Y", nResults - 1);
                    
                    // Add ROI to Manager
                    currentSlice = getSliceNumber();
                    roiManager("Add");
                    
                    // Mark click position (optional)
                    if (markClickPosition) {
                        // Keep current ROI selected
                        roiManager("Select", roiManager("count") - 1);
                        
                        // Mark centroid with small dot
                        setColor(255, 255, 0);  // Yellow
                        fillOval(centroidX - 2, centroidY - 2, 4, 4);
                    }
                    
                    showStatus("Object detected: centroid=(" + round(centroidX) + ", " + round(centroidY) + ") | Slice " + currentSlice);
                    
                    // Advance to next slice
                    if (autoAdvanceSlice) {
                        if (currentSlice < nSlices) {
                            run("Next Slice [>]");
                        } else {
                            showMessage("Reached the last slice");
                            running = false;
                        }
                    }
                } else {
                    showStatus("Object not detected. Try adjusting the tolerance.");
                }
                
            } else {
                // === Oval ROI mode (classic behavior) ===
                roiX = x - width / 2;
                roiY = y - height / 2;
                makeOval(roiX, roiY, width, height);
                roiManager("Add");
                
                if (markClickPosition) {
                    run("Fill", "slice");
                }
                
                currentSlice = getSliceNumber();
                showStatus("Oval ROI added: (" + x + ", " + y + ") | Slice " + currentSlice);
                
                // Advance to next slice
                if (autoAdvanceSlice) {
                    if (currentSlice < nSlices) {
                        run("Next Slice [>]");
                    } else {
                        showMessage("Reached the last slice");
                        running = false;
                    }
                }
            }
        }
    }
    
    wait(10);  // Reduce CPU load
}

// === Cleanup ===
setOption("DisablePopupMenu", false);
run("Select None");

// Summary
roiCount = roiManager("count");
if (roiCount > 0) {
    showMessage("ChikoChikoMachine Complete", 
        "Total ROIs created: " + roiCount + "\n\n" +
        "Save ROIs: ROI Manager > More > Save\n" +
        "Measure: ROI Manager > Measure");
}
