// ChikoChikoMachine v3 - Cell-Centered Tracking & Crop Macro
// 
// Purpose:
//   Track a moving cell across time-lapse frames and generate a cropped
//   movie where the cell of interest is always at the center.
//
// Modes:
//   A) Auto-track:  Click cell on first frame only -> auto-tracks all frames
//   B) Semi-auto:   Click each frame -> auto-detects nearest cell centroid
//   C) Manual:      Click position = center (no detection)
//   D) Re-crop:     Use existing ROIs to re-crop at a different size
//
// ROI naming convention (used for re-crop):
//   "T0001_C123_456" or "S0001_C123_456"
//    ^frame          ^centroidX ^centroidY
//
// GitHub: https://github.com/yugo8849/Chikochiko_machine

// =====================================================================
//  Initialization
// =====================================================================
requires("1.53f");

originalID = getImageID();
originalTitle = getTitle();

getPixelSize(unit, pixelWidth, pixelHeight);
imgWidth = getWidth();
imgHeight = getHeight();
imgBitDepth = bitDepth();

isHyperstack = Stack.isHyperstack;
nChannels = 1;
nZslices = 1;
nTimepoints = 1;

if (isHyperstack) {
    Stack.getDimensions(imgWidth, imgHeight, nChannels, nZslices, nTimepoints);
    totalFrames = nTimepoints;
} else {
    totalFrames = nSlices;
}

if (imgBitDepth == 8) maxValue = 255;
else if (imgBitDepth == 16) maxValue = 65535;
else if (imgBitDepth == 32) maxValue = 1.0;
else maxValue = 255;

// =====================================================================
//  Mode Selection (first dialog)
// =====================================================================
existingROIs = roiManager("count");

modeChoices = newArray(
    "New tracking",
    "Review & Fix existing ROIs",
    "Measure & Export (shape + intensity)",
    "Re-crop from existing ROIs (change size only)"
);

Dialog.create("ChikoChikoMachine v3");
Dialog.addMessage("=== Image ===");
if (isHyperstack) {
    Dialog.addMessage("  Hyperstack: " + nChannels + "C x " + nZslices + "Z x " + nTimepoints + "T");
} else {
    Dialog.addMessage("  Stack: " + totalFrames + " slices");
}
Dialog.addMessage("  Size: " + imgWidth + " x " + imgHeight + " px (" + imgBitDepth + "-bit)");

if (existingROIs > 0) {
    Dialog.addMessage("\n  ROI Manager: " + existingROIs + " ROIs found");
    Dialog.addChoice("Mode:", modeChoices, modeChoices[1]);
} else {
    Dialog.addMessage("\n  ROI Manager: empty");
    Dialog.addChoice("Mode:", modeChoices, modeChoices[0]);
}
Dialog.addNumber("Square ROI size (px):", 100);
Dialog.show();

runMode = Dialog.getChoice();
roiSize = Dialog.getNumber();
roiHalf = floor(roiSize / 2);

isRecropMode  = (runMode == modeChoices[3]);
isReviewMode  = (runMode == modeChoices[1]);
isMeasureMode = (runMode == modeChoices[2]);

// =====================================================================
//  Branch: Re-crop from existing ROIs
// =====================================================================
if (isRecropMode) {
    roiCount = roiManager("count");
    if (roiCount == 0) {
        showMessage("Error", "No ROIs in ROI Manager.\nRun 'New tracking' first.");
        exit;
    }
    
    frameNums = newArray(roiCount);
    centroidsX = newArray(roiCount);
    centroidsY = newArray(roiCount);
    isHyperstackROI = false;
    parseErrors = 0;
    
    for (i = 0; i < roiCount; i++) {
        roiManager("Select", i);
        rName = Roi.getName;
        
        prefix = substring(rName, 0, 1);
        if (prefix == "T") isHyperstackROI = true;
        
        cPos = indexOf(rName, "_C");
        if (cPos < 0) {
            getBoundingRect(bx, by, bw, bh);
            centroidsX[i] = bx + floor(bw / 2);
            centroidsY[i] = by + floor(bh / 2);
            frameNums[i] = i + 1;
            parseErrors++;
        } else {
            frameStr = substring(rName, 1, cPos);
            frameNums[i] = parseInt(frameStr);
            coordStr = substring(rName, cPos + 2);
            underscorePos = indexOf(coordStr, "_");
            if (underscorePos < 0) {
                getBoundingRect(bx, by, bw, bh);
                centroidsX[i] = bx + floor(bw / 2);
                centroidsY[i] = by + floor(bh / 2);
                parseErrors++;
            } else {
                centroidsX[i] = parseInt(substring(coordStr, 0, underscorePos));
                centroidsY[i] = parseInt(substring(coordStr, underscorePos + 1));
            }
        }
    }
    
    if (parseErrors > 0) {
        showMessage("Warning", parseErrors + " ROI(s) had non-standard names.\n" +
                    "Used bounding rect center as fallback.");
    }
    
    updateROIs = getBoolean("Update ROI Manager entries to new size (" + roiSize + " px)?");
    if (updateROIs) {
        for (i = 0; i < roiCount; i++) {
            cx = centroidsX[i];
            cy = centroidsY[i];
            rx = cx - roiHalf;
            ry = cy - roiHalf;
            if (rx < 0) rx = 0;
            if (ry < 0) ry = 0;
            if (rx + roiSize > imgWidth) rx = imgWidth - roiSize;
            if (ry + roiSize > imgHeight) ry = imgHeight - roiSize;
            actualW = roiSize;
            actualH = roiSize;
            if (actualW > imgWidth) { actualW = imgWidth; rx = 0; }
            if (actualH > imgHeight) { actualH = imgHeight; ry = 0; }
            selectImage(originalID);
            if (isHyperstack) {
                Stack.getPosition(dummyC, trackingZ, dummyT);
                Stack.setPosition(1, trackingZ, frameNums[i]);
            } else {
                setSlice(frameNums[i]);
            }
            roiManager("Select", i);
            makeRectangle(rx, ry, actualW, actualH);
            roiManager("Update");
        }
    }
    
    showStatus("Re-cropping at " + roiSize + " px ...");
    startTime = getTime();
    cropW = roiSize;
    cropH = roiSize;
    if (cropW > imgWidth) cropW = imgWidth;
    if (cropH > imgHeight) cropH = imgHeight;
    
    setBatchMode(true);
    newTitle = originalTitle + "_tracked_" + roiSize + "px";
    
    if (isHyperstack && nChannels > 1) {
        newImage(newTitle, imgBitDepth + "-bit black", cropW, cropH, nChannels, nZslices, roiCount);
        outputID = getImageID();
        for (i = 0; i < roiCount; i++) {
            cx = centroidsX[i]; cy = centroidsY[i];
            rx = cx - roiHalf; ry = cy - roiHalf;
            if (rx < 0) rx = 0;
            if (ry < 0) ry = 0;
            if (rx + cropW > imgWidth) rx = imgWidth - cropW;
            if (ry + cropH > imgHeight) ry = imgHeight - cropH;
            for (c = 1; c <= nChannels; c++) {
                for (zs = 1; zs <= nZslices; zs++) {
                    selectImage(originalID);
                    Stack.setPosition(c, zs, frameNums[i]);
                    makeRectangle(rx, ry, cropW, cropH);
                    run("Copy");
                    selectImage(outputID);
                    Stack.setPosition(c, zs, i + 1);
                    run("Paste");
                }
            }
            showProgress(i + 1, roiCount);
        }
    } else {
        newImage(newTitle, imgBitDepth + "-bit black", cropW, cropH, 1, 1, roiCount);
        outputID = getImageID();
        for (i = 0; i < roiCount; i++) {
            cx = centroidsX[i]; cy = centroidsY[i];
            rx = cx - roiHalf; ry = cy - roiHalf;
            if (rx < 0) rx = 0;
            if (ry < 0) ry = 0;
            if (rx + cropW > imgWidth) rx = imgWidth - cropW;
            if (ry + cropH > imgHeight) ry = imgHeight - cropH;
            selectImage(originalID);
            if (isHyperstackROI || isHyperstack) {
                Stack.getPosition(dummyC, trackingZ2, dummyT);
                Stack.setPosition(1, trackingZ2, frameNums[i]);
            } else {
                setSlice(frameNums[i]);
            }
            makeRectangle(rx, ry, cropW, cropH);
            run("Copy");
            selectImage(outputID);
            setSlice(i + 1);
            run("Paste");
            showProgress(i + 1, roiCount);
        }
    }
    
    setBatchMode(false);
    elapsed = (getTime() - startTime) / 1000;
    selectImage(outputID);
    run("Select None");
    selectImage(originalID);
    getMinAndMax(dispMin, dispMax);
    selectImage(outputID);
    setMinAndMax(dispMin, dispMax);
    
    showMessage("ChikoChikoMachine v3 - Re-crop Complete",
        "Re-cropped " + roiCount + " frames at " + roiSize + " x " + roiSize + " px.\n\n" +
        "Output: \"" + newTitle + "\"\n" +
        "Time: " + d2s(elapsed, 1) + " sec\n\n" +
        "You can run Re-crop again with a different size.\n" +
        "Save movie: File > Save As > AVI or TIFF");
    exit;
}

