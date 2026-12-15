package com.autototem.module;

public enum Category {
    COMBAT("Combat"),
    VISUAL("Visual");

    public final String label;

    Category(String label) {
        this.label = label;
    }
}
