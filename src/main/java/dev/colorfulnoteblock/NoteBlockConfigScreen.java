package dev.colorfulnoteblock;

import net.minecraft.block.BlockState;
import net.minecraft.block.NoteBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Sneak + Right-Click configuration GUI for Note Blocks:
 * - Left: Instrument search/list (128 GM + Drums)
 * - Right: Pitch input/steps/list (MIDI 21..108)
 * - Middle Row 1: Glow Color (7), Curve Type (7), Curve Direction (10), Particle Type (24)
 * - Middle Row 2: Particle Density (1..20)
 * - Middle Row 3: Particle Speed (1..20)
 * - Bottom Box:
 *   Row 1: Wooden-Sword Particle Link (1-to-1)
 *   Row 2: Stone-Sword Musical Staff Link (1-to-1) + Staff Visibility Toggle
 */
public final class NoteBlockConfigScreen extends Screen {
    private static final int PANEL_W = 438;
    private static final int PANEL_H = 234;
    private static final int INST_VISIBLE_ROWS = 4;
    private static final int INST_ROW_H = 13;
    private static final int PITCH_VISIBLE_ROWS = 3;
    private static final int PITCH_ROW_H = 12;
    private static final int DROP_ROW_H = 13;

    private enum OpenDropdown {
        NONE,
        COLOR,
        CURVE,
        DIRECTION,
        PARTICLE_TYPE
    }

    private final BlockPos pos;
    private final NoteBlockData workingData;
    private boolean vanilla;

    private int panelX;
    private int panelY;

    // Left column: Instrument
    private TextFieldWidget instrumentInput;
    private final List<GmInstruments.InstrumentEntry> filteredInstruments = new ArrayList<>();
    private int instrumentScroll = 0;
    private int instListX, instListY, instListW, instListH;

    // Right column: Pitch
    private TextFieldWidget pitchInput;
    private final List<Integer> availablePitches = new ArrayList<>();
    private int pitchScroll = 0;
    private int pitchListX, pitchListY, pitchListW, pitchListH;

    // 4 Dropdown boxes
    private int colorBoxX, colorBoxY, colorBoxW, colorBoxH;
    private int curveBoxX, curveBoxY, curveBoxW, curveBoxH;
    private int dirBoxX, dirBoxY, dirBoxW, dirBoxH;
    private int particleBoxX, particleBoxY, particleBoxW, particleBoxH;
    private OpenDropdown openDropdown = OpenDropdown.NONE;
    private int dropdownScroll = 0;

    // Particle density & speed inputs (1..20)
    private TextFieldWidget densityInput;
    private TextFieldWidget speedInput;

    // Particle link (Wooden Sword, 1-to-1) & Staff link (Stone Sword, 1-to-1)
    private TextFieldWidget particleTargetInput;
    private TextFieldWidget staffTargetInput;
    private ButtonWidget disconnectParticleInBtn;
    private ButtonWidget disconnectStaffInBtn;
    private ButtonWidget staffToggleBtn;
    private String linkStatusBanner = "§7木剑连粒子 / 石剑连五线谱（均1对1，中间块自动上谱）";

    public NoteBlockConfigScreen(BlockPos pos, NoteBlockData initialData) {
        super(Text.literal("Colorful Note Block 控制面板"));
        this.pos = pos.toImmutable();
        this.workingData = initialData.copy();
    }

