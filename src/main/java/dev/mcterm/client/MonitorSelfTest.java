package dev.mcterm.client;

import dev.mcterm.McComputerMod;
import dev.mcterm.block.MonitorBlock;
import dev.mcterm.block.PcCaseBlockEntity;
import dev.mcterm.registry.McRegistry;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Development-only harness that proves what an in-world monitor looks like.
 *
 * <p>Enabled with {@code -Dmccomputer.monitortest=true} (or the {@code MCC_SELFTEST=1}
 * environment variable). Once a world is loaded it clears a pocket in front of the player and
 * builds three setups: one free standing monitor, a two block wide screen and a 2x2 wall. Then it
 * points the camera at each of them, opens the control screen once and writes screenshots.
 * Rotation is applied a few ticks before each shot because the screenshot captures the frame that
 * was already rendered.
 */
public final class MonitorSelfTest {
    private static final String SHOT_PREFIX = "monitortest-";
    /** {@code -Dmccomputer.guitest=true} runs the assembly GUI test instead of the monitor shots. */
    private static final boolean GUI_TEST = Boolean.getBoolean("mccomputer.guitest");
    /** {@code -Dmccomputer.oretest=true} only counts the mod's ores in freshly generated chunks. */
    private static final boolean ORE_TEST = Boolean.getBoolean("mccomputer.oretest");
    /** {@code -Dmccomputer.shoptest=true} opens the ordering tablet and buys through the real packet. */
    private static final boolean SHOP_TEST = Boolean.getBoolean("mccomputer.shoptest");

    /** Verifies monitor <-> computer binding and the desk peripherals. */
    private static final boolean LINK_TEST = Boolean.getBoolean("mccomputer.linktest");

    /** Verifies the 3x3 big monitor (slicing, one-item placement, group-wide removal). */
    private static final boolean BIG_TEST = Boolean.getBoolean("mccomputer.bigtest");

    /** Drives the in-world control screen of a 3x3 monitor and checks the mouse lock end to end. */
    private static final boolean OPEN_TEST = Boolean.getBoolean("mccomputer.opentest");

    private static BlockPos bigMasterPos;
    private static BlockPos bigCasePos;
    private static BlockPos loneMonitorPos;
    private static Vec3 bigCenter;

    private static int ticks = -1;
    private static int shot;
    private static Vec3 singleCenter;
    private static Vec3 pairCenter;
    private static Vec3 wallCenter;
    private static Vec3 overviewCenter;
    private static BlockPos singlePos;
    private static BlockPos wallAnchor;
    /** Block the assembly GUI test placed, so a later tick can fill it up. */
    private static BlockPos casePos;
    private static Direction facing = Direction.NORTH;
    /** While set, the player is pinned here every tick so gravity and server corrections do not drift it. */
    private static Vec3 holdPos;
    private static Vec3 linkSpawn;

    private MonitorSelfTest() {
    }

    public static boolean enabled() {
        return Boolean.getBoolean("mccomputer.monitortest")
                || Boolean.getBoolean("mccomputer.guitest")
                || Boolean.getBoolean("mccomputer.oretest")
                || Boolean.getBoolean("mccomputer.shoptest")
                || Boolean.getBoolean("mccomputer.linktest")
                || Boolean.getBoolean("mccomputer.bigtest")
                || Boolean.getBoolean("mccomputer.opentest")
                || "1".equals(System.getenv("MCC_SELFTEST"));
    }

    public static void register() {
        if (!enabled()) {
            return;
        }
        McComputerMod.LOGGER.info("[mccomputer] self test enabled");
        ClientTickEvents.END_CLIENT_TICK.register(MonitorSelfTest::tick);
    }

