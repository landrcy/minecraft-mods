package com.nanomultitool.item;

public enum ToolForm {
    PICKAXE(0, "Pickaxe", 1 << 0),
    SHOVEL(1, "Shovel", 1 << 1),
    AXE(2, "Axe", 1 << 2),
    SWORD(3, "Sword", 1 << 3),
    BOW(4, "Compound Bow", 1 << 4);

    public static final int ALL_MEGA_MASK = (1 << 5) - 1;

    public final int id;
    public final String label;
    public final int megaBit;

    ToolForm(int id, String label, int megaBit) {
        this.id = id;
        this.label = label;
        this.megaBit = megaBit;
    }

    public static ToolForm byId(int id) {
        for (ToolForm f : values()) {
            if (f.id == id) return f;
        }
        return PICKAXE;
    }

    public boolean isMegaUnlocked(int mask) {
        return (mask & this.megaBit) != 0;
    }
}
