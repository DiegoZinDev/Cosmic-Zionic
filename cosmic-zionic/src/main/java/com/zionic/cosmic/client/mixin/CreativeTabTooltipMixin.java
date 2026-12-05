package com.zionic.cosmic.client.mixin;

import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(CreativeModeInventoryScreen.class)
abstract class CreativeTabTooltipMixin {
    private static final String ZIONIC_TITLE = "itemGroup.cosmiczionic";
    private static final long PERIOD_MS = 2800L;
    private static final int[] PALETTE = {0xA04DFF, 0x000000, 0xFFFFFF};

    @ModifyArg(
        method = "checkTabHovering",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;setTooltipForNextFrame(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;II)V"),
        index = 1
    )
    private Component zionic$animateTabTooltip(Component tooltip) {
        if (!(tooltip.getContents() instanceof TranslatableContents translated) || !ZIONIC_TITLE.equals(translated.getKey())) {
            return tooltip;
        }

        String label = tooltip.getString();
        MutableComponent animated = Component.empty();
        double phase = (System.nanoTime() / 1_000_000L % PERIOD_MS) / (double) PERIOD_MS;
        int count = label.codePointCount(0, label.length());
        for (int offset = 0, index = 0; offset < label.length(); index++) {
            int end = offset + Character.charCount(label.codePointAt(offset));
            double position = index / (double) Math.max(1, count - 1) - phase;
            double palettePosition = (position - Math.floor(position)) * PALETTE.length;
            int segment = (int) palettePosition;
            double blend = palettePosition - segment;
            int color = zionic$lerpRgb(PALETTE[segment], PALETTE[(segment + 1) % PALETTE.length], blend);
            // A light offset keeps the black part of the wave legible on dark tooltips.
            int shadow = (((color >> 16) & 255) + ((color >> 8) & 255) + (color & 255) < 145)
                ? 0xFFBCA2D9 : 0xFF241234;
            animated.append(Component.literal(label.substring(offset, end))
                .withStyle(Style.EMPTY.withColor(color).withShadowColor(shadow)));
            offset = end;
        }
        return animated;
    }

    private static int zionic$lerpRgb(int from, int to, double blend) {
        int color = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = (from >> shift) & 255;
            int b = (to >> shift) & 255;
            color |= ((int) Math.round(a + (b - a) * blend)) << shift;
        }
        return color;
    }
}

