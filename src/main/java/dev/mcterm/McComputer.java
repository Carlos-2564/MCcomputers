package dev.mcterm;

import dev.mcterm.registry.McRegistry;
import dev.mcterm.shop.ShopLoot;
import dev.mcterm.shop.ShopNetwork;
import dev.mcterm.world.OreGeneration;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class McComputer implements ModInitializer {
    public static final String MOD_ID = "mccomputer";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        McRegistry.register();
        OreGeneration.register();
        ShopNetwork.register();
        ShopLoot.register();
        LOGGER.info("[mccomputer] common init ok");
    }
}