// =====================================================================
//  Branch: Review & Fix existing ROIs
// =====================================================================
if (isReviewMode) {
    roiCount = roiManager("count");
    if (roiCount == 0) {
        showMessage("Error", "No ROIs in ROI Manager.\nRun 'New tracking' first.");
        exit;
    }
    
    // --- Settings for review mode ---
    Dialog.create("Review & Fix - Settings");
    Dialog.addMessage("Review " + roiCount + " ROIs and fix any incorrect ones.\n");
    Dialog.addChoice("Fix method:",
        newArray("Auto detect (nearest cell centroid)",
                 "Click position (manual center)"),
        "Auto detect (nearest cell centroid)");
    Dialog.addNumber("Approx. cell diameter (px):", 50);
    Dialog.addChoice("Cell appearance:",
        newArray("Bright cells on dark background (fluorescence)",
                 "Dark cells on bright background (brightfield)"),
        "Bright cells on dark background (fluorescence)");
    Dialog.addChoice("Threshold method:",
        newArray("Otsu", "Triangle", "Li", "Huang", "Mean", "Moments"),
        "Otsu");
    Dialog.addNumber("Start reviewing from ROI #:", 1);
    Dialog.addMessage("\n--- Controls ---");
    Dialog.addMessage("Right-click: OK, next ROI");
    Dialog.addMessage("Left-click:  Fix this ROI (re-select cell)");
    Dialog.addMessage("Hold Shift + Right-click: Finish review");
    Dialog.show();
    
    fixModeChoice = Dialog.getChoice();
    rvCellDiameter = Dialog.getNumber();
    rvCellAppearance = Dialog.getChoice();
    rvThresholdMethod = Dialog.getChoice();
    rvStartFrom = Dialog.getNumber();
    
    rvUseDetection = (indexOf(fixModeChoice, "Auto detect") >= 0);
    rvBrightCells = (indexOf(rvCellAppearance, "Bright") >= 0);
    rvSearchRadius = round(rvCellDiameter * 1.0);
    rvCellArea = PI * (rvCellDiameter / 2) * (rvCellDiameter / 2);
    rvMinParticle = round(rvCellArea * 0.1);
    rvMaxParticle = round(rvCellArea * 5.0);
    
    if (rvStartFrom < 1) rvStartFrom = 1;
    if (rvStartFrom > roiCount) rvStartFrom = roiCount;
    
    // --- Parse existing ROI info ---
    frameNums = newArray(roiCount);
    centroidsX = newArray(roiCount);
    centroidsY = newArray(roiCount);
    
    for (i = 0; i < roiCount; i++) {
        roiManager("Select", i);
        rName = Roi.getName;
        cPos = indexOf(rName, "_C");
        if (cPos >= 0) {
            frameNums[i] = parseInt(substring(rName, 1, cPos));
            coordStr = substring(rName, cPos + 2);
            underscorePos = indexOf(coordStr, "_");
            if (underscorePos >= 0) {
                centroidsX[i] = parseInt(substring(coordStr, 0, underscorePos));
                centroidsY[i] = parseInt(substring(coordStr, underscorePos + 1));
            } else {
                getBoundingRect(bx, by, bw, bh);
                centroidsX[i] = bx + floor(bw / 2);
                centroidsY[i] = by + floor(bh / 2);
            }
        } else {
            frameNums[i] = i + 1;
            getBoundingRect(bx, by, bw, bh);
            centroidsX[i] = bx + floor(bw / 2);
            centroidsY[i] = by + floor(bh / 2);
        }
    }
    
    // --- Review loop ---
    setOption("DisablePopupMenu", true);
    leftButton = 16;
    rightButton = 4;
    shiftKey = 1;
    fixedCount = 0;
    
    for (ri = rvStartFrom - 1; ri < roiCount; ri++) {
        // Navigate to this ROI's frame
        selectImage(originalID);
        if (isHyperstack) {
            Stack.getPosition(dummyC, trackingZ, dummyT);
            Stack.setPosition(1, trackingZ, frameNums[ri]);
        } else {
            setSlice(frameNums[ri]);
        }
        
        // Show current ROI highlighted
        roiManager("Select", ri);
        
        // Draw centroid crosshair on overlay
        run("Remove Overlay");
        setColor(255, 255, 0);
        ocx = centroidsX[ri];
        ocy = centroidsY[ri];
        Overlay.drawLine(ocx - 10, ocy, ocx + 10, ocy);
        Overlay.drawLine(ocx, ocy - 10, ocx, ocy + 10);
        // Draw circle around centroid
        Overlay.drawEllipse(ocx - rvCellDiameter/2, ocy - rvCellDiameter/2, rvCellDiameter, rvCellDiameter);
        Overlay.show;
        
        showStatus("REVIEW " + (ri + 1) + "/" + roiCount + 
                    " | Frame " + frameNums[ri] + 
                    " | Right-click=OK/Next | Left-click=Fix | Shift+Right=Done");
        
        // Wait for user action
        wasLeftPressed = false;
        reviewing = true;
        
        while (reviewing) {
            getCursorLoc(x, y, z, flags);
            
            // Shift + Right-click = finish review entirely
            if ((flags & rightButton != 0) && (flags & shiftKey != 0)) {
                // Wait for release
                while (flags & rightButton != 0) {
                    getCursorLoc(x, y, z, flags);
                    wait(10);
                }
                ri = roiCount;  // Exit outer for-loop
                reviewing = false;
                break;
            }
            
            // Right-click = accept, move to next
            if (flags & rightButton != 0) {
                while (flags & rightButton != 0) {
                    getCursorLoc(x, y, z, flags);
                    wait(10);
                }
                reviewing = false;
                break;
            }
            
            // Left-click = fix this ROI
            if (flags & leftButton != 0) {
                wasLeftPressed = true;
            } else if (wasLeftPressed) {
                wasLeftPressed = false;
                
                cx = x;
                cy = y;
                
                if (rvUseDetection) {
                    // --- Detect cell at click position ---
                    setBatchMode(true);
                    
                    localX = x - rvSearchRadius;
                    localY = y - rvSearchRadius;
                    localW = rvSearchRadius * 2;
                    localH = rvSearchRadius * 2;
                    if (localX < 0) localX = 0;
                    if (localY < 0) localY = 0;
                    if (localX + localW > imgWidth) localW = imgWidth - localX;
                    if (localY + localH > imgHeight) localH = imgHeight - localY;
                    
                    selectImage(originalID);
                    makeRectangle(localX, localY, localW, localH);
                    run("Duplicate...", " ");
                    localID = getImageID();
                    run("Set Scale...", "distance=0 known=0 unit=pixel");
                    
                    if (rvBrightCells) setAutoThreshold(rvThresholdMethod + " dark");
                    else setAutoThreshold(rvThresholdMethod);
                    run("Convert to Mask");
                    run("Open");
                    
                    run("Set Measurements...", "centroid redirect=None decimal=3");
                    nBefore = nResults;
                    run("Analyze Particles...", "size=" + rvMinParticle + "-" + rvMaxParticle + " show=Nothing display");
                    nAfter = nResults;
                    nParticles = nAfter - nBefore;
                    
                    if (nParticles > 0) {
                        localSearchX = x - localX;
                        localSearchY = y - localY;
                        bestDist = 1e10;
                        for (p = nBefore; p < nAfter; p++) {
                            px = getResult("X", p);
                            py = getResult("Y", p);
                            dist = (px - localSearchX) * (px - localSearchX) + (py - localSearchY) * (py - localSearchY);
                            if (dist < bestDist) {
                                bestDist = dist;
                                cx = localX + round(px);
                                cy = localY + round(py);
                            }
                        }
                    }
                    
                    close();
                    setBatchMode(false);
                    selectImage(originalID);
                }
                // else: manual — cx, cy = x, y
                
                // --- Update the ROI ---
                centroidsX[ri] = cx;
                centroidsY[ri] = cy;
                
                rx = cx - roiHalf;
                ry = cy - roiHalf;
                if (rx < 0) rx = 0;
                if (ry < 0) ry = 0;
                if (rx + roiSize > imgWidth) rx = imgWidth - roiSize;
                if (ry + roiSize > imgHeight) ry = imgHeight - roiSize;
                actualW = roiSize;
                actualH = roiSize;
                if (actualW > imgWidth) { actualW = imgWidth; rx = 0; }
                if (actualH > imgHeight) { actualH = imgHeight; ry = 0; }
                
                // Navigate to correct slice for ROI association
                if (isHyperstack) {
                    Stack.setPosition(1, trackingZ, frameNums[ri]);
                } else {
                    setSlice(frameNums[ri]);
                }
                
                makeRectangle(rx, ry, actualW, actualH);
                roiManager("Select", ri);
                roiManager("Update");
                
                // Update ROI name with new centroid
                prefix = substring(Roi.getName, 0, 1);
                newRoiName = prefix + IJ.pad(frameNums[ri], 4) + "_C" + cx + "_" + cy;
                roiManager("Rename", newRoiName);
                
                fixedCount++;
                
                // Update overlay to show new position
                run("Remove Overlay");
                setColor(0, 255, 0);  // Green for fixed
                Overlay.drawLine(cx - 10, cy, cx + 10, cy);
                Overlay.drawLine(cx, cy - 10, cx, cy + 10);
                Overlay.drawEllipse(cx - rvCellDiameter/2, cy - rvCellDiameter/2, rvCellDiameter, rvCellDiameter);
                Overlay.show;
                
                showStatus("FIXED ROI " + (ri + 1) + " -> (" + cx + "," + cy + 
                            ") | Right-click=Next | Left-click=Fix again");
            }
            
            wait(10);
        }
    }
    
    // --- Review complete ---
    setOption("DisablePopupMenu", false);
    run("Remove Overlay");
    run("Select None");
    
    showMessage("Review & Fix Complete",
        "Reviewed " + roiCount + " ROIs.\n" +
        "Fixed: " + fixedCount + " ROIs.\n\n" +
        "Next steps:\n" +
        "  - Run macro again -> 'Re-crop' to generate movie\n" +
        "  - Or run 'Review & Fix' again to check more\n\n" +
        "Save ROIs: ROI Manager > More > Save");
    exit;
}

