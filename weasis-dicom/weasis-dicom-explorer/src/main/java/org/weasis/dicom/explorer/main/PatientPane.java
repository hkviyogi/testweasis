
/*
 * Copyright (c) 2025 Weasis Team and other contributors.
 *
 * This program and the accompanying materials are made available under the terms of the Eclipse
 * Public License 2.0 which is available at https://www.eclipse.org/legal/epl-2.0, or the Apache
 * License, Version 2.0 which is available at https://www.apache.org/licenses/LICENSE-2.0.
 *
 * SPDX-License-Identifier: EPL-2.0 OR Apache-2.0
 */
package org.weasis.dicom.explorer.main;

import java.awt.*;
import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.border.TitledBorder;
import net.miginfocom.swing.MigLayout;
import org.weasis.core.api.gui.util.GuiUtils;
import org.weasis.core.api.media.data.MediaSeriesGroup;

public class PatientPane extends JPanel
        implements PatientSelectionManager.PatientSelectionListener,
        Scrollable {

    // =========================================================
    // Anatovision configuration
    // =========================================================

    private static final boolean EMBEDDED =
            Boolean.getBoolean("weasis.embedded");

    private static final Color SIDEBAR_BACKGROUND =
            new Color(16, 27, 69);

    private static final String VERTICAL_LAYOUT_CONSTRAINTS =
            "fillx, flowy, insets 0";

    private static final String HORIZONTAL_LAYOUT_CONSTRAINTS =
            "fillx, flowx, insets 0";

    private static final String COLUMN_CONSTRAINTS =
            "[grow,left]";

    private static final String EMBEDDED_LAYOUT_CONSTRAINTS =
            "fillx, insets 0, wrap 1, gapy 12lp";

    private static final String EMBEDDED_COLUMN_CONSTRAINTS =
            "[grow,fill]";

    private static final Dimension STUDY_PANE_SIZE =
            new Dimension(50, 50);

    private final DicomExplorer explorer;

    private MediaSeriesGroup currentPatient;
    private boolean titleShown;

    public PatientPane(DicomExplorer explorer) {
        this.explorer = Objects.requireNonNull(explorer);
        initializeComponent();
    }

    private void initializeComponent() {

        setAlignmentX(LEFT_ALIGNMENT);
        setAlignmentY(TOP_ALIGNMENT);
        setFocusable(false);

        if (EMBEDDED) {
            setOpaque(true);
            setBackground(SIDEBAR_BACKGROUND);

            updateLayout();
        }
    }

    // =========================================================
    // Patient selection
    // =========================================================

    @Override
    public void patientSelected(MediaSeriesGroup patient) {

        this.currentPatient = patient;

        showTitle(false);
        refreshLayout();
    }

    @Override
    public void patientCleared() {

        this.currentPatient = null;

        showTitle(false);
        removeAll();

        revalidate();
        repaint();
    }

    public void showTitle(boolean show) {

        this.titleShown = show;

        Optional<MediaSeriesGroup> patient =
                getCurrentPatient();

        if (show && patient.isPresent()) {

            TitledBorder title =
                    GuiUtils.getTitledBorder(
                            patient.get().toString()
                    );

            setBorder(
                    BorderFactory.createCompoundBorder(
                            GuiUtils.getEmptyBorder(0, 3, 5, 3),
                            title
                    )
            );

        } else {

            setBorder(BorderFactory.createEmptyBorder());
        }
    }

    public boolean isStudyVisible(MediaSeriesGroup study) {

        if (study == null) {
            return false;
        }

        return getStudyPanes()
                .anyMatch(studyPane -> studyPane.isStudy(study));
    }

    // =========================================================
    // Layout refresh
    // =========================================================

    void refreshLayout() {

        updateLayout();
        removeAll();

        getCurrentPatient()
                .map(patient ->
                        explorer.getPaneManager().getStudyList(patient))
                .ifPresent(
                        studies ->
                                studies.stream()
                                        .filter(this::hasVisibleContent)
                                        .forEach(this::addStudyPane)
                );

        revalidate();
        repaint();
    }

    public void showAllStudies() {

        if (EMBEDDED) {
            updateLayout();
        }

        removeAll();

        Optional<MediaSeriesGroup> patient =
                getCurrentPatient();

        if (patient.isEmpty()) {
            revalidate();
            return;
        }

        var paneManager = explorer.getPaneManager();

        for (StudyPane studyPane :
                paneManager.getStudyList(patient.get())) {

            studyPane.showAllSeries(paneManager);

            if (hasVisibleContent(studyPane)) {
                addPane(studyPane);
            }

            if (!EMBEDDED) {
                studyPane.doLayout();
            }
        }

        revalidate();
        repaint();
    }

    // =========================================================
    // Add full-width study pane
    // =========================================================

    public void addPane(StudyPane studyPane) {

        if (studyPane == null) {
            return;
        }

        if (EMBEDDED) {

            studyPane.setAlignmentX(LEFT_ALIGNMENT);

            add(studyPane, "growx, pushx, wrap");

        } else {

            add(studyPane);
        }

        studyPane.refreshLayout();
    }

    public boolean isPatient(MediaSeriesGroup patient) {
        return Objects.equals(currentPatient, patient);
    }

    public Optional<MediaSeriesGroup> getCurrentPatient() {
        return Optional.ofNullable(currentPatient);
    }

    // =========================================================
    // Main layout configuration
    // =========================================================

    private void updateLayout() {

        if (EMBEDDED) {

            setLayout(
                    new MigLayout(
                            EMBEDDED_LAYOUT_CONSTRAINTS,
                            EMBEDDED_COLUMN_CONSTRAINTS,
                            "[]"
                    )
            );

            return;
        }

        String layoutConstraints =
                explorer.isVerticalLayout()
                        ? VERTICAL_LAYOUT_CONSTRAINTS
                        : HORIZONTAL_LAYOUT_CONSTRAINTS;

        setLayout(
                new MigLayout(
                        layoutConstraints,
                        COLUMN_CONSTRAINTS
                )
        );
    }

    private boolean hasVisibleContent(StudyPane studyPane) {

        return studyPane != null
                && studyPane.hasSeriesPanes();
    }

    private void addStudyPane(StudyPane studyPane) {

        // Preserve the original standalone behavior.
        // In embedded mode, let MigLayout determine the size.

        if (!EMBEDDED) {
            studyPane.setSize(STUDY_PANE_SIZE);
        }

        addPane(studyPane);

        if (!EMBEDDED) {
            studyPane.doLayout();
        }
    }

    private Stream<StudyPane> getStudyPanes() {

        return Arrays.stream(getComponents())
                .filter(StudyPane.class::isInstance)
                .map(StudyPane.class::cast);
    }

    // =========================================================
    // Scrollable implementation
    // =========================================================

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return getPreferredSize();
    }

    @Override
    public int getScrollableUnitIncrement(
            Rectangle visibleRect,
            int orientation,
            int direction) {

        return EMBEDDED
                ? GuiUtils.getScaleLength(16)
                : 16;
    }

    @Override
    public int getScrollableBlockIncrement(
            Rectangle visibleRect,
            int orientation,
            int direction) {

        int increment = getScrollableUnitIncrement(
                visibleRect,
                orientation,
                direction
        );

        int visibleSize =
                orientation == SwingConstants.VERTICAL
                        ? visibleRect.height
                        : visibleRect.width;

        return Math.max(
                increment,
                visibleSize - increment
        );
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {

        // Force PatientPane to occupy the viewport width.

        if (EMBEDDED) {
            return true;
        }

        return getParent() instanceof javax.swing.JViewport viewport
                && viewport.getWidth() > getPreferredSize().width;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {

        // Keep vertical scrolling available.

        return false;
    }

    // =========================================================
    // Patient identity masking
    // =========================================================

    public void refreshIdentityLabels() {

        showTitle(titleShown);

        getStudyPanes()
                .forEach(StudyPane::refreshIdentityLabels);

        revalidate();
        repaint();
    }
}
