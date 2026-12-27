package dev.colorfulnoteblock;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.command.CommandSource;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

/**
 * Registers commands for Colorful Note Block (clean release build without song presets):
 * - /notebook : re-give the 12-page guide book
 * - /notetext [on|off] : toggle top-face text
 * - /notestaff [on|off] : toggle 3D curved particle musical staff between connected note blocks
 * - /colorfulnoteblock text|vanilla|glow|particle|staff|density|speed|flyspeed|book|status|set
 */
public final class SampledNotesCommands {
    private static final String PREFIX = "§6[Colorful Note Block] ";

    private SampledNotesCommands() {
    }

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(
                CommandManager.literal("notebook")
                        .executes(ctx -> giveGuideBookCommand(ctx.getSource()))
        );

        dispatcher.register(
                CommandManager.literal("notetext")
                        .executes(ctx -> {
                            boolean next = !NoteBlockStateManager.isTopTextEnabled();
                            NoteBlockStateManager.setTopTextEnabled(next);
                            sendTextFeedback(ctx.getSource(), next);
                            return 1;
                        })
                        .then(CommandManager.literal("on").executes(ctx -> {
                            NoteBlockStateManager.setTopTextEnabled(true);
                            sendTextFeedback(ctx.getSource(), true);
                            return 1;
                        }))
                        .then(CommandManager.literal("off").executes(ctx -> {
                            NoteBlockStateManager.setTopTextEnabled(false);
                            sendTextFeedback(ctx.getSource(), false);
                            return 1;
                        }))
        );

        dispatcher.register(
                CommandManager.literal("notestaff")
                        .executes(ctx -> {
                            boolean next = !NoteBlockStateManager.isStaffEnabled();
                            NoteBlockStateManager.setStaffEnabled(next);
                            sendStaffFeedback(ctx.getSource(), next);
                            return 1;
                        })
                        .then(CommandManager.literal("on").executes(ctx -> {
                            NoteBlockStateManager.setStaffEnabled(true);
                            sendStaffFeedback(ctx.getSource(), true);
                            return 1;
                        }))
                        .then(CommandManager.literal("off").executes(ctx -> {
                            NoteBlockStateManager.setStaffEnabled(false);
                            sendStaffFeedback(ctx.getSource(), false);
                            return 1;
                        }))
        );

