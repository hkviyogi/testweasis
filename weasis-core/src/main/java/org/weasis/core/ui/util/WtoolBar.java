/*
 * Copyright (c) 2009-2020 Weasis Team and other contributors.
 *
 * This program and the accompanying materials are made available under the terms of the Eclipse
 * Public License 2.0 which is available at https://www.eclipse.org/legal/epl-2.0, or the Apache
 * License, Version 2.0 which is available at https://www.apache.org/licenses/LICENSE-2.0.
 *
 * SPDX-License-Identifier: EPL-2.0 OR Apache-2.0
 */
package org.weasis.core.ui.util;

import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.Font;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Action;
import javax.swing.AbstractButton;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;
import javax.swing.LookAndFeel;
import javax.swing.UIManager;
import com.formdev.flatlaf.util.UIScale;
import org.weasis.core.api.gui.Insertable;
import org.weasis.core.api.util.ResourceUtil;

public class WtoolBar extends JToolBar implements Toolbar {
  private static final boolean EMBEDDED = Boolean.getBoolean("weasis.embedded");
  private final String barName;
  private int barPosition;
  private Insertable attachedInsertable;

  public WtoolBar(String barName, int position) {
    setFloatable(false);
    setBorder(null);
    this.barName = barName;
    this.barPosition = position;
    if (EMBEDDED) {
      setBackground(new Color(16, 27, 69));
      setOpaque(true);
    }
    addSeparator();
  }

  @Override
  protected void addImpl(Component comp, Object constraints, int index) {
    super.addImpl(comp, constraints, index);
    if (EMBEDDED && (comp instanceof JButton || comp instanceof JToggleButton)
        && comp instanceof AbstractButton button && !"empty".equals(barName)) {
      styleButton(button);
      if (Boolean.parseBoolean(System.getProperty("anatovision.toolbar.labels", "true"))) {
        installButtonLabel(button);
      }
    }
  }

  private static void styleButton(AbstractButton button) {
    // Preserve custom button UI, icons, action, model and tooltip.
    LookAndFeel laf = UIManager.getLookAndFeel();
    if (laf == null || !laf.getClass().getName().startsWith("com.formdev.flatlaf.")) {
      return;
    }
    button.setBackground(new Color(24, 61, 133));
    button.setForeground(new Color(245, 250, 255));
    button.setRolloverEnabled(true);
    button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    button.setMargin(new Insets(8, 10, 8, 10));
    if (button.getClientProperty("FlatLaf.style") == null) {
      button.putClientProperty("FlatLaf.style",
        "arc: 16; toolbar.spacingInsets: 3,4,3,4; "
        + "toolbar.hoverBackground: #245BC4; toolbar.pressedBackground: #1941B4; "
        + "toolbar.selectedBackground: #305FFF; toolbar.selectedForeground: #F5FAFF");
    }
  }

  // Labels are presentation only: never replace the Action or ButtonModel.
  private static final String LABEL_INSTALLED = "anatovision.label.installed";
  private static final String GENERATED_LABEL = "anatovision.label.generated";

  private static void installButtonLabel(AbstractButton button) {
    if (Boolean.TRUE.equals(button.getClientProperty(LABEL_INSTALLED))) {
      return;
    }
    button.putClientProperty(LABEL_INSTALLED, Boolean.TRUE);
    button.addPropertyChangeListener(event -> {
      String property = event.getPropertyName();
      if ("ToolTipText".equals(property) || "icon".equals(property)
          || "action".equals(property)) {
        SwingUtilities.invokeLater(() -> updateButtonLabel(button));
      }
    });
    // Subclasses sometimes assign the icon or tooltip after adding the button.
    SwingUtilities.invokeLater(() -> updateButtonLabel(button));
  }

  private static void updateButtonLabel(AbstractButton button) {
    if (button.getIcon() == null || button.getHideActionText()
        || Boolean.TRUE.equals(button.getClientProperty("anatovision.label.skip"))) {
      return;
    }
    String current = button.getText();
    Object generated = button.getClientProperty(GENERATED_LABEL);
    if (current != null && !current.isBlank() && !current.equals(generated)) {
      return; // Preserve text explicitly provided by the original toolbar.
    }
    String label = button.getToolTipText();
    if ((label == null || label.isBlank()) && button.getAction() != null) {
      Object name = button.getAction().getValue(Action.NAME);
      if (name instanceof String value) label = value;
    }
    if (label == null) return;
    // Do not turn rich, multiline help or long descriptions into toolbar text.
    label = label.strip();
    if (label.isEmpty() || label.indexOf('<') >= 0 || label.indexOf('\n') >= 0
        || label.indexOf('\r') >= 0) {
      if (generated != null && current != null && current.equals(generated)) {
        button.setText(null);
        button.putClientProperty(GENERATED_LABEL, null);
      }
      return;
    }

if (label.length() > 20) {
    label = label.substring(0, 17).stripTrailing() + "...";
}

    button.putClientProperty(GENERATED_LABEL, label);
    button.setText(label);
    button.setHorizontalAlignment(SwingConstants.CENTER);
    button.setVerticalAlignment(SwingConstants.CENTER);
    button.setHorizontalTextPosition(SwingConstants.CENTER);
    button.setVerticalTextPosition(SwingConstants.BOTTOM);
    button.setIconTextGap(UIScale.scale(5));
    Font font = button.getFont();
    if (font != null) button.setFont(font.deriveFont(Font.PLAIN, (float) UIScale.scale(10)));
    button.revalidate();
    button.repaint();
  }

  @Override
  public void addSeparator() {
    if (EMBEDDED) {
      add(Box.createRigidArea(new Dimension(UIScale.scale(8), 0)));
      add(new JToolBar.Separator(new Dimension(UIScale.scale(3), UIScale.scale(ResourceUtil.TOOLBAR_ICON_SIZE + 12))));
      add(Box.createRigidArea(new Dimension(UIScale.scale(4), 0)));
    } else {
      add(Box.createRigidArea(new Dimension(5, 0)));
      add(new JToolBar.Separator(new Dimension(3, ResourceUtil.TOOLBAR_ICON_SIZE)));
    }
  }

  @Override public Type getType() { return Type.TOOLBAR; }
  @Override public int getComponentPosition() { return barPosition; }
  @Override public void setComponentPosition(int position) { this.barPosition = position; }
  public Insertable getAttachedInsertable() { return attachedInsertable; }
  public void setAttachedInsertable(Insertable attachedInsertable) { this.attachedInsertable = attachedInsertable; }
  @Override public String toString() { return barName; }
  @Override public String getComponentName() { return barName; }
  @Override public final WtoolBar getComponent() { return this; }
  @Override public boolean isComponentEnabled() { return isEnabled(); }
  @Override public void setComponentEnabled(boolean enabled) {
    if (isComponentEnabled() != enabled) { setEnabled(enabled); }
  }
}
