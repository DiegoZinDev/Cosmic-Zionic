package com.zionic.core.ui;

import com.zionic.core.color.ZioPalette;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Clean procedural Obsidian-Purple & Neon-Gold/Cyan/Crimson/Sgardian UI widget renderer
 * built natively on Minecraft 26.1.2's GuiGraphicsExtractor.
 */
public final class ZioGuiWidgets {
    private ZioGuiWidgets() {}

    public static void drawObsidianPanel(GuiGraphicsExtractor gfx, int x, int y, int width, int height, int borderAccentArgb) {
        // Outer shadow & glowing border
        gfx.fill(x - 2, y - 2, x + width + 2, y + height + 2, ZioPalette.OBSIDIAN_PURPLE_DARK);
        gfx.fill(x - 1, y - 1, x + width + 1, y + height + 1, borderAccentArgb);
        // Inner Obsidian Purple gradient panel
        gfx.fillGradient(x, y, x + width, y + height, ZioPalette.OBSIDIAN_PURPLE_LIGHT, ZioPalette.OBSIDIAN_PURPLE_DARK);
    }

    public static void drawSlotFrame(GuiGraphicsExtractor gfx, int x, int y, int accentArgb) {
        gfx.fill(x - 1, y - 1, x + 17, y + 17, accentArgb);
        gfx.fill(x, y, x + 16, y + 16, 0xFF0E0518);
    }

    public static void drawVerticalEnergyBar(
        GuiGraphicsExtractor gfx,
        int x,
        int y,
        int width,
        int height,
        long stored,
        long capacity,
        int colorBottom,
        int colorTop
    ) {
        gfx.fill(x - 1, y - 1, x + width + 1, y + height + 1, ZioPalette.SGARDIAN_RUNE_AMBER);
        gfx.fill(x, y, x + width, y + height, 0xFF090312);
        if (capacity <= 0L || stored <= 0L) return;

        double ratio = Math.clamp((double) stored / (double) capacity, 0.0, 1.0);
        int filled = (int) Math.round(height * ratio);
        if (filled > 0) {
            gfx.fillGradient(x, y + (height - filled), x + width, y + height, colorTop, colorBottom);
        }
    }

    public static void drawHorizontalProgressBar(
        GuiGraphicsExtractor gfx,
        int x,
        int y,
        int width,
        int height,
        float progress01,
        int accentArgb
    ) {
        gfx.fill(x - 1, y - 1, x + width + 1, y + height + 1, 0xFF3D1E5D);
        gfx.fill(x, y, x + width, y + height, 0xFF0B0414);
        int filled = Math.round(width * Math.clamp(progress01, 0.0f, 1.0f));
        if (filled > 0) {
            gfx.fillGradient(x, y, x + filled, y + height, accentArgb, ZioPalette.SGARDIAN_STAR_WHITE);
        }
    }
}
