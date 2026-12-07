package dev.colorfulnoteblock;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Selectable particle types for Note Block curve trajectories and landing ripples.
 * Includes Image 1's Shooting Star Comet (Golden head + Ice-blue tail + 5-pointed stars ☆),
 * Spherical Firework Burst, Beaded Star Chain, Lightning Arc, Galaxy Vortex, and 18+ vanilla particles.
 * Also defines bounds for particleDensity (1..20) and particleSpeed (1..20).
 */
public enum NoteParticleType {
    STARLIGHT_COMET(0, "🌠 星辰彗星 (图1金核冰蓝尾+五角星☆)"),
    GRAND_FIREWORK(1, "🎇 球形烟火 (图1漫天星火球形绽放)"),
    STAR_BEAD_CHAIN(2, "📿 流光星珠 (图1点阵光链+高亮星核)"),
    RAINBOW_STAR(3, "🌈 彩虹星尘 (随光色闪烁)"),
    NOTE(4, "🎵 音符粒子 (原版音符)"),
    FLAME(5, "🔥 烈焰粒子 (原版火焰)"),
    SOUL_FIRE(6, "🩵 灵魂蓝火 (灵魂火焰)"),
    COPPER_FIRE(7, "💚 铜绿火焰 (铜火粒子)"),
    END_ROD(8, "✨ 末地烛光 (纯白星芒)"),
    FIREWORK(9, "🎆 烟花星火 (璀璨火花)"),
    HEART(10, "❤️ 爱心粒子 (浪漫红心)"),
    CHERRY_LEAVES(11, "🌸 绯樱流星 (落樱花瓣+粉星☆)"),
    ELECTRIC_SPARK(12, "⚡ 雷霆电弧 (3D闪电+电弧火花)"),
    SNOWFLAKE(13, "❄️ 冰雪霜花 (晶莹雪花)"),
    SCULK_SOUL(14, "💀 幽匿灵魂 (深暗幽魂)"),
    ENCHANT(15, "📖 附魔符文 (神秘字符)"),
    TOTEM(16, "🔰 图腾金光 (不死图腾)"),
    WITCH(17, "🔮 女巫紫芒 (魔法星尘)"),
    HAPPY_VILLAGER(18, "🍀 绿宝石星 (翡翠闪光)"),
    LAVA_SPARK(19, "🌋 熔岩火星 (炽热飞溅)"),
    FIREFLY_GLOW(20, "💎 萤火虫光 (荧光微粒)"),
    GALAXY_VORTEX(21, "🪐 银河星璇 (双环星云+星芒)"),
    ENDER_NEBULA(22, "🌌 末影星云 (紫晶旋涡+星光)"),
    TRIAL_OMEN(23, "🔱 试炼幽焰 (青金试炼火+星火)");

    public static final NoteParticleType[] VALUES = values();

    public static final int MIN_DENSITY = 1;
    public static final int MAX_DENSITY = 20;
    public static final int DEFAULT_DENSITY = 8;

    public static final int MIN_SPEED = 1;
    public static final int MAX_SPEED = 20;
    public static final int DEFAULT_SPEED = 10;

    private final int index;
    private final String displayName;

    NoteParticleType(int index, String displayName) {
        this.index = index;
        this.displayName = displayName;
    }

    public int index() {
        return index;
    }

    public String displayName() {
        return displayName;
    }

    public static NoteParticleType byIndex(int idx) {
        if (idx < 0 || idx >= VALUES.length) {
            return STARLIGHT_COMET;
        }
        return VALUES[idx];
    }

    public static int clampDensity(int density) {
        return Math.clamp(density, MIN_DENSITY, MAX_DENSITY);
    }

    public static int clampSpeed(int speed) {
        return Math.clamp(speed, MIN_SPEED, MAX_SPEED);
    }

    /**
     * Computes the flight duration in milliseconds from source to target Note Block
     * based on configurable particleSpeed (1 = slowest ~1200ms, 10 = medium ~260ms, 20 = ultra-fast ~75ms).
     */
    public static int computeFlightDurationMs(int speed, double distance) {
        int clamped = clampSpeed(speed);
        // Normalized speed factor: speed=1 -> 1.0, speed=10 -> 0.526, speed=20 -> 0.0
        double inv = (double) (MAX_SPEED - clamped) / (double) (MAX_SPEED - MIN_SPEED);
        // Curve from 70ms (at speed 20) up to 1150ms (at speed 1), plus distance scaling
        double baseMs = 70.0 + 1050.0 * Math.pow(inv, 1.65);
        double distMs = distance * (4.0 + 60.0 * Math.pow(inv, 1.5));
        return (int) Math.clamp(Math.round(baseMs + distMs), 65L, 1800L);
    }

