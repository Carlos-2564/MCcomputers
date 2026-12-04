import io

p = r"D:\MCTerminal\NEXT.md"
add = """
# 2026-12-04 输入层统一（RemoteScreen）+ 3x3 按 K 无反应修复

用户实测报了两件事：3x3 那边按 K 完全没反应；普通显示器按 K 有画面但鼠标不锁。

## 根因

1. `MonitorControlScreen.extractRenderState` 的守卫写的是 `blockState.getBlock() instanceof MonitorBlock`，
   而 3x3 是 `BigMonitorBlock`（故意不继承 `MonitorBlock`）。于是屏幕被打开后**同一帧就 onClose**，
   玩家看到的就是"按 K 完全没反应"。
2. 世界内控制窗口（普通显示器走的就是它）从来没有相对锁定代码，`mapMouse()` 每帧拿绝对 gui 坐标映射，
   所以"有画面但光标是自由指针"。
3. `openAt` 收到 3x3 的从属格时没有解析到主方块；主从格的 signal 虽然会同步，但主块才是持有链路的那一个。

## 改法

- 新增 `client/RemoteScreen.java`（abstract extends Screen）：全屏窗口和世界内窗口**共用一份输入实现**。
  `InputConstants.grabMouse` 打开 SDL 相对模式（不用 `MouseHandler.grabMouse`，那个会关 Screen）、
  每帧 `SDL_GetRelativeMouseState` 取 dx/dy → 乘 `-Dmccomputer.sensitivity` → 累加进虚拟光标 → 夹在画面内、
  `SDL_GetMouseState` 轮询 mask（SDL 的 1/2/4 正好是 RFB mask）、`TAB` 切换捕获、`ESC` 关屏并补发抬键。
  `MouseHandlerMixin` 改为看 `RemoteScreen.keepScreenOnGrab`。
- `ComputerScreen` 只剩"全屏黑底 + 等比居中 + 提示行"。
- `MonitorControlScreen`：`openAt` 两种方块都认，从属格走 `BigMonitorBlockEntity.masterAnchor()` 找主块，
  按主块 signal 判定 LIVE/UNPOWERED；守卫两种方块都认；底部多一行 `mouse captured/absolute ... pointer x,y`。
- `BigMonitorBlock.setPlacedBy` 放不下时把挡住的那一格打进日志；自检 `stampBig` 先把九格清成空气再走真实物品路径。

## 验证（`-Pmccomputer.opentest=true`，日志 `mcmod/build/opentest2.log`）

```
bigtest placed big monitor via item at BlockPos{x=-25, y=84, z=-24} (present 9/9)
opentest master live, opening slave cell BlockPos{x=-26, y=86, z=-24}
MonitorControlScreen mouse locked=true
opentest opened-from-slave screen=MonitorControlScreen monitor=-24, 84, -24 relative=true locked=true
MonitorControlScreen mouse locked=false
opentest closed screen relative=true          # 关屏后 relative=true 是正常的：回到世界鼠标被重新抓住
opentest opened-from-master screen=MonitorControlScreen monitor=-24, 84, -24 relative=true locked=true
```

从属格开屏 → 解析到主块、窗口进入 SDL 相对模式、锁定位为真；关屏后回到世界鼠标恢复抓取。

## 产物

- `D:\\MCTerminal\\dist\\mccomputer-0.1.0.jar` 241,183 字节，
  SHA256 `847C569BE55F1765808B70946AC3EC771A490F2B889604EE48C0D029C66BFA65`
  （副本 `mcmod/build/libs/`、`dist/ftest/mods/`）。
- `dist/INSTALL.md` 加了本次构建记录与 3x3 开屏说明。

## 下次先看这里

- 手感（灵敏度）走 `-Dmccomputer.sensitivity`，1.0 = 物理鼠标 1 px 对应虚拟机画面 1 texel。
- 想加"对着显示器右键直接接管"之外的入口，走 `MonitorControlScreen.openAt(minecraft, pos)`。
- 老存档里若有修复前的 1x1 退化大屏（NBT 里 group=1x1），拆掉重放即可，不影响新方块。
"""

with io.open(p, "a", encoding="utf-8") as f:
    f.write(add)
print("NEXT.md updated")
