package dev.colorfulnoteblock;

import net.minecraft.block.enums.NoteBlockInstrument;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Complete registry of 128 General MIDI instruments (000..127) + GM Drum Kit ("drums")
 * rendered from FluidR3_GM.sf2, with Chinese & English names and pitch helpers.
 */
public final class GmInstruments {
    public static final int PITCH_MIN = 21; // A0
    public static final int PITCH_MAX = 108; // C8
    public static final int DRUM_MIN = 35;
    public static final int DRUM_MAX = 81;
    public static final int DEFAULT_PITCH = 60; // C4 (Middle C)
    public static final String DEFAULT_INSTRUMENT = "000_acoustic_grand_piano";
    public static final String DRUMS_ID = "drums";

    public record InstrumentEntry(
            String id,
            int program,
            String zhName,
            String enName,
            boolean isDrums
    ) {
        public String shortLabel() {
            if (isDrums) {
                return "鼓组 · " + zhName;
            }
            return String.format(Locale.ROOT, "%03d %s", program, zhName);
        }

        public String fullLabel() {
            if (isDrums) {
                return "🥁 鼓组 " + zhName + " (" + enName + ")";
            }
            return String.format(Locale.ROOT, "%03d %s (%s)", program, zhName, enName);
        }

        public boolean matchesSearch(String query) {
            if (query == null || query.isBlank()) {
                return true;
            }
            String q = query.trim().toLowerCase(Locale.ROOT);
            return id.toLowerCase(Locale.ROOT).contains(q)
                    || zhName.toLowerCase(Locale.ROOT).contains(q)
                    || enName.toLowerCase(Locale.ROOT).contains(q)
                    || (!isDrums && String.valueOf(program).equals(q))
                    || (!isDrums && String.format(Locale.ROOT, "%03d", program).contains(q));
        }
    }

    private static final String[] GM_RAW_IDS = {
            "acoustic_grand_piano", "bright_acoustic_piano", "electric_grand_piano", "honky_tonk_piano",
            "electric_piano_1", "electric_piano_2", "harpsichord", "clavinet",
            "celesta", "glockenspiel", "music_box", "vibraphone",
            "marimba", "xylophone", "tubular_bells", "dulcimer",
            "drawbar_organ", "percussive_organ", "rock_organ", "church_organ",
            "reed_organ", "accordion", "harmonica", "tango_accordion",
            "nylon_guitar", "steel_guitar", "jazz_guitar", "clean_guitar",
            "muted_guitar", "overdriven_guitar", "distortion_guitar", "guitar_harmonics",
            "acoustic_bass", "finger_bass", "pick_bass", "fretless_bass",
            "slap_bass_1", "slap_bass_2", "synth_bass_1", "synth_bass_2",
            "violin", "viola", "cello", "contrabass",
            "tremolo_strings", "pizzicato_strings", "orchestral_harp", "timpani",
            "string_ensemble_1", "string_ensemble_2", "synth_strings_1", "synth_strings_2",
            "choir_aahs", "voice_oohs", "synth_voice", "orchestra_hit",
            "trumpet", "trombone", "tuba", "muted_trumpet",
            "french_horn", "brass_section", "synth_brass_1", "synth_brass_2",
            "soprano_sax", "alto_sax", "tenor_sax", "baritone_sax",
            "oboe", "english_horn", "bassoon", "clarinet",
            "piccolo", "flute", "recorder", "pan_flute",
            "blown_bottle", "shakuhachi", "whistle", "ocarina",
            "square_lead", "saw_lead", "calliope_lead", "chiff_lead",
            "charang_lead", "voice_lead", "fifths_lead", "bass_lead",
            "new_age_pad", "warm_pad", "polysynth_pad", "choir_pad",
            "bowed_pad", "metallic_pad", "halo_pad", "sweep_pad",
            "rain", "soundtrack", "crystal", "atmosphere",
            "brightness", "goblins", "echoes", "sci_fi",
            "sitar", "banjo", "shamisen", "koto",
            "kalimba", "bagpipe", "fiddle", "shanai",
            "tinkle_bell", "agogo", "steel_drums", "woodblock",
            "taiko_drum", "melodic_tom", "synth_drum", "reverse_cymbal",
            "guitar_fret_noise", "breath_noise", "seashore", "bird_tweet",
            "telephone", "helicopter", "applause", "gunshot"
    };

