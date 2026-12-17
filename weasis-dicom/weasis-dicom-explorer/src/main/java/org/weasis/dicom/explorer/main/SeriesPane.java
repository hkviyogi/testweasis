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

import com.formdev.flatlaf.ui.FlatUIUtils;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.font.FontRenderContext;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.function.Function;
import javax.swing.*;
import net.miginfocom.swing.MigLayout;
import org.dcm4che3.data.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.weasis.core.api.gui.util.GuiExecutor;
import org.weasis.core.api.gui.util.GuiUtils;
import org.weasis.core.api.media.data.IdentityMask;
import org.weasis.core.api.media.data.MediaSeriesGroup;
import org.weasis.core.api.media.data.SeriesThumbnail;
import org.weasis.core.api.media.data.TagW;
import org.weasis.core.api.util.FontItem;
import org.weasis.core.api.util.ResourceUtil;
import org.weasis.core.util.StringUtil;
import org.weasis.dicom.codec.DicomSeries;
import org.weasis.dicom.codec.HiddenSeriesManager;
import org.weasis.dicom.codec.Redaction;
import org.weasis.dicom.codec.TagD;
import org.weasis.dicom.explorer.DicomModel;
import org.weasis.dicom.explorer.wado.LoadSeries;

public class SeriesPane extends JPanel {
  private static final Logger LOGGER = LoggerFactory.getLogger(SeriesPane.class);
  private static final boolean EMBEDDED = Boolean.getBoolean("weasis.embedded");
  private static final Color CARD = new Color(24, 61, 133);
  private static final Color HOVER = new Color(36, 91, 196);
  private static final Color BORDER = new Color(56, 125, 255);
  private static final Color ACCENT = new Color(0, 229, 255);
  private static final Color TEXT = new Color(245, 250, 255);
  private static final int LABEL_GAP = EMBEDDED ? 6 : 1;
  private static final String LAYOUT_CONSTRAINTS = "wrap 1, insets 0, gapy " + LABEL_GAP + "lp";
  private static final String COLUMN_CONSTRAINTS = "[center]";
  private final DicomSeries dicomSeries;
  private final JLabel label;
  private final DicomModel model;
  private SeriesThumbnail thumbnail;
  private int currentThumbnailSize;
  private boolean hovered;
  private final MouseAdapter hoverListener = new MouseAdapter() {
    @Override public void mouseEntered(MouseEvent e) { hovered = true; repaint(); }
    @Override public void mouseExited(MouseEvent e) {
      SwingUtilities.invokeLater(() -> {
        hovered = getMousePosition(true) != null;
        repaint();
      });
    }
  };

  public SeriesPane(DicomSeries dicomSeries, DicomModel model) {
    this.dicomSeries = Objects.requireNonNull(dicomSeries);
    this.model = Objects.requireNonNull(model);
    this.label = createDescriptionLabel();
    initializeLayout();
    initializeComponents();
  }

    private void initializeLayout() {

        System.out.println(
                "ANATOVISION: NEW SERIES PANE LOADED"
        );

        System.out.println(
                "ANATOVISION: Embedded = " + EMBEDDED
        );

        setLayout(new MigLayout(
                LAYOUT_CONSTRAINTS,
                COLUMN_CONSTRAINTS
        ));

        setFocusable(false);

        setOpaque(false);

        setBorder(GuiUtils.getEmptyBorder(20));

        addMouseListener(hoverListener);
        label.addMouseListener(hoverListener);
    }

  @Override
  protected void paintComponent(Graphics g) {
    if (!EMBEDDED) {
      super.paintComponent(g);
      return;
    }
    Graphics2D g2 = (Graphics2D) g.create();
    try {
      g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      Color normal = FlatUIUtils.getUIColor(SeriesSelectionModel.BACKGROUND, Color.LIGHT_GRAY);
      // Keep the existing selection model authoritative; do not set selection from hover.
      boolean selected = !Objects.equals(getBackground(), normal);
      int arc = GuiUtils.getScaleLength(16);
      int inset = GuiUtils.getScaleLength(2);
      int w = Math.max(0, getWidth() - 2 * inset - 1);
      int h = Math.max(0, getHeight() - 2 * inset - 1);
      g2.setColor(selected ? HOVER : hovered ? HOVER : CARD);
      g2.fillRoundRect(inset, inset, w, h, arc, arc);
      g2.setColor(selected || hovered ? ACCENT : BORDER);
      g2.setStroke(new BasicStroke(GuiUtils.getScaleLength(selected ? 2 : 1)));
      g2.drawRoundRect(inset, inset, w, h, arc, arc);
    } finally { g2.dispose(); }
  }

  private void initializeComponents() {
    currentThumbnailSize = SeriesThumbnail.getThumbnailSizeFromPreferences();
    thumbnail = getOrCreateThumbnail();
    if (thumbnail != null) {
      add(thumbnail);
      if (EMBEDDED) thumbnail.addMouseListener(hoverListener);
    }
    updateSize(currentThumbnailSize);
    add(label);
  }

  public void updateThumbnail() {
    SeriesThumbnail newThumb = (SeriesThumbnail) dicomSeries.getTagValue(TagW.Thumbnail);
    if (newThumb != this.thumbnail) {
      if (EMBEDDED && this.thumbnail != null) this.thumbnail.removeMouseListener(hoverListener);
      this.thumbnail = newThumb;
      removeAll();
      if (this.thumbnail != null) {
        add(this.thumbnail);
        if (EMBEDDED) this.thumbnail.addMouseListener(hoverListener);
      }
      add(label);
      updateSize(currentThumbnailSize);
      revalidate();
      repaint();
    }
  }

