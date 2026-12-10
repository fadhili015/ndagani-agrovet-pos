package com.ndagani.pos.swing;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.Component;

/**
 * Small layout helpers shared by the Swing back-office panels.
 *
 * @author Ndagani Agrovet Development Team
 */
final class BoxUtils {

    private BoxUtils() { }

    /** A fixed horizontal gap, for use inside BoxLayout X-axis containers. */
    static Component hgap(int width) {
        return Box.createHorizontalStrut(width);
    }

    /** A fixed vertical gap, for use inside BoxLayout Y-axis containers. */
    static Component vgap(int height) {
        return Box.createVerticalStrut(height);
    }

    /**
     * Builds a left-aligned labelled row: a fixed-width label followed by
     * the field that takes the remaining space.
     */
    static JPanel row(String text, JComponent field) {
        JPanel row = new JPanel();
        row.setLayout(new BoxLayout(row, BoxLayout.X_AXIS));
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel l = new JLabel(text);
        l.setPreferredSize(new java.awt.Dimension(140, l.getPreferredSize().height));
        l.setMinimumSize(l.getPreferredSize());
        row.add(l);
        row.add(field);
        row.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));
        return row;
    }
}
