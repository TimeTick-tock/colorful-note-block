<div align="center">

<img src="src/main/resources/assets/colorfulnoteblock/icon.png" alt="Colorful Note Block Logo" width="128" />

# Colorful Note Block

**Minecraft `1.21.11` · Fabric · Java 21 · MIT License**

作者：**[TimeTick-tock](https://github.com/TimeTick-tock)**

</div>

---

## 模组简介

模组改造了原版的音符盒，现在音符盒能支持 128 种不同的乐器，并且支持全部音高。音符盒还可以发光，发光颜色有彩虹的七种。你可以使用命令来控制它是否发光，并在页面上选择发光的颜色。使用木剑可以连接两个音符盒，被连接的两个音符盒可以用粒子相连。模组内置了许多粒子，如抛物线、正弦波、还有星辰特效等，可以调节粒子的密度和速度。使用石剑，同样可以连接两个音符盒，被连接的两个音符盒会出现五线谱，音符会在上面显示。你可以打开游戏内的教程书尝试更多内容。

---

## 核心特色

- **128 种 GM 乐器 + 标准鼓组 · 全音域采样**
  - 内置 `10,686` 条独立 `.ogg` 采样，无需额外下载音源包或前置模组，装上即可直接使用。
  - 支持 `A0 ~ C8`（MIDI `21 ~ 108`）等全部音高，并保留原版音符盒顶部实时音色与音高文字提示。
- **七彩真彩霓虹自发光（完美兼容光影）**
  - 支持 **赤、橙、黄、绿、青、蓝、紫** 七种彩虹发光颜色，发声时长自动与 `.ogg` 采样时长同步。
  - 采用与光影兼容的自发光管线，在 Iris / 主流光影下依然能呈现纯正高饱和彩色光晕与地面光斑，不会发白或偏黄。
- **配置面板与交互操作**
  - **普通右键（不潜行）**：音高升 1 半音并立即试听。
  - **潜行 + 右键（空手或普通物品）**：打开控制面板，自由搜索并切换 128 种乐器、调节全音域音高、设置发光颜色、粒子类型、轨迹曲线、弯曲方向、粒子密度（1~20）、粒子速度（1~20）以及五线谱投影开关。
- **木剑连线 · 3D 粒子轨迹与落地波纹**
  - 手持 **木剑** 潜行右键起点音符盒，再潜行右键目标音符盒即可建立粒子飞行轨道（1 出 1 入）。
  - 内置 **7 种飞行轨迹**（抛物线、螺旋线、双螺旋星链、正弦声波线、侧旋回旋弧、流星折线、星尘彩虹桥）、**10 种弯曲方向**、**24 种粒子特效**（星辰彗星、球形烟火、流光星珠、雷霆电弧、绯樱流星等），以及落点光环波纹。
- **石剑连线 · 3D 弯曲粒子五线谱**
  - 手持 **石剑** 潜行右键起点与终点音符盒即可生成悬浮 3D 弯曲五线谱（与木剑粒子连线互不干扰）。
  - 不仅两端节点，路径沿线及两旁所有经过的音符盒发声时都会自动将符头、升降号与连音星芒投影到五线谱对应音高位置。
- **游戏内使用指南**
  - 首次进入世界会自动发放《Colorful Note Block 使用指南》（共 12 页），也可随时输入 `/notebook` 重新领取。

---

## 快捷命令

| 命令 | 说明 |
| --- | --- |
| `/notebook` | 重新领取《Colorful Note Block 使用指南》 |
| `/notetext [on\|off]` | 显示 / 隐藏音符盒顶面音色与音高文字 |
| `/notestaff [on\|off]` | 开启 / 关闭 3D 弯曲粒子五线谱 |
| `/colorfulnoteblock vanilla [on\|off]` | 开启 / 关闭原版音色，省略参数可切换 |
| `/colorfulnoteblock glow [on\|off]` | 开启 / 关闭音符盒发声彩虹发光 |
| `/colorfulnoteblock particle [on\|off]` | 开启 / 关闭 3D 粒子轨迹与落地波纹 |
| `/colorfulnoteblock density <1~20>` | 批量设置已记录音符盒的粒子密度 |
| `/colorfulnoteblock speed <1~20>` | 批量设置已记录音符盒的粒子飞行速度 |
| `/colorfulnoteblock flyspeed <0.1~10.0\|reset>` | 调整创造模式飞行速度倍率 |
| `/colorfulnoteblock status` | 查看当前模组开关状态与已配置音符盒数量 |

输入 `/colorfulnoteblock vanilla on` 后，音符盒使用 Minecraft 自带的音色。音色由正下方的方块决定，例如木板对应贝斯、金块对应铃铛、羊毛对应吉他。普通右键按原版 25 档循环调音，红石和敲击按原版规则发声。上方放普通方块会静音，放生物头颅则优先播放头颅音效。发光、粒子和五线谱保留原有设置，潜行右键仍可调整特效。

输入 `/colorfulnoteblock vanilla off` 可恢复之前的模组乐器和音高。切换本身不会改写方块状态。默认使用模组音色，开关保存在 `config/colorfulnoteblock/settings.json`，同一实例的存档共用。联机时由房主或有相应权限的管理员设置，对全服生效，服务端和客户端请一起更新。

---

## 安装与环境要求

- **Minecraft 版本**：`1.21.11`
- **加载器**：Fabric Loader `>= 0.16.0`（推荐 `0.18+` / `0.20+`）
- **Java 版本**：`Java 21` 及以上
- **依赖说明**：不强制依赖额外前置模组；如需在游戏内查看模组列表信息，建议搭配安装 [Mod Menu](https://modrinth.com/mod/modmenu)。

### 安装方法
1. 从 [Releases](../../releases) 下载 `colorful-note-block-1.0.2.jar`。
2. 如已安装旧版，请先移出旧版 JAR。将新版放入 `.minecraft/mods`（或对应版本的 `mods`）文件夹后启动游戏即可。

### 自定义外部音频覆盖（可选）
如需替换个别乐器或音高的采样文件，可将对应 `<MIDI编号>.ogg` 放入：

```text
config/colorfulnoteblock/pack/assets/colorfulnoteblock/sounds/notes/<乐器ID>/<MIDI编号>.ogg
```

重启或重载资源包后即可自动生效，未覆盖的其余采样仍使用模组内置音频。

---

## 从源码构建

```bash
git clone https://github.com/TimeTick-tock/colorful-note-block.git
cd colorful-note-block
./gradlew build
```

构建完成后，成品 JAR 位于 `build/libs/colorful-note-block-<version>.jar`。

---

## 开源协议与致谢

- 本项目源码基于 **MIT License** 开源，详见 [LICENSE](LICENSE)。
- 内置乐器与打击乐采样源自 **Fluid (R3) SoundFont**（Copyright (c) 2000-2002, 2008 Frank Wen，基于 MIT License 分发）。