    private static final String[] GM_ZH_NAMES = {
            "大钢琴", "明亮钢琴", "电声大钢琴", "酒吧钢琴",
            "电钢琴1", "电钢琴2", "羽管键琴", "克拉维넷电翼琴",
            "钢片琴", "钟琴", "八音盒", "颤音琴",
            "马林巴琴", "木琴", "管钟", "扬琴",
            "拉杆风琴", "打击式风琴", "摇滚风琴", "教堂管风琴",
            "簧管风琴", "手风琴", "口琴", "探戈手风琴",
            "尼龙弦吉他", "钢弦吉他", "爵士电吉他", "清音电吉他",
            "闷音电吉他", "过载吉他", "失真吉他", "吉他泛音",
            "原声贝斯", "指弹电贝斯", "拨片电贝斯", "无品贝斯",
            "击勾贝斯1", "击勾贝斯2", "合成贝斯1", "合成贝斯2",
            "小提琴", "中提琴", "大提琴", "低音提琴",
            "震音弦乐", "拨奏弦乐", "竖琴", "定音鼓",
            "弦乐合奏1", "弦乐合奏2", "合成弦乐1", "合成弦乐2",
            "合唱“啊”音", "人声“喔”音", "合成人声", "交响齐奏",
            "小号", "长号", "大号", "弱音小号",
            "圆号", "铜管合奏", "合成铜管1", "合成铜管2",
            "高音萨克斯", "中音萨克斯", "次中音萨克斯", "上低音萨克斯",
            "双簧管", "英国管", "巴松管", "单簧管",
            "短笛", "长笛", "竖笛", "排箫",
            "吹瓶音", "尺八", "口哨", "陶笛",
            "方波主音", "锯齿波主音", "汽笛风琴主音", "吹管主音",
            "电吉他主音", "人声主音", "五度音主音", "贝斯主音",
            "新世纪铺底", "温暖铺底", "复音合成铺底", "合唱铺底",
            "弓弦铺底", "金属铺底", "光环铺底", "扫频铺底",
            "雨声", "音轨音效", "水晶音效", "大气音效",
            "明亮音效", "哥布林音效", "回声", "科幻音效",
            "西塔尔琴", "班卓琴", "三味线", "古筝",
            "卡林巴拇指琴", "风笛", "民俗小提琴", "唢呐/山奈",
            "叮当铃", "阿戈戈铃", "钢鼓", "木鱼",
            "太鼓", "旋律通通鼓", "合成鼓", "反向镲片",
            "吉他擦弦声", "呼吸声", "海浪声", "鸟鸣声",
            "电话铃声", "直升机声", "掌声", "枪声"
    };

    private static final String[] NOTE_NAMES = {
            "C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"
    };