// =====================================================================
//  Branch: Measure & Export (shape + intensity)
// =====================================================================
if (isMeasureMode) {
    roiCount = roiManager("count");
    if (roiCount == 0) {
        showMessage("Error", "No ROIs in ROI Manager.\nRun 'New tracking' first.");
        exit;
    }
    
    // --- Settings ---
    Dialog.create("Measure & Export - Settings");
    Dialog.addMessage("Detect cell contour for each ROI and measure\n" +
                      "shape + intensity on the original image.\n");
    Dialog.addNumber("Approx. cell diameter (px):", 50);
    Dialog.addChoice("Cell appearance:",
        newArray("Bright cells on dark background (fluorescence)",
                 "Dark cells on bright background (brightfield)"),
        "Bright cells on dark background (fluorescence)");
    Dialog.addChoice("Threshold method:",
        newArray("Otsu", "Triangle", "Li", "Huang", "Mean", "Moments"),
        "Otsu");
    if (isHyperstack && nChannels > 1) {
        Dialog.addNumber("Detect contour on channel:", 1);
        Dialog.addCheckbox("Measure ALL channels separately", true);
    }
    Dialog.addCheckbox("Save cell contour ROIs to ROI Manager", false);
    Dialog.show();
    
    msCellDiameter = Dialog.getNumber();
    msCellAppearance = Dialog.getChoice();
    msThresholdMethod = Dialog.getChoice();
    if (isHyperstack && nChannels > 1) {
        msDetectChannel = Dialog.getNumber();
        msMeasureAllCh = Dialog.getCheckbox();
    } else {
        msDetectChannel = 1;
        msMeasureAllCh = false;
    }
    msSaveContours = Dialog.getCheckbox();
    
    msBrightCells = (indexOf(msCellAppearance, "Bright") >= 0);
    msSearchRadius = round(msCellDiameter * 0.75);
    msCellArea = PI * (msCellDiameter / 2) * (msCellDiameter / 2);
    msMinParticle = round(msCellArea * 0.1);
    msMaxParticle = round(msCellArea * 5.0);
    
    // --- Parse ROI names (only tracking ROIs: S/T prefix with _C) ---
    // First pass: count valid tracking ROIs
    validCount = 0;
    for (i = 0; i < roiCount; i++) {
        roiManager("Select", i);
        rName = Roi.getName;
        prefix = substring(rName, 0, 1);
        cPos = indexOf(rName, "_C");
        if ((prefix == "S" || prefix == "T") && cPos >= 2) {
            validCount++;
        }
    }
    
    if (validCount == 0) {
        showMessage("Error", "No valid tracking ROIs found.\n" +
                    "Expected format: S0001_C123_456 or T0001_C123_456\n\n" +
                    "Run 'New tracking' first.");
        exit;
    }
    
    if (validCount < roiCount) {
        showMessage("Note", "Found " + validCount + " tracking ROIs out of " + roiCount + " total.\n" +
                    "Skipping " + (roiCount - validCount) + " non-tracking ROIs (e.g., Contour ROIs).");
    }
    
    // Second pass: collect only valid tracking ROIs
    frameNums = newArray(validCount);
    centroidsX = newArray(validCount);
    centroidsY = newArray(validCount);
    vi = 0;
    
    for (i = 0; i < roiCount; i++) {
        roiManager("Select", i);
        rName = Roi.getName;
        prefix = substring(rName, 0, 1);
        cPos = indexOf(rName, "_C");
        
        if ((prefix == "S" || prefix == "T") && cPos >= 2) {
            frameStr = substring(rName, 1, cPos);
            frameNums[vi] = parseInt(frameStr);
            
            // Bounds check
            if (frameNums[vi] < 1) frameNums[vi] = 1;
            if (!isHyperstack && frameNums[vi] > totalFrames) frameNums[vi] = totalFrames;
            if (isHyperstack && frameNums[vi] > nTimepoints) frameNums[vi] = nTimepoints;
            
            coordStr = substring(rName, cPos + 2);
            underscorePos = indexOf(coordStr, "_");
            if (underscorePos >= 0) {
                centroidsX[vi] = parseInt(substring(coordStr, 0, underscorePos));
                centroidsY[vi] = parseInt(substring(coordStr, underscorePos + 1));
            } else {
                getBoundingRect(bx, by, bw, bh);
                centroidsX[vi] = bx + floor(bw / 2);
                centroidsY[vi] = by + floor(bh / 2);
            }
            vi++;
        }
    }
    
    msROICount = validCount;
    
    nMeasureChannels = 1;
    if (msMeasureAllCh) nMeasureChannels = nChannels;
    
    // --- Prepare Results table ---
    run("Clear Results");
    
    // --- Main measurement loop ---
    setBatchMode(true);
    showStatus("Measuring " + msROICount + " ROIs...");
    detectedCount = 0;
    
    for (i = 0; i < msROICount; i++) {
        cx = centroidsX[i];
        cy = centroidsY[i];
        
        // --- Local crop for contour detection ---
        localX = cx - msSearchRadius;
        localY = cy - msSearchRadius;
        localW = msSearchRadius * 2;
        localH = msSearchRadius * 2;
        if (localX < 0) localX = 0;
        if (localY < 0) localY = 0;
        if (localX + localW > imgWidth) localW = imgWidth - localX;
        if (localY + localH > imgHeight) localH = imgHeight - localY;
        
        localCX = cx - localX;
        localCY = cy - localY;
        
        // --- Create mask from detection channel ---
        selectImage(originalID);
        if (isHyperstack) {
            Stack.getPosition(dummyC, trackingZ, dummyT);
            Stack.setPosition(msDetectChannel, trackingZ, frameNums[i]);
        } else {
            setSlice(frameNums[i]);
        }
        makeRectangle(localX, localY, localW, localH);
        run("Duplicate...", " ");
        localMaskID = getImageID();
        run("Set Scale...", "distance=0 known=0 unit=pixel");
        
        if (msBrightCells) setAutoThreshold(msThresholdMethod + " dark");
        else setAutoThreshold(msThresholdMethod);
        run("Convert to Mask");
        run("Open");
        
        // --- Select the cell at centroid position using doWand on mask ---
        // doWand with tolerance=0 on a binary mask selects the connected white region
        cellDetected = false;
        contourX = newArray(0);
        contourY = newArray(0);
        
        // Try doWand at centroid
        doWand(round(localCX), round(localCY), 0, "8-connected");
        if (selectionType() != -1) {
            getSelectionBounds(sx, sy, sw, sh);
            selArea = sw * sh;
            // Check it's a reasonable cell, not background
            if (selArea >= msMinParticle && selArea <= msMaxParticle) {
                cellDetected = true;
                getSelectionCoordinates(contourX, contourY);
            }
        }
        
        // If doWand at centroid failed (e.g., centroid is on background pixel),
        // scan a small spiral around centroid to find a foreground pixel
        if (!cellDetected) {
            scanDist = round(msCellDiameter * 0.3);
            for (sd = 1; sd <= scanDist && !cellDetected; sd++) {
                // Check 8 directions at distance sd
                dxArr = newArray(sd, sd, 0, -sd, -sd, -sd, 0, sd);
                dyArr = newArray(0, sd, sd, sd, 0, -sd, -sd, -sd);
                for (di = 0; di < 8 && !cellDetected; di++) {
                    tryX = round(localCX) + dxArr[di];
                    tryY = round(localCY) + dyArr[di];
                    if (tryX >= 0 && tryX < localW && tryY >= 0 && tryY < localH) {
                        // Check if this pixel is foreground (white = 255)
                        selectImage(localMaskID);
                        if (getPixel(tryX, tryY) > 128) {
                            doWand(tryX, tryY, 0, "8-connected");
                            if (selectionType() != -1) {
                                getSelectionBounds(sx, sy, sw, sh);
                                selArea = sw * sh;
                                if (selArea >= msMinParticle && selArea <= msMaxParticle) {
                                    cellDetected = true;
                                    getSelectionCoordinates(contourX, contourY);
                                }
                            }
                        }
                    }
                }
            }
        }
        
        close();  // Close mask
        
        // --- Measure on each channel ---
        for (mc = 0; mc < nMeasureChannels; mc++) {
            if (msMeasureAllCh) measCh = mc + 1;
            else measCh = msDetectChannel;
            
            if (cellDetected) {
                // Get the measurement channel image
                selectImage(originalID);
                if (isHyperstack) {
                    Stack.setPosition(measCh, trackingZ, frameNums[i]);
                } else {
                    setSlice(frameNums[i]);
                }
                makeRectangle(localX, localY, localW, localH);
                run("Duplicate...", " ");
                measID = getImageID();
                run("Set Scale...", "distance=0 known=0 unit=pixel");
                
                // Apply the contour selection
                makeSelection("freehand", contourX, contourY);
                
                // Measure shape + intensity
                run("Set Measurements...", "area centroid center perimeter shape feret's " +
                    "integrated mean standard min redirect=None decimal=3");
                
                List.setMeasurements;
                msArea     = List.getValue("Area");
                msCentX    = List.getValue("X");
                msCentY    = List.getValue("Y");
                msPerim    = List.getValue("Perim.");
                msCirc     = List.getValue("Circ.");
                msAR       = List.getValue("AR");
                msRound    = List.getValue("Round");
                msSolidity = List.getValue("Solidity");
                msFeret    = List.getValue("Feret");
                msMinFeret = List.getValue("MinFeret");
                msMean     = List.getValue("Mean");
                msStd      = List.getValue("StdDev");
                msMin      = List.getValue("Min");
                msMax      = List.getValue("Max");
                msIntDen   = List.getValue("IntDen");
                
                close();  // Close measurement image
                
                // Write to Results table (global coordinates)
                row = nResults;
                setResult("Frame",       row, frameNums[i]);
                if (msMeasureAllCh) setResult("Channel", row, measCh);
                setResult("CentroidX",   row, localX + msCentX);
                setResult("CentroidY",   row, localY + msCentY);
                setResult("Area",        row, msArea);
                setResult("Perimeter",   row, msPerim);
                setResult("Circularity", row, msCirc);
                setResult("AspectRatio", row, msAR);
                setResult("Roundness",   row, msRound);
                setResult("Solidity",    row, msSolidity);
                setResult("Feret",       row, msFeret);
                setResult("MinFeret",    row, msMinFeret);
                setResult("Mean",        row, msMean);
                setResult("StdDev",      row, msStd);
                setResult("Min",         row, msMin);
                setResult("Max",         row, msMax);
                setResult("IntDen",      row, msIntDen);
                updateResults();
                
            } else {
                // Cell not detected — write frame info with NaN
                row = nResults;
                setResult("Frame",       row, frameNums[i]);
                if (msMeasureAllCh) setResult("Channel", row, measCh);
                setResult("CentroidX",   row, cx);
                setResult("CentroidY",   row, cy);
                setResult("Area",        row, NaN);
                setResult("Perimeter",   row, NaN);
                setResult("Circularity", row, NaN);
                setResult("AspectRatio", row, NaN);
                setResult("Roundness",   row, NaN);
                setResult("Solidity",    row, NaN);
                setResult("Feret",       row, NaN);
                setResult("MinFeret",    row, NaN);
                setResult("Mean",        row, NaN);
                setResult("StdDev",      row, NaN);
                setResult("Min",         row, NaN);
                setResult("Max",         row, NaN);
                setResult("IntDen",      row, NaN);
                updateResults();
            }
        }
        
        // Save contour ROI if requested
        if (cellDetected && msSaveContours) {
            // Translate contour to global coordinates
            globalContourX = newArray(contourX.length);
            globalContourY = newArray(contourY.length);
            for (gc = 0; gc < contourX.length; gc++) {
                globalContourX[gc] = contourX[gc] + localX;
                globalContourY[gc] = contourY[gc] + localY;
            }
            selectImage(originalID);
            if (isHyperstack) {
                Stack.setPosition(msDetectChannel, trackingZ, frameNums[i]);
            } else {
                setSlice(frameNums[i]);
            }
            makeSelection("freehand", globalContourX, globalContourY);
            roiManager("Add");
            roiManager("Select", roiManager("count") - 1);
            roiManager("Rename", "Contour_F" + IJ.pad(frameNums[i], 4));
            detectedCount++;
        } else if (cellDetected) {
            detectedCount++;
        }
        
        showProgress(i + 1, msROICount);
    }
    
    setBatchMode(false);
    updateResults();
    
    selectImage(originalID);
    run("Select None");
    
    failedCount = msROICount - detectedCount;
    
    contourMsg = "";
    if (msSaveContours) {
        contourMsg = "\nContour ROIs added to ROI Manager (" + detectedCount + ").\n" +
                     "Save: ROI Manager > More > Save";
    }
    
    showMessage("Measure & Export Complete",
        "Measured: " + msROICount + " frames\n" +
        "Detected: " + detectedCount + "  |  Failed: " + failedCount + "\n" +
        "Results rows: " + nResults + "\n\n" +
        "Columns:\n" +
        "  Frame, CentroidX/Y, Area, Perimeter,\n" +
        "  Circularity, AspectRatio, Roundness, Solidity,\n" +
        "  Feret, MinFeret, Mean, StdDev, Min, Max, IntDen\n\n" +
        "Save: Results window > File > Save As..." +
        contourMsg);
    exit;
}