    /**
     * Spawns this particle type at (x, y, z) on the client world.
     */
    public void spawnAt(ClientWorld world, double x, double y, double z, RainbowColor color, boolean brightBlink) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        double jx = (rng.nextDouble() - 0.5) * 0.045;
        double jy = (rng.nextDouble() - 0.5) * 0.045;
        double jz = (rng.nextDouble() - 0.5) * 0.045;

        switch (this) {
            case STARLIGHT_COMET -> {
                // Image 1 style: Ice-blue + white core stream + golden stardust sparks
                world.addImportantParticleClient(new DustParticleEffect(0x55D8FF, 0.95f), true, x + jx, y + jy, z + jz, 0, 0, 0);
                world.addImportantParticleClient(new DustParticleEffect(0xFFFFFF, 0.65f), true, x, y, z, 0, 0, 0);
                if (brightBlink) {
                    world.addImportantParticleClient(new DustParticleEffect(0xFFE878, 0.85f), true, x - jx, y - jy, z - jz, 0, 0, 0);
                    world.addImportantParticleClient(ParticleTypes.END_ROD, true, x, y, z, jx * 0.1, 0.004, jz * 0.1);
                }
            }
            case GRAND_FIREWORK -> {
                // Image 1 style: Dazzling multi-directional firework spark shower + colored glowing dust
                double vx = (rng.nextDouble() - 0.5) * 0.08;
                double vy = (rng.nextDouble() - 0.35) * 0.08;
                double vz = (rng.nextDouble() - 0.5) * 0.08;
                world.addImportantParticleClient(ParticleTypes.FIREWORK, true, x + jx, y + jy, z + jz, vx, vy, vz);
                world.addImportantParticleClient(new DustParticleEffect(color.rgb(), 0.9f), true, x + jx * 2, y + jy * 2, z + jz * 2, 0, 0, 0);
                if (brightBlink) {
                    world.addImportantParticleClient(ParticleTypes.END_ROD, true, x, y, z, vx * 0.6, vy * 0.6, vz * 0.6);
                }
            }
            case STAR_BEAD_CHAIN -> {
                world.addImportantParticleClient(new DustParticleEffect(0xFFF4A8, 0.8f), true, x, y, z, 0, 0, 0);
                if (brightBlink) {
                    world.addImportantParticleClient(ParticleTypes.END_ROD, true, x, y, z, 0, 0.002, 0);
                }
            }
            case RAINBOW_STAR -> {
                float scale = brightBlink ? 1.05f : 0.65f;
                world.addImportantParticleClient(new DustParticleEffect(color.rgb(), scale), true, x + jx, y + jy, z + jz, 0, 0, 0);
                if (brightBlink) {
                    world.addImportantParticleClient(ParticleTypes.END_ROD, true, x, y, z, 0, 0.004, 0);
                }
            }
            case NOTE -> {
                double noteColorArg = ((color.index() * 3.5) + rng.nextDouble() * 1.5) / 24.0;
                world.addImportantParticleClient(ParticleTypes.NOTE, true, x + jx, y + jy, z + jz, noteColorArg, 0, 0);
                if (brightBlink) {
                    world.addImportantParticleClient(new DustParticleEffect(color.rgb(), 0.7f), true, x, y, z, 0, 0, 0);
                }
            }
            case FLAME -> {
                ParticleEffect effect = brightBlink ? ParticleTypes.FLAME : ParticleTypes.SMALL_FLAME;
                world.addImportantParticleClient(effect, true, x + jx, y + jy, z + jz, 0, 0.006, 0);
            }
            case SOUL_FIRE -> {
                world.addImportantParticleClient(ParticleTypes.SOUL_FIRE_FLAME, true, x + jx, y + jy, z + jz, 0, 0.006, 0);
                if (brightBlink) {
                    world.addImportantParticleClient(ParticleTypes.SCULK_CHARGE_POP, true, x, y, z, 0, 0.004, 0);
                }
            }
            case COPPER_FIRE -> {
                world.addImportantParticleClient(ParticleTypes.COPPER_FIRE_FLAME, true, x + jx, y + jy, z + jz, 0, 0.006, 0);
                if (brightBlink) {
                    world.addImportantParticleClient(ParticleTypes.WAX_OFF, true, x, y, z, 0, 0, 0);
                }
            }
            case END_ROD -> {
                world.addImportantParticleClient(ParticleTypes.END_ROD, true, x + jx, y + jy, z + jz, 0, 0.003, 0);
            }
            case FIREWORK -> {
                world.addImportantParticleClient(ParticleTypes.FIREWORK, true, x + jx, y + jy, z + jz, jx * 0.15, 0.005, jz * 0.15);
                if (brightBlink) {
                    world.addImportantParticleClient(new DustParticleEffect(color.rgb(), 0.8f), true, x, y, z, 0, 0, 0);
                }
            }
            case HEART -> {
                world.addImportantParticleClient(ParticleTypes.HEART, true, x + jx * 2, y + jy * 2, z + jz * 2, 0, 0.01, 0);
            }
            case CHERRY_LEAVES -> {
                world.addImportantParticleClient(ParticleTypes.CHERRY_LEAVES, true, x + jx * 2, y + jy * 2, z + jz * 2, 0, -0.01, 0);
                if (brightBlink) {
                    world.addImportantParticleClient(new DustParticleEffect(0xFFB2D8, 0.75f), true, x, y, z, 0, 0, 0);
                }
            }
            case ELECTRIC_SPARK -> {
                world.addImportantParticleClient(ParticleTypes.ELECTRIC_SPARK, true, x + jx, y + jy, z + jz, 0, 0, 0);
                if (brightBlink) {
                    world.addImportantParticleClient(ParticleTypes.WAX_ON, true, x, y, z, 0, 0, 0);
                }
            }
            case SNOWFLAKE -> {
                world.addImportantParticleClient(ParticleTypes.SNOWFLAKE, true, x + jx, y + jy, z + jz, 0, -0.005, 0);
            }
            case SCULK_SOUL -> {
                ParticleEffect effect = brightBlink ? ParticleTypes.SCULK_SOUL : ParticleTypes.SCULK_CHARGE_POP;
                world.addImportantParticleClient(effect, true, x + jx, y + jy, z + jz, 0, 0.008, 0);
            }
            case ENCHANT -> {
                world.addImportantParticleClient(ParticleTypes.ENCHANT, true, x + jx, y + jy + 0.15, z + jz, jx * 2, -0.05, jz * 2);
                if (brightBlink) {
                    world.addImportantParticleClient(ParticleTypes.ENCHANTED_HIT, true, x, y, z, 0, 0, 0);
                }
            }
            case TOTEM -> {
                world.addImportantParticleClient(ParticleTypes.TOTEM_OF_UNDYING, true, x + jx, y + jy, z + jz, 0, 0.01, 0);
            }
            case WITCH -> {
                world.addImportantParticleClient(ParticleTypes.WITCH, true, x + jx, y + jy, z + jz, 0, 0.005, 0);
            }
            case HAPPY_VILLAGER -> {
                world.addImportantParticleClient(ParticleTypes.HAPPY_VILLAGER, true, x + jx * 2, y + jy * 2, z + jz * 2, 0, 0.005, 0);
            }
            case LAVA_SPARK -> {
                ParticleEffect effect = brightBlink ? ParticleTypes.LAVA : ParticleTypes.FLAME;
                world.addImportantParticleClient(effect, true, x + jx, y + jy, z + jz, 0, 0.005, 0);
            }
            case FIREFLY_GLOW -> {
                ParticleEffect effect = brightBlink ? ParticleTypes.FIREFLY : ParticleTypes.GLOW;
                world.addImportantParticleClient(effect, true, x + jx, y + jy, z + jz, 0, 0.002, 0);
            }
            case GALAXY_VORTEX -> {
                double angle = rng.nextDouble() * Math.PI * 2.0;
                double r = 0.14;
                world.addImportantParticleClient(new DustParticleEffect(0x7058FF, 0.85f), true, x + Math.cos(angle) * r, y + jy, z + Math.sin(angle) * r, 0, 0, 0);
                if (brightBlink) {
                    world.addImportantParticleClient(ParticleTypes.END_ROD, true, x, y, z, 0, 0.003, 0);
                }
            }
            case ENDER_NEBULA -> {
                world.addImportantParticleClient(ParticleTypes.PORTAL, true, x + jx, y + jy, z + jz, jx * 2, jy * 2, jz * 2);
                world.addImportantParticleClient(new DustParticleEffect(0xD050FF, 0.8f), true, x, y, z, 0, 0, 0);
            }
            case TRIAL_OMEN -> {
                ParticleEffect effect = brightBlink ? ParticleTypes.TRIAL_SPAWNER_DETECTION_OMINOUS : ParticleTypes.TRIAL_SPAWNER_DETECTION;
                world.addImportantParticleClient(effect, true, x + jx, y + jy, z + jz, 0, 0.006, 0);
            }
        }
    }
}
