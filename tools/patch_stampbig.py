import io

p = r'D:\MCTerminal\mcmod\src\main\java\dev\mcterm\client\MonitorSelfTest.java'
t = io.open(p, encoding='utf-8-sig').read()

old = '''    private static void stampBig(ServerLevel level, BlockPos master, Direction screenFacing) {
        BlockState big = McRegistry.BIG_MONITOR.defaultBlockState()
                .setValue(dev.mcterm.block.BigMonitorBlock.FACING, screenFacing);
        java.util.List<BlockPos> cells = dev.mcterm.block.BigMonitorBlock.cells(master, screenFacing);
        for (BlockPos cell : cells) {
            level.setBlock(cell, big, 3);
        }
        for (int i = 0; i < cells.size(); i++) {
            if (level.getBlockEntity(cells.get(i)) instanceof dev.mcterm.block.BigMonitorBlockEntity be) {
                be.configure(i % dev.mcterm.block.BigMonitorBlock.WIDTH,
                        i / dev.mcterm.block.BigMonitorBlock.WIDTH, master);
            }
        }
        McComputerMod.LOGGER.info("[mccomputer] bigtest stamped {} cells at {}", cells.size(), master);
    }'''

new = '''    private static void stampBig(ServerLevel level, BlockPos master, Direction screenFacing) {
        // Go through the real item path (setPlacedBy) instead of writing the nine cells by hand:
        // that is the code a player hits, and it used to refund the item and remove the block
        // because the clicked cell was tested for "can be replaced" while it already held us.
        BlockState big = McRegistry.BIG_MONITOR.defaultBlockState()
                .setValue(dev.mcterm.block.BigMonitorBlock.FACING, screenFacing);
        BlockPos clicked = master.relative(screenFacing.getCounterClockWise(), 1);
        level.setBlock(clicked, big, 3);
        ((net.minecraft.world.level.block.Block) McRegistry.BIG_MONITOR).setPlacedBy(level, clicked, big, null,
                new ItemStack(McRegistry.BIG_MONITOR_ITEM));
        int present = 0;
        for (BlockPos cell : dev.mcterm.block.BigMonitorBlock.cells(master, screenFacing)) {
            if (level.getBlockState(cell).getBlock() == McRegistry.BIG_MONITOR) {
                present++;
            }
        }
        McComputerMod.LOGGER.info("[mccomputer] bigtest placed big monitor via item at {} (present {}/9)",
                clicked, present);
    }'''

assert old in t, 'stampBig pattern not found'
t = t.replace(old, new)
io.open(p, 'w', encoding='utf-8', newline='\n').write(t)
print('patched stampBig')