    private static final Map<Integer, String> DRUM_NAMES_ZH = Map.ofEntries(
            Map.entry(35, "原声大鼓"),
            Map.entry(36, "低音大鼓1"),
            Map.entry(37, "军鼓边击"),
            Map.entry(38, "原声军鼓"),
            Map.entry(39, "拍手声"),
            Map.entry(40, "电声军鼓"),
            Map.entry(41, "低音落地通鼓"),
            Map.entry(42, "闭合踩镲"),
            Map.entry(43, "高音落地通鼓"),
            Map.entry(44, "脚踏踩镲"),
            Map.entry(45, "低音通鼓"),
            Map.entry(46, "开放踩镲"),
            Map.entry(47, "中低音通鼓"),
            Map.entry(48, "中高音通鼓"),
            Map.entry(49, "碎音镲1"),
            Map.entry(50, "高音通鼓"),
            Map.entry(51, "叮叮镲1"),
            Map.entry(52, "中国镲"),
            Map.entry(53, "叮叮镲帽"),
            Map.entry(54, "铃鼓"),
            Map.entry(55, "飞溅镲"),
            Map.entry(56, "牛铃"),
            Map.entry(57, "碎音镲2"),
            Map.entry(58, "颤音器"),
            Map.entry(59, "叮叮镲2"),
            Map.entry(60, "高音邦戈鼓"),
            Map.entry(61, "低音邦戈鼓"),
            Map.entry(62, "闷音高音康加鼓"),
            Map.entry(63, "开放高音康加鼓"),
            Map.entry(64, "低音康加鼓"),
            Map.entry(65, "高音天巴鼓"),
            Map.entry(66, "低音天巴鼓"),
            Map.entry(67, "高音阿戈戈铃"),
            Map.entry(68, "低音阿戈戈铃"),
            Map.entry(69, "卡巴萨"),
            Map.entry(70, "沙锤"),
            Map.entry(71, "短哨"),
            Map.entry(72, "长哨"),
            Map.entry(73, "短刮瓜"),
            Map.entry(74, "长刮瓜"),
            Map.entry(75, "响棒"),
            Map.entry(76, "高音木鱼"),
            Map.entry(77, "低音木鱼"),
            Map.entry(78, "弱音库伊卡鼓"),
            Map.entry(79, "开放库伊卡鼓"),
            Map.entry(80, "弱音三角铁"),
            Map.entry(81, "开放三角铁")
    );

    public static final List<InstrumentEntry> ALL;
    public static final Map<String, InstrumentEntry> BY_ID;

    static {
        List<InstrumentEntry> list = new ArrayList<>(129);
        Map<String, InstrumentEntry> map = new LinkedHashMap<>(160);
        for (int i = 0; i < 128; i++) {
            String id = String.format(Locale.ROOT, "%03d_%s", i, GM_RAW_IDS[i]);
            String en = formatEnglishName(GM_RAW_IDS[i]);
            InstrumentEntry entry = new InstrumentEntry(id, i, GM_ZH_NAMES[i], en, false);
            list.add(entry);
            map.put(id, entry);
        }
        InstrumentEntry drums = new InstrumentEntry(DRUMS_ID, 128, "标准鼓组", "GM Drum Kit", true);
        list.add(drums);
        map.put(DRUMS_ID, drums);

        ALL = Collections.unmodifiableList(list);
        BY_ID = Collections.unmodifiableMap(map);
    }

    private GmInstruments() {
    }