    private void addSoundControls(int leftX, int rightX, int colW) {
        int topInputY = panelY + 27;

        // 1. Left: Instrument
        this.instrumentInput = new TextFieldWidget(
                this.textRenderer, leftX, topInputY, colW, 15, Text.literal("搜索或输入音色")
        );
        this.instrumentInput.setMaxLength(48);
        this.instrumentInput.setPlaceholder(Text.literal("§7输入编号/中英文筛选 (如 0, 钢琴)..."));
        this.instrumentInput.setChangedListener(this::onInstrumentFilterChanged);
        this.addDrawableChild(this.instrumentInput);

        this.instListX = leftX;
        this.instListY = panelY + 44;
        this.instListW = colW;
        this.instListH = INST_VISIBLE_ROWS * INST_ROW_H;

        // 2. Right: Pitch
        this.pitchInput = new TextFieldWidget(
                this.textRenderer, rightX, topInputY, colW - 38, 15, Text.literal("输入音高")
        );
        this.pitchInput.setMaxLength(16);
        this.pitchInput.setText(GmInstruments.midiToNoteName(workingData.midiNote()) + " (" + workingData.midiNote() + ")");
        this.pitchInput.setPlaceholder(Text.literal("§7如 E4 或 64"));
        this.addDrawableChild(this.pitchInput);

        this.addDrawableChild(ButtonWidget.builder(Text.literal("应用"), btn -> applyTypedPitch())
                .dimensions(rightX + colW - 36, topInputY - 1, 36, 17)
                .build());

        int stepBtnY = panelY + 44;
        int stepW = (colW - 8) / 5;
        this.addDrawableChild(ButtonWidget.builder(Text.literal("-八度"), btn -> adjustPitch(-12))
                .dimensions(rightX, stepBtnY, stepW, 14).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("-半音"), btn -> adjustPitch(-1))
                .dimensions(rightX + (stepW + 2), stepBtnY, stepW, 14).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("中央C"), btn -> setExactPitch(60))
                .dimensions(rightX + (stepW + 2) * 2, stepBtnY, stepW, 14).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("+半音"), btn -> adjustPitch(1))
                .dimensions(rightX + (stepW + 2) * 3, stepBtnY, stepW, 14).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("+八度"), btn -> adjustPitch(12))
                .dimensions(rightX + (stepW + 2) * 4, stepBtnY, colW - (stepW + 2) * 4, 14).build());

        this.pitchListX = rightX;
        this.pitchListY = panelY + 60;
        this.pitchListW = colW;
        this.pitchListH = PITCH_VISIBLE_ROWS * PITCH_ROW_H;

    }

    @Override
    protected void init() {
        super.init();
        this.panelX = Math.max(2, (this.width - PANEL_W) / 2);
        this.panelY = Math.max(2, (this.height - PANEL_H) / 2);

        int leftX = panelX + 10;
        int colW = 204;
        int rightX = panelX + PANEL_W - 10 - colW;
        vanilla = NoteBlockStateManager.isVanillaSoundEnabled();
        if (vanilla) {
            instrumentInput = pitchInput = null;
            instListW = pitchListW = 0;
        } else {
            addSoundControls(leftX, rightX, colW);
        }

        // 3. Middle Row 1: 4 Dropdowns
        int dropY = panelY + 108;
        int totalInnerW = PANEL_W - 20;
        int gap = 5;
        int dropW = (totalInnerW - gap * 3) / 4;

        this.colorBoxX = leftX;
        this.colorBoxY = dropY;
        this.colorBoxW = dropW;
        this.colorBoxH = 16;

        this.curveBoxX = leftX + (dropW + gap);
        this.curveBoxY = dropY;
        this.curveBoxW = dropW;
        this.curveBoxH = 16;

        this.dirBoxX = leftX + (dropW + gap) * 2;
        this.dirBoxY = dropY;
        this.dirBoxW = dropW;
        this.dirBoxH = 16;

        this.particleBoxX = leftX + (dropW + gap) * 3;
        this.particleBoxY = dropY;
        this.particleBoxW = totalInnerW - (dropW + gap) * 3;
        this.particleBoxH = 16;

        // 4. Middle Row 2 (Compact Combined Row): Left = Density (1..20), Right = Speed (1..20)
        int dsY = panelY + 127;
        this.addDrawableChild(ButtonWidget.builder(Text.literal("-5"), btn -> adjustDensity(-5))
                .dimensions(leftX + 28, dsY, 20, 15).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("-1"), btn -> adjustDensity(-1))
                .dimensions(leftX + 49, dsY, 18, 15).build());

        this.densityInput = new TextFieldWidget(
                this.textRenderer, leftX + 68, dsY + 1, 24, 13, Text.literal("密度")
        );
        this.densityInput.setMaxLength(3);
        this.densityInput.setText(String.valueOf(workingData.particleDensity()));
        this.densityInput.setChangedListener(txt -> {
            try {
                int val = Integer.parseInt(txt.trim());
                if (val >= NoteParticleType.MIN_DENSITY && val <= NoteParticleType.MAX_DENSITY) {
                    workingData.setParticleDensity(val);
                    syncAndSave();
                }
            } catch (NumberFormatException ignored) {
            }
        });
        this.addDrawableChild(this.densityInput);

        this.addDrawableChild(ButtonWidget.builder(Text.literal("+1"), btn -> adjustDensity(1))
                .dimensions(leftX + 93, dsY, 18, 15).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("+5"), btn -> adjustDensity(5))
                .dimensions(leftX + 112, dsY, 20, 15).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("设"), btn -> applyTypedDensity())
                .dimensions(leftX + 133, dsY, 18, 15).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("-5"), btn -> adjustSpeed(-5))
                .dimensions(rightX + 28, dsY, 20, 15).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("-1"), btn -> adjustSpeed(-1))
                .dimensions(rightX + 49, dsY, 18, 15).build());

        this.speedInput = new TextFieldWidget(
                this.textRenderer, rightX + 68, dsY + 1, 24, 13, Text.literal("速度")
        );
        this.speedInput.setMaxLength(3);
        this.speedInput.setText(String.valueOf(workingData.particleSpeed()));
        this.speedInput.setChangedListener(txt -> {
            try {
                int val = Integer.parseInt(txt.trim());
                if (val >= NoteParticleType.MIN_SPEED && val <= NoteParticleType.MAX_SPEED) {
                    workingData.setParticleSpeed(val);
                    syncAndSave();
                }
            } catch (NumberFormatException ignored) {
            }
        });
        this.addDrawableChild(this.speedInput);

        this.addDrawableChild(ButtonWidget.builder(Text.literal("+1"), btn -> adjustSpeed(1))
                .dimensions(rightX + 93, dsY, 18, 15).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("+5"), btn -> adjustSpeed(5))
                .dimensions(rightX + 112, dsY, 20, 15).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("设"), btn -> applyTypedSpeed())
                .dimensions(rightX + 133, dsY, 18, 15).build());

        // 5. Bottom Connection Box: Wooden Sword (Particles) + Stone Sword (Musical Staff)
        int row1Y = panelY + 159; // Particle link
        int row2Y = panelY + 176; // Staff link
        int row3Y = panelY + 193; // Incoming & Staff Mode toggle

        this.particleTargetInput = new TextFieldWidget(
                this.textRenderer, leftX + 78, row1Y, 136, 14, Text.literal("粒子连出目标")
        );
        this.particleTargetInput.setMaxLength(32);
        this.particleTargetInput.setPlaceholder(Text.literal("§7粒子目标 X, Y, Z"));
        this.addDrawableChild(this.particleTargetInput);

        this.addDrawableChild(ButtonWidget.builder(Text.literal("连粒子"), btn -> connectParticleTarget(particleTargetInput.getText()))
                .dimensions(leftX + 217, row1Y, 46, 15).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("断粒子"), btn -> disconnectParticleTarget())
                .dimensions(leftX + 265, row1Y, 46, 15).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("预览"), btn -> previewParticleTarget())
                .dimensions(leftX + 313, row1Y, 36, 15).build());
        this.disconnectParticleInBtn = this.addDrawableChild(ButtonWidget.builder(Text.literal("断入粒"), btn -> disconnectIncomingParticle())
                .dimensions(leftX + 351, row1Y, 63, 15).build());

        this.staffTargetInput = new TextFieldWidget(
                this.textRenderer, leftX + 78, row2Y, 136, 14, Text.literal("五线谱连出目标")
        );
        this.staffTargetInput.setMaxLength(32);
        this.staffTargetInput.setPlaceholder(Text.literal("§7谱线目标 X, Y, Z"));
        this.addDrawableChild(this.staffTargetInput);

        this.addDrawableChild(ButtonWidget.builder(Text.literal("连谱线"), btn -> connectStaffTarget(staffTargetInput.getText()))
                .dimensions(leftX + 217, row2Y, 46, 15).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("断谱线"), btn -> disconnectStaffTarget())
                .dimensions(leftX + 265, row2Y, 46, 15).build());
        this.disconnectStaffInBtn = this.addDrawableChild(ButtonWidget.builder(Text.literal("断入谱"), btn -> disconnectIncomingStaff())
                .dimensions(leftX + 313, row2Y, 101, 15).build());

        this.staffToggleBtn = this.addDrawableChild(ButtonWidget.builder(Text.literal(staffButtonLabel()), btn -> toggleStaffMode())
                .dimensions(leftX + 280, row3Y - 1, 134, 15).build());

        // 6. Footer
        int footerY = panelY + PANEL_H - 22;
        this.addDrawableChild(ButtonWidget.builder(Text.literal("🔊 试听并预览发光与3D粒子"), btn -> {
                    syncAndSave();
                    previewNoteAndEffects();
                })
                .dimensions(leftX, footerY, colW, 18).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("✔ 保存并关闭 (ESC)"), btn -> {
                    syncAndSave();
                    this.close();
                })
                .dimensions(rightX, footerY, colW, 18).build());

        rebuildFilteredInstruments("");
        scrollToSelectedInstrument();
        rebuildPitchList();
        scrollToSelectedPitch();
        refreshLinkFieldsFromData();
    }

    @Override
    public void tick() {
        super.tick();
        if (vanilla != NoteBlockStateManager.isVanillaSoundEnabled()) {
            clearAndInit();
        }
    }

    private String staffButtonLabel() {
        return workingData.staffMode() ? "🎼 本块五线谱: §a开启" : "🎼 本块五线谱: §c关闭";
    }

    private void toggleStaffMode() {
        workingData.setStaffMode(!workingData.staffMode());
        if (this.staffToggleBtn != null) {
            this.staffToggleBtn.setMessage(Text.literal(staffButtonLabel()));
        }
        syncAndSave();
    }

    private void refreshLinkFieldsFromData() {
        BlockPos pOut = workingData.nextPos();
        if (this.particleTargetInput != null) {
            this.particleTargetInput.setText(pOut != null ? formatPos(pOut) : "");
        }
        BlockPos sOut = workingData.staffNextPos();
        if (this.staffTargetInput != null) {
            this.staffTargetInput.setText(sOut != null ? formatPos(sOut) : "");
        }
        if (this.disconnectParticleInBtn != null) {
            this.disconnectParticleInBtn.active = NoteBlockStateManager.getSingleIncomingLink(this.pos) != null;
        }
        if (this.disconnectStaffInBtn != null) {
            this.disconnectStaffInBtn.active = NoteBlockStateManager.getSingleIncomingStaffLink(this.pos) != null;
        }
        if (this.staffToggleBtn != null) {
            this.staffToggleBtn.setMessage(Text.literal(staffButtonLabel()));
        }
    }

    private static String formatPos(BlockPos p) {
        return p.getX() + ", " + p.getY() + ", " + p.getZ();
    }

    private static BlockPos parsePosInput(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String cleaned = text.trim().replace('(', ' ').replace(')', ' ').replace('，', ',');
        String[] parts = cleaned.split("[,\\s]+");
        List<Integer> nums = new ArrayList<>(3);
        for (String part : parts) {
            if (part.isBlank()) continue;
            try {
                nums.add(Integer.parseInt(part.trim()));
            } catch (NumberFormatException e) {
                return null;
            }
        }
        if (nums.size() != 3) {
            return null;
        }
        return new BlockPos(nums.get(0), nums.get(1), nums.get(2));
    }

    private void connectParticleTarget(String rawCoords) {
        BlockPos target = parsePosInput(rawCoords);
        if (target == null) {
            this.linkStatusBanner = "§c粒子坐标格式有误！请输入 X, Y, Z";
            return;
        }
        if (target.equals(this.pos)) {
            this.linkStatusBanner = "§c粒子目标不能是自身坐标！";
            return;
        }
        int incomingOnTarget = NoteBlockStateManager.countIncomingLinks(target);
        boolean already = NoteBlockStateManager.getIfPresent(this.pos) != null
                && NoteBlockStateManager.getIfPresent(this.pos).hasLinkTo(target);
        if (!already && incomingOnTarget >= NoteBlockData.MAX_INCOMING_LINKS) {
            this.linkStatusBanner = "§c目标 (" + formatPos(target) + ") 已被连接粒子 (上限 1/1)！";
            return;
        }
        workingData.clearLinks();
        workingData.addLink(target.toImmutable());
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world != null) {
            NoteBlockStateManager.getOrCreate(mc.world, target);
        }
        syncAndSave();
        refreshLinkFieldsFromData();
        this.linkStatusBanner = "§a✔ 粒子已连出 → (" + formatPos(target) + ")";
        NoteParticleManager.launchLinkPreview(this.pos, target, this.workingData);
    }

    private void disconnectParticleTarget() {
        BlockPos removed = workingData.nextPos();
        if (removed == null) {
            if (particleTargetInput != null) particleTargetInput.setText("");
            this.linkStatusBanner = "§7当前未连出粒子目标。";
            return;
        }
        workingData.clearLinks();
        syncAndSave();
        refreshLinkFieldsFromData();
        this.linkStatusBanner = "§e已断开粒子连出 ↛ (" + formatPos(removed) + ")";
    }

    private void previewParticleTarget() {
        BlockPos dst = workingData.nextPos();
        if (dst == null) {
            this.linkStatusBanner = "§7尚未连接粒子目标，无法预览。";
            return;
        }
        NoteParticleManager.launchLinkPreview(this.pos, dst, this.workingData);
        this.linkStatusBanner = "§b已发射 → (" + formatPos(dst) + ") 3D 粒子轨迹预览！";
    }

    private void disconnectIncomingParticle() {
        BlockPos src = NoteBlockStateManager.getSingleIncomingLink(this.pos);
        if (src != null && NoteBlockStateManager.disconnectLink(src, this.pos)) {
            this.linkStatusBanner = "§e已断开来自 (" + formatPos(src) + ") 的粒子连入！";
        }
        refreshLinkFieldsFromData();
    }

    private void connectStaffTarget(String rawCoords) {
        BlockPos target = parsePosInput(rawCoords);
        if (target == null) {
            this.linkStatusBanner = "§c五线谱坐标格式有误！请输入 X, Y, Z";
            return;
        }
        if (target.equals(this.pos)) {
            this.linkStatusBanner = "§c五线谱不能连接到自身坐标！";
            return;
        }
        int incomingOnTarget = NoteBlockStateManager.countIncomingStaffLinks(target);
        boolean already = NoteBlockStateManager.getIfPresent(this.pos) != null
                && NoteBlockStateManager.getIfPresent(this.pos).hasStaffLinkTo(target);
        if (!already && incomingOnTarget >= 1) {
            this.linkStatusBanner = "§c目标 (" + formatPos(target) + ") 已被连入五线谱 (上限 1/1)！";
            return;
        }
        workingData.setStaffNextPos(target.toImmutable());
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world != null) {
            NoteBlockStateManager.getOrCreate(mc.world, target);
        }
        syncAndSave();
        refreshLinkFieldsFromData();
        this.linkStatusBanner = "§b✔ 五线谱已连接 → (" + formatPos(target) + ")，中间块自动上谱！";
    }

    private void disconnectStaffTarget() {
        BlockPos removed = workingData.staffNextPos();
        if (removed == null) {
            if (staffTargetInput != null) staffTargetInput.setText("");
            this.linkStatusBanner = "§7当前未连出五线谱轨道。";
            return;
        }
        workingData.clearStaffLink();
        syncAndSave();
        refreshLinkFieldsFromData();
        this.linkStatusBanner = "§e已断开五线谱连出 ↛ (" + formatPos(removed) + ")";
    }

    private void disconnectIncomingStaff() {
        BlockPos src = NoteBlockStateManager.getSingleIncomingStaffLink(this.pos);
        if (src != null && NoteBlockStateManager.disconnectStaffLink(src, this.pos)) {
            this.linkStatusBanner = "§e已断开来自 (" + formatPos(src) + ") 的五线谱连入！";
        }
        refreshLinkFieldsFromData();
    }

    private void adjustDensity(int delta) {
        int next = NoteParticleType.clampDensity(workingData.particleDensity() + delta);
        workingData.setParticleDensity(next);
        if (this.densityInput != null) {
            this.densityInput.setText(String.valueOf(next));
        }
        syncAndSave();
    }

    private void applyTypedDensity() {
        if (this.densityInput == null) return;
        try {
            int val = Integer.parseInt(this.densityInput.getText().trim());
            int clamped = NoteParticleType.clampDensity(val);
            workingData.setParticleDensity(clamped);
            this.densityInput.setText(String.valueOf(clamped));
            syncAndSave();
        } catch (NumberFormatException e) {
            this.densityInput.setText(String.valueOf(workingData.particleDensity()));
        }
    }

    private void adjustSpeed(int delta) {
        int next = NoteParticleType.clampSpeed(workingData.particleSpeed() + delta);
        workingData.setParticleSpeed(next);
        if (this.speedInput != null) {
            this.speedInput.setText(String.valueOf(next));
        }
        syncAndSave();
    }

    private void applyTypedSpeed() {
        if (this.speedInput == null) return;
        try {
            int val = Integer.parseInt(this.speedInput.getText().trim());
            int clamped = NoteParticleType.clampSpeed(val);
            workingData.setParticleSpeed(clamped);
            this.speedInput.setText(String.valueOf(clamped));
            syncAndSave();
        } catch (NumberFormatException e) {
            this.speedInput.setText(String.valueOf(workingData.particleSpeed()));
        }
    }

    private void onInstrumentFilterChanged(String query) {
        rebuildFilteredInstruments(query);
        this.instrumentScroll = 0;
    }

    private void rebuildFilteredInstruments(String query) {
        this.filteredInstruments.clear();
        for (GmInstruments.InstrumentEntry entry : GmInstruments.ALL) {
            if (entry.matchesSearch(query)) {
                this.filteredInstruments.add(entry);
            }
        }
    }

    private void scrollToSelectedInstrument() {
        for (int i = 0; i < filteredInstruments.size(); i++) {
            if (filteredInstruments.get(i).id().equals(workingData.instrumentId())) {
                instrumentScroll = Math.clamp(i - INST_VISIBLE_ROWS / 2, 0, Math.max(0, filteredInstruments.size() - INST_VISIBLE_ROWS));
                return;
            }
        }
    }

    private void rebuildPitchList() {
        this.availablePitches.clear();
        int min = GmInstruments.minPitch(workingData.instrumentId());
        int max = GmInstruments.maxPitch(workingData.instrumentId());
        for (int m = min; m <= max; m++) {
            this.availablePitches.add(m);
        }
    }

    private void scrollToSelectedPitch() {
        int idx = availablePitches.indexOf(workingData.midiNote());
        if (idx >= 0) {
            pitchScroll = Math.clamp(idx - PITCH_VISIBLE_ROWS / 2, 0, Math.max(0, availablePitches.size() - PITCH_VISIBLE_ROWS));
        }
    }

    private void applyTypedPitch() {
        int parsed = GmInstruments.parsePitchInput(this.pitchInput.getText(), workingData.instrumentId());
        if (parsed >= 0) {
            setExactPitch(parsed);
        } else {
            this.pitchInput.setText(GmInstruments.midiToNoteName(workingData.midiNote()) + " (" + workingData.midiNote() + ")");
        }
    }

    private void adjustPitch(int delta) {
        int next = GmInstruments.clampPitch(workingData.instrumentId(), workingData.midiNote() + delta);
        setExactPitch(next);
    }

    private void setExactPitch(int midi) {
        workingData.setMidiNote(midi);
        this.pitchInput.setText(GmInstruments.midiToNoteName(workingData.midiNote()) + " (" + workingData.midiNote() + ")");
        scrollToSelectedPitch();
        syncAndSave();
        playPreviewSoundOnly();
    }

    private void selectInstrument(GmInstruments.InstrumentEntry entry) {
        workingData.setInstrumentId(entry.id(), true);
        rebuildPitchList();
        this.pitchInput.setText(GmInstruments.midiToNoteName(workingData.midiNote()) + " (" + workingData.midiNote() + ")");
        scrollToSelectedPitch();
        syncAndSave();
        playPreviewSoundOnly();
    }

    private void syncAndSave() {
        NoteBlockStateManager.put(this.pos, this.workingData);
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null && mc.player.networkHandler != null && !mc.isInSingleplayer()) {
            String cmd = String.format(
                    Locale.ROOT,
                    "colorfulnoteblock set %d %d %d %s %d %d %d %d %d %d %d %b",
                    pos.getX(), pos.getY(), pos.getZ(),
                    workingData.instrumentId(),
                    workingData.midiNote(),
                    workingData.glowColor().index(),
                    workingData.curveType().index(),
                    workingData.curveDirection().index(),
                    workingData.particleType().index(),
                    workingData.particleDensity(),
                    workingData.particleSpeed(),
                    workingData.staffMode()
            );
            mc.player.networkHandler.sendChatCommand(cmd);
        }
    }

    private void playPreviewSoundOnly() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || NoteBlockStateManager.isVanillaSoundEnabled()) return;
        String inst = workingData.instrumentId();
        int midi = workingData.midiNote();
        if (SampleIndex.has(inst, midi)) {
            Identifier soundId = Identifier.of(SampledNotesMod.MOD_ID, "notes." + inst + "." + midi);
            mc.world.playSoundClient(
                    pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    SoundEvent.of(soundId), SoundCategory.RECORDS, 3.0f, 1.0f, false
            );
        }
    }

    private void previewNoteAndEffects() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) return;
        BlockState state = mc.world.getBlockState(pos);
        if (NoteBlockStateManager.isNoteBlock(state)) {
            if (NoteBlockStateManager.isVanillaSoundEnabled()) {
                VanillaNote.preview(state, mc.world, pos);
            } else {
                NoteBlockInteractionHandler.onSyncedNoteBlockEvent(state, mc.world, pos);
            }
        } else {
            playPreviewSoundOnly();
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, this.width, this.height, 0x88080A10);

        context.fill(panelX, panelY, panelX + PANEL_W, panelY + PANEL_H, 0xF2121622);
        context.drawStrokedRectangle(panelX, panelY, PANEL_W, PANEL_H, workingData.glowColor().argb(0xFF));
        context.fill(panelX + 1, panelY + 1, panelX + PANEL_W - 1, panelY + 4, workingData.glowColor().argb(0xFF));

        int leftX = panelX + 10;
        int colW = 204;
        int rightX = panelX + PANEL_W - 10 - colW;

        GmInstruments.InstrumentEntry currentInst = GmInstruments.getOrDefault(workingData.instrumentId());
        BlockPos pIn = NoteBlockStateManager.getSingleIncomingLink(this.pos);
        BlockPos sIn = NoteBlockStateManager.getSingleIncomingStaffLink(this.pos);
        int pOutCount = workingData.nextPositions().size();
        int sOutCount = workingData.staffNextPos() != null ? 1 : 0;

        context.drawTextWithShadow(
                this.textRenderer,
                Text.literal("§l§f♪ Colorful Note Block 控制面板 §r§7坐标: §b(" + formatPos(pos) + ") §7| 粒:§a" + pOutCount + "/1 §7| 谱:§b" + sOutCount + "/1"),
                leftX, panelY + 6, 0xFFFFFFFF
        );

        if (vanilla) {
            BlockState state = this.client.world.getBlockState(pos);
            context.fill(leftX, panelY + 22, rightX + colW, panelY + 92, 0xFF0C0F17);
            if (NoteBlockStateManager.isNoteBlock(state)) {
                String label = "§a原版音色  §f" + VanillaNote.instrumentName(state.get(NoteBlock.INSTRUMENT))
                        + "    §e音高  §f" + VanillaNote.pitchLabel(state);
                context.drawTextWithShadow(textRenderer, label, leftX + 8, panelY + 30, 0xFFFFFFFF);
                var instrument = state.get(NoteBlock.INSTRUMENT);
                String hint = instrument.isNotBaseBlock()
                        ? "上方的头颅决定音效，右键调音不会改变头颅的声音。"
                        : !this.client.world.getBlockState(pos.up()).isAir()
                        ? "音符盒上方被挡住了。移开上方方块后再试听。"
                        : "音色由音符盒正下方的方块决定。木板是贝斯，金块是铃铛。普通右键调音。";
                context.drawTextWithShadow(textRenderer, hint, leftX + 8, panelY + 47, 0xFFCED8EA);
            }
            context.drawTextWithShadow(textRenderer, "已保留模组音色和音高，输入 §b/colorfulnoteblock vanilla off §r可恢复。",
                    leftX + 8, panelY + 65, 0xFFCED8EA);
        } else {
            context.drawTextWithShadow(
                    this.textRenderer,
                    Text.literal("§b▼ 左栏：音色 §7(§f" + currentInst.shortLabel() + "§7)"),
                    leftX, panelY + 17, 0xFFFFFFFF
            );
            context.drawTextWithShadow(
                    this.textRenderer,
                    Text.literal("§e▼ 右栏：音高 §7(§f" + GmInstruments.formatShortPitch(workingData.instrumentId(), workingData.midiNote()) + "§7)"),
                    rightX, panelY + 17, 0xFFFFFFFF
            );

            renderInstrumentList(context, mouseX, mouseY);
            renderPitchList(context, mouseX, mouseY);
        }

        int labelY = colorBoxY - 9;
        context.drawTextWithShadow(this.textRenderer, Text.literal("§d发光颜色:"), colorBoxX, labelY, 0xFFFFFFFF);
        context.drawTextWithShadow(this.textRenderer, Text.literal("§b曲线样式:"), curveBoxX, labelY, 0xFFFFFFFF);
        context.drawTextWithShadow(this.textRenderer, Text.literal("§a弯曲方向:"), dirBoxX, labelY, 0xFFFFFFFF);
        context.drawTextWithShadow(this.textRenderer, Text.literal("§63D粒子类型:"), particleBoxX, labelY, 0xFFFFFFFF);

        renderDropdownButton(context, colorBoxX, colorBoxY, colorBoxW, colorBoxH,
                workingData.glowColor().chatFormat() + "■ " + workingData.glowColor().displayName(),
                openDropdown == OpenDropdown.COLOR, mouseX, mouseY);
        renderDropdownButton(context, curveBoxX, curveBoxY, curveBoxW, curveBoxH,
                workingData.curveType().displayName(),
                openDropdown == OpenDropdown.CURVE, mouseX, mouseY);
        renderDropdownButton(context, dirBoxX, dirBoxY, dirBoxW, dirBoxH,
                workingData.curveDirection().displayName(),
                openDropdown == OpenDropdown.DIRECTION, mouseX, mouseY);
        renderDropdownButton(context, particleBoxX, particleBoxY, particleBoxW, particleBoxH,
                workingData.particleType().displayName(),
                openDropdown == OpenDropdown.PARTICLE_TYPE, mouseX, mouseY);

        // Merged Density + Speed row
        int dsY = panelY + 127;
        context.drawTextWithShadow(this.textRenderer, Text.literal("§b密度:"), leftX, dsY + 4, 0xFFFFFFFF);
        int dBarX = leftX + 153;
        int dBarW = 51;
        int barH = 13;
        context.fill(dBarX, dsY + 1, dBarX + dBarW, dsY + 1 + barH, 0xFF0C0F17);
        context.drawStrokedRectangle(dBarX, dsY + 1, dBarW, barH, 0xFF3A445E);
        float densityRatio = (float) workingData.particleDensity() / (float) NoteParticleType.MAX_DENSITY;
        int fillW = Math.round((dBarW - 2) * densityRatio);
        context.fill(dBarX + 1, dsY + 2, dBarX + 1 + fillW, dsY + barH, workingData.glowColor().argb(0xCC));
        String densityLabel = workingData.particleDensity() + "/" + NoteParticleType.MAX_DENSITY;
        context.drawTextWithShadow(this.textRenderer, densityLabel,
                dBarX + (dBarW - this.textRenderer.getWidth(densityLabel)) / 2, dsY + 3, 0xFFFFFFFF);

        context.drawTextWithShadow(this.textRenderer, Text.literal("§e速度:"), rightX, dsY + 4, 0xFFFFFFFF);
        int sBarX = rightX + 153;
        context.fill(sBarX, dsY + 1, sBarX + dBarW, dsY + 1 + barH, 0xFF0C0F17);
        context.drawStrokedRectangle(sBarX, dsY + 1, dBarW, barH, 0xFF3A445E);
        float speedRatio = (float) workingData.particleSpeed() / (float) NoteParticleType.MAX_SPEED;
        int speedFillW = Math.round((dBarW - 2) * speedRatio);
        context.fill(sBarX + 1, dsY + 2, sBarX + 1 + speedFillW, dsY + barH, 0xCCFFB833);
        int estMs = NoteParticleType.computeFlightDurationMs(workingData.particleSpeed(), 2.0);
        String speedLabel = workingData.particleSpeed() + "·" + estMs + "ms";
        context.drawTextWithShadow(this.textRenderer, speedLabel,
                sBarX + (dBarW - this.textRenderer.getWidth(speedLabel)) / 2, dsY + 3, 0xFFFFFFFF);

        // Connection Box
        int linkBoxY = panelY + 145;
        int linkBoxW = PANEL_W - 20;
        int linkBoxH = 64;
        context.fill(leftX, linkBoxY, leftX + linkBoxW, linkBoxY + linkBoxH, 0xFF0D111B);
        context.drawStrokedRectangle(leftX, linkBoxY, linkBoxW, linkBoxH, 0xFF34405A);

        String headerBanner = this.textRenderer.trimToWidth("§6🔗 双轨连线 §8| " + this.linkStatusBanner, linkBoxW - 10);
        context.drawTextWithShadow(
                this.textRenderer,
                headerBanner,
                leftX + 5, linkBoxY + 3, 0xFFFFFFFF
        );

        int row1Y = panelY + 159;
        int row2Y = panelY + 176;
        int row3Y = panelY + 193;

        String pStatus = workingData.nextPos() != null ? "§a●" : "§7○";
        String sStatus = workingData.staffNextPos() != null ? "§b●" : "§7○";
        context.drawTextWithShadow(this.textRenderer, Text.literal("§e木剑·粒子[" + pStatus + "§e]:"), leftX + 4, row1Y + 3, 0xFFFFFFFF);
        context.drawTextWithShadow(this.textRenderer, Text.literal("§b石剑·谱线[" + sStatus + "§b]:"), leftX + 4, row2Y + 3, 0xFFFFFFFF);

        String pInText = pIn != null ? "§a(" + formatPos(pIn) + ")" : "§8无";
        String sInText = sIn != null ? "§b(" + formatPos(sIn) + ")" : "§8无";
        String incomingLine = this.textRenderer.trimToWidth("§7被连粒: " + pInText + " §8| §7被连谱: " + sInText, 272);
        context.drawTextWithShadow(
                this.textRenderer,
                incomingLine,
                leftX + 4, row3Y + 3, 0xFFFFFFFF
        );

        super.render(context, mouseX, mouseY, delta);
        renderOpenDropdownOverlay(context, mouseX, mouseY);
    }

    private void renderInstrumentList(DrawContext context, int mouseX, int mouseY) {
        context.fill(instListX, instListY, instListX + instListW, instListY + instListH, 0xFF0C0F17);
        context.drawStrokedRectangle(instListX, instListY, instListW, instListH, 0xFF3A445E);

        int maxScroll = Math.max(0, filteredInstruments.size() - INST_VISIBLE_ROWS);
        instrumentScroll = Math.clamp(instrumentScroll, 0, maxScroll);

        for (int i = 0; i < INST_VISIBLE_ROWS; i++) {
            int idx = instrumentScroll + i;
            if (idx >= filteredInstruments.size()) break;
            GmInstruments.InstrumentEntry entry = filteredInstruments.get(idx);
            int rowY = instListY + i * INST_ROW_H;
            boolean selected = entry.id().equals(workingData.instrumentId());
            boolean hovered = openDropdown == OpenDropdown.NONE
                    && mouseX >= instListX && mouseX < instListX + instListW - 6
                    && mouseY >= rowY && mouseY < rowY + INST_ROW_H;

            if (selected) {
                context.fill(instListX + 1, rowY + 1, instListX + instListW - 6, rowY + INST_ROW_H - 1, 0xFF284B7A);
            } else if (hovered) {
                context.fill(instListX + 1, rowY + 1, instListX + instListW - 6, rowY + INST_ROW_H - 1, 0xFF1E2738);
            }

            String label = (selected ? "§e▶ §f" : "§7  §f") + entry.shortLabel() + " §8(" + entry.enName() + ")";
            String trimmed = this.textRenderer.trimToWidth(label, instListW - 14);
            context.drawTextWithShadow(this.textRenderer, trimmed, instListX + 4, rowY + 3, 0xFFFFFFFF);
        }

        if (filteredInstruments.size() > INST_VISIBLE_ROWS) {
            int barH = Math.max(8, (int) ((float) INST_VISIBLE_ROWS / filteredInstruments.size() * (instListH - 2)));
            int barY = instListY + 1 + (int) ((float) instrumentScroll / maxScroll * (instListH - 2 - barH));
            context.fill(instListX + instListW - 5, instListY + 1, instListX + instListW - 1, instListY + instListH - 1, 0xFF181C26);
            context.fill(instListX + instListW - 5, barY, instListX + instListW - 1, barY + barH, 0xFF5C7CFA);
        }
    }

    private void renderPitchList(DrawContext context, int mouseX, int mouseY) {
        context.fill(pitchListX, pitchListY, pitchListX + pitchListW, pitchListY + pitchListH, 0xFF0C0F17);
        context.drawStrokedRectangle(pitchListX, pitchListY, pitchListW, pitchListH, 0xFF3A445E);

        int maxScroll = Math.max(0, availablePitches.size() - PITCH_VISIBLE_ROWS);
        pitchScroll = Math.clamp(pitchScroll, 0, maxScroll);

        for (int i = 0; i < PITCH_VISIBLE_ROWS; i++) {
            int idx = pitchScroll + i;
            if (idx >= availablePitches.size()) break;
            int midi = availablePitches.get(idx);
            int rowY = pitchListY + i * PITCH_ROW_H;
            boolean selected = (midi == workingData.midiNote());
            boolean hovered = openDropdown == OpenDropdown.NONE
                    && mouseX >= pitchListX && mouseX < pitchListX + pitchListW - 6
                    && mouseY >= rowY && mouseY < rowY + PITCH_ROW_H;

            if (selected) {
                context.fill(pitchListX + 1, rowY + 1, pitchListX + pitchListW - 6, rowY + PITCH_ROW_H - 1, 0xFF2E5B3C);
            } else if (hovered) {
                context.fill(pitchListX + 1, rowY + 1, pitchListX + pitchListW - 6, rowY + PITCH_ROW_H - 1, 0xFF1E2738);
            }

            String label = (selected ? "§a▶ §f" : "§7  §f") + GmInstruments.formatPitchLabel(workingData.instrumentId(), midi);
            String trimmed = this.textRenderer.trimToWidth(label, pitchListW - 14);
            context.drawTextWithShadow(this.textRenderer, trimmed, pitchListX + 4, rowY + 2, 0xFFFFFFFF);
        }

        if (availablePitches.size() > PITCH_VISIBLE_ROWS) {
            int barH = Math.max(8, (int) ((float) PITCH_VISIBLE_ROWS / availablePitches.size() * (pitchListH - 2)));
            int barY = pitchListY + 1 + (int) ((float) pitchScroll / maxScroll * (pitchListH - 2 - barH));
            context.fill(pitchListX + pitchListW - 5, pitchListY + 1, pitchListX + pitchListW - 1, pitchListY + pitchListH - 1, 0xFF181C26);
            context.fill(pitchListX + pitchListW - 5, barY, pitchListX + pitchListW - 1, barY + barH, 0xFF38D9A9);
        }
    }

    private void renderDropdownButton(
            DrawContext context, int x, int y, int w, int h, String text, boolean isOpen, int mouseX, int mouseY
    ) {
        boolean hovered = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        int bg = isOpen ? 0xFF2B3856 : (hovered ? 0xFF202A40 : 0xFF121724);
        int border = isOpen ? 0xFF74C0FC : (hovered ? 0xFF5C7CFA : 0xFF3A445E);
        context.fill(x, y, x + w, y + h, bg);
        context.drawStrokedRectangle(x, y, w, h, border);

        String trimmed = this.textRenderer.trimToWidth(text, w - 15);
        context.drawTextWithShadow(this.textRenderer, trimmed, x + 4, y + 4, 0xFFFFFFFF);
        context.drawTextWithShadow(this.textRenderer, isOpen ? "▲" : "▼", x + w - 10, y + 4, 0xFFADB5BD);
    }

    private void renderOpenDropdownOverlay(DrawContext context, int mouseX, int mouseY) {
        if (openDropdown == OpenDropdown.NONE) {
            return;
        }
        int boxX, boxY, boxW;
        List<String> items = new ArrayList<>();
        int selectedIndex;

        switch (openDropdown) {
            case COLOR -> {
                boxX = colorBoxX;
                boxY = colorBoxY;
                boxW = colorBoxW;
                selectedIndex = workingData.glowColor().index();
                for (RainbowColor c : RainbowColor.VALUES) {
                    items.add(c.chatFormat() + "■ " + c.displayName());
                }
            }
            case CURVE -> {
                boxX = curveBoxX;
                boxY = curveBoxY;
                boxW = curveBoxW + 28;
                selectedIndex = workingData.curveType().index();
                for (CurveType ct : CurveType.VALUES) {
                    items.add(ct.displayName());
                }
            }
            case DIRECTION -> {
                boxX = dirBoxX;
                boxY = dirBoxY;
                boxW = dirBoxW + 28;
                selectedIndex = workingData.curveDirection().index();
                for (CurveDirection cd : CurveDirection.VALUES) {
                    items.add(cd.displayName());
                }
            }
            case PARTICLE_TYPE -> {
                boxW = 186;
                boxX = Math.min(particleBoxX, panelX + PANEL_W - 10 - boxW);
                boxY = particleBoxY;
                selectedIndex = workingData.particleType().index();
                for (NoteParticleType pt : NoteParticleType.VALUES) {
                    items.add(pt.displayName());
                }
            }
            default -> {
                return;
            }
        }

        int maxVisible = Math.min(7, items.size());
        int listH = maxVisible * DROP_ROW_H + 2;
        int listY = Math.max(2, boxY - listH - 2);
        int maxScroll = Math.max(0, items.size() - maxVisible);
        dropdownScroll = Math.clamp(dropdownScroll, 0, maxScroll);

        context.fill(boxX, listY, boxX + boxW, listY + listH, 0xFA0E1320);
        context.drawStrokedRectangle(boxX, listY, boxW, listH, 0xFF74C0FC);

        for (int i = 0; i < maxVisible; i++) {
            int idx = dropdownScroll + i;
            if (idx >= items.size()) break;
            int rowY = listY + 1 + i * DROP_ROW_H;
            boolean hovered = mouseX >= boxX && mouseX < boxX + boxW && mouseY >= rowY && mouseY < rowY + DROP_ROW_H;
            boolean isSel = (idx == selectedIndex);

            if (isSel) {
                context.fill(boxX + 1, rowY, boxX + boxW - 5, rowY + DROP_ROW_H, 0xFF2B4C7E);
            } else if (hovered) {
                context.fill(boxX + 1, rowY, boxX + boxW - 5, rowY + DROP_ROW_H, 0xFF222D44);
            }
            String trimmed = this.textRenderer.trimToWidth(items.get(idx), boxW - 12);
            context.drawTextWithShadow(this.textRenderer, trimmed, boxX + 5, rowY + 3, 0xFFFFFFFF);
        }

        if (items.size() > maxVisible) {
            int barH = Math.max(10, (int) ((float) maxVisible / items.size() * (listH - 2)));
            int barY = listY + 1 + (int) ((float) dropdownScroll / maxScroll * (listH - 2 - barH));
            context.fill(boxX + boxW - 4, listY + 1, boxX + boxW - 1, listY + listH - 1, 0xFF181C26);
            context.fill(boxX + boxW - 4, barY, boxX + boxW - 1, barY + barH, 0xFF74C0FC);
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mouseX = click.x();
        double mouseY = click.y();

        if (openDropdown != OpenDropdown.NONE) {
            if (handleOpenDropdownClick(mouseX, mouseY)) {
                return true;
            }
            openDropdown = OpenDropdown.NONE;
            return true;
        }

        if (isInside(mouseX, mouseY, colorBoxX, colorBoxY, colorBoxW, colorBoxH)) {
            openDropdown = OpenDropdown.COLOR;
            dropdownScroll = 0;
            return true;
        }
        if (isInside(mouseX, mouseY, curveBoxX, curveBoxY, curveBoxW, curveBoxH)) {
            openDropdown = OpenDropdown.CURVE;
            dropdownScroll = 0;
            return true;
        }
        if (isInside(mouseX, mouseY, dirBoxX, dirBoxY, dirBoxW, dirBoxH)) {
            openDropdown = OpenDropdown.DIRECTION;
            dropdownScroll = 0;
            return true;
        }
        if (isInside(mouseX, mouseY, particleBoxX, particleBoxY, particleBoxW, particleBoxH)) {
            openDropdown = OpenDropdown.PARTICLE_TYPE;
            dropdownScroll = Math.max(0, workingData.particleType().index() - 3);
            return true;
        }

        if (isInside(mouseX, mouseY, instListX, instListY, instListW, instListH)) {
            int row = (int) ((mouseY - instListY) / INST_ROW_H);
            int idx = instrumentScroll + row;
            if (idx >= 0 && idx < filteredInstruments.size()) {
                selectInstrument(filteredInstruments.get(idx));
                return true;
            }
        }

        if (isInside(mouseX, mouseY, pitchListX, pitchListY, pitchListW, pitchListH)) {
            int row = (int) ((mouseY - pitchListY) / PITCH_ROW_H);
            int idx = pitchScroll + row;
            if (idx >= 0 && idx < availablePitches.size()) {
                setExactPitch(availablePitches.get(idx));
                return true;
            }
        }

        return super.mouseClicked(click, doubled);
    }

    private boolean handleOpenDropdownClick(double mouseX, double mouseY) {
        int boxX, boxY, boxW, count;
        switch (openDropdown) {
            case COLOR -> {
                boxX = colorBoxX;
                boxY = colorBoxY;
                boxW = colorBoxW;
                count = RainbowColor.VALUES.length;
            }
            case CURVE -> {
                boxX = curveBoxX;
                boxY = curveBoxY;
                boxW = curveBoxW + 28;
                count = CurveType.VALUES.length;
            }
            case DIRECTION -> {
                boxX = dirBoxX;
                boxY = dirBoxY;
                boxW = dirBoxW + 28;
                count = CurveDirection.VALUES.length;
            }
            case PARTICLE_TYPE -> {
                boxW = 186;
                boxX = Math.min(particleBoxX, panelX + PANEL_W - 10 - boxW);
                boxY = particleBoxY;
                count = NoteParticleType.VALUES.length;
            }
            default -> {
                return false;
            }
        }

        int maxVisible = Math.min(7, count);
        int listH = maxVisible * DROP_ROW_H + 2;
        int listY = Math.max(2, boxY - listH - 2);

        if (isInside(mouseX, mouseY, boxX, listY, boxW, listH)) {
            int row = (int) ((mouseY - (listY + 1)) / DROP_ROW_H);
            int idx = dropdownScroll + row;
            if (idx >= 0 && idx < count) {
                switch (openDropdown) {
                    case COLOR -> workingData.setGlowColor(RainbowColor.byIndex(idx));
                    case CURVE -> workingData.setCurveType(CurveType.byIndex(idx));
                    case DIRECTION -> workingData.setCurveDirection(CurveDirection.byIndex(idx));
                    case PARTICLE_TYPE -> workingData.setParticleType(NoteParticleType.byIndex(idx));
                    default -> {
                    }
                }
                syncAndSave();
                openDropdown = OpenDropdown.NONE;
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        int step = verticalAmount > 0 ? -1 : (verticalAmount < 0 ? 1 : 0);
        if (step == 0) {
            return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
        }
        if (openDropdown != OpenDropdown.NONE) {
            dropdownScroll = Math.max(0, dropdownScroll + step);
            return true;
        }
        if (isInside(mouseX, mouseY, instListX, instListY, instListW, instListH)) {
            int maxScroll = Math.max(0, filteredInstruments.size() - INST_VISIBLE_ROWS);
            instrumentScroll = Math.clamp(instrumentScroll + step * 2, 0, maxScroll);
            return true;
        }
        if (isInside(mouseX, mouseY, pitchListX, pitchListY, pitchListW, pitchListH)) {
            int maxScroll = Math.max(0, availablePitches.size() - PITCH_VISIBLE_ROWS);
            pitchScroll = Math.clamp(pitchScroll + step * 2, 0, maxScroll);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (key == 257 || key == 335) {
            if (this.pitchInput != null && this.pitchInput.isFocused()) {
                applyTypedPitch();
                return true;
            }
            if (this.densityInput != null && this.densityInput.isFocused()) {
                applyTypedDensity();
                return true;
            }
            if (this.speedInput != null && this.speedInput.isFocused()) {
                applyTypedSpeed();
                return true;
            }
            if (this.particleTargetInput != null && this.particleTargetInput.isFocused()) {
                connectParticleTarget(this.particleTargetInput.getText());
                return true;
            }
            if (this.staffTargetInput != null && this.staffTargetInput.isFocused()) {
                connectStaffTarget(this.staffTargetInput.getText());
                return true;
            }
            if (this.instrumentInput != null && this.instrumentInput.isFocused() && !filteredInstruments.isEmpty()) {
                selectInstrument(filteredInstruments.getFirst());
                return true;
            }
        }
        return super.keyPressed(input);
    }

    @Override
    public void close() {
        applyTypedDensity();
        applyTypedSpeed();
        syncAndSave();
        super.close();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private static boolean isInside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