// =====================================================================
//  New Tracking Mode — Settings Dialog
// =====================================================================
Dialog.create("ChikoChikoMachine v3 - Tracking Settings");

Dialog.addMessage("=== Tracking Mode ===");
Dialog.addChoice("Mode:",
    newArray("Auto-track (click first frame only)",
             "Semi-auto (click each frame, auto-detect centroid)",
             "Manual (click position = center)"),
    "Auto-track (click first frame only)");

Dialog.addMessage("\n=== Cell Detection Settings ===");
Dialog.addNumber("Approx. cell diameter (px):", 50);
Dialog.addChoice("Cell appearance:",
    newArray("Bright cells on dark background (fluorescence)",
             "Dark cells on bright background (brightfield)"),
    "Bright cells on dark background (fluorescence)");
Dialog.addChoice("Threshold method:",
    newArray("Otsu", "Triangle", "Li", "Huang", "Mean", "Moments"),
    "Otsu");
Dialog.addNumber("Max displacement per frame (px):", 30);
Dialog.addMessage("  (Auto-track: how far the cell can move between frames)");

Dialog.addMessage("\n=== Tracking Range ===");
if (isHyperstack) {
    Dialog.addNumber("Start timepoint:", 1);
    Dialog.addNumber("End timepoint:", nTimepoints);
    Dialog.addMessage("  (Z-slice: current Z position)");
} else {
    Dialog.addNumber("Start slice:", 1);
    Dialog.addNumber("End slice:", totalFrames);
}

