<div align="center">

# MC 电脑 (MC Computer)

在 Minecraft 世界里，摆一块能显示真实电脑桌面的显示器。

<a href="README.md"><img alt="English" src="https://img.shields.io/badge/Language-English-2f81f7?style=flat-square"></a>
<a href="README_zh.md"><img alt="简体中文" src="https://img.shields.io/badge/Language-%E7%AE%80%E4%BD%93%E4%B8%AD%E6%96%87-e63946?style=flat-square"></a>

</div>

> 下载：https://github.com/Carlos-2564/MCcomputers/releases

在 Minecraft 里放一块**能显示真实电脑画面**的显示器，走过去右键就能用鼠标键盘操作那台虚拟机——
画面是通过 VNC（RFB 协议）拉过来的，所以屏幕里跑的是货真价实的操作系统，不是贴图。

一台真实的 Windows 桌面，放在方块上，在 Minecraft 里操作：

![控制窗口](docs/images/control-screen.png)

---

## 它做了什么

```
Minecraft 客户端 (Fabric)                    你的局域网 / 本机
┌────────────────────────────┐   RFB over TCP   ┌──────────────────────┐
│ 方块显示器 (方块实体 + 渲染) │ ◄──────────────► │ VNC 服务端            │
│ 控制窗口 (相对鼠标 + 键盘)    │   raw 编码, 640×360 │ (VMware / TightVNC…) │
└────────────────────────────┘                  └──────────────────────┘
```

- 显示器是**世界里的方块**，不是全屏界面：可以拼、可以贴墙、可以从侧面看、可以挡在建筑里。
- 一块显示器默认显示 16:9 的画面并**严格铺满面板**；相邻的显示器会自动拼成一块更大的屏（最多 4 格宽 × 3 格高），每格渲染画面的一片，接缝对齐。
- 还有独立的 **3×3 大显示器**：一次放置占 3×3 格，九个方块共享一块画面（每格 1/9 切片），破坏任意一格整组消失并只掉一个物品。
- 单块显示器带**脖子 + 底座**模型，拼屏时自动切换成无支架的裸面板。

## 玩法概览

| 内容 | 说明 |
|---|---|
| 组装电脑 | 机箱里放齐 CPU、内存、显卡、主板、硬盘，五件齐了电脑就"组装完成" |
| 供电 | 发电机（可烧**任何原版可燃物**，燃烧值按原版炉子折算）在 8 格内就能给机箱供电；插座只用来把电送远 |
| 绑定显示器 | 潜行 + 空手右键显示器，绑到 16 格内最近一台已组装的电脑；再点一次解绑 |
| 开屏操作 | 对显示器右键，或对着它按 `K`。只有**真正在跑电脑**的显示器才会打开，黑屏会告诉你原因 |
| 鼠标键盘 | 开屏后鼠标进入**相对锁定**模式（和原版视角一样被捕获），键盘输入直接送进虚拟机；`TAB` 释放鼠标、`ESC` 关屏，关屏时会补发所有抬键事件 |
| 零件与耗电 | 五件零件各占权重，全基础 1.00、全高级 0.40；高级件的唯一区别就是**省电**（同样燃料能撑 2.5 倍） |
| 商店 | 手持平板右键打开商店，用**美元**下单零件，由无人机送货；美元可以采矿掉落、开箱子，也可以和**图书管理员**用绿宝石换 |
| 进度 | 8 个成就（拿显示器、装齐五件、通电、看到画面、拼屏、3×3、下单、换美元），独立的显示器标签页 |
| 装饰件 | 键盘、鼠标、电缆方块（暂时是纯装饰） |

## 前置条件

- Minecraft **26.3** + Fabric Loader **0.20.1** + Fabric API **0.165.0+26.3** + **Java 25**
- 一台提供 VNC 的机器（默认 `127.0.0.1:5910`）。用 VMware 的话，在 `.vmx` 里加三行：

```ini
RemoteDisplay.vnc.enabled = "TRUE"
RemoteDisplay.vnc.port    = "5910"
RemoteDisplay.vnc.key     = ""
```

