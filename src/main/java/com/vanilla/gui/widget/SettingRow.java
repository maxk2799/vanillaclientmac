package com.vanilla.gui.widget;

import com.vanilla.gui.Theme;
import com.vanilla.setting.*;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/** Builds the right row widget for a given Setting<?>. Dark-themed. */
public final class SettingRow {

    public static JComponent of(Setting<?> s) {
        if (s instanceof BooleanSetting bs) return booleanRow(bs);
        if (s instanceof NumberSetting ns)  return numberRow(ns);
        if (s instanceof ModeSetting ms)    return modeRow(ms);
        return placeholder(s);
    }

    private static JComponent booleanRow(BooleanSetting s) {
        JPanel row = baseRow(s);
        ToggleSwitch sw = new ToggleSwitch(s::get, s::set);
        row.add(sw, BorderLayout.EAST);
        return row;
    }

    private static JComponent modeRow(ModeSetting s) {
        JPanel row = baseRow(s);
        JComboBox<String> box = new JComboBox<>(s.modes.toArray(new String[0]));
        box.setSelectedItem(s.get());
        box.setBackground(Theme.BG_PANEL);
        box.setForeground(Theme.TEXT);
        box.setFont(Theme.BODY);
        box.addActionListener(e -> s.set((String) box.getSelectedItem()));
        row.add(box, BorderLayout.EAST);
        return row;
    }

    private static JComponent numberRow(NumberSetting s) {
        JPanel row = baseRow(s);
        int steps = (int) Math.max(1, Math.round((s.max - s.min) / s.step));
        int cur = (int) Math.round((s.get() - s.min) / s.step);

        JPanel east = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        east.setOpaque(false);

        JLabel readout = new JLabel(fmt(s.get(), s.step));
        readout.setForeground(Theme.TEXT);
        readout.setFont(Theme.MONO);

        JSlider sl = new JSlider(0, steps, cur);
        sl.setOpaque(false);
        sl.setPreferredSize(new Dimension(180, 20));
        sl.setFocusable(false);
        sl.setBackground(Theme.BG_CARD);
        sl.setForeground(Theme.ACCENT);
        sl.addChangeListener(e -> {
            double v = s.min + sl.getValue() * s.step;
            v = Math.round(v / s.step) * s.step;
            s.set(v);
            readout.setText(fmt(v, s.step));
            Container c = row.getParent();
            while (c != null) { c.repaint(); c = c.getParent(); } // refresh badges
        });
        east.add(sl);
        east.add(readout);
        row.add(east, BorderLayout.EAST);
        return row;
    }

    private static JComponent placeholder(Setting<?> s) {
        JPanel row = baseRow(s);
        JLabel v = new JLabel(String.valueOf(s.get()));
        v.setForeground(Theme.TEXT_DIM);
        v.setFont(Theme.BODY);
        row.add(v, BorderLayout.EAST);
        return row;
    }

    // -- shared ---------------------------------------------------------

    private static JPanel baseRow(Setting<?> s) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        row.setBorder(new EmptyBorder(2, 0, 2, 0));

        JPanel label = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        label.setOpaque(false);
        JLabel name = new JLabel(s.name);
        name.setForeground(Theme.TEXT);
        name.setFont(Theme.BODY);
        label.add(name);

        WarningBadge wb = new WarningBadge(s::warning);
        wb.setPreferredSize(new Dimension(16, 16));
        label.add(wb);

        row.add(label, BorderLayout.WEST);
        return row;
    }

    private static String fmt(double v, double step) {
        return step >= 1.0 ? Integer.toString((int) Math.round(v)) : String.format("%.2f", v);
    }
}