Dialog.addMessage("\n=== Options ===");
Dialog.addCheckbox("Mark centroid on overlay", true);
Dialog.addCheckbox("Auto-crop after tracking", true);

Dialog.addMessage("\n--- Controls ---");
Dialog.addMessage("Left-click: Select cell | Right-click: Stop");
Dialog.show();

trackModeChoice = Dialog.getChoice();
cellDiameter = Dialog.getNumber();
cellAppearance = Dialog.getChoice();
thresholdMethod = Dialog.getChoice();
maxDisplacement = Dialog.getNumber();
startFrame = Dialog.getNumber();
endFrame = Dialog.getNumber();
markCentroid = Dialog.getCheckbox();
autoCrop = Dialog.getCheckbox();

isAutoTrack = (indexOf(trackModeChoice, "Auto-track") >= 0);
isSemiAuto  = (indexOf(trackModeChoice, "Semi-auto") >= 0);
isManual    = (indexOf(trackModeChoice, "Manual") >= 0);
useDetection = !isManual;

brightCells = (indexOf(cellAppearance, "Bright") >= 0);

// Search radii
searchRadius = round(cellDiameter * 1.0);
autoSearchRadius = maxDisplacement + round(cellDiameter * 0.5);

// Particle size filter
cellArea = PI * (cellDiameter / 2) * (cellDiameter / 2);
minParticleArea = round(cellArea * 0.1);
maxParticleArea = round(cellArea * 5.0);