> VNC 密码留空 = 任何能连到你 5910 端口的人都能看到并操作这台虚拟机。**只在回环/可信网络里这么做。**

## 安装

1. 装好 Fabric Loader 0.20.1（MC 26.3）。
2. 把 `mccomputer-0.1.0.jar` 和 `fabric-api-0.165.0+26.3.jar` 一起丢进 `mods/`。
3. 进游戏，按 `L` 确认模组加载（会多一个进度标签页），或直接 `/give` 拿方块。

详细步骤、配方与排错见 [docs/INSTALL.md](docs/INSTALL.md)。

## 可调参数

都是 JVM 参数（启动器里加到"JVM 参数"一栏）：

| 参数 | 默认 | 说明 |
|---|---|---|
| `-Dmccomputer.host` | `127.0.0.1` | VNC 主机 |
| `-Dmccomputer.port` | `5910` | VNC 端口 |
| `-Dmccomputer.sensitivity` | `1.0` | 开屏后的鼠标灵敏度（相对模式，调大更快） |
| `-Dmccomputer.letterbox` | `false` | `true` 时画面等比居中留黑边，默认拉伸铺满面板 |
| `-Dmccomputer.autoscreen` | 关闭 | `true` 时进世界自动开屏（调试用） |

## 从源码构建

需要 **JDK 25**（本项目在 JetBrains Runtime 25 上开发）。

```bash
git clone https://github.com/Carlos-2564/MCcomputers.git
cd MCcomputers
./gradlew build          # Windows: gradlew.bat build
# 产物：build/libs/mccomputer-0.1.0.jar
```

- Jade / JEI 的兼容代码是可选的：把 `jade-26.3.5.jar`、`jei-31.24.0.132.jar` 放进 `libs/` 才会编译那两个类，
  没有它们也能正常构建（只是少了信息条和 JEI 页面）。
- 开发客户端：`./gradlew runClient`。仓库里挂了一堆自检开关，用 `-Pmccomputer.<名字>=true` 打开，
  比如 `-Pmccomputer.bigtest=true -Pmccomputer.world=<存档目录名>` 会自动搭好 3×3 场景、截图并退出。

## 目录结构

```
src/main/java/dev/mcterm/
├── block/      方块与方块实体（显示器、3×3 大屏、机箱、发电机、插座…）
├── client/     渲染器、控制/全屏窗口（RemoteScreen 输入层）、自检脚手架
├── compat/     Jade / JEI 可选兼容
├── entity/     送货无人机实体
├── item/       电脑零件与商店平板
├── menu/       机箱界面（五个零件槽）
├── mixin/      鼠标处理器的 mixin，保证开屏时捕获干净
├── power/      供电网格
├── progress/   进度（成就）授予
├── registry/   注册表与创造模式标签页
├── rfb/        RFB(VNC) 客户端与帧缓冲
├── shop/       平板商店、美元、无人机送货
└── world/      矿物生成
src/main/resources/
├── assets/mccomputer/    模型、贴图、方块状态、语言（en_us / zh_cn）
└── data/mccomputer/      配方、战利品表、矿物生成、村民交易、进度
tools/                     生成贴图/模型/数据包内容的 Python 脚本
docs/                      安装说明与截图
```

## 截图

| 单块显示器（带支架） | 2×2 拼屏 |
|---|---|
| ![支架](docs/images/monitor-stand.png) | ![拼屏](docs/images/monitor-wall.png) |

进度标签页（自检截图，右下角是授予时的 toast）：

![进度](docs/images/2026-12-06_20.03.08.png)

## 已知限制

- 只实现了 RFB 的 **raw 编码**：回环/局域网没问题，跨公网会很吃带宽。
- 不支持 VNC 认证（密码必须为空）——要暴露出去请套 SSH 隧道或 VPN。
- 音效、剪贴板、多显示器（VNC 侧）都没有。
- 键盘/鼠标/电缆方块目前是装饰。
- 画面按面板比例拉伸（`-Dmccomputer.letterbox=true` 可改成等比留边）。

## 许可

[MIT](LICENSE)。不是 Mojang 或 Fabric 的官方项目。
