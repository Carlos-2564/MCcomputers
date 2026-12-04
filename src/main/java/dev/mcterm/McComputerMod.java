package dev.mcterm;

import com.mojang.blaze3d.platform.InputConstants;
import dev.mcterm.client.ComputerFeed;
import dev.mcterm.client.ComputerScreen;
import dev.mcterm.client.DeliveryDroneRenderer;
import dev.mcterm.client.MonitorControlScreen;
import dev.mcterm.client.BigMonitorRenderer;
import dev.mcterm.client.MonitorRenderer;
import dev.mcterm.client.MonitorSelfTest;
import dev.mcterm.client.PcCaseScreen;
import dev.mcterm.client.TabletScreen;
import dev.mcterm.item.TabletItem;
import dev.mcterm.registry.McRegistry;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.InteractionResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class McComputerMod implements ClientModInitializer {
    public static final String MOD_ID = "mccomputer";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static KeyMapping openComputerKey;

    public static boolean regrabAfterClose;
    private static boolean autoDone;
    private static int titleTicks;
    private static int autoTries;
    private static String lastScreenName = "";

    @Override
    public void onInitializeClient() {
        openComputerKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.mccomputer.open",
                InputConstants.Type.KEYBOARD,
                InputConstants.KEY_K,
                KeyMapping.Category.MISC));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Every remote desktop is pumped from the tick loop, not from the render path: a block
            // entity renderer runs per monitor per frame and must stay cheap.
            ComputerFeed.tickAll();

            Screen screen = client.gui.screen();
            String name = screen == null ? "null" : screen.getClass().getSimpleName();
            if (!name.equals(lastScreenName)) {
                LOGGER.info("[mccomputer] screen {} -> {}", lastScreenName, name);
                lastScreenName = name;
            }

            if (regrabAfterClose && client.gui.screen() == null) {
                regrabAfterClose = false;
                client.setScreenAndShow(new ComputerScreen());
            }

            while (openComputerKey.consumeClick()) {
                // Only a monitor that is driving a live computer counts: pressing K while staring
                // at a dead panel explains why it is dead instead of handing out a desktop.
                MonitorControlScreen.openTargeted(client);
            }

            if (autoDone || !Boolean.getBoolean("mccomputer.autoscreen")) {
                return;
            }
            // Only open once the title screen has been up for a while: opening earlier gets
            // replaced by the title screen that Minecraft installs when the resource reload ends.
            if (screen instanceof TitleScreen) {
                titleTicks++;
                if (titleTicks > 60 && autoTries < 5) {
                    autoTries++;
                    LOGGER.info("[mccomputer] autoscreen: opening computer screen (try {})", autoTries);
                    client.setScreenAndShow(new ComputerScreen());
                    titleTicks = 0;
                }
            } else if (screen instanceof ComputerScreen) {
                autoDone = true;
                LOGGER.info("[mccomputer] autoscreen: computer screen is up");
            } else {
                titleTicks = 0;
            }
        });

        BlockEntityRenderers.register(McRegistry.MONITOR_BE, MonitorRenderer::new);
        BlockEntityRenderers.register(McRegistry.BIG_MONITOR_BE, BigMonitorRenderer::new);
        EntityRenderers.register(McRegistry.DELIVERY_DRONE, DeliveryDroneRenderer::new);

        MenuScreens.register(McRegistry.PC_CASE_MENU, PcCaseScreen::new);

        // Right clicking the tablet opens the shop. The screen only exists on the client, so this
        // handler lives in the client initializer and never runs on a dedicated server.
        UseItemCallback.EVENT.register((player, level, hand) -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player != player || !(player.getItemInHand(hand).getItem() instanceof TabletItem)) {
                return InteractionResult.PASS;
            }
            if (minecraft.gui.screen() == null) {
                minecraft.setScreenAndShow(new TabletScreen());
            }
            return InteractionResult.SUCCESS;
        });

        MonitorSelfTest.register();
        dev.mcterm.client.TradeSelfTest.register();
        dev.mcterm.client.AdvancementSelfTest.register();

        LOGGER.info("[mccomputer] client init ok");
    }
}