if (startFrame < 1) startFrame = 1;
if (isHyperstack) {
    if (endFrame > nTimepoints) endFrame = nTimepoints;
} else {
    if (endFrame > totalFrames) endFrame = totalFrames;
}

// =====================================================================
//  Prepare for Tracking
// =====================================================================
setOption("DisablePopupMenu", true);

if (roiManager("count") > 0) {
    doClear = getBoolean("ROI Manager is not empty.\nClear existing ROIs?");
    if (doClear) roiManager("Reset");
}

if (markCentroid) run("Remove Overlay");

selectImage(originalID);
if (isHyperstack) {
    Stack.getPosition(currentC, trackingZ, currentT);
    Stack.setPosition(1, trackingZ, startFrame);
} else {
    setSlice(startFrame);
}

centroidXarray = newArray(endFrame - startFrame + 1);
centroidYarray = newArray(endFrame - startFrame + 1);
trackIndex = 0;

// =====================================================================
//  Helper: detectCell
//  Detects nearest cell to (searchX, searchY) within currentSearchRadius.
//  Must be called inside setBatchMode(true).
//  Sets: detectCX, detectCY, detectFound
// =====================================================================
// (ImageJ macro has no functions — implemented inline via variables.
//  Set searchX, searchY, currentSearchRadius before each call.)

// =====================================================================
//  Main Tracking Loop
// =====================================================================
leftButton = 16;
rightButton = 4;
wasLeftPressed = false;
x2 = -1; y2 = -1; z2 = -1;
currentFrame = startFrame;
prevCX = -1;
prevCY = -1;

if (isAutoTrack) {
    showStatus("AUTO-TRACK | Frame " + currentFrame + " | Left-click the cell to start | Right-click to cancel");
} else if (isSemiAuto) {
    showStatus("SEMI-AUTO | Frame " + currentFrame + "/" + endFrame + " | Left-click near cell | Right-click to finish");
} else {
    showStatus("MANUAL | Frame " + currentFrame + "/" + endFrame + " | Left-click = center | Right-click to finish");
}

