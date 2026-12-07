package dev.colorfulnoteblock;

import java.util.concurrent.ThreadLocalRandom;

/**
 * The 7 rainbow colors (赤、橙、黄、绿、青、蓝、紫).
 * Tuned for ultra-high hue purity so HDR shader bloom & tonemapping never desaturates
 * glowing red/orange/green/cyan/blue/purple blocks into pale yellow or white.
 */
public enum RainbowColor {
    RED(0, "赤 (鲜红)", "赤", 0xFF1418, "§c"),
    ORANGE(1, "橙 (亮橙)", "橙", 0xFF6800, "§6"),
    YELLOW(2, "黄 (明黄)", "黄", 0xFFE000, "§e"),
    GREEN(3, "绿 (翠绿)", "绿", 0x10EC40, "§a"),
    CYAN(4, "青 (天青)", "青", 0x00DCFF, "§b"),
    BLUE(5, "蓝 (蔚蓝)", "蓝", 0x1A66FF, "§9"),
    PURPLE(6, "紫 (霓虹紫)", "紫", 0xB818FF, "§d");

    public static final RainbowColor[] VALUES = values();

    private final int index;
    private final String displayName;
    private final String shortName;
    private final int rgb;
    private final String chatFormat;

    RainbowColor(int index, String displayName, String shortName, int rgb, String chatFormat) {
        this.index = index;
        this.displayName = displayName;
        this.shortName = shortName;
        this.rgb = rgb;
        this.chatFormat = chatFormat;
    }

    public int index() {
        return index;
    }

    public String displayName() {
        return displayName;
    }

    public String shortName() {
        return shortName;
    }

    public int rgb() {
        return rgb;
    }

    public int argb(int alpha) {
        return ((alpha & 0xFF) << 24) | (rgb & 0xFFFFFF);
    }

    public float r() {
        return ((rgb >> 16) & 0xFF) / 255.0f;
    }

    public float g() {
        return ((rgb >> 8) & 0xFF) / 255.0f;
    }

    public float b() {
        return (rgb & 0xFF) / 255.0f;
    }

    public String chatFormat() {
        return chatFormat;
    }

    public static RainbowColor byIndex(int idx) {
        if (idx < 0 || idx >= VALUES.length) {
            return VALUES[Math.floorMod(idx, VALUES.length)];
        }
        return VALUES[idx];
    }

    public static RainbowColor randomOneSeventh() {
        return VALUES[ThreadLocalRandom.current().nextInt(VALUES.length)];
    }
}