        dispatcher.register(buildRootCommand("colorfulnoteblock"));
    }

    private static LiteralArgumentBuilder<ServerCommandSource> buildRootCommand(String rootLiteral) {
        return CommandManager.literal(rootLiteral)
                .then(CommandManager.literal("text")
                        .executes(ctx -> {
                            boolean next = !NoteBlockStateManager.isTopTextEnabled();
                            NoteBlockStateManager.setTopTextEnabled(next);
                            sendTextFeedback(ctx.getSource(), next);
                            return 1;
                        })
                        .then(CommandManager.literal("on").executes(ctx -> {
                            NoteBlockStateManager.setTopTextEnabled(true);
                            sendTextFeedback(ctx.getSource(), true);
                            return 1;
                        }))
                        .then(CommandManager.literal("off").executes(ctx -> {
                            NoteBlockStateManager.setTopTextEnabled(false);
                            sendTextFeedback(ctx.getSource(), false);
                            return 1;
                        }))
                )
                .then(CommandManager.literal("vanilla")
                        .requires(src -> CommandManager.GAMEMASTERS_CHECK.allows(src.getPermissions())
                                || (src.getPlayer() != null && src.getServer().isHost(src.getPlayer().getPlayerConfigEntry())))
                        .executes(ctx -> setVanillaSound(ctx.getSource(), !NoteBlockStateManager.isVanillaSoundEnabled()))
                        .then(CommandManager.literal("on").executes(ctx -> setVanillaSound(ctx.getSource(), true)))
                        .then(CommandManager.literal("off").executes(ctx -> setVanillaSound(ctx.getSource(), false)))
                )
                .then(CommandManager.literal("glow")
                        .executes(ctx -> {
                            boolean next = !NoteBlockStateManager.isGlowEnabled();
                            NoteBlockStateManager.setGlowEnabled(next);
                            sendGlowFeedback(ctx.getSource(), next);
                            return 1;
                        })
                        .then(CommandManager.literal("on").executes(ctx -> {
                            NoteBlockStateManager.setGlowEnabled(true);
                            sendGlowFeedback(ctx.getSource(), true);
                            return 1;
                        }))
                        .then(CommandManager.literal("off").executes(ctx -> {
                            NoteBlockStateManager.setGlowEnabled(false);
                            sendGlowFeedback(ctx.getSource(), false);
                            return 1;
                        }))
                )
                .then(CommandManager.literal("particle")
                        .executes(ctx -> {
                            boolean next = !NoteBlockStateManager.isParticleEnabled();
                            NoteBlockStateManager.setParticleEnabled(next);
                            sendParticleFeedback(ctx.getSource(), next);
                            return 1;
                        })
                        .then(CommandManager.literal("on").executes(ctx -> {
                            NoteBlockStateManager.setParticleEnabled(true);
                            sendParticleFeedback(ctx.getSource(), true);
                            return 1;
                        }))
                        .then(CommandManager.literal("off").executes(ctx -> {
                            NoteBlockStateManager.setParticleEnabled(false);
                            sendParticleFeedback(ctx.getSource(), false);
                            return 1;
                        }))
                )
                .then(CommandManager.literal("staff")
                        .executes(ctx -> {
                            boolean next = !NoteBlockStateManager.isStaffEnabled();
                            NoteBlockStateManager.setStaffEnabled(next);
                            sendStaffFeedback(ctx.getSource(), next);
                            return 1;
                        })
                        .then(CommandManager.literal("on").executes(ctx -> {
                            NoteBlockStateManager.setStaffEnabled(true);
                            sendStaffFeedback(ctx.getSource(), true);
                            return 1;
                        }))
                        .then(CommandManager.literal("off").executes(ctx -> {
                            NoteBlockStateManager.setStaffEnabled(false);
                            sendStaffFeedback(ctx.getSource(), false);
                            return 1;
                        }))
                )
                .then(CommandManager.literal("density")
                        .then(CommandManager.argument("value", IntegerArgumentType.integer(NoteParticleType.MIN_DENSITY, NoteParticleType.MAX_DENSITY))
                                .executes(ctx -> {
                                    int d = NoteParticleType.clampDensity(IntegerArgumentType.getInteger(ctx, "value"));
                                    for (NoteBlockData data : NoteBlockStateManager.allData().values()) {
                                        data.setParticleDensity(d);
                                    }
                                    NoteBlockStateManager.saveWorldData();
                                    ctx.getSource().sendFeedback(() -> Text.literal(
                                            PREFIX + "§f已将所有已记录音符盒的粒子密度设为 §b" + d + " §7(范围: 1~20)"
                                    ), false);
                                    return 1;
                                })
                        )
                )
                .then(CommandManager.literal("speed")
                        .then(CommandManager.argument("value", IntegerArgumentType.integer(NoteParticleType.MIN_SPEED, NoteParticleType.MAX_SPEED))
                                .executes(ctx -> {
                                    int s = NoteParticleType.clampSpeed(IntegerArgumentType.getInteger(ctx, "value"));
                                    for (NoteBlockData data : NoteBlockStateManager.allData().values()) {
                                        data.setParticleSpeed(s);
                                    }
                                    NoteBlockStateManager.saveWorldData();
                                    ctx.getSource().sendFeedback(() -> Text.literal(
                                            PREFIX + "§f已将所有已记录音符盒的粒子速度设为 §e" + s + " §7(范围: 1~20，约 "
                                                    + NoteParticleType.computeFlightDurationMs(s, 2.0) + "ms 飞行)"
                                    ), false);
                                    return 1;
                                })
                        )
                )
                .then(CommandManager.literal("book").executes(ctx -> giveGuideBookCommand(ctx.getSource())))
                .then(CommandManager.literal("status").executes(ctx -> {
                    boolean textOn = NoteBlockStateManager.isTopTextEnabled();
                    boolean glow = NoteBlockStateManager.isGlowEnabled();
                    boolean part = NoteBlockStateManager.isParticleEnabled();
                    boolean staff = NoteBlockStateManager.isStaffEnabled();
                    int samples = SampleIndex.size();
                    int configured = NoteBlockStateManager.allData().size();
                    ctx.getSource().sendFeedback(() -> Text.literal(
                            PREFIX + "§f当前运行状态：\n"
                                    + " §7- §f音符盒音色： " + (NoteBlockStateManager.isVanillaSoundEnabled() ? "§a原版 (vanilla on)" : "§b模组 (vanilla off)") + "\n"
                                    + " §7- §f顶面音色/音高文字： " + (textOn ? "§a显示中 (ON)" : "§c已隐藏 (OFF)") + "\n"
                                    + " §7- §f发声彩虹发光： " + (glow ? "§a已开启 (ON)" : "§c已关闭 (OFF)") + "\n"
                                    + " §7- §f粒子曲线与落地波纹： " + (part ? "§a已开启 (ON)" : "§c已关闭 (OFF)") + "\n"
                                    + " §7- §f连接音符盒3D五线谱： " + (staff ? "§a已开启 (ON)" : "§c已关闭 (OFF)") + "\n"
                                    + " §7- §f已加载独立采样数： §b" + samples + " 条\n"
                                    + " §7- §f已记录特制音符盒数： §e" + configured + " 个"
                    ), false);
                    return 1;
                }))
                .then(CommandManager.literal("set")
                        .then(CommandManager.argument("x", IntegerArgumentType.integer())
                                .then(CommandManager.argument("y", IntegerArgumentType.integer())
                                        .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                                .then(CommandManager.argument("instrument", StringArgumentType.word())
                                                        .then(CommandManager.argument("midi", IntegerArgumentType.integer(0, 127))
                                                                .then(CommandManager.argument("color", IntegerArgumentType.integer(0, 6))
                                                                        .then(CommandManager.argument("curve", IntegerArgumentType.integer(0, 10))
                                                                                .then(CommandManager.argument("direction", IntegerArgumentType.integer(0, 15))
                                                                                        .then(CommandManager.argument("particleType", IntegerArgumentType.integer(0, 30))
                                                                                                .then(CommandManager.argument("density", IntegerArgumentType.integer(1, 20))
                                                                                                        .then(CommandManager.argument("speed", IntegerArgumentType.integer(1, 20))
                                                                                                                .then(CommandManager.argument("staffMode", BoolArgumentType.bool())
                                                                                                                        .executes(ctx -> {
                                                                                                                            BlockPos pos = new BlockPos(
                                                                                                                                    IntegerArgumentType.getInteger(ctx, "x"),
                                                                                                                                    IntegerArgumentType.getInteger(ctx, "y"),
                                                                                                                                    IntegerArgumentType.getInteger(ctx, "z")
                                                                                                                            );
                                                                                                                            NoteBlockData data = NoteBlockStateManager.getOrCreate(ctx.getSource().getWorld(), pos);
                                                                                                                            if (!NoteBlockStateManager.isVanillaSoundEnabled()) {
                                                                                                                                data.setInstrumentId(StringArgumentType.getString(ctx, "instrument"), true);
                                                                                                                                data.setMidiNote(IntegerArgumentType.getInteger(ctx, "midi"));
                                                                                                                            }
                                                                                                                            data.setGlowColor(RainbowColor.byIndex(IntegerArgumentType.getInteger(ctx, "color")));
                                                                                                                            data.setCurveType(CurveType.byIndex(IntegerArgumentType.getInteger(ctx, "curve")));
                                                                                                                            data.setCurveDirection(CurveDirection.byIndex(IntegerArgumentType.getInteger(ctx, "direction")));
                                                                                                                            data.setParticleType(NoteParticleType.byIndex(IntegerArgumentType.getInteger(ctx, "particleType")));
                                                                                                                            data.setParticleDensity(IntegerArgumentType.getInteger(ctx, "density"));
                                                                                                                            data.setParticleSpeed(IntegerArgumentType.getInteger(ctx, "speed"));
                                                                                                                            data.setStaffMode(BoolArgumentType.getBool(ctx, "staffMode"));
                                                                                                                            NoteBlockStateManager.put(pos, data);
                                                                                                                            return 1;
                                                                                                                        })
                                                                                                                )
                                                                                                        )
                                                                                                )
                                                                                        )
                                                                                )
                                                                        )
                                                                )
                                                        )
                                                )
                                        )
                                )
                        )
                )
                .then(buildFlySpeedCommand());
    }

    private static LiteralArgumentBuilder<ServerCommandSource> buildFlySpeedCommand() {
        final float baseFlySpeed = 0.05f;
        return CommandManager.literal("flyspeed")
                .executes(ctx -> {
                    var player = ctx.getSource().getPlayer();
                    if (player == null) {
                        ctx.getSource().sendError(Text.literal("§c[Colorful Note Block] 该命令只能由玩家执行"));
                        return 0;
                    }
                    float mult = player.getAbilities().getFlySpeed() / baseFlySpeed;
                    ctx.getSource().sendFeedback(() -> Text.literal(
                            String.format(java.util.Locale.ROOT,
                                    PREFIX + "§f当前创造飞行速度：§b%.2fx §7(默认 1.0x) | 用法：§e/colorfulnoteblock flyspeed <0.1~10.0> §7或 §e/colorfulnoteblock flyspeed reset",
                                    mult)
                    ), false);
                    return 1;
                })
                .then(CommandManager.literal("reset").executes(ctx -> {
                    var player = ctx.getSource().getPlayer();
                    if (player == null) {
                        ctx.getSource().sendError(Text.literal("§c[Colorful Note Block] 该命令只能由玩家执行"));
                        return 0;
                    }
                    player.getAbilities().setFlySpeed(baseFlySpeed);
                    player.sendAbilitiesUpdate();
                    ctx.getSource().sendFeedback(() -> Text.literal(
                            PREFIX + "§f飞行速度已恢复默认 §a1.0x §7(0.05)"
                    ), false);
                    return 1;
                }))
                .then(CommandManager.argument("multiplier", FloatArgumentType.floatArg(0.1f, 10.0f))
                        .suggests((ctx, builder) -> CommandSource.suggestMatching(
                                new String[]{"1.0", "1.5", "2.0", "3.0", "5.0"}, builder))
                        .executes(ctx -> {
                            var player = ctx.getSource().getPlayer();
                            if (player == null) {
                                ctx.getSource().sendError(Text.literal("§c[Colorful Note Block] 该命令只能由玩家执行"));
                                return 0;
                            }
                            float mult = FloatArgumentType.getFloat(ctx, "multiplier");
                            player.getAbilities().setFlySpeed(baseFlySpeed * mult);
                            player.sendAbilitiesUpdate();
                            ctx.getSource().sendFeedback(() -> Text.literal(
                                    String.format(java.util.Locale.ROOT,
                                            PREFIX + "§f已将创造飞行速度设为 §b%.2fx §7(恢复默认输入 §e/colorfulnoteblock flyspeed reset§7)",
                                            mult)
                            ), false);
                            return 1;
                        })
                );
    }

    private static int giveGuideBookCommand(ServerCommandSource source) {
        var player = source.getPlayer();
        if (player != null) {
            player.giveOrDropStack(SampledNotesGuideBook.createGuideBook());
            source.sendFeedback(() -> Text.literal(PREFIX + "§f已向您的背包发放 §e《Colorful Note Block 使用指南》§f！"), false);
            return 1;
        }
        return 0;
    }

    private static void sendTextFeedback(ServerCommandSource source, boolean enabled) {
        source.sendFeedback(() -> Text.literal(
                PREFIX + "§f音符盒顶面文字已 " + (enabled ? "§a显示 (ON) §7— 再次输入命令可隐藏" : "§c隐藏 (OFF) §7— 再次输入命令可重新打开")
        ), false);
    }

    private static int setVanillaSound(ServerCommandSource source, boolean enabled) {
        NoteBlockStateManager.setVanillaSoundEnabled(enabled);
        source.getServer().getPlayerManager().sendToAll(VanillaSoundSync.packet());
        source.sendFeedback(() -> Text.literal(PREFIX + (enabled
                ? "§a已启用原版音符盒。§f下方方块决定音色，右键调音，特效设置不变。输入 §e/colorfulnoteblock vanilla off §f恢复模组音色。"
                : "§b已恢复模组音色和音高。§f光效设置不变。")), false);
        return 1;
    }

    private static void sendGlowFeedback(ServerCommandSource source, boolean enabled) {
        source.sendFeedback(() -> Text.literal(
                PREFIX + "§f音符盒发声彩虹发光已 " + (enabled ? "§a开启 (ON)" : "§c关闭 (OFF)")
        ), false);
    }

    private static void sendParticleFeedback(ServerCommandSource source, boolean enabled) {
        source.sendFeedback(() -> Text.literal(
                PREFIX + "§f音符盒闪烁粒子轨迹与落地波纹已 " + (enabled ? "§a开启 (ON)" : "§c关闭 (OFF)")
        ), false);
    }

    private static void sendStaffFeedback(ServerCommandSource source, boolean enabled) {
        source.sendFeedback(() -> Text.literal(
                PREFIX + "§f连接音符盒 3D 弯曲粒子五线谱已 " + (enabled ? "§a开启 (ON) §7— 再次输入 /notestaff 或 /colorfulnoteblock staff 可关闭" : "§c关闭 (OFF) §7— 再次输入可开启")
        ), false);
    }
}
