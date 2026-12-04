package com.maximasoft.onedrop.render;

/** Per-window look: frame material, glass tint, lights in the background. */
public final class Theme {
    public static final int GRAIN_NONE = 0, GRAIN_WOOD = 1, GRAIN_METAL = 2, GRAIN_PAINT = 3;

    public final int base, light, dark, grain, glassTint;
    public final int[] bokeh;
    public final float bokehSpeed;
    public final int rainColor;
    public final boolean lightning;

    Theme(int base, int light, int dark, int grain, int glassTint, int[] bokeh, float bokehSpeed, int rainColor, boolean lightning) {
        this.base = base;
        this.light = light;
        this.dark = dark;
        this.grain = grain;
        this.glassTint = glassTint;
        this.bokeh = bokeh;
        this.bokehSpeed = bokehSpeed;
        this.rainColor = rainColor;
        this.lightning = lightning;
    }

    public static Theme of(int chapter) {
        switch (chapter) {
            case 1: return new Theme(0xFFE6DDCF, 0xFFFFFFFF, 0xFF8F8576, GRAIN_PAINT, 0x1A6080A0,
                    new int[]{0xFFFFB74D, 0xFFFFE0B2, 0xFFFFCC80}, 0.02f, 0x30DDEEFF, false);
            case 2: return new Theme(0xFF2E3236, 0xFF6E777D, 0xFF0E1012, GRAIN_METAL, 0x22104050,
                    new int[]{0xFFFFB74D, 0xFFFF8A65, 0xFF80DEEA, 0xFFFFF59D}, -0.5f, 0x30CCE6FF, false);
            case 3: return new Theme(0xFF5A3A22, 0xFF94694A, 0xFF2A180C, GRAIN_WOOD, 0x14FFB060,
                    new int[]{0xFFFFB74D, 0xFFFFD180, 0xFFFF8A65}, 0.01f, 0x28FFFFFF, false);
            case 4: return new Theme(0xFF19191D, 0xFF44444E, 0xFF040405, GRAIN_NONE, 0x22000818,
                    new int[]{0xFFFF1744, 0xFF00E676, 0xFFFFC400, 0xFFFFFFFF, 0xFFFF5252}, 0.05f, 0x40DDEEFF, true);
            case 5: return new Theme(0xFFD9E0E2, 0xFFFFFFFF, 0xFF8C9A9E, GRAIN_METAL, 0x10A0C0C0,
                    new int[]{0xFFFFFFFF, 0xFFB2EBF2}, 0.005f, 0x20FFFFFF, false);
            case 6: return new Theme(0xFF3C4854, 0xFF91A5B7, 0xFF161C23, GRAIN_METAL, 0x2A0A2040,
                    new int[]{0xFF90CAF9, 0xFFFFCC80, 0xFFFFFFFF, 0xFFFF8A80}, 0.01f, 0x38DDEEFF, true);
            case 7: return new Theme(0xFF5C6470, 0xFFA3ACB7, 0xFF262B32, GRAIN_METAL, 0x16FFC080,
                    new int[]{0xFFFFE0B2, 0xFFFFCC80, 0xFFFFFFFF}, -0.25f, 0x34EEEEFF, false);
            default: return new Theme(0xFF6B4A35, 0xFF9C7556, 0xFF33221A, GRAIN_WOOD, 0x14FFB060,
                    new int[]{0xFFFFB74D, 0xFFFFE0B2, 0xFF80DEEA, 0xFFF48FB1}, 0.01f, 0x28FFFFFF, false);
        }
    }
}
