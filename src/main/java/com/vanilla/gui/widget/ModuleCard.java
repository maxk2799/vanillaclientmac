package com.vanilla.gui.widget;

import com.vanilla.gui.Theme;
import com.vanilla.module.Module;
import com.vanilla.setting.BooleanSetting;
import com.vanilla.setting.KeybindSetting;
import com.vanilla.setting.ModeSetting;
import com.vanilla.setting.NumberSetting;
import com.vanilla.setting.Setting;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * One module per card. Collapsed by default — shows name, description,
 * toggle switch, and a ⚠ dot if any setting carries a warning. Click the
 * header to expand into inline settings (sliders, toggles, dropdowns).
 */
public final class ModuleCard extends RoundedPanel {

    private final Module module;
    private final JPanel body;
    private boolean expanded;

    public ModuleCard(Module m) {
        super(12, new BorderLayout());
        this.module = m;
        setBorder(new EmptyBorder(10, 14, 10, 14));
        setAccent(Theme.categoryAccent(m.category.display));

        JPanel header = buildHeader();
        body = buildBody();
        body.setVisible(false);

        add(header, BorderLayout.NORTH);
        add(body, BorderLayout.CENTER);

        header.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getX() > getWidth() - 60) return; // don't collapse when clicking the toggle
                expanded = !expanded;
                body.setVisible(expanded);
                revalidate(); repaint();
                Container c = getParent();
                while (c != null) { c.revalidate(); c.repaint(); c = c.getParent(); }
            }
        });
    }

    private JPanel buildHeader() {
        JPanel h = new JPanel(new BorderLayout(10, 0));
        h.setOpaque(false);

        JPanel left = new JPanel();
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        left.setOpaque(false);

        JLabel name = new JLabel(module.name);
        name.setForeground(Theme.TEXT);
        name.setFont(Theme.H1);

        JLabel desc = new JLabel(module.description);
        desc.setForeground(Theme.TEXT_DIM);
        desc.setFont(Theme.SMALL);
        desc.setBorder(new EmptyBorder(2, 0, 0, 0));

        left.add(name);
        left.add(desc);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);

        WarningBadge warn = new WarningBadge(this::anyWarning);
        right.add(warn);

        ToggleSwitch sw = new ToggleSwitch(module::isEnabled, module::setEnabled);
        right.add(sw);

        h.add(left,  BorderLayout.CENTER);
        h.add(right, BorderLayout.EAST);
        h.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return h;
    }

    private JPanel buildBody() {
        JPanel b = new JPanel();
        b.setLayout(new BoxLayout(b, BoxLayout.Y_AXIS));
        b.setOpaque(false);
        b.setBorder(new EmptyBorder(14, 0, 2, 0));
        for (Setting<?> s : module.settings()) {
            if (s instanceof KeybindSetting) continue; // future: show in header
            b.add(SettingRow.of(s));
            b.add(Box.createVerticalStrut(6));
        }
        return b;
    }

    private String anyWarning() {
        StringBuilder sb = new StringBuilder();
        for (Setting<?> s : module.settings()) {
            String w = s.warning();
            if (w != null) {
                if (sb.length() > 0) sb.append("\n");
                sb.append("• ").append(s.name).append(": ").append(w);
            }
        }
        return sb.length() == 0 ? null : "<html><body style='width:240px'>" + sb.toString().replace("\n", "<br>") + "</body></html>";
    }
}