while (currentFrame <= endFrame) {
    
    // =================================================================
    //  AUTO-TRACK: frames 2+ (after first click)
    // =================================================================
    if (isAutoTrack && prevCX >= 0) {
        
        // --- Detect cell near previous position ---
        setBatchMode(true);
        
        searchX = prevCX;
        searchY = prevCY;
        currentSearchRadius = autoSearchRadius;
        
        // Clamp search region
        localX = searchX - currentSearchRadius;
        localY = searchY - currentSearchRadius;
        localW = currentSearchRadius * 2;
        localH = currentSearchRadius * 2;
        if (localX < 0) localX = 0;
        if (localY < 0) localY = 0;
        if (localX + localW > imgWidth) localW = imgWidth - localX;
        if (localY + localH > imgHeight) localH = imgHeight - localY;
        
        selectImage(originalID);
        makeRectangle(localX, localY, localW, localH);
        run("Duplicate...", " ");
        localID = getImageID();
        run("Set Scale...", "distance=0 known=0 unit=pixel");
        
        if (brightCells) setAutoThreshold(thresholdMethod + " dark");
        else setAutoThreshold(thresholdMethod);
        run("Convert to Mask");
        run("Open");
        
        run("Set Measurements...", "centroid redirect=None decimal=3");
        nBefore = nResults;
        run("Analyze Particles...", "size=" + minParticleArea + "-" + maxParticleArea + " show=Nothing display");
        nAfter = nResults;
        nParticles = nAfter - nBefore;
        
        cx = prevCX;
        cy = prevCY;
        detectFound = false;
        
        if (nParticles > 0) {
            localSearchX = searchX - localX;
            localSearchY = searchY - localY;
            bestDist = 1e10;
            
            for (p = nBefore; p < nAfter; p++) {
                px = getResult("X", p);
                py = getResult("Y", p);
                dist = (px - localSearchX) * (px - localSearchX) + (py - localSearchY) * (py - localSearchY);
                if (dist < bestDist) {
                    bestDist = dist;
                    bestPX = px;
                    bestPY = py;
                }
            }
            
            candidateCX = localX + round(bestPX);
            candidateCY = localY + round(bestPY);
            displacement = sqrt((candidateCX - prevCX) * (candidateCX - prevCX) + 
                               (candidateCY - prevCY) * (candidateCY - prevCY));
            
            if (displacement <= maxDisplacement) {
                cx = candidateCX;
                cy = candidateCY;
                detectFound = true;
            } else {
                // Cell jumped too far — keep previous position
                cx = prevCX;
                cy = prevCY;
                detectFound = true;  // Continue anyway with last known pos
            }
        }
        
        close();
        setBatchMode(false);
        selectImage(originalID);
        
        if (!detectFound) {
            // Lost the cell completely
            showMessage("Auto-track stopped",
                "Cell lost at frame " + currentFrame + ".\n" +
                "No cell found near previous position (" + prevCX + "," + prevCY + ").\n\n" +
                "Tracked " + trackIndex + " frames successfully.\n\n" +
                "Tips:\n" +
                "- Increase 'Max displacement' if cell moves fast\n" +
                "- Increase 'Cell diameter' to widen search area\n" +
                "- Try a different threshold method");
            break;
        }
        
        // --- Register ROI ---
        roiX = cx - roiHalf;
        roiY = cy - roiHalf;
        if (roiX < 0) roiX = 0;
        if (roiY < 0) roiY = 0;
        if (roiX + roiSize > imgWidth) roiX = imgWidth - roiSize;
        if (roiY + roiSize > imgHeight) roiY = imgHeight - roiSize;
        actualW = roiSize;
        actualH = roiSize;
        if (actualW > imgWidth) { actualW = imgWidth; roiX = 0; }
        if (actualH > imgHeight) { actualH = imgHeight; roiY = 0; }
        
        makeRectangle(roiX, roiY, actualW, actualH);
        
        if (isHyperstack) {
            roiName = "T" + IJ.pad(currentFrame, 4) + "_C" + cx + "_" + cy;
        } else {
            roiName = "S" + IJ.pad(currentFrame, 4) + "_C" + cx + "_" + cy;
        }
        roiManager("Add");
        roiManager("Select", roiManager("count") - 1);
        roiManager("Rename", roiName);
        
        centroidXarray[trackIndex] = cx;
        centroidYarray[trackIndex] = cy;
        trackIndex++;
        prevCX = cx;
        prevCY = cy;
        
        if (markCentroid) {
            setColor(255, 255, 0);
            Overlay.drawLine(cx - 5, cy, cx + 5, cy);
            Overlay.drawLine(cx, cy - 5, cx, cy + 5);
            Overlay.show;
        }
        
        showStatus("AUTO " + currentFrame + "/" + endFrame +
                    " | (" + cx + "," + cy + ") | ROIs: " + roiManager("count"));
        showProgress(currentFrame - startFrame, endFrame - startFrame);
        
        // Advance to next frame
        currentFrame++;
        if (currentFrame <= endFrame) {
            if (isHyperstack) {
                Stack.setPosition(1, trackingZ, currentFrame);
            } else {
                setSlice(currentFrame);
            }
        }
        
        continue;
    }
    
    // =================================================================
    //  CLICK-BASED: first frame of auto-track / all frames of
    //  semi-auto / manual
    // =================================================================
    getCursorLoc(x, y, z, flags);
    
    // Right-click to exit
    if (flags & rightButton != 0) {
        showStatus("Tracking stopped by user at frame " + currentFrame);
        while (flags & rightButton != 0) {
            getCursorLoc(x, y, z, flags);
            wait(10);
        }
        break;
    }
    
    // Left-click processing
    if (flags & leftButton != 0) {
        wasLeftPressed = true;
    } else if (wasLeftPressed) {
        wasLeftPressed = false;
        
        if (x != x2 || y != y2 || z != z2) {
            x2 = x; y2 = y; z2 = z;
            
            cx = x;
            cy = y;
            
            if (useDetection) {
                // --- Cell detection via threshold + particle analysis ---
                setBatchMode(true);
                
                searchX = x;
                searchY = y;
                currentSearchRadius = searchRadius;
                
                localX = searchX - currentSearchRadius;
                localY = searchY - currentSearchRadius;
                localW = currentSearchRadius * 2;
                localH = currentSearchRadius * 2;
                if (localX < 0) localX = 0;
                if (localY < 0) localY = 0;
                if (localX + localW > imgWidth) localW = imgWidth - localX;
                if (localY + localH > imgHeight) localH = imgHeight - localY;
                
                selectImage(originalID);
                makeRectangle(localX, localY, localW, localH);
                run("Duplicate...", " ");
                localID = getImageID();
                run("Set Scale...", "distance=0 known=0 unit=pixel");
                
                if (brightCells) setAutoThreshold(thresholdMethod + " dark");
                else setAutoThreshold(thresholdMethod);
                run("Convert to Mask");
                run("Open");
                
                run("Set Measurements...", "centroid redirect=None decimal=3");
                nBefore = nResults;
                run("Analyze Particles...", "size=" + minParticleArea + "-" + maxParticleArea + " show=Nothing display");
                nAfter = nResults;
                nParticles = nAfter - nBefore;
                
                if (nParticles > 0) {
                    localSearchX = searchX - localX;
                    localSearchY = searchY - localY;
                    bestDist = 1e10;
                    bestCX = localSearchX;
                    bestCY = localSearchY;
                    
                    for (p = nBefore; p < nAfter; p++) {
                        px = getResult("X", p);
                        py = getResult("Y", p);
                        dist = (px - localSearchX) * (px - localSearchX) + (py - localSearchY) * (py - localSearchY);
                        if (dist < bestDist) {
                            bestDist = dist;
                            bestCX = px;
                            bestCY = py;
                        }
                    }
                    cx = localX + round(bestCX);
                    cy = localY + round(bestCY);
                    detectedMsg = "Detected (" + cx + "," + cy +
                               ") | dist from click: " + round(sqrt(bestDist)) + " px";
                } else {
                    detectedMsg = "No cell detected. Using click position.";
                }
                
                close();
                setBatchMode(false);
                selectImage(originalID);
                showStatus(detectedMsg);
            }
            // else: manual mode — cx, cy = x, y
            
            // --- Register ROI ---
            roiX = cx - roiHalf;
            roiY = cy - roiHalf;
            if (roiX < 0) roiX = 0;
            if (roiY < 0) roiY = 0;
            if (roiX + roiSize > imgWidth) roiX = imgWidth - roiSize;
            if (roiY + roiSize > imgHeight) roiY = imgHeight - roiSize;
            actualW = roiSize;
            actualH = roiSize;
            if (actualW > imgWidth) { actualW = imgWidth; roiX = 0; }
            if (actualH > imgHeight) { actualH = imgHeight; roiY = 0; }
            
            makeRectangle(roiX, roiY, actualW, actualH);
            
            if (isHyperstack) {
                roiName = "T" + IJ.pad(currentFrame, 4) + "_C" + cx + "_" + cy;
            } else {
                roiName = "S" + IJ.pad(currentFrame, 4) + "_C" + cx + "_" + cy;
            }
            roiManager("Add");
            roiManager("Select", roiManager("count") - 1);
            roiManager("Rename", roiName);
            
            centroidXarray[trackIndex] = cx;
            centroidYarray[trackIndex] = cy;
            trackIndex++;
            prevCX = cx;
            prevCY = cy;
            
            if (markCentroid) {
                setColor(255, 255, 0);
                Overlay.drawLine(cx - 5, cy, cx + 5, cy);
                Overlay.drawLine(cx, cy - 5, cx, cy + 5);
                Overlay.show;
            }
            
            showStatus("Frame " + currentFrame + "/" + endFrame +
                        " | (" + cx + "," + cy + ") | ROIs: " + roiManager("count"));
            
            // Advance
            currentFrame++;
            if (currentFrame <= endFrame) {
                if (isHyperstack) {
                    Stack.setPosition(1, trackingZ, currentFrame);
                } else {
                    setSlice(currentFrame);
                }
                x2 = -1; y2 = -1; z2 = -1;
                
                if (isAutoTrack) {
                    showStatus("Auto-tracking from frame " + currentFrame + "...");
                } else if (isSemiAuto) {
                    showStatus("SEMI-AUTO | Frame " + currentFrame + "/" + endFrame + " | Left-click near cell");
                } else {
                    showStatus("MANUAL | Frame " + currentFrame + "/" + endFrame + " | Left-click = center");
                }
            }
        }
    }
    
    wait(10);
}

