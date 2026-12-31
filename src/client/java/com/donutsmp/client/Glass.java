package com.donutsmp.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

final class Glass {
    static final int TEXT = 0xFFF0F5F2;
    static final int MUTED = 0xFFAFBDBA;
    static final int QUIET = 0xFF879994;
    private static final Style REGULAR = Style.EMPTY.withFont(new FontDescription.Resource(DonutClient.id("regular")));
    private static final Style BOLD = Style.EMPTY.withFont(new FontDescription.Resource(DonutClient.id("bold")));
    private static final Map<String, Identifier> SPRITES = new HashMap<>();
    final GuiGraphicsExtractor g;
    private final Font font;

    Glass(GuiGraphicsExtractor g, Font font) { this.g = g; this.font = font; }

    void tile(String name, int x, int y, int w, int h) {
        g.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITES.computeIfAbsent(name, DonutClient::id), x, y, w, h);
    }

    void rect(int x, int y, int w, int h, int color) { g.fill(x, y, x + w, y + h, color); }

    void pill(int x, int y, int w, int h, int color) {
        double r = Math.min(w, h) / 2.0;
        for (int i = 0; i < h; i++) {
            double dy = Math.max(0, Math.abs(i + 0.5 - h / 2.0) - (h / 2.0 - r));
            int inset = (int) (r - Math.sqrt(Math.max(0, r * r - dy * dy)));
            rect(x + inset, y + i, w - inset * 2, 1, color);
        }
    }

    private Component styled(String text, boolean bold) { return Component.literal(text).withStyle(bold ? BOLD : REGULAR); }
    int measure(String text, boolean bold) { return font.width(styled(text, bold)); }
    void label(String text, int x, int y, int color, boolean bold) { g.text(font, styled(text, bold), x, y, color, false); }

    void sized(String text, int x, int y, float scale, int color, boolean bold) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale);
        label(text, 0, 0, color, bold);
        g.pose().popMatrix();
    }

    void center(String text, int x, int y, int color, boolean bold) { label(text, x - measure(text, bold) / 2, y, color, bold); }

    String trim(String text, int width, boolean bold) {
        if (width < measure("…", bold)) return "";
        while (!text.isEmpty() && measure(text, bold) > width) {
            int end = text.endsWith("…") ? text.length() - 1 : text.length();
            text = text.substring(0, text.offsetByCodePoints(end, -1)).stripTrailing() + "…";
        }
        return text;
    }

    void fit(String text, int x, int y, int width, int color, boolean bold) { label(trim(text, width, bold), x, y, color, bold); }

    List<String> wrap(String text, int width, int limit) {
        List<String> rows = new ArrayList<>();
        String remaining = text;
        while (!remaining.isBlank() && rows.size() < limit) {
            if (rows.size() == limit - 1 || measure(remaining, false) <= width) {
                rows.add(trim(remaining, width, false));
                break;
            }
            int split = remaining.length();
            do { split = remaining.lastIndexOf(' ', split - 1); }
            while (split > 0 && measure(remaining.substring(0, split), false) > width);
            if (split <= 0) {
                rows.add(trim(remaining, width, false));
                break;
            }
            rows.add(remaining.substring(0, split));
            remaining = remaining.substring(split + 1).stripLeading();
        }
        return rows;
    }

    void paragraph(String text, int x, int y, int width, int maxLines, int color) {
        for (String line : wrap(text, width, maxLines)) {
            label(line, x, y, color, false);
            y += 14;
        }
    }

    void toggle(int x, int y, boolean active, int accent) {
        pill(x, y, 36, 20, active ? accent : 0xFF505C5C);
        pill(x + 1, y + 1, 34, 18, active ? accent : 0xFF343D3F);
        pill(x + (active ? 18 : 3), y + 3, 14, 14, active ? 0xFF1C392F : 0xFFF1F7F6);
    }
}
