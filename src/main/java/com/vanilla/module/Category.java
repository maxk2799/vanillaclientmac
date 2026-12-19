package com.vanilla.module;

public enum Category {
    COMBAT("Combat"),
    CPVP("CPvP"),
    MACE("Mace"),
    MOVEMENT("Movement"),
    VISUAL("Visual"),
    MISC("Misc");

    public final String display;
    Category(String display) { this.display = display; }
}
