import io

text = '''

# 2026-12-04 电力死锁 / 3×3 秒消失 / 无电也能开屏 —— 三个 bug 修复

用户实测反馈（原话要点）：「煤进去了、也确实点着了，但下一 tick 就灭，因为 load=0.0」「深挖下去是个循环依赖（死锁）……三者互锁 → 永远 load=0.0」「即使显示器没有通电，按 K 依然能操控虚拟机」「放置 3×3 显示器的时候不管放在什么地形这个显示器都会瞬间消失」。

## 1. 3×3 放下去就消失（真 bug）

`dev/mcterm/block/BigMonitorBlock.java` 的 `setPlacedBy` 调 `canPlaceGroup(...)` 检查九格是否可替换，但此时**被点击的那一格已经放上了本方块**，`canBeReplaced()` 为 false → 判定放不下 → `removeBlock` + 退回物品。

修法：`canPlaceGroup(Level, BlockPos, Direction, @Nullable BlockPos alreadyPlaced)` 新增四参版并跳过 `alreadyPlaced`，三参版委托 `null`；`setPlacedBy` 传 `pos`。

`MonitorSelfTest.stampBig` 也从"手写九格"改成走真实物品路径（`setPlacedBy` + 从底部中间格放），自检日志现在打印 `placed big monitor via item at ... (present 9/9)`。

## 2. 发电机点着就灭（供电链自锁）

原链路：`computeTotalLoadNear` 只经"发电机 8 格内的插座"找机箱 → 插座要给电得发电机在烧 → 发电机要烧得 `load > 0` → 而 load 又要求插座已经通。三者互锁，`Load` 永远 0.00。

修法（`dev/mcterm/power/PowerGrid.java`）：

- 负载改成"直接看发电机周围 8 格内的已组装机箱"（新增 `collectCasesNear`），插座只作为额外来源之一；
- `computeCasePowered` 在检查插座之前先看 `anyBurningGenerator(level, casePos, GENERATOR_RANGE)` —— **发电机可以直接给附近机箱供电**；
- `computeDemandNear` 直接复用 `totalLoadNear(...) > 0`，两套判断不再打架；
- 删掉废弃的 `hasComputerNear`。

结论：需求只看"附近有没有装好的机箱"，不再看"机箱是否已通电"，环路打开。插座变成"把电送远"的可选中间站。

## 3. 没通电也能按 K 开屏

`MonitorControlScreen.openTargeted` 本来就只认 `SIGNAL_LIVE` 并会提示没电/没信号，但从来没被调用；`McComputerMod` 的 K 直接 `setScreenAndShow(new ComputerScreen())`。

修法：新增 `MonitorControlScreen.openAt(Minecraft, BlockPos)`（同时支持普通显示器与大屏，非 LIVE 时按 UNPOWERED 区分提示），`openTargeted` 改成 pick 到方块就 `openAt`；`McComputerMod` 的 K 改成 `openTargeted`；`MonitorBlock.useWithoutItem` / `BigMonitorBlock.useWithoutItem` 的非潜行分支改成"打开屏幕并返回 SUCCESS"，潜行绑定逻辑不变。

## 产物

- `D:\\MCTerminal\\dist\\mccomputer-0.1.0.jar`，231,163 字节，SHA256 `2CBB89F57164BEBF77955D7F0DAEB9DE456DB8A2BB717BA44D10361B829245DA`（副本在 `mcmod/build/libs/` 与 `dist/ftest/mods/`）。
- 自检：`-Pmccomputer.bigtest=true -Pmccomputer.world=bigtest` 全流程通过 —— `placed big monitor via item (present 9/9)`、`broke cell ... itemsAfter=1`、`cellsPresent=0/9`。
- 存档兼容：没有增删方块与物品、没有改配方。

## 下次可以接着做

- 给自检加一个"发电机直连机箱、不放插座"的场景断言（现在只在代码层面保证，没有日志证据）。
- `PowerGrid` 的缓存是 20 tick 刷新，改用电瞬间最多有 1 秒延迟，属预期。
'''

p = r'D:\MCTerminal\NEXT.md'
with io.open(p, 'a', encoding='utf-8', newline='\n') as f:
    f.write(text)
print('appended', len(text), 'chars')
