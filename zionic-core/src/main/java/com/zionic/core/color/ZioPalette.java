package com.zionic.core.color;

/**
 * Canonical color palette of the ZioNic ecosystem (Obsidian Purple base + 4 Tiers + Sgardios/Hell Annihilator accents).
 * All constants are packed 32-bit ARGB integers (0xAARRGGBB).
 */
public final class ZioPalette {
    private ZioPalette() {}

    // Base Dark Metals & Stones (Obsidian Purple family)
    public static final int OBSIDIAN_PURPLE_DARK   = 0xFF160724;
    public static final int OBSIDIAN_PURPLE        = 0xFF1E0B2E;
    public static final int OBSIDIAN_PURPLE_LIGHT  = 0xFF2E1248;

    // Tier 1: Proto-Zio (Electric Cyan)
    public static final int PROTO_ZIO_PRIMARY      = 0xFF00E5FF;
    public static final int PROTO_ZIO_CORE         = 0xFFB8FFFF;

    // Tier 2: Solaris (Solar Gold-Amber)
    public static final int SOLARIS_PRIMARY        = 0xFFFFB300;
    public static final int SOLARIS_CORE           = 0xFFFFF3C4;

    // Tier 3: Entropic (Abyssal Crimson & Deep Violet)
    public static final int ENTROPIC_PRIMARY       = 0xFFFF1744;
    public static final int ENTROPIC_VIOLET        = 0xFF4A0072;
    public static final int ENTROPIC_CORE          = 0xFFFF8A9B;

    // Tier 4: Sgardian ZioNic (Starlight White, Sgardian Purple, Gold-Amber Runes & Cosmic Magenta)
    public static final int SGARDIAN_PURPLE        = 0xFF7B2CBF;
    public static final int SGARDIAN_MAGENTA       = 0xFFD500F9;
    public static final int SGARDIAN_STAR_WHITE    = 0xFFF8FAFC;
    public static final int SGARDIAN_RUNE_AMBER    = 0xFFFFB300;

    // Hell Annihilator Accents
    public static final int HELL_ANNIHILATOR_BLACK = 0xFF07040A;
    public static final int HELL_EYE_GREEN         = 0xFF00FF66;

    public static int withAlpha(int rgb, int alpha) {
        return ((alpha & 0xFF) << 24) | (rgb & 0x00FFFFFF);
    }

    public static int lerpArgb(int c1, int c2, float t) {
        float clamped = Math.clamp(t, 0.0f, 1.0f);
        int a1 = (c1 >>> 24) & 0xFF, r1 = (c1 >>> 16) & 0xFF, g1 = (c1 >>> 8) & 0xFF, b1 = c1 & 0xFF;
        int a2 = (c2 >>> 24) & 0xFF, r2 = (c2 >>> 16) & 0xFF, g2 = (c2 >>> 8) & 0xFF, b2 = c2 & 0xFF;
        int a = (int) (a1 + (a2 - a1) * clamped);
        int r = (int) (r1 + (r2 - r1) * clamped);
        int g = (int) (g1 + (g2 - g1) * clamped);
        int b = (int) (b1 + (b2 - b1) * clamped);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static int tierColor(int tierIndex) {
        return switch (tierIndex) {
            case 0 -> PROTO_ZIO_PRIMARY;
            case 1 -> SOLARIS_PRIMARY;
            case 2 -> ENTROPIC_PRIMARY;
            default -> SGARDIAN_MAGENTA;
        };
    }
}
