package com.vanilla.gui;

import java.awt.*;

/** Centralised palette + fonts so the whole GUI reads as one system. */
public final class Theme {

    public static final Color BG            = new Color(16, 17, 20);
    public static final Color BG_PANEL      = new Color(23, 24, 28);
    public static final Color BG_CARD       = new Color(28, 30, 35);
    public static final Color BG_CARD_HOVER = new Color(35, 37, 44);
    public static final Color BG_SELECTED   = new Color(40, 44, 54);

    public static final Color TEXT          = new Color(230, 231, 235);
    public static final Color TEXT_DIM      = new Color(140, 142, 150);
    public static final Color TEXT_MUTED    = new Color(95, 97, 105);

    public static final Color ACCENT        = new Color(120, 220, 160);
    public static final Color ACCENT_DIM    = new Color(60, 110, 85);
    public static final Color WARN          = new Color(255, 180, 70);
    public static final Color DANGER        = new Color(255, 95, 95);
    public static final Color DIVIDER       = new Color(45, 47, 55);

    public static final Font  H1            = new Font(Font.SANS_SERIF, Font.BOLD,  14);
    public static final Font  BODY          = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
    public static final Font  BODY_B        = new Font(Font.SANS_SERIF, Font.BOLD,  12);
    public static final Font  SMALL         = new Font(Font.SANS_SERIF, Font.PLAIN, 11);
    public static final Font  MONO          = new Font(Font.MONOSPACED, Font.PLAIN, 11);

    public static Color categoryAccent(String cat) {
        return switch (cat.toLowerCase()) {
            case "combat"   -> new Color(255, 120, 110);
            case "cpvp"     -> new Color(210, 130, 255);
            case "mace"     -> new Color(255, 180, 90);
            case "movement" -> new Color(120, 180, 255);
            case "visual"   -> new Color(140, 230, 190);
            default         -> new Color(180, 180, 190);
        };
    }

    private Theme() {}
}