// =====================================================================
//  Cleanup Tracking Phase
// =====================================================================
setOption("DisablePopupMenu", false);
run("Select None");

roiCount = roiManager("count");
if (roiCount == 0) {
    showMessage("ChikoChikoMachine v3", "No ROIs were created. Exiting.");
    exit;
}

showStatus("Tracking complete. " + roiCount + " ROIs registered.");

// =====================================================================
//  Crop and Assemble Centered Stack
// =====================================================================
if (!autoCrop) {
    doAssemble = getBoolean("Tracking complete (" + roiCount + " ROIs).\n\nCrop ROIs and create centered movie now?");
    if (!doAssemble) {
        showMessage("ChikoChikoMachine v3 Complete",
            "ROIs registered: " + roiCount + "\n\n" +
            "To re-crop at a different size later:\n" +
            "  Run macro again -> choose 'Re-crop from existing ROIs'\n\n" +
            "Save ROIs: ROI Manager > More > Save");
        exit;
    }
}

showStatus("Creating cropped stack... (batch mode)");
startTime = getTime();

cropW = roiSize;
cropH = roiSize;
if (cropW > imgWidth) cropW = imgWidth;
if (cropH > imgHeight) cropH = imgHeight;

setBatchMode(true);

newTitle = originalTitle + "_tracked_" + roiSize + "px";

if (isHyperstack && nChannels > 1) {
    newImage(newTitle, imgBitDepth + "-bit black", cropW, cropH, nChannels, nZslices, roiCount);
    outputID = getImageID();
    
    for (i = 0; i < roiCount; i++) {
        selectImage(originalID);
        roiManager("Select", i);
        rName = Roi.getName;
        frameNum = parseInt(substring(rName, 1, indexOf(rName, "_C")));
        getBoundingRect(rx, ry, rw, rh);
        
        for (c = 1; c <= nChannels; c++) {
            for (zs = 1; zs <= nZslices; zs++) {
                selectImage(originalID);
                Stack.setPosition(c, zs, frameNum);
                makeRectangle(rx, ry, rw, rh);
                run("Copy");
                selectImage(outputID);
                Stack.setPosition(c, zs, i + 1);
                run("Paste");
            }
        }
        showProgress(i + 1, roiCount);
    }
} else {
    newImage(newTitle, imgBitDepth + "-bit black", cropW, cropH, 1, 1, roiCount);
    outputID = getImageID();
    
    for (i = 0; i < roiCount; i++) {
        selectImage(originalID);
        roiManager("Select", i);
        rName = Roi.getName;
        frameNum = parseInt(substring(rName, 1, indexOf(rName, "_C")));
        getBoundingRect(rx, ry, rw, rh);
        
        if (isHyperstack) {
            Stack.setPosition(1, trackingZ, frameNum);
        } else {
            setSlice(frameNum);
        }
        
        makeRectangle(rx, ry, rw, rh);
        run("Copy");
        selectImage(outputID);
        setSlice(i + 1);
        run("Paste");
        showProgress(i + 1, roiCount);
    }
}

setBatchMode(false);

elapsed = (getTime() - startTime) / 1000;
showStatus("Cropping done in " + d2s(elapsed, 1) + " sec (" + roiCount + " frames)");

selectImage(outputID);
run("Select None");

selectImage(originalID);
getMinAndMax(dispMin, dispMax);
selectImage(outputID);
setMinAndMax(dispMin, dispMax);

// =====================================================================
//  Done
// =====================================================================
showStatus("ChikoChikoMachine v3 complete!");
showMessage("ChikoChikoMachine v3 Complete",
    "Tracked " + roiCount + " frames.\n\n" +
    "Output: \"" + newTitle + "\" (" + cropW + " x " + cropH + " px)\n" +
    "Time: " + d2s(elapsed, 1) + " sec\n\n" +
    "To re-crop at a different size:\n" +
    "  Run macro again -> 'Re-crop from existing ROIs'\n\n" +
    "Save ROIs: ROI Manager > More > Save\n" +
    "Save movie: File > Save As > AVI or TIFF");
