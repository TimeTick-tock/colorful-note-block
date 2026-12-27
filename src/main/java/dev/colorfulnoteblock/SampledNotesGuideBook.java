package dev.colorfulnoteblock;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.WrittenBookContentComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.RawFilteredPair;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds the in-game Minecraft Written Book ("Colorful Note Block 使用指南").
 * Strict <=11 chars/line, <=12 lines/page across 13 pages so no text is blurry or clipped.
 */
public final class SampledNotesGuideBook {
    public static final String BOOK_TITLE = "Colorful Note Block指南";
    public static final String BOOK_AUTHOR = "TimeTick-tock";

    private SampledNotesGuideBook() {
    }

    public static boolean isGuideBook(ItemStack stack) {
        if (stack == null || !stack.isOf(Items.WRITTEN_BOOK)) {
            return false;
        }
        WrittenBookContentComponent content = stack.get(DataComponentTypes.WRITTEN_BOOK_CONTENT);
        if (content == null) {
            return false;
        }
        String title = content.title().raw();
        return BOOK_TITLE.equals(title);
    }

    public static ItemStack createGuideBook() {
        List<RawFilteredPair<Text>> pages = new ArrayList<>();

        // 第 1 页 (11行)
        pages.add(page(
                "【Colorful Note Block】\n"
                        + "------------------\n"
                        + "本模组内置128种GM乐器\n"
                        + "与标准鼓组，共10694条\n"
                        + "独立高保真.ogg采样。\n"
                        + "\n"
                        + "【目录导航 (上)】\n"
                        + "第2页：目录导航 (下)\n"
                        + "第3页：基础操作与调音\n"
                        + "第4页：面板音色与音高\n"
                        + "第5页：真彩霓虹与光影"
        ));

        // 第 2 页 (11行)
        pages.add(page(
                "【目录导航 (下)】\n"
                        + "------------------\n"
                        + "第6页：3D粒子密度与速度\n"
                        + "第7页：7种曲线与方向\n"
                        + "第8页：木剑连线(粒子)\n"
                        + "第9页：石剑连线(五线谱)\n"
                        + "第10页：五线谱自动上谱\n"
                        + "第11页：快捷命令 (上)\n"
                        + "第12页：快捷命令 (下)\n"
                        + "第13页：保留原版音色\n"
                        + "提示：输入 /notebook\n"
                        + "可随时重新领取本书。"
        ));

        // 第 3 页 (12行)
        pages.add(page(
                "一、基础操作与调音\n"
                        + "------------------\n"
                        + "1. 放置音符盒：\n"
                        + "随机分配赤橙黄绿青蓝紫\n"
                        + "七种彩虹发光色之一。\n"
                        + "2. 普通右键(不潜行)：\n"
                        + "音高升1半音并立即播放\n"
                        + "对应采样，底部显示信息\n"
                        + "3. 潜行 + 右键：\n"
                        + "空手或持普通物品潜行右\n"
                        + "键，打开音符盒控制面板\n"
                        + "4. 红石或左键：触发发声"
        ));

        // 第 4 页 (12行)
        pages.add(page(
                "二、面板：音色与音高\n"
                        + "------------------\n"
                        + "1. 左栏修改音色：\n"
                        + "含128种乐器+标准鼓组。\n"
                        + "可在输入框打字搜索编号\n"
                        + "或名称(如: 0、钢琴、鼓)\n"
                        + "滚轮翻页，点击即可切换\n"
                        + "2. 右栏修改音高：\n"
                        + "支持88键全音域(A0~C8)\n"
                        + "即 MIDI 21~108。\n"
                        + "可输入 C4、F#4 或 60\n"
                        + "点[应用]或用加减按钮。"
        ));

        // 第 5 页 (11行)
        pages.add(page(
                "三、真彩霓虹与光影\n"
                        + "------------------\n"
                        + "1. 采样时长精准同步：\n"
                        + "模组自动读取每条.ogg音\n"
                        + "频时长，声音响多久，音\n"
                        + "符盒就持续发光多久！\n"
                        + "2. 真彩霓虹完美兼容光影\n"
                        + "保留深色木格底衬，四周\n"
                        + "与地面泛起纯正七彩霓虹\n"
                        + "开光影也不偏黄不发白，\n"
                        + "四侧显示当前音名(如G5)"
        ));

        // 第 6 页 (12行)
        pages.add(page(
                "四、3D粒子与速度密度\n"
                        + "------------------\n"
                        + "1. 新增3D光效粒子：\n"
                        + "星辰彗星(金核冰蓝尾+\n"
                        + "立体五角星)、3D球形\n"
                        + "爆裂烟火、流光星珠链、\n"
                        + "3D雷霆闪电、绯樱等。\n"
                        + "2. 密度与速度 (1~20)：\n"
                        + "快节奏音乐将速度调高至\n"
                        + "15~20(约75ms极速飞抵)\n"
                        + "粒子绝对不会拖拍！"
        ));

        // 第 7 页 (12行)
        pages.add(page(
                "五、7种曲线与方向\n"
                        + "------------------\n"
                        + "1. 7种3D飞行轨迹：\n"
                        + "[1]抛物线  [2]螺旋线\n"
                        + "[3]双螺旋  [4]正弦波\n"
                        + "[5]侧旋弧  [6]流星折线\n"
                        + "[7]星尘彩虹桥\n"
                        + "2. 10种弯曲方向：\n"
                        + "支持向上、向下、东南西\n"
                        + "北及四个45度斜向拱起。\n"
                        + "3. 落地1秒波纹：\n"
                        + "抵达目标顶面绽放光环。"
        ));

        // 第 8 页 (12行)
        pages.add(page(
                "六、木剑连线 (粒子)\n"
                        + "------------------\n"
                        + "1. 专门控制粒子飞行：\n"
                        + "手持木剑潜行右键起点A，\n"
                        + "再潜行右键目标B，即可\n"
                        + "让粒子从A飞往B！\n"
                        + "2. 1对1单链与断开：\n"
                        + "每个音符盒最多连出1个、\n"
                        + "被连1个。选A后再点已连\n"
                        + "B可断开；连点A两次清空\n"
                        + "不会因密集轨道而混乱。"
        ));

        // 第 9 页 (12行)
        pages.add(page(
                "七、石剑连线(五线谱)\n"
                        + "------------------\n"
                        + "1. 五线谱独立连接方式：\n"
                        + "手持[石剑]潜行右键起点\n"
                        + "和终点(同样1出1入)！\n"
                        + "与木剑粒子连线互不干扰\n"
                        + "2. 不用逐块全部连接：\n"
                        + "一排密集的音符盒，只需\n"
                        + "用石剑连接头尾(或弯道\n"
                        + "转折点)，五线谱就会沿\n"
                        + "音符盒摆法平滑生成！"
        ));

        // 第 10 页 (12行)
        pages.add(page(
                "八、五线谱自动上谱\n"
                        + "------------------\n"
                        + "不仅石剑直接连的节点，\n"
                        + "所有位于五线谱轨道下方\n"
                        + "及两旁的中间未连音符盒\n"
                        + "只要发声，都会自动投影\n"
                        + "到五线谱对应音高位置！\n"
                        + "- E4~F5落五线四间，超\n"
                        + "  出自动加线，升音带#\n"
                        + "- 含亮光符头/符干/符尾\n"
                        + "  星芒闪光与连音弧线。"
        ));

        // 第 11 页 (12行)
        pages.add(page(
                "九、快捷命令 (上)\n"
                        + "------------------\n"
                        + "主命令/colorfulnoteblock\n"
                        + "1. 开关3D五线谱：\n"
                        + "/notestaff\n"
                        + "2. 隐藏/显示顶面文字：\n"
                        + "/notetext\n"
                        + "3. 开关彩虹发光：\n"
                        + "/colorfulnoteblock glow\n"
                        + "4. 开关粒子与波纹：\n"
                        + "/colorfulnoteblock\n"
                        + "   particle"
        ));

        // 第 12 页 (12行)
        pages.add(page(
                "十、快捷命令 (下)\n"
                        + "------------------\n"
                        + "5. 批量设粒子速度(1~20)\n"
                        + "/colorfulnoteblock speed\n"
                        + "6. 批量设粒子密度(1~20)\n"
                        + "/colorfulnoteblock\n"
                        + "   density <值>\n"
                        + "7. 飞行速度倍率(0.1~10)\n"
                        + "/colorfulnoteblock\n"
                        + "   flyspeed <倍率>\n"
                        + "8. 查看状态：status\n"
                        + "9. 重领本指南：/notebook"
        ));

        // 第 13 页
        pages.add(page(
                "十一、保留原版音色\n"
                        + "------------------\n"
                        + "输入下列命令（同一行）\n"
                        + "/colorfulnoteblock\n"
                        + " vanilla on\n"
                        + "保留光效，按原版方块\n"
                        + "和音高播放红石音乐。\n"
                        + "普通右键照常调音。\n"
                        + "将 on 改为 off 即可\n"
                        + "恢复模组音色和音高。\n"
                        + "设置自动保存。"
        ));

        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        WrittenBookContentComponent content = new WrittenBookContentComponent(
                RawFilteredPair.of(BOOK_TITLE),
                BOOK_AUTHOR,
                0,
                pages,
                true
        );
        book.set(DataComponentTypes.WRITTEN_BOOK_CONTENT, content);
        book.set(DataComponentTypes.CUSTOM_NAME, Text.literal("Colorful Note Block 使用指南"));
        return book;
    }

    private static RawFilteredPair<Text> page(String text) {
        return RawFilteredPair.of(Text.literal(text));
    }
}
