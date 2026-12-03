package com.anankor.mod.nature;

import com.anankor.mod.anankor;

/**
 * The seven fundamental Natures of Anankor.
 */
public enum Nature {
    FIRE("fire"),
    WATER("water"),
    EARTH("earth"),
    SPACE("space"),
    ELECTRICITY("electricity"),
    LIGHT("light"),
    DARK("dark");

    private final String id;

    Nature(String id) {
        this.id = id;
    }

    public String getId() {
        return id;
    }

    public String getTranslationKey() {
        return "nature." + anankor.MODID + "." + id;
    }
}
