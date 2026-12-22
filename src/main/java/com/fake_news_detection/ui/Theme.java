package com.fake_news_detection.ui;

import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.font.TextAttribute;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Warm editorial paper-and-ink design tokens on a 4px spacing scale.
 */
public final class Theme {

    private Theme() {
    }

    // 4px spacing scale
    public static final int SPACE_4 = 4;
    public static final int SPACE_8 = 8;
    public static final int SPACE_12 = 12;
    public static final int SPACE_16 = 16;
    public static final int SPACE_20 = 20;
    public static final int SPACE_24 = 24;

    // Radii (nested: outer 12 - 4 padding = 8 inner)
    public static final int RADIUS_TAG = 4;
    public static final int RADIUS_CONTROL = 8;
    public static final int RADIUS_CARD = 12;

    // Warm paper & ink ramp
    public static final Color BG_PAGE = new Color(0xF7, 0xF4, 0xEE);
    public static final Color BG_CARD = new Color(0xFD, 0xFB, 0xF7);
    public static final Color BG_RAISED = new Color(0xEF, 0xE9, 0xDF);
    public static final Color BG_RAISED_HOVER = new Color(0xE6, 0xDE, 0xD1);

    public static final Color HAIRLINE = new Color(31, 27, 22, 26);
    public static final Color HAIRLINE_STRONG = new Color(31, 27, 22, 48);

    public static final Color TEXT_PRIMARY = new Color(0x1F, 0x1B, 0x16);
    public static final Color TEXT_SECONDARY = new Color(0x5E, 0x55, 0x4A);
    public static final Color TEXT_MUTED = new Color(0x7B, 0x72, 0x66);

    // Single editorial accent
    public static final Color ACCENT = new Color(0x1E, 0x40, 0xAF);
    public static final Color ACCENT_HOVER = new Color(0x1E, 0x3A, 0x8A);
    public static final Color ACCENT_SOFT = new Color(0xEA, 0xEF, 0xFA);

    // Semantic colors tuned to warm paper
    public static final Color POSITIVE = new Color(0x15, 0x80, 0x3D);
    public static final Color POSITIVE_BG = new Color(0xEC, 0xFD, 0xF5);
    public static final Color NEGATIVE = new Color(0xB9, 0x1C, 0x1C);
    public static final Color NEGATIVE_BG = new Color(0xFE, 0xF2, 0xF2);
    public static final Color WARNING = new Color(0xB4, 0x53, 0x09);
    public static final Color WARNING_BG = new Color(0xFF, 0xFB, 0xEB);

    private static final String SANS_FAMILY = pickFontFamily(
            new String[]{"Segoe UI", "Inter", "DM Sans", "SansSerif"},
            Font.SANS_SERIF
    );
    private static final String MONO_FAMILY = pickFontFamily(
            new String[]{"Consolas", "JetBrains Mono", "Cascadia Mono", "Monospaced"},
            Font.MONOSPACED
    );

    public static final Font FONT_TITLE = font(SANS_FAMILY, 20f, TextAttribute.WEIGHT_SEMIBOLD);
    public static final Font FONT_SUBTITLE = font(SANS_FAMILY, 13f, TextAttribute.WEIGHT_REGULAR);
    public static final Font FONT_SECTION = font(SANS_FAMILY, 14f, TextAttribute.WEIGHT_SEMIBOLD);
    public static final Font FONT_BODY = font(SANS_FAMILY, 14f, TextAttribute.WEIGHT_REGULAR);
    public static final Font FONT_BUTTON = font(SANS_FAMILY, 13f, TextAttribute.WEIGHT_MEDIUM);
    public static final Font FONT_META = font(SANS_FAMILY, 12f, TextAttribute.WEIGHT_REGULAR);
    public static final Font FONT_METRIC = font(SANS_FAMILY, 26f, TextAttribute.WEIGHT_SEMIBOLD);
    public static final Font FONT_VERDICT = font(SANS_FAMILY, 24f, TextAttribute.WEIGHT_SEMIBOLD);
    public static final Font FONT_MONO = new Font(MONO_FAMILY, Font.PLAIN, 12);

    private static Font font(String family, float size, Float weight) {
        Map<TextAttribute, Object> attrs = new HashMap<>();
        attrs.put(TextAttribute.FAMILY, family);
        attrs.put(TextAttribute.SIZE, size);
        attrs.put(TextAttribute.WEIGHT, weight);
        return new Font(attrs);
    }

    private static String pickFontFamily(String[] preferred, String fallback) {
        Set<String> available = Set.of(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()
        );
        for (String name : preferred) {
            if (available.contains(name)) {
                return name;
            }
        }
        return fallback;
    }

    /**
     * Maps semantic labels like "fake" or "real" to appropriate foreground/background pairs.
     */
    public static Color semanticColorForLabel(String label) {
        if (label == null) {
            return ACCENT;
        }
        String lower = label.trim().toLowerCase();
        if (lower.contains("fake") || lower.contains("false") || lower.contains("hoax")
                || lower.contains("rumor") || lower.contains("misinfo") || lower.equals("0")) {
            return NEGATIVE;
        }
        if (lower.contains("real") || lower.contains("true") || lower.contains("verified")
                || lower.contains("reliable") || lower.equals("1")) {
            return POSITIVE;
        }
        return ACCENT;
    }

    public static Color semanticBgForLabel(String label) {
        Color fg = semanticColorForLabel(label);
        if (fg.equals(NEGATIVE)) {
            return NEGATIVE_BG;
        }
        if (fg.equals(POSITIVE)) {
            return POSITIVE_BG;
        }
        return ACCENT_SOFT;
    }
}