    private static String formatEnglishName(String snakeCase) {
        String[] parts = snakeCase.split("_");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) continue;
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return sb.toString();
    }

    public static InstrumentEntry getOrDefault(String id) {
        if (id == null) {
            return BY_ID.get(DEFAULT_INSTRUMENT);
        }
        InstrumentEntry found = BY_ID.get(id);
        if (found != null) {
            return found;
        }
        // Check if vanilla short name was passed
        String mapped = fromVanillaName(id);
        return BY_ID.getOrDefault(mapped, BY_ID.get(DEFAULT_INSTRUMENT));
    }

    public static String fromVanillaInstrument(NoteBlockInstrument vanilla) {
        if (vanilla == null) {
            return DEFAULT_INSTRUMENT;
        }
        return fromVanillaName(vanilla.asString());
    }

    public static String fromVanillaName(String name) {
        if (name == null) return DEFAULT_INSTRUMENT;
        return switch (name) {
            case "harp" -> "000_acoustic_grand_piano";
            case "bass" -> "032_acoustic_bass";
            case "basedrum", "snare", "hat" -> DRUMS_ID;
            case "bell" -> "014_tubular_bells";
            case "flute" -> "073_flute";
            case "chime" -> "009_glockenspiel";
            case "guitar" -> "024_nylon_guitar";
            case "xylophone" -> "013_xylophone";
            case "iron_xylophone" -> "011_vibraphone";
            case "cow_bell" -> "113_agogo";
            case "didgeridoo" -> "058_tuba";
            case "bit" -> "080_square_lead";
            case "banjo" -> "105_banjo";
            case "pling" -> "004_electric_piano_1";
            default -> BY_ID.containsKey(name) ? name : DEFAULT_INSTRUMENT;
        };
    }

    public static int minPitch(String instrumentId) {
        return DRUMS_ID.equals(instrumentId) ? DRUM_MIN : PITCH_MIN;
    }

    public static int maxPitch(String instrumentId) {
        return DRUMS_ID.equals(instrumentId) ? DRUM_MAX : PITCH_MAX;
    }

    public static int clampPitch(String instrumentId, int midi) {
        int min = minPitch(instrumentId);
        int max = maxPitch(instrumentId);
        if (midi < min) return min;
        return Math.min(midi, max);
    }

    public static int nextPitchSemitone(String instrumentId, int currentMidi) {
        int min = minPitch(instrumentId);
        int max = maxPitch(instrumentId);
        int next = currentMidi + 1;
        if (next > max || next < min) {
            return min;
        }
        return next;
    }

    /**
     * Converts a MIDI note (e.g. 60) to note name (e.g. "C4").
     */
    public static String midiToNoteName(int midi) {
        int noteInOctave = Math.floorMod(midi, 12);
        int octave = (midi / 12) - 1;
        return NOTE_NAMES[noteInOctave] + octave;
    }

    public static String formatPitchLabel(String instrumentId, int midi) {
        if (DRUMS_ID.equals(instrumentId)) {
            String drumZh = DRUM_NAMES_ZH.getOrDefault(midi, "打击乐");
            return midi + " · " + drumZh + " (" + midiToNoteName(midi) + ")";
        }
        String noteName = midiToNoteName(midi);
        if (midi == 60) {
            return noteName + " (" + midi + " · 中央C)";
        }
        return noteName + " (MIDI " + midi + ")";
    }

    public static String formatShortPitch(String instrumentId, int midi) {
        if (DRUMS_ID.equals(instrumentId)) {
            String drumZh = DRUM_NAMES_ZH.getOrDefault(midi, "鼓");
            return drumZh + " (" + midi + ")";
        }
        return midiToNoteName(midi) + " (" + midi + ")";
    }

    /**
     * Parses user keyboard input into a MIDI note number, supporting both numbers ("60")
     * and note names ("C4", "F#3", "Bb4", "c#5"). Returns -1 if invalid.
     */
    public static int parsePitchInput(String input, String instrumentId) {
        if (input == null || input.isBlank()) {
            return -1;
        }
        String s = input.trim().toUpperCase(Locale.ROOT);
        try {
            int val = Integer.parseInt(s);
            if (val >= minPitch(instrumentId) && val <= maxPitch(instrumentId)) {
                return val;
            }
        } catch (NumberFormatException ignored) {
        }

        // Parse note name like C4, C#4, DB4, F#2
        if (s.length() >= 2 && s.length() <= 4) {
            char letter = s.charAt(0);
            int baseSemitone = switch (letter) {
                case 'C' -> 0;
                case 'D' -> 2;
                case 'E' -> 4;
                case 'F' -> 5;
                case 'G' -> 7;
                case 'A' -> 9;
                case 'B' -> 11;
                default -> -1;
            };
            if (baseSemitone >= 0) {
                int idx = 1;
                if (idx < s.length() && (s.charAt(idx) == '#' || s.charAt(idx) == '♯')) {
                    baseSemitone += 1;
                    idx++;
                } else if (idx < s.length() && (s.charAt(idx) == 'B' || s.charAt(idx) == '♭')) {
                    baseSemitone -= 1;
                    idx++;
                }
                if (idx < s.length()) {
                    try {
                        int octave = Integer.parseInt(s.substring(idx));
                        int midi = (octave + 1) * 12 + baseSemitone;
                        if (midi >= minPitch(instrumentId) && midi <= maxPitch(instrumentId)) {
                            return midi;
                        }
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
        return -1;
    }
}