    private static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            ticks = -1;
            return;
        }
        if (mc.gui.screen() != null
                && !(mc.gui.screen() instanceof MonitorControlScreen)
                && !(mc.gui.screen() instanceof PcCaseScreen)
                && !(mc.gui.screen() instanceof TabletScreen)
                && !(mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen)) {
            return;
        }
        if (ticks < 0) {
            ticks = 0;
            if (!GUI_TEST && !SHOP_TEST && !LINK_TEST && !BIG_TEST && !OPEN_TEST) {
                build(mc);
            }
            return;
        }
        ticks++;

        if (holdPos != null) {
            mc.player.setPos(holdPos.x, holdPos.y, holdPos.z);
        }

        if (GUI_TEST) {
            tickGuiTest(mc);
            return;
        }

        if (SHOP_TEST) {
            tickShopTest(mc);
            return;
        }

        if (LINK_TEST) {
            tickLinkTest(mc);
            return;
        }

        if (BIG_TEST) {
            tickBigTest(mc);
            return;
        }

        if (OPEN_TEST) {
            tickOpenTest(mc);
            return;
        }

        if (ORE_TEST) {
            if (ticks == 5) {
                oreTest(mc);
            }
            return;
        }

        if (ticks % 40 == 0) {
            ComputerFeed view = ComputerFeed.defaultFeed();
            McComputerMod.LOGGER.info("[mccomputer] selftest t={} status={} tex={}x{} uploads={} frames={} eye={} yaw={} pitch={}",
                    ticks, view.status(), view.texW(), view.texH(), view.uploadCount(),
                    view.client().frameCount(), mc.player.getEyePosition(), mc.player.getYRot(), mc.player.getXRot());
        }
        switch (ticks) {
            case 10 -> nudge(mc);
            case 25 -> nudge(mc);
            case 40 -> aim(mc, singleCenter);
            case 55 -> shot(mc, "single");
            case 70 -> aim(mc, pairCenter);
            case 85 -> shot(mc, "pair2x1");
            case 100 -> aim(mc, wallCenter);
            case 115 -> shot(mc, "wall2x2");
            case 130 -> pullBack(mc, overviewCenter, 9.0D);
            case 145 -> shot(mc, "overview");
            case 158 -> closeUp(mc, singleCenter, 2.6);
            case 160 -> closeUp(mc, singleCenter, 2.6);
            case 161 -> shot(mc, "single-closeup");
            case 168 -> closeUp(mc, pairCenter, 2.8);
            case 170 -> closeUp(mc, pairCenter, 2.8);
            case 171 -> shot(mc, "pair2x1-closeup");
            case 178 -> closeUp(mc, wallCenter, 3.4);
            case 180 -> closeUp(mc, wallCenter, 3.4);
            case 181 -> shot(mc, "wall-closeup");
            case 193 -> closeUp(mc, singleCenter, 2.6);
            case 195 -> {
                aim(mc, singleCenter);
                mc.setScreenAndShow(new MonitorControlScreen(singlePos, ComputerFeed.defaultFeed()));
                McComputerMod.LOGGER.info("[mccomputer] selftest opened control screen on {}", singlePos);
            }
            case 200 -> shot(mc, "controlscreen");
            case 205 -> mc.setScreenAndShow(null);
            case 215 -> McComputerMod.LOGGER.info("[mccomputer] selftest finished");
            default -> {
            }
        }
    }

    /** Counts the mod's ores in freshly generated chunks so world generation can be verified. */
    private static void oreTest(Minecraft mc) {
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null) {
            McComputerMod.LOGGER.warn("[mccomputer] oretest: no integrated server");
            return;
        }
        server.execute(() -> {
            if (server.getPlayerList().getPlayers().isEmpty()) {
                McComputerMod.LOGGER.warn("[mccomputer] oretest: no player yet");
                return;
            }
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            ServerLevel level = player.level();
            int baseX = 20000;
            int baseZ = 20000;
            for (int cx = 0; cx < 3; cx++) {
                for (int cz = 0; cz < 3; cz++) {
                    level.getChunk(baseX + cx * 16, baseZ + cz * 16);
                }
            }
            int tin = 0;
            int deepTin = 0;
            int bauxite = 0;
            int deepBauxite = 0;
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            for (int x = baseX; x < baseX + 48; x++) {
                for (int z = baseZ; z < baseZ + 48; z++) {
                    for (int y = -16; y < 120; y++) {
                        BlockState state = level.getBlockState(cursor.set(x, y, z));
                        if (state.is(McRegistry.TIN_ORE)) {
                            tin++;
                        } else if (state.is(McRegistry.DEEPSLATE_TIN_ORE)) {
                            deepTin++;
                        } else if (state.is(McRegistry.BAUXITE_ORE)) {
                            bauxite++;
                        } else if (state.is(McRegistry.DEEPSLATE_BAUXITE_ORE)) {
                            deepBauxite++;
                        }
                    }
                }
            }
            McComputerMod.LOGGER.info(
                    "[mccomputer] oretest: 9 chunks at {},{}, y -16..120 -> tin={} deepTin={} bauxite={} deepBauxite={}",
                    baseX, baseZ, tin, deepTin, bauxite, deepBauxite);
        });
    }

    /** Assembly GUI test: fill a case through the real server side, then capture the open menu. */
    /** Shop test: hand over dollars, open the tablet and buy through the real click + packet path. */
    private static void tickShopTest(Minecraft mc) {
        switch (ticks) {
            case 5 -> giveTestWallet(mc);
            case 15 -> {
                // Use the real right-click path so the use-item hook is covered, not just setScreenAndShow.
                if (mc.player != null) {
                    mc.gameMode.useItem(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND);
                    McComputerMod.LOGGER.info("[mccomputer] shoptest: useItem sent for the tablet");
                }
            }
            case 22 -> McComputerMod.LOGGER.info("[mccomputer] shoptest: screen after useItem = {}",
                    mc.gui.screen());
            case 30 -> shot(mc, "tablet");
            case 40 -> realClick(mc, 0); // basic CPU, 12 dollars
            case 42 -> mc.setScreenAndShow(null);
            case 44 -> aimAtDrone(mc);
            case 47 -> shot(mc, "drone-approach");
            case 50 -> aimAtDrone(mc);
            case 53 -> shot(mc, "drone-hover");
            case 56 -> aimAtDrone(mc);
            case 59 -> shot(mc, "drone-leaving");
            case 66 -> logWallet(mc, "after-first");
            case 70 -> mc.setScreenAndShow(new TabletScreen());
            case 74 -> realClick(mc, 5); // advanced CPU, 48 dollars
            case 78 -> realClick(mc, 4); // HDD, 8 dollars
            case 80 -> mc.setScreenAndShow(null);
            case 86 -> {
                aimAtDrone(mc);
                shot(mc, "drones-pair");
            }
            case 120 -> {
                aimAtDrone(mc);
                shot(mc, "delivered");
            }
            case 128 -> clearDollars(mc);
            case 134 -> mc.setScreenAndShow(new TabletScreen());
            case 140 -> realClick(mc, 0); // no money left: must show the red feedback line
            case 146 -> shot(mc, "no-money");
            case 152 -> {
                logWallet(mc, "end");
                mc.setScreenAndShow(null);
                McComputerMod.LOGGER.info("[mccomputer] shoptest finished");
            }
            default -> {
            }
        }
    }

    /** Points the camera at the drone that is currently flying in, if there is one. */
    private static void aimAtDrone(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            return;
        }
        java.util.List<dev.mcterm.entity.DeliveryDrone> drones = mc.level.getEntitiesOfClass(
                dev.mcterm.entity.DeliveryDrone.class, mc.player.getBoundingBox().inflate(160.0D));
        if (drones.isEmpty()) {
            McComputerMod.LOGGER.warn("[mccomputer] shoptest: no drone in sight");
            return;
        }
        dev.mcterm.entity.DeliveryDrone drone = drones.get(0);
        aim(mc, new net.minecraft.world.phys.Vec3(drone.getX(), drone.getY(), drone.getZ()));
        McComputerMod.LOGGER.info("[mccomputer] shoptest: aimed at drone at {}, {}, {}",
                drone.getX(), drone.getY(), drone.getZ());
    }

    private static void giveTestWallet(Minecraft mc) {
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null) {
            McComputerMod.LOGGER.warn("[mccomputer] shoptest: no integrated server");
            return;
        }
        server.execute(() -> {
            ServerPlayer sp = server.getPlayerList().getPlayers().get(0);
            sp.getInventory().add(new ItemStack(McRegistry.DOLLAR, 100));
            sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(McRegistry.TABLET));
            sp.containerMenu.broadcastChanges();
            logWallet(sp, "given");
        });
    }

    /**
     * Clicks an offer row the way a player does: warps the cursor onto the row and feeds a press and
     * release through {@code MouseHandler}, so the whole input path is exercised rather than a direct
     * method call.
     */
    private static void realClick(Minecraft mc, int index) {
        if (!(mc.gui.screen() instanceof TabletScreen tablet)) {
            McComputerMod.LOGGER.warn("[mccomputer] shoptest: tablet screen is not open");
            return;
        }
        net.minecraft.client.gui.screens.Screen screen = mc.gui.screen();
        double guiX = tablet.offerCentreX(index);
        double guiY = tablet.offerCentreY(index);
        var window = mc.getWindow();
        double windowX = guiX * window.getScreenWidth() / (double) window.getGuiScaledWidth();
        double windowY = guiY * window.getScreenHeight() / (double) window.getGuiScaledHeight();
        long handle = window.handle();
        // onMove feeds the cursor position the same way the GLFW callback does, so the click below is
        // dispatched with the coordinates a player's mouse would produce.
        mc.mouseHandler.onMove(handle, windowX, windowY, 0.0D, 0.0D);
        net.minecraft.client.input.MouseButtonInfo info = new net.minecraft.client.input.MouseButtonInfo(0, 0);
        mc.mouseHandler.onButton(handle, info, 1);
        mc.mouseHandler.onButton(handle, info, 0);
        McComputerMod.LOGGER.info("[mccomputer] shoptest: real click offer {} at {},{} (screen {})",
                index, guiX, guiY, screen == null ? "none" : screen.getClass().getSimpleName());
    }

    /** Wipes the wallet so the "not enough money" path can be tested. */
    private static void clearDollars(Minecraft mc) {
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null) {
            return;
        }
        server.execute(() -> {
            ServerPlayer sp = server.getPlayerList().getPlayers().get(0);
            for (int slot = 0; slot < sp.getInventory().getContainerSize(); slot++) {
                ItemStack stack = sp.getInventory().getItem(slot);
                if (stack.is(McRegistry.DOLLAR)) {
                    sp.getInventory().setItem(slot, ItemStack.EMPTY);
                }
            }
            sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(McRegistry.TABLET));
            sp.containerMenu.broadcastChanges();
            logWallet(sp, "cleared");
        });
    }

    /** Clicks an offer row of the tablet screen without a real mouse. */
    private static void clickOffer(Minecraft mc, int index) {
        if (!(mc.gui.screen() instanceof TabletScreen tablet)) {
            McComputerMod.LOGGER.warn("[mccomputer] shoptest: tablet screen is not open");
            return;
        }
        double x = tablet.offerCentreX(index);
        double y = tablet.offerCentreY(index);
        boolean handled = tablet.mouseClicked(
                new net.minecraft.client.input.MouseButtonEvent(x, y,
                        new net.minecraft.client.input.MouseButtonInfo(0, 0)),
                false);
        McComputerMod.LOGGER.info("[mccomputer] shoptest: clicked offer {} at {},{} handled={}",
                index, x, y, handled);
    }

    private static void logWallet(Minecraft mc, String tag) {
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null) {
            return;
        }
        server.execute(() -> logWallet(server.getPlayerList().getPlayers().get(0), tag));
    }

    private static void logWallet(ServerPlayer player, String tag) {
        int dollars = dev.mcterm.shop.ShopNetwork.countDollars(player.getInventory());
        int cpu = count(player, McRegistry.CPU);
        int advancedCpu = count(player, McRegistry.ADVANCED_CPU);
        int hdd = count(player, McRegistry.HDD);
        McComputerMod.LOGGER.info("[mccomputer] shoptest wallet({}): dollars={} cpu={} advanced_cpu={} hdd={}",
                tag, dollars, cpu, advancedCpu, hdd);
    }

    private static int count(ServerPlayer player, net.minecraft.world.item.Item item) {
        int total = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static void tickGuiTest(Minecraft mc) {        switch (ticks) {
            case 5 -> buildCaseGui(mc);
            case 45 -> shot(mc, "case-menu");
            case 52 -> fillCaseGui(mc);
            case 60 -> shot(mc, "case-assembled");
            case 75 -> {
                mc.setScreenAndShow(null);
                McComputerMod.LOGGER.info("[mccomputer] guitest finished");
            }
            default -> {
            }
        }
    }

    private static void fillCaseGui(Minecraft mc) {
        MinecraftServer server = mc.getSingleplayerServer();
        BlockPos pos = casePos;
        if (server == null || pos == null) {
            return;
        }
        server.execute(() -> {
            ServerPlayer sp = server.getPlayerList().getPlayers().get(0);
            if (sp.level().getBlockEntity(pos) instanceof PcCaseBlockEntity be) {
                be.setPart(PcCaseBlockEntity.SLOT_MOTHERBOARD, new ItemStack(McRegistry.MOTHERBOARD));
                be.setPart(PcCaseBlockEntity.SLOT_HDD, new ItemStack(McRegistry.HDD));
                McComputerMod.LOGGER.info("[mccomputer] guitest: case full, assembled={} name={}",
                        be.assembled(), be.computerName());
            }
        });
    }

    private static void buildCaseGui(Minecraft mc) {
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null) {
            McComputerMod.LOGGER.warn("[mccomputer] guitest: no integrated server");
            return;
        }
        BlockPos pos = BlockPos.containing(mc.player.getEyePosition()).relative(facing, 3);
        casePos = pos;
        server.execute(() -> {
            ServerPlayer sp = server.getPlayerList().getPlayers().get(0);
            ServerLevel level = sp.level();
            level.setBlockAndUpdate(pos, McRegistry.PC_CASE.defaultBlockState());
            if (level.getBlockEntity(pos) instanceof PcCaseBlockEntity be) {
                be.setPart(PcCaseBlockEntity.SLOT_CPU, new ItemStack(McRegistry.CPU));
                be.setPart(PcCaseBlockEntity.SLOT_RAM, new ItemStack(McRegistry.RAM));
                be.setPart(PcCaseBlockEntity.SLOT_GPU, new ItemStack(McRegistry.GPU));
                sp.openMenu(be);
                McComputerMod.LOGGER.info("[mccomputer] guitest: opened case menu at {} filled={} assembled={}",
                        pos, be.filledCount(), be.assembled());
            } else {
                McComputerMod.LOGGER.warn("[mccomputer] guitest: no case block entity at {}", pos);
            }
        });
    }

    /**
     * The VM blanks its display when idle; an RFB client is a remote mouse, so a small pointer
     * move plus a key press wakes the desktop and forces a fresh framebuffer update.
     */
    private static void nudge(Minecraft mc) {
        ComputerFeed view = ComputerFeed.defaultFeed();
        if (!view.isConnected()) {
            return;
        }
        dev.mcterm.rfb.RfbClient client = view.client();
        int w = Math.max(1, client.width());
        int h = Math.max(1, client.height());
        client.pointer(0, w / 2, h / 2);
        client.pointer(0, w / 2 + 40, h / 2 + 25);
        client.key(0xFF0D, true);
        client.key(0xFF0D, false);
        McComputerMod.LOGGER.info("[mccomputer] selftest nudged vm, frames={}", client.frameCount());
    }

    /** Builds one free standing monitor, a 2x1 screen and a 2x2 wall, all facing the player. */
    private static void build(Minecraft mc) {
        Vec3 eye = mc.player.getEyePosition();
        Vec3 look = mc.player.getLookAngle();
        Direction toWall = Direction.getApproximateNearest(look.x, 0.0, look.z);
        if (toWall.getAxis() == Direction.Axis.Y) {
            toWall = Direction.SOUTH;
        }
        Direction facing = toWall.getOpposite(); // screen faces the player
        MonitorSelfTest.facing = facing;
        Direction right = facing.getCounterClockWise();
        BlockPos base = BlockPos.containing(eye.x, eye.y, eye.z).relative(toWall, 6);
        BlockState monitor = McRegistry.MONITOR.defaultBlockState().setValue(MonitorBlock.FACING, facing);

        // A lone monitor, a two block wide screen and a 2x2 wall, separated so they never merge.
        singlePos = base;
        place(mc, mc.level, base, monitor, facing);
        BlockPos pairBase = base.relative(right, 3);
        for (int col = 0; col < 2; col++) {
            place(mc, mc.level, pairBase.relative(right, col), monitor, facing);
        }
        wallAnchor = base.relative(right, 7).above(1);
        for (int col = 0; col < 2; col++) {
            for (int row = 0; row < 2; row++) {
                place(mc, mc.level, wallAnchor.relative(right, col).below(row), monitor, facing);
            }
        }

        singleCenter = Vec3.atCenterOf(base);
        pairCenter = Vec3.atCenterOf(pairBase).add(right.getStepX() * 0.5, 0.0, right.getStepZ() * 0.5);
        // the 2x2 group spans two columns along `right` and two rows downward from the anchor
        Vec3 wallCorner = Vec3.atCenterOf(wallAnchor);
        wallCenter = new Vec3(wallCorner.x + right.getStepX() * 0.5, wallCorner.y - 0.5,
                wallCorner.z + right.getStepZ() * 0.5);
        overviewCenter = singleCenter.add(right.getStepX() * 4.0, 0.0, right.getStepZ() * 4.0).add(
                0.0, -0.3, 0.0);
        McComputerMod.LOGGER.info("[mccomputer] selftest eye={} toWall={} facing={} single={} pairBase={} wallAnchor={}",
                eye, toWall, facing, base, pairBase, wallAnchor);
    }

    private static void place(Minecraft mc, net.minecraft.world.level.Level level, BlockPos pos, BlockState monitor, Direction facing) {
        // carve a pocket on the viewer side so the panel is never buried in terrain
        for (int d = 1; d <= 2; d++) {
            level.setBlock(pos.relative(facing, d), Blocks.AIR.defaultBlockState(), 3);
        }
        boolean ok = level.setBlock(pos, monitor, 3);
        // wall behind the panel, i.e. on the side it does not face
        level.setBlock(pos.relative(facing.getOpposite(), 1), Blocks.STONE.defaultBlockState(), 3);
        McComputerMod.LOGGER.info("[mccomputer] place {} ok={} state={} be={}", pos, ok,
                level.getBlockState(pos), level.getBlockEntity(pos) != null);
    }

    /** Moves the player in front of a screen so the picture is large enough to judge quality. */
    private static void closeUp(Minecraft mc, Vec3 target, double dist) {
        double x = target.x + facing.getStepX() * dist;
        double z = target.z + facing.getStepZ() * dist;
        holdPos = new Vec3(x, target.y - 0.9D - 1.62D, z); // eye ends up slightly below the centre
        placeCamera(mc, holdPos);
        aim(mc, target);
    }

    /** Steps back from the whole setup so every monitor fits in one shot. */
    private static void pullBack(Minecraft mc, Vec3 target, double dist) {
        double x = target.x + facing.getStepX() * dist;
        double z = target.z + facing.getStepZ() * dist;
        holdPos = new Vec3(x, target.y - 0.3D - 1.62D, z);
        placeCamera(mc, holdPos);
        aim(mc, target);
    }

    /**
     * Teleports the local player and pins it there: without this the client keeps falling and the server keeps correcting
     * the position, which slides the camera into whatever hill is behind the test scene.
     */
    private static void placeCamera(Minecraft mc, Vec3 pos) {
        mc.player.setNoGravity(true);
        mc.player.noPhysics = true;
        mc.player.setPos(pos.x, pos.y, pos.z);
        mc.player.setDeltaMovement(Vec3.ZERO);
    }

    /** Points the camera at a world position; the screenshot must be taken on a later tick. */
    private static void aim(Minecraft mc, Vec3 target) {
        Vec3 eye = mc.player.getEyePosition();
        double dx = target.x - eye.x;
        double dy = target.y - eye.y;
        double dz = target.z - eye.z;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) Math.toDegrees(-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        mc.player.setYRot(yaw);
        mc.player.setXRot(pitch);
        mc.player.setYHeadRot(yaw);
        McComputerMod.LOGGER.info("[mccomputer] aim at {} -> yaw={} pitch={}", target, yaw, pitch);
    }

    private static void shot(Minecraft mc, String tag) {
        String prefix = SHOP_TEST ? "shoptest-" : SHOT_PREFIX;
        String name = prefix + (++shot) + "-" + tag + ".png";
        McComputerMod.LOGGER.info("[mccomputer] shot {} at pos={} yaw={} pitch={} center={}", tag,
                mc.player.position(), mc.player.getYRot(), mc.player.getXRot(), bigCenter);
        Screenshot.grab(mc.gameDirectory, name, mc.gameRenderer.mainRenderTarget(), 1, msg ->
                McComputerMod.LOGGER.info("[mccomputer] selftest screenshot {} -> {}", name, msg.getString()));
        if (shot == 1 && !GUI_TEST && !SHOP_TEST) {
            ComputerFeed view = ComputerFeed.defaultFeed();
            boolean dumped = view.dumpFrame(mc.gameDirectory.toPath().resolve("screenshots").resolve("selftest-frame.png"));
            McComputerMod.LOGGER.info("[mccomputer] selftest dumped raw frame: {}", dumped);
        }
        McComputerMod.LOGGER.info("[mccomputer] selftest requested screenshot {}", name);
    }

    // ------------------------------------------------------------ 3x3 big monitor

    private static void tickBigTest(Minecraft mc) {
        switch (ticks) {
            case 5 -> buildBigScene(mc);
            case 6 -> probeFuels(mc);
            case 20 -> pullBack(mc, bigCenter, 8.0D);
            case 24 -> pullBack(mc, bigCenter, 8.0D);
            case 25 -> shot(mc, "big-bars");
            case 35 -> closeUp(mc, bigCenter, 6.0D);
            case 39 -> closeUp(mc, bigCenter, 6.0D);
            case 40 -> shot(mc, "big-bars-closeup");
            case 50 -> {
                // stand right in front of the pedestal monitor, eye a little above its centre
                Vec3 lone = Vec3.atCenterOf(loneMonitorPos);
                Vec3 eye = new Vec3(lone.x + facing.getStepX() * 2.4D, lone.y + 0.30D,
                        lone.z + facing.getStepZ() * 2.4D);
                holdPos = new Vec3(eye.x, eye.y - 1.62D, eye.z);
                placeCamera(mc, holdPos);
                aim(mc, lone);
            }
            case 53 -> shot(mc, "single-stand");
            case 60 -> bindBigToNewCase(mc);
            case 100 -> closeUp(mc, bigCenter, 4.5D);
            case 104 -> closeUp(mc, bigCenter, 4.5D);
            case 105 -> shot(mc, "big-live");
            case 115 -> breakBigCell(mc, 2, 2);
            case 120 -> logBig(mc, "after-break");
            case 126 -> closeUp(mc, bigCenter, 4.5D);
            case 129 -> closeUp(mc, bigCenter, 4.5D);
            case 130 -> shot(mc, "big-destroyed");
            case 140 -> {
                McComputerMod.LOGGER.info("[mccomputer] bigtest finished");
                mc.setScreenAndShow(null);
            }
            case 160 -> {
                McComputerMod.LOGGER.info("[mccomputer] bigtest leaving");
                System.exit(0);
            }
            default -> {
            }
        }
    }

    // -------------------------------------------- in-world control screen (opentest)

    private static int openStage;
    private static int openWait;
    private static BlockPos openSlavePos;

    /**
     * Presses K on a 3x3 monitor's slave cell and on its master cell, then checks that the control
     * screen stays open and that the window really went into SDL relative-mouse mode.
     */
    private static void tickOpenTest(Minecraft mc) {
        switch (ticks) {
            case 5 -> {
                buildBigScene(mc);
                return;
            }
            case 20 -> {
                bindBigToNewCase(mc);
                return;
            }
            default -> {
            }
        }
        if (ticks < 60) {
            return;
        }
        if (openStage == 0) {
            if (!masterLive(mc)) {
                if (ticks % 40 == 0) {
                    McComputerMod.LOGGER.info("[mccomputer] opentest waiting for master signal at {}", bigMasterPos);
                }
                return;
            }
            openSlavePos = dev.mcterm.block.BigMonitorBlock.cells(bigMasterPos, facing).get(8);
            McComputerMod.LOGGER.info("[mccomputer] opentest master live, opening slave cell {}", openSlavePos);
            MonitorControlScreen.openAt(mc, openSlavePos);
            openStage = 1;
            openWait = ticks;
            return;
        }
        if (ticks - openWait < 3) {
            return;
        }
        switch (openStage) {
            case 1 -> {
                logOpenState(mc, "opened-from-slave");
                openStage = 2;
                openWait = ticks;
            }
            case 2 -> {
                mc.setScreenAndShow(null);
                McComputerMod.LOGGER.info("[mccomputer] opentest closed screen relative={}", relativeMode(mc));
                openStage = 3;
                openWait = ticks;
            }
            case 3 -> {
                MonitorControlScreen.openAt(mc, bigMasterPos);
                openStage = 4;
                openWait = ticks;
            }
            case 4 -> {
                logOpenState(mc, "opened-from-master");
                openStage = 5;
                openWait = ticks;
            }
            default -> {
                mc.setScreenAndShow(null);
                McComputerMod.LOGGER.info("[mccomputer] opentest finished relative={}", relativeMode(mc));
                System.exit(0);
            }
        }
    }

    private static boolean masterLive(Minecraft mc) {
        return mc.level != null
                && mc.level.getBlockEntity(bigMasterPos) instanceof dev.mcterm.block.MonitorBlockEntity monitor
                && monitor.signal() == dev.mcterm.block.MonitorBlockEntity.SIGNAL_LIVE;
    }

    private static boolean relativeMode(Minecraft mc) {
        return mc.getWindow() != null && org.lwjgl.sdl.SDLMouse.SDL_GetWindowRelativeMouseMode(mc.getWindow().handle());
    }

    private static void logOpenState(Minecraft mc, String tag) {
        var screen = mc.gui.screen();
        String monitor = screen instanceof MonitorControlScreen control ? control.monitorPos().toShortString() : "-";
        boolean locked = screen instanceof RemoteScreen remote && remote.isMouseLocked();
        McComputerMod.LOGGER.info("[mccomputer] opentest {} screen={} monitor={} relative={} locked={}",
                tag, screen == null ? "null" : screen.getClass().getSimpleName(), monitor,
                relativeMode(mc), locked);
    }

    /**
     * Prints the resolved fuel table of the generator, so "does coal still give 900 s and does a
     * plank give something sane" can be checked from the log without clicking a block by hand.
     */
    private static void probeFuels(Minecraft mc) {
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null || mc.level == null) {
            McComputerMod.LOGGER.info("[mccomputer] fuel probe skipped (no server)");
            return;
        }
        ServerLevel level = server.getLevel(mc.level.dimension());
        if (level == null) {
            McComputerMod.LOGGER.info("[mccomputer] fuel probe skipped (no level)");
            return;
        }
        BlockPos pos = bigMasterPos;
        BlockState state = McRegistry.POWER_GENERATOR.defaultBlockState();
        ItemStack[] samples = {
                new ItemStack(net.minecraft.world.item.Items.COAL),
                new ItemStack(net.minecraft.world.item.Items.CHARCOAL),
                new ItemStack(net.minecraft.world.item.Items.COAL_BLOCK),
                new ItemStack(net.minecraft.world.item.Items.OAK_PLANKS),
                new ItemStack(net.minecraft.world.item.Items.OAK_LOG),
                new ItemStack(net.minecraft.world.item.Items.STICK),
                new ItemStack(net.minecraft.world.item.Items.BLAZE_ROD),
                new ItemStack(net.minecraft.world.item.Items.LAVA_BUCKET),
                new ItemStack(net.minecraft.world.item.Items.DRIED_KELP_BLOCK),
                new ItemStack(net.minecraft.world.item.Items.BAMBOO),
                new ItemStack(net.minecraft.world.item.Items.CRAFTING_TABLE),
                new ItemStack(net.minecraft.world.item.Items.ROTTEN_FLESH),
        };
        for (ItemStack sample : samples) {
            int ticks = dev.mcterm.block.PowerGeneratorBlock.fuelTicksOf(level, pos, state, sample);
            McComputerMod.LOGGER.info("[mccomputer] fuel {} -> {} ticks ({} s)", sample.getItem(), ticks, ticks / 20);
        }
    }

    /** Puts a fresh assembled computer next to the screen and links the master, so the live picture is shown. */
    private static void bindBigToNewCase(Minecraft mc) {
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null) {
            return;
        }
        server.execute(() -> {
            ServerLevel level = server.overworld();
            BlockPos casePos = bigMasterPos.relative(facing.getCounterClockWise(), 4);
            level.setBlock(casePos, McRegistry.PC_CASE.defaultBlockState(), 3);
            // power chain: a socket beside the case and a fuelled generator two blocks further out
            BlockPos outletPos = casePos.relative(facing.getCounterClockWise(), 1);
            BlockPos generatorPos = casePos.relative(facing.getCounterClockWise(), 2);
            level.setBlock(outletPos, McRegistry.POWER_OUTLET.defaultBlockState(), 3);
            level.setBlock(generatorPos, McRegistry.POWER_GENERATOR.defaultBlockState(), 3);
            if (level.getBlockEntity(generatorPos)
                    instanceof dev.mcterm.block.PowerGeneratorBlockEntity generator) {
                generator.addFuel(dev.mcterm.block.PowerGeneratorBlockEntity.COAL_TICKS * 4);
            }
            if (level.getBlockEntity(casePos) instanceof PcCaseBlockEntity pc) {
                pc.setPart(PcCaseBlockEntity.SLOT_CPU, new ItemStack(McRegistry.CPU));
                pc.setPart(PcCaseBlockEntity.SLOT_RAM, new ItemStack(McRegistry.RAM));
                pc.setPart(PcCaseBlockEntity.SLOT_GPU, new ItemStack(McRegistry.GPU));
                pc.setPart(PcCaseBlockEntity.SLOT_MOTHERBOARD, new ItemStack(McRegistry.MOTHERBOARD));
                pc.setPart(PcCaseBlockEntity.SLOT_HDD, new ItemStack(McRegistry.HDD));
                if (level.getBlockEntity(bigMasterPos) instanceof dev.mcterm.block.BigMonitorBlockEntity master) {
                    master.bindTo(casePos, pc.computerName());
                }
                McComputerMod.LOGGER.info("[mccomputer] bigtest bound master to {} assembled={} name={} outlet={} gen={}",
                        casePos, pc.assembled(), pc.computerName(), outletPos, generatorPos);
            }
        });
    }

    /** Builds a lone monitor on a pedestal (to judge the stand) and a 3x3 big screen on a wall. */
    private static void buildBigScene(Minecraft mc) {
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null) {
            McComputerMod.LOGGER.warn("[mccomputer] bigtest: no integrated server");
            return;
        }
        // pin the camera from the start, otherwise the player keeps falling into the hillside while the scene builds
        mc.player.setNoGravity(true);
        mc.player.noPhysics = true;
        mc.player.setDeltaMovement(Vec3.ZERO);
        Vec3 eye = mc.player.getEyePosition();
        Vec3 look = mc.player.getLookAngle();
        Direction toWall = Direction.getApproximateNearest(look.x, 0.0, look.z);
        if (toWall.getAxis() == Direction.Axis.Y) {
            toWall = Direction.SOUTH;
        }
        Direction screenFacing = toWall.getOpposite();
        MonitorSelfTest.facing = screenFacing;
        Direction right = screenFacing.getCounterClockWise();
        BlockPos front = BlockPos.containing(eye.x, eye.y, eye.z).relative(toWall, 6);
        // build the setup in open sky, otherwise the hillside in front of the screen swallows the camera
        bigMasterPos = front.above(9);
        // centre of the 3x3 taken straight from the block's own cell list, so the camera cannot drift by a cell
        bigCenter = Vec3.atCenterOf(
                dev.mcterm.block.BigMonitorBlock.cells(bigMasterPos, screenFacing).get(4));

        server.execute(() -> {
            ServerLevel level = server.overworld();
            // clear the pocket so the screens are never buried in terrain
            for (BlockPos cursor : BlockPos.betweenClosed(
                    bigMasterPos.offset(-9, -4, -9), bigMasterPos.offset(9, 5, 9))) {
                net.minecraft.world.level.block.Block block = level.getBlockState(cursor).getBlock();
                if (block == McRegistry.MONITOR || block == McRegistry.BIG_MONITOR
                        || block == McRegistry.PC_CASE) {
                    level.setBlock(cursor, Blocks.AIR.defaultBlockState(), 3);
                }
            }
            for (BlockPos cell : dev.mcterm.block.BigMonitorBlock.cells(bigMasterPos, screenFacing)) {
                // the nine cells themselves must be air, otherwise the item path refuses to place
                level.setBlock(cell, Blocks.AIR.defaultBlockState(), 3);
                for (int d = 1; d <= 2; d++) {
                    level.setBlock(cell.relative(screenFacing, d), Blocks.AIR.defaultBlockState(), 3);
                }
                level.setBlock(cell.relative(screenFacing.getOpposite(), 1), Blocks.STONE.defaultBlockState(), 3);
            }
            stampBig(level, bigMasterPos, screenFacing);

            // a lone monitor standing on a stone pedestal, for the neck + foot model
            BlockPos pedestal = bigMasterPos.relative(right, -5).below(1);
            level.setBlock(pedestal, Blocks.STONE.defaultBlockState(), 3);
            BlockPos lone = pedestal.above();
            loneMonitorPos = lone;
            level.setBlock(lone, McRegistry.MONITOR.defaultBlockState()
                    .setValue(MonitorBlock.FACING, screenFacing).setValue(MonitorBlock.STAND, true), 3);
            level.setBlock(lone.relative(screenFacing, 1), Blocks.AIR.defaultBlockState(), 3);

            // a computer far enough away that auto-bind does not grab it during the colour bar shots
            bigCasePos = bigMasterPos.relative(right, -20);
            level.setBlock(bigCasePos, McRegistry.PC_CASE.defaultBlockState(), 3);
            if (level.getBlockEntity(bigCasePos) instanceof PcCaseBlockEntity pc) {
                pc.setPart(PcCaseBlockEntity.SLOT_CPU, new ItemStack(McRegistry.CPU));
                pc.setPart(PcCaseBlockEntity.SLOT_RAM, new ItemStack(McRegistry.RAM));
                pc.setPart(PcCaseBlockEntity.SLOT_GPU, new ItemStack(McRegistry.GPU));
                pc.setPart(PcCaseBlockEntity.SLOT_MOTHERBOARD, new ItemStack(McRegistry.MOTHERBOARD));
                pc.setPart(PcCaseBlockEntity.SLOT_HDD, new ItemStack(McRegistry.HDD));
                McComputerMod.LOGGER.info("[mccomputer] bigtest case assembled={} name={}", pc.assembled(),
                        pc.computerName());
            }
            McComputerMod.LOGGER.info("[mccomputer] bigtest master={} center={} facing={}",
                    bigMasterPos, bigCenter, screenFacing);
        });
    }

    /** Same nine-block stamp the item performs, without needing a fake player. */
    private static void stampBig(ServerLevel level, BlockPos master, Direction screenFacing) {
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
    }

    /** Breaks one cell the way a player does, so the whole screen must come down and drop one item. */
    private static void breakBigCell(Minecraft mc, int col, int row) {
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null) {
            return;
        }
        server.execute(() -> {
            ServerLevel level = server.overworld();
            BlockPos cell = bigMasterPos.relative(facing.getCounterClockWise(), col).above(row);
            ServerPlayer sp = server.getPlayerList().getPlayers().get(0);
            boolean wasCreative = sp.getAbilities().instabuild;
            int before = countBigItemsNear(level, cell);
            boolean removed;
            if (wasCreative) {
                // the drop is gated on "not in creative", so borrow survival for the break
                sp.getAbilities().instabuild = false;
                sp.onUpdateAbilities();
            }
            try {
                removed = sp.gameMode.destroyBlock(cell);
            } finally {
                if (wasCreative) {
                    sp.getAbilities().instabuild = true;
                    sp.onUpdateAbilities();
                }
            }
            int after = countBigItemsNear(level, cell);
            McComputerMod.LOGGER.info("[mccomputer] bigtest broke cell {} col={} row={} removed={} itemsBefore={} itemsAfter={}",
                    cell, col, row, removed, before, after);
        });
    }

    private static int countBigItemsNear(ServerLevel level, BlockPos pos) {
        return level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        new net.minecraft.world.phys.AABB(pos).inflate(6.0D))
                .stream()
                .filter(item -> item.getItem().is(McRegistry.BIG_MONITOR_ITEM))
                .mapToInt(item -> item.getItem().getCount())
                .sum();
    }

    /** Prints the state of all nine cells so a failed group can be read straight from the log. */
    private static void logBig(Minecraft mc, String tag) {
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null) {
            return;
        }
        server.execute(() -> {
            ServerLevel level = server.overworld();
            java.util.List<BlockPos> cells = dev.mcterm.block.BigMonitorBlock.cells(bigMasterPos, facing);
            int present = 0;
            for (BlockPos cell : cells) {
                BlockState state = level.getBlockState(cell);
                String info = "-";
                if (level.getBlockEntity(cell) instanceof dev.mcterm.block.BigMonitorBlockEntity be) {
                    info = "col=" + be.groupCol() + " row=" + be.groupRow()
                            + " master=" + be.isMaster() + " signal=" + be.signal();
                    present++;
                }
                McComputerMod.LOGGER.info("[mccomputer] bigtest {} {} block={} be[{}]",
                        tag, cell.toShortString(), state.getBlock(), info);
            }
            McComputerMod.LOGGER.info("[mccomputer] bigtest {} cellsPresent={}/9", tag, present);
        });
    }

    // ------------------------------------------------- monitor binding / peripherals

    private static BlockPos linkMonitorPos;
    private static BlockPos linkCasePos;
    private static Vec3 keyboardCenter;
    private static Vec3 mouseCenter;
    private static BlockPos linkOutletPos = BlockPos.ZERO;
    private static BlockPos linkCablePos = BlockPos.ZERO;
    private static final BlockPos[] linkLShape = new BlockPos[3];
    private static BlockPos linkGeneratorPos = BlockPos.ZERO;

    private static void tickLinkTest(Minecraft mc) {
        switch (ticks) {
            case 5 -> buildLinkScene(mc);
            case 20 -> logSignals(mc, "unbound");
            case 30 -> aim(mc, Vec3.atCenterOf(linkMonitorPos));
            case 33 -> shot(mc, "link-nosignal");
            case 40 -> bindMonitor(mc);
            case 45 -> nudge(mc); // the VM screen sleeps when idle: wake it so the live shot has a picture
            case 75 -> nudge(mc);
            case 50 -> logSignals(mc, "bound");
            case 105 -> nudge(mc);
            case 135 -> aim(mc, Vec3.atCenterOf(linkMonitorPos));
            case 138 -> shot(mc, "link-live");
            case 145 -> {
                holdPos = keyboardCenter.add(0.0D, 2.0D, 1.4D);
                mc.player.setPos(holdPos.x, holdPos.y, holdPos.z);
                aim(mc, keyboardCenter);
            }
            case 149 -> shot(mc, "peripherals");
            case 155 -> cutPower(mc);
            case 185 -> logSignals(mc, "power-cut");
            case 186 -> {
                // back to where we started: that framing is the one the first shots used
                holdPos = linkSpawn;
                mc.player.setPos(linkSpawn.x, linkSpawn.y, linkSpawn.z);
                aim(mc, Vec3.atCenterOf(linkMonitorPos));
            }
            case 191 -> shot(mc, "link-nopower");
            case 194 -> {
                // close-up on the socket so its model can be judged
                holdPos = Vec3.atCenterOf(linkOutletPos).relative(facing.getOpposite(), 2.2D);
                mc.player.setPos(holdPos.x, holdPos.y, holdPos.z);
                aim(mc, Vec3.atCenterOf(linkOutletPos));
            }
            case 200 -> shot(mc, "outlet-closeup");
            case 203 -> {
                holdPos = Vec3.atCenterOf(linkCablePos).relative(facing.getOpposite(), 2.0D);
                mc.player.setPos(holdPos.x, holdPos.y, holdPos.z);
                aim(mc, Vec3.atCenterOf(linkCablePos));
            }
            case 209 -> shot(mc, "cable-closeup");
            case 212 -> logGroups(mc);
            case 214 -> {
                holdPos = Vec3.atCenterOf(linkLShape[1]).relative(facing.getOpposite(), 3.0D);
                mc.player.setPos(holdPos.x, holdPos.y, holdPos.z);
                aim(mc, Vec3.atCenterOf(linkLShape[1]));
            }
            case 221 -> shot(mc, "lshape");
            case 232 -> {
                // Jade: stand in front of the monitor with no screen open so the HUD tooltip renders.
                holdPos = Vec3.atCenterOf(linkLShape[1]).relative(facing.getOpposite(), 2.4D);
                mc.player.setPos(holdPos.x, holdPos.y, holdPos.z);
                aim(mc, Vec3.atCenterOf(linkLShape[1]));
            }
            case 238 -> shot(mc, "jade-monitor");
            case 244 -> {
                Vec3 caseAim = Vec3.atCenterOf(linkCasePos);
                Vec3 caseEye = caseAim.relative(facing.getOpposite(), 2.0D).add(0.0D, 0.55D, 0.0D);
                holdPos = caseEye;
                mc.player.setPos(caseEye.x, caseEye.y - 1.62D, caseEye.z);
                aim(mc, caseAim);
            }
            case 250 -> shot(mc, "jade-case");
            case 256 -> mc.setScreenAndShow(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
            case 262 -> shot(mc, "jei-inventory");
            case 268 -> {
                McComputerMod.LOGGER.info("[mccomputer] linktest finished");
                mc.setScreenAndShow(null);
            }
            default -> {
            }
        }
    }

    /** Logs the rectangle each monitor of a shape decides it is part of; they must agree. */
    private static void logGroups(Minecraft mc) {
        if (mc.level == null) {
            return;
        }
        Direction right = facing.getCounterClockWise();
        McComputerMod.LOGGER.info("[mccomputer] grouptest facing={} right={}", facing, right);

        BlockPos rowStart = linkMonitorPos.relative(right, 6);
        for (int i = 0; i < 3; i++) {
            logGroup(mc, "ROW", rowStart.relative(right, i));
        }
        for (BlockPos spot : linkLShape) {
            logGroup(mc, "L", spot);
        }
    }

    private static void logGroup(Minecraft mc, String label, BlockPos spot) {
        BlockState state = mc.level.getBlockState(spot);
        if (!(state.getBlock() instanceof dev.mcterm.block.MonitorBlock)) {
            McComputerMod.LOGGER.info("[mccomputer] grouptest {} {} -> not a monitor ({})",
                    label, spot.toShortString(), state.getBlock());
            return;
        }
        var group = dev.mcterm.client.MonitorRenderer.findGroup(mc.level, spot, state.getValue(dev.mcterm.block.MonitorBlock.FACING));
        McComputerMod.LOGGER.info("[mccomputer] grouptest {} {} -> cols={} rows={} col={} row={}",
                label, spot.toShortString(), group.cols(), group.rows(), group.col(), group.row());
    }

    /** Mimics {@link dev.mcterm.block.CableBlock#getStateForPlacement} for blocks placed by code. */
    private static BlockState cableState(LevelReader level, BlockPos pos) {
        BlockState state = McRegistry.CABLE.defaultBlockState();
        for (Direction direction : Direction.values()) {
            if (dev.mcterm.block.CableBlock.connectsTo(level.getBlockState(pos.relative(direction)))) {
                state = state.setValue(dev.mcterm.block.CableBlock.propertyFor(direction), true);
            }
        }
        return state;
    }

    private static void buildLinkScene(Minecraft mc) {
        var server = mc.getSingleplayerServer();
        if (server == null) {
            return;
        }
        Vec3 eye = mc.player.getEyePosition();
        Vec3 look = mc.player.getLookAngle();
        Direction toWall = Direction.getApproximateNearest(look.x, 0.0, look.z);
        if (toWall.getAxis() == Direction.Axis.Y) {
            toWall = Direction.SOUTH;
        }
        Direction screenFacing = toWall.getOpposite();
        MonitorSelfTest.facing = screenFacing;
        linkSpawn = mc.player.position();
        Direction right = screenFacing.getCounterClockWise();
        BlockPos base = BlockPos.containing(eye.x, eye.y, eye.z).relative(toWall, 5);
        linkMonitorPos = base;
        linkCasePos = base.relative(right, 3);
        BlockPos desk = BlockPos.containing(eye.x, eye.y, eye.z).relative(toWall, 3).below(1);

        server.execute(() -> {
            var level = server.overworld();
            // the copied save accumulates monitors from earlier runs: wipe ours in a small box first
            for (BlockPos cursor : BlockPos.betweenClosed(base.offset(-7, -3, -7), base.offset(7, 3, 7))) {
                var block = level.getBlockState(cursor).getBlock();
                if (block == McRegistry.MONITOR || block == McRegistry.PC_CASE
                        || block == McRegistry.KEYBOARD || block == McRegistry.MOUSE) {
                    level.setBlock(cursor, Blocks.AIR.defaultBlockState(), 3);
                }
            }
            // the monitor sits on the wall, unbound: it must show the colour bars
            for (int d = 1; d <= 2; d++) {
                level.setBlock(linkMonitorPos.relative(screenFacing, d), Blocks.AIR.defaultBlockState(), 3);
            }
            level.setBlock(linkMonitorPos,
                    McRegistry.MONITOR.defaultBlockState().setValue(MonitorBlock.FACING, screenFacing), 3);
            level.setBlock(linkMonitorPos.relative(screenFacing.getOpposite(), 1),
                    Blocks.STONE.defaultBlockState(), 3);
            // auto-bind would grab the case below; the "unbound" shot has to look at a fresh monitor
            if (level.getBlockEntity(linkMonitorPos) instanceof dev.mcterm.block.MonitorBlockEntity monitor) {
                monitor.unbind();
                McComputerMod.LOGGER.info("[mccomputer] linktest monitor unbound signal={}", monitor.signal());
            }

            // an assembled PC a few blocks to the side
            level.setBlock(linkCasePos, McRegistry.PC_CASE.defaultBlockState(), 3);
            if (level.getBlockEntity(linkCasePos) instanceof dev.mcterm.block.PcCaseBlockEntity pc) {
                pc.setPart(dev.mcterm.block.PcCaseBlockEntity.SLOT_CPU, new ItemStack(McRegistry.CPU));
                pc.setPart(dev.mcterm.block.PcCaseBlockEntity.SLOT_RAM, new ItemStack(McRegistry.RAM));
                pc.setPart(dev.mcterm.block.PcCaseBlockEntity.SLOT_GPU, new ItemStack(McRegistry.GPU));
                pc.setPart(dev.mcterm.block.PcCaseBlockEntity.SLOT_MOTHERBOARD,
                        new ItemStack(McRegistry.MOTHERBOARD));
                pc.setPart(dev.mcterm.block.PcCaseBlockEntity.SLOT_HDD, new ItemStack(McRegistry.HDD));
                McComputerMod.LOGGER.info("[mccomputer] linktest case assembled={} name={}", pc.assembled(),
                        pc.computerName());
            }

            // desk peripherals: a two wide stone shelf with a keyboard and a mouse on top
            level.setBlock(desk, Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(desk.relative(right, 1), Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(desk.relative(right, 2), Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(desk.above(), McRegistry.KEYBOARD.defaultBlockState(), 3);
            level.setBlock(desk.relative(right, 2).above(), McRegistry.MOUSE.defaultBlockState(), 3);
            keyboardCenter = Vec3.atCenterOf(desk.above());
            mouseCenter = Vec3.atCenterOf(desk.relative(right, 2).above());

            // power chain: a socket next to the case, a fuelled generator a few blocks away
            linkOutletPos = linkCasePos.relative(right, 1);
            linkGeneratorPos = linkCasePos.relative(right, 3);
            level.setBlock(linkOutletPos, McRegistry.POWER_OUTLET.defaultBlockState(), 3);
            level.setBlock(linkGeneratorPos, McRegistry.POWER_GENERATOR.defaultBlockState(), 3);

            // an L shape: two side by side plus one under the right one (used to break grouping)
            BlockPos lLeft = linkMonitorPos.relative(right, -4);
            linkLShape[0] = lLeft;
            linkLShape[1] = lLeft.relative(right, 1);
            linkLShape[2] = lLeft.relative(right, 1).below(1);
            for (BlockPos spot : linkLShape) {
                level.setBlock(spot, McRegistry.MONITOR.defaultBlockState()
                        .setValue(dev.mcterm.block.MonitorBlock.FACING, facing), 3);
            }

            // a three wide row, to check that wide walls still group into one screen
            BlockPos rowStart = linkMonitorPos.relative(right, 6);
            for (int i = 0; i < 3; i++) {
                level.setBlock(rowStart.relative(right, i), McRegistry.MONITOR.defaultBlockState()
                        .setValue(dev.mcterm.block.MonitorBlock.FACING, facing), 3);
            }

            // decorative cable: a short run right next to the socket, so the arms can be judged
            linkCablePos = linkCasePos.relative(right, 2);
            level.setBlock(linkCablePos, cableState(level, linkCablePos), 3);
            level.setBlock(linkCablePos.above(), cableState(level, linkCablePos.above()), 3);
            if (level.getBlockEntity(linkGeneratorPos)
                    instanceof dev.mcterm.block.PowerGeneratorBlockEntity generator) {
                generator.addFuel(dev.mcterm.block.PowerGeneratorBlockEntity.COAL_TICKS);
            }
            McComputerMod.LOGGER.info("[mccomputer] linktest scene monitor={} case={} keyboard={} mouse={}"
                            + " outlet={} generator={}",
                    linkMonitorPos, linkCasePos, desk.above(), desk.relative(right, 2).above(),
                    linkOutletPos, linkGeneratorPos);
        });
    }

    /** Companion switch for the "no power" half of the link test. */
    private static void cutPower(Minecraft mc) {
        var server = mc.getSingleplayerServer();
        if (server == null) {
            return;
        }
        server.execute(() -> {
            var level = server.overworld();
            level.setBlock(linkGeneratorPos, Blocks.AIR.defaultBlockState(), 3);
            McComputerMod.LOGGER.info("[mccomputer] linktest generator removed at {}", linkGeneratorPos);
        });
    }

    private static void bindMonitor(Minecraft mc) {
        var server = mc.getSingleplayerServer();
        if (server == null) {
            return;
        }
        server.execute(() -> {
            if (server.overworld().getBlockEntity(linkMonitorPos)
                    instanceof dev.mcterm.block.MonitorBlockEntity monitor) {
                monitor.bindTo(linkCasePos, "pc-" + linkCasePos.toShortString());
                McComputerMod.LOGGER.info("[mccomputer] linktest bound signal={}", monitor.signal());
            }
        });
    }

    private static void logSignals(Minecraft mc, String tag) {
        var server = mc.getSingleplayerServer();
        if (server == null) {
            return;
        }
        server.execute(() -> {
            var level = server.overworld();
            int signal = level.getBlockEntity(linkMonitorPos)
                    instanceof dev.mcterm.block.MonitorBlockEntity monitor ? monitor.signal() : -1;
            boolean assembled = level.getBlockEntity(linkCasePos)
                    instanceof dev.mcterm.block.PcCaseBlockEntity pc && pc.assembled();
            McComputerMod.LOGGER.info("[mccomputer] linktest {} signal={} assembled={}", tag, signal, assembled);
        });
    }
}