  private SeriesThumbnail getOrCreateThumbnail() {
    SeriesThumbnail thumb = (SeriesThumbnail) dicomSeries.getTagValue(TagW.Thumbnail);
    if (thumb == null) {
      thumb = createThumbnail(dicomSeries, model, currentThumbnailSize);
      if (thumb != null) dicomSeries.setTag(TagW.Thumbnail, thumb);
    }
    return thumb;
  }

  private JLabel createDescriptionLabel() {
    JLabel descLabel = new JLabel(getSeriesDescription(), SwingConstants.CENTER);
    descLabel.setFont(EMBEDDED ? new Font("Segoe UI", Font.BOLD, GuiUtils.getScaleLength(14)) : FontItem.MINI.getFont());
    if (EMBEDDED) descLabel.setForeground(TEXT);
    descLabel.setFocusable(false);
    return descLabel;
  }

  private String getSeriesDescription() {
    String desc = TagD.getTagValue(dicomSeries, Tag.SeriesDescription, String.class);
    desc = IdentityMask.maskText(TagD.get(Tag.SeriesDescription), desc);
    return desc == null ? StringUtil.EMPTY_STRING : desc;
  }

  public void updateSize(int thumbnailSize) {
    if (thumbnailSize <= 0) {
      LOGGER.warn("Invalid thumbnail size: {}", thumbnailSize);
      return;
    }
    if (!EMBEDDED && currentThumbnailSize == thumbnailSize
        && label.getMaximumSize() != null && label.getMaximumSize().width == thumbnailSize) return;
    currentThumbnailSize = thumbnailSize;
    updateThumbnailSize(thumbnailSize);
    updateLabelSize(thumbnailSize);
    SwingUtilities.invokeLater(() -> { revalidate(); repaint(); });
  }

  private void updateThumbnailSize(int thumbnailSize) {
    SeriesThumbnail thumb = (SeriesThumbnail) dicomSeries.getTagValue(TagW.Thumbnail);
    if (thumb != null) thumb.setThumbnailSize(thumbnailSize);
  }

  private void updateLabelSize(int thumbnailSize) {
    try {
      FontRenderContext frc = new FontRenderContext(null, false, false);
      int width = GuiUtils.getScaleLength(thumbnailSize);
      int height = (int) Math.ceil(label.getFont().getStringBounds("0", frc).getHeight())
          + GuiUtils.getScaleLength(LABEL_GAP);
      Dimension dimension = new Dimension(width, height);
      label.setPreferredSize(dimension);
      label.setMaximumSize(dimension);
    } catch (Exception e) {
      LOGGER.warn("Error updating label size of thumbnail: {}", thumbnailSize, e);
    }
  }

  public void updateText() {
    String description = getSeriesDescription();
    SwingUtilities.invokeLater(() -> label.setText(description));
  }

  public boolean isSeries(MediaSeriesGroup sequence) { return this.dicomSeries.equals(sequence); }
  public DicomSeries getDicomSeries() { return dicomSeries; }
  public JLabel getLabel() { return label; }
  public DicomModel getModel() { return model; }
  public int getCurrentThumbnailSize() { return currentThumbnailSize; }

  public static SeriesThumbnail createThumbnail(DicomSeries series, DicomModel dicomModel, int thumbnailSize) {
    if (series == null || dicomModel == null || thumbnailSize <= 0) {
      LOGGER.warn("Invalid parameters for thumbnail creation: series={}, model={}, size={}", series, dicomModel, thumbnailSize);
      return null;
    }
    Callable<SeriesThumbnail> callable = () -> createThumbnailInternal(series, dicomModel, thumbnailSize);
    FutureTask<SeriesThumbnail> future = new FutureTask<>(callable);
    try {
      GuiExecutor.invokeAndWait(future);
      return future.get();
    } catch (InterruptedException e) {
      LOGGER.warn("Thumbnail creation interrupted for series: {}", series);
      Thread.currentThread().interrupt();
      return null;
    } catch (ExecutionException e) {
      LOGGER.error("Error creating thumbnail for series: {}", series, e);
      return null;
    }
  }

  private static SeriesThumbnail createThumbnailInternal(DicomSeries series, DicomModel dicomModel, int thumbnailSize) {
    Function<String, Set<ResourceUtil.ResourceIconPath>> drawIcons = HiddenSeriesManager::getRelatedIcons;
    SeriesThumbnail thumb = new SeriesThumbnail(series, thumbnailSize, drawIcons, Redaction.thumbnailOps(series));
    if (series.getSeriesLoader() instanceof LoadSeries loader) {
      thumb.setProgressBar(loader.isDone() ? null : loader.getProgressBar());
    }
    thumb.registerListeners();
    ThumbnailMouseAndKeyAdapter thumbAdapter = new ThumbnailMouseAndKeyAdapter(series, dicomModel, null);
    thumb.addMouseListener(thumbAdapter);
    thumb.addKeyListener(thumbAdapter);
    return thumb;
  }

  public void dispose() {
    if (EMBEDDED && thumbnail != null) thumbnail.removeMouseListener(hoverListener);
    SeriesThumbnail thumb = (SeriesThumbnail) dicomSeries.getTagValue(TagW.Thumbnail);
    if (thumb != null) thumb.removeMouseAndKeyListener();
  }
}
