package dev.mcterm.registry;

import dev.mcterm.McComputer;
import dev.mcterm.block.BigMonitorBlock;
import dev.mcterm.block.BigMonitorBlockEntity;
import dev.mcterm.block.CableBlock;
import dev.mcterm.block.KeyboardBlock;
import dev.mcterm.block.MonitorBlock;
import dev.mcterm.block.MonitorBlockEntity;
import dev.mcterm.block.MouseBlock;
import dev.mcterm.block.PowerGeneratorBlock;
import dev.mcterm.block.PowerGeneratorBlockEntity;
import dev.mcterm.block.PowerOutletBlock;
import dev.mcterm.block.PcCaseBlock;
import dev.mcterm.block.PcCaseBlockEntity;
import dev.mcterm.entity.DeliveryDrone;
import dev.mcterm.menu.PcCaseMenu;
import dev.mcterm.item.TabletItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * Registers every block, item and block entity of the mod.
 *
 * <p>Materials follow a "recommended" progression: tin and bauxite ore are mined in the world and
 * turned into solder, cases and heatsinks; silicon comes from sand plus quartz. The five base parts
 * are craftable from those materials, while the {@code advanced_*} parts have no recipe on purpose -
 * they can only be ordered from the shop.
 */
public final class McRegistry {
    private McRegistry() {
    }

    private static ResourceKey<Block> blockKey(String name) {
        return ResourceKey.create(Registries.BLOCK, McComputer.id(name));
    }

    private static ResourceKey<Item> itemKey(String name) {
        return ResourceKey.create(Registries.ITEM, McComputer.id(name));
    }

    public static final Block PC_CASE = new PcCaseBlock(
            BlockBehaviour.Properties.of().setId(blockKey("pc_case")).strength(2.0F).noOcclusion());
    public static final Block MONITOR = new MonitorBlock(
            BlockBehaviour.Properties.of().setId(blockKey("monitor")).strength(2.0F).noOcclusion());
    /** 3x3 screen: one item, nine blocks. */
    public static final Block BIG_MONITOR = new BigMonitorBlock(
            BlockBehaviour.Properties.of().setId(blockKey("big_monitor")).strength(2.0F).noOcclusion());

    // desk peripherals: pure dressing, but they make a setup look like a real computer
    public static final Block KEYBOARD = new KeyboardBlock(
            BlockBehaviour.Properties.of().setId(blockKey("keyboard")).strength(1.0F).noOcclusion());
    public static final Block MOUSE = new MouseBlock(
            BlockBehaviour.Properties.of().setId(blockKey("mouse")).strength(1.0F).noOcclusion());

    // power chain: generator -> socket -> computer case
    public static final Block POWER_GENERATOR = new PowerGeneratorBlock(
            BlockBehaviour.Properties.of().setId(blockKey("generator")).strength(2.5F));
    public static final Block POWER_OUTLET = new PowerOutletBlock(
            BlockBehaviour.Properties.of().setId(blockKey("outlet")).strength(1.0F).noOcclusion());

    public static final Block TIN_ORE = registerOre("tin_ore");
    public static final Block DEEPSLATE_TIN_ORE = registerOre("deepslate_tin_ore");
    public static final Block BAUXITE_ORE = registerOre("bauxite_ore");
    public static final Block DEEPSLATE_BAUXITE_ORE = registerOre("deepslate_bauxite_ore");

    public static final BlockEntityType<PcCaseBlockEntity> PC_CASE_BE = new BlockEntityType<>(
            PcCaseBlockEntity::new, Set.of(PC_CASE));
    public static final BlockEntityType<MonitorBlockEntity> MONITOR_BE = new BlockEntityType<>(
            MonitorBlockEntity::new, Set.of(MONITOR));
    public static final BlockEntityType<BigMonitorBlockEntity> BIG_MONITOR_BE = new BlockEntityType<>(
            BigMonitorBlockEntity::new, Set.of(BIG_MONITOR));
    public static final BlockEntityType<PowerGeneratorBlockEntity> POWER_GENERATOR_BE = new BlockEntityType<>(
            PowerGeneratorBlockEntity::new, Set.of(POWER_GENERATOR));

    public static final MenuType<PcCaseMenu> PC_CASE_MENU =
            new MenuType<>(PcCaseMenu::new, FeatureFlags.VANILLA_SET);

    public static final EntityType<DeliveryDrone> DELIVERY_DRONE = EntityType.Builder
            .of(DeliveryDrone::new, MobCategory.MISC)
            .sized(0.9F, 0.5F)
            .clientTrackingRange(8)
            .updateInterval(2)
            .build(ResourceKey.create(Registries.ENTITY_TYPE, McComputer.id("delivery_drone")));

    // base parts: craftable from the materials below
    public static final Item CPU = plainItem("cpu");
    public static final Item RAM = plainItem("ram");
    public static final Item GPU = plainItem("gpu");
    public static final Item MOTHERBOARD = plainItem("motherboard");
    public static final Item HDD = plainItem("hdd");

    // advanced parts: intentionally recipe-free, shop only
    public static final Item ADVANCED_CPU = bonusItem("advanced_cpu");
    public static final Item ADVANCED_RAM = bonusItem("advanced_ram");
    public static final Item ADVANCED_GPU = bonusItem("advanced_gpu");
    public static final Item ADVANCED_MOTHERBOARD = bonusItem("advanced_motherboard");
    public static final Item ADVANCED_HDD = bonusItem("advanced_hdd");

    // materials
    public static final Item RAW_TIN = plainItem("raw_tin");
    public static final Item RAW_ALUMINUM = plainItem("raw_aluminum");
    public static final Item TIN_INGOT = plainItem("tin_ingot");
    public static final Item ALUMINUM_INGOT = plainItem("aluminum_ingot");
    public static final Item SILICA_SAND = plainItem("silica_sand");
    public static final Item SILICON_WAFER = plainItem("silicon_wafer");
    public static final Item COPPER_WIRE = plainItem("copper_wire");
    public static final Item PLASTIC_SHEET = plainItem("plastic_sheet");
    public static final Item PCB = plainItem("pcb");
    public static final Item CHIP = plainItem("chip");
    public static final Item HEATSINK = plainItem("heatsink");
    public static final Item MAGNET = plainItem("magnet");

    // shop currency and the tablet that opens the shop
    public static final Item DOLLAR = plainItem("dollar");
    public static final Item TABLET = new TabletItem(new Item.Properties().setId(itemKey("tablet")).stacksTo(1));

    public static final Item KEYBOARD_ITEM = new BlockItem(KEYBOARD, new Item.Properties().setId(itemKey("keyboard")));
    public static final Item MOUSE_ITEM = new BlockItem(MOUSE, new Item.Properties().setId(itemKey("mouse")));
    public static final Item POWER_GENERATOR_ITEM = new BlockItem(POWER_GENERATOR, new Item.Properties().setId(itemKey("generator")));
    public static final Item POWER_OUTLET_ITEM = new BlockItem(POWER_OUTLET, new Item.Properties().setId(itemKey("outlet")));
    public static final Block CABLE = new CableBlock(BlockBehaviour.Properties.of().setId(blockKey("cable")).strength(0.4F).noOcclusion());
    public static final Item CABLE_ITEM = new BlockItem(CABLE, new Item.Properties().setId(itemKey("cable")));
    public static final Item PC_CASE_ITEM = new BlockItem(PC_CASE, new Item.Properties().setId(itemKey("pc_case")));
    public static final Item MONITOR_ITEM = new BlockItem(MONITOR, new Item.Properties().setId(itemKey("monitor")));
    public static final Item BIG_MONITOR_ITEM =
            new BlockItem(BIG_MONITOR, new Item.Properties().setId(itemKey("big_monitor")));
    public static final Item TIN_ORE_ITEM = new BlockItem(TIN_ORE, new Item.Properties().setId(itemKey("tin_ore")));
    public static final Item DEEPSLATE_TIN_ORE_ITEM =
            new BlockItem(DEEPSLATE_TIN_ORE, new Item.Properties().setId(itemKey("deepslate_tin_ore")));
    public static final Item BAUXITE_ORE_ITEM =
            new BlockItem(BAUXITE_ORE, new Item.Properties().setId(itemKey("bauxite_ore")));
    public static final Item DEEPSLATE_BAUXITE_ORE_ITEM =
            new BlockItem(DEEPSLATE_BAUXITE_ORE, new Item.Properties().setId(itemKey("deepslate_bauxite_ore")));

    public static CreativeModeTab TAB;

    private static final List<Block> ORES = List.of(TIN_ORE, DEEPSLATE_TIN_ORE, BAUXITE_ORE, DEEPSLATE_BAUXITE_ORE);
    private static final List<Item> ORE_ITEMS = List.of(
            TIN_ORE_ITEM, DEEPSLATE_TIN_ORE_ITEM, BAUXITE_ORE_ITEM, DEEPSLATE_BAUXITE_ORE_ITEM);
    private static final List<Item> MATERIALS = List.of(
            RAW_TIN, RAW_ALUMINUM, TIN_INGOT, ALUMINUM_INGOT, SILICA_SAND, SILICON_WAFER,
            COPPER_WIRE, PLASTIC_SHEET, PCB, CHIP, HEATSINK, MAGNET);
    private static final List<Item> BASE_PARTS = List.of(CPU, RAM, GPU, MOTHERBOARD, HDD);
    private static final List<Item> ADVANCED_PARTS =
            List.of(ADVANCED_CPU, ADVANCED_RAM, ADVANCED_GPU, ADVANCED_MOTHERBOARD, ADVANCED_HDD);

    private static Item plainItem(String name) {
        return new Item(new Item.Properties().setId(itemKey(name)));
    }

    /** Shop-only part: same item, plus one grey line that explains its bonus. */
    private static Item bonusItem(String name) {
        return new dev.mcterm.item.PartItem(new Item.Properties().setId(itemKey(name)),
                "tooltip.mccomputer." + name);
    }

    private static Block registerOre(String name) {
        return new Block(BlockBehaviour.Properties.of()
                .setId(blockKey(name))
                .strength(3.0F, 3.0F)
                .requiresCorrectToolForDrops());
    }

    public static void register() {
        Registry.register(BuiltInRegistries.BLOCK, McComputer.id("pc_case"), PC_CASE);
        Registry.register(BuiltInRegistries.BLOCK, McComputer.id("keyboard"), KEYBOARD);
        Registry.register(BuiltInRegistries.BLOCK, McComputer.id("mouse"), MOUSE);
        Registry.register(BuiltInRegistries.BLOCK, McComputer.id("generator"), POWER_GENERATOR);
        Registry.register(BuiltInRegistries.BLOCK, McComputer.id("outlet"), POWER_OUTLET);
        Registry.register(BuiltInRegistries.BLOCK, McComputer.id("cable"), CABLE);
        Registry.register(BuiltInRegistries.BLOCK, McComputer.id("monitor"), MONITOR);
        Registry.register(BuiltInRegistries.BLOCK, McComputer.id("big_monitor"), BIG_MONITOR);
        Registry.register(BuiltInRegistries.BLOCK, McComputer.id("tin_ore"), TIN_ORE);
        Registry.register(BuiltInRegistries.BLOCK, McComputer.id("deepslate_tin_ore"), DEEPSLATE_TIN_ORE);
        Registry.register(BuiltInRegistries.BLOCK, McComputer.id("bauxite_ore"), BAUXITE_ORE);
        Registry.register(BuiltInRegistries.BLOCK, McComputer.id("deepslate_bauxite_ore"), DEEPSLATE_BAUXITE_ORE);

        Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, McComputer.id("pc_case"), PC_CASE_BE);
        Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, McComputer.id("monitor"), MONITOR_BE);
        Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, McComputer.id("big_monitor"), BIG_MONITOR_BE);
        Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, McComputer.id("generator"), POWER_GENERATOR_BE);

        Registry.register(BuiltInRegistries.MENU, McComputer.id("pc_case"), PC_CASE_MENU);
        Registry.register(BuiltInRegistries.ENTITY_TYPE, McComputer.id("delivery_drone"), DELIVERY_DRONE);

        registerItem("cpu", CPU);
        registerItem("ram", RAM);
        registerItem("gpu", GPU);
        registerItem("motherboard", MOTHERBOARD);
        registerItem("hdd", HDD);
        registerItem("advanced_cpu", ADVANCED_CPU);
        registerItem("advanced_ram", ADVANCED_RAM);
        registerItem("advanced_gpu", ADVANCED_GPU);
        registerItem("advanced_motherboard", ADVANCED_MOTHERBOARD);
        registerItem("advanced_hdd", ADVANCED_HDD);
        registerItem("raw_tin", RAW_TIN);
        registerItem("raw_aluminum", RAW_ALUMINUM);
        registerItem("tin_ingot", TIN_INGOT);
        registerItem("aluminum_ingot", ALUMINUM_INGOT);
        registerItem("silica_sand", SILICA_SAND);
        registerItem("silicon_wafer", SILICON_WAFER);
        registerItem("copper_wire", COPPER_WIRE);
        registerItem("plastic_sheet", PLASTIC_SHEET);
        registerItem("pcb", PCB);
        registerItem("chip", CHIP);
        registerItem("heatsink", HEATSINK);
        registerItem("magnet", MAGNET);
        registerItem("pc_case", PC_CASE_ITEM);
        registerItem("keyboard", KEYBOARD_ITEM);
        registerItem("mouse", MOUSE_ITEM);
        registerItem("generator", POWER_GENERATOR_ITEM);
        registerItem("outlet", POWER_OUTLET_ITEM);
        registerItem("cable", CABLE_ITEM);
        registerItem("dollar", DOLLAR);
        registerItem("tablet", TABLET);
        registerItem("monitor", MONITOR_ITEM);
        registerItem("big_monitor", BIG_MONITOR_ITEM);
        registerItem("tin_ore", TIN_ORE_ITEM);
        registerItem("deepslate_tin_ore", DEEPSLATE_TIN_ORE_ITEM);
        registerItem("bauxite_ore", BAUXITE_ORE_ITEM);
        registerItem("deepslate_bauxite_ore", DEEPSLATE_BAUXITE_ORE_ITEM);

        Identifier tabId = McComputer.id("parts");
        TAB = FabricCreativeModeTab.builder()
                .title(Component.translatable("itemGroup.mccomputer.parts"))
                .icon(() -> new ItemStack(CPU))
                .displayItems((params, output) -> {
                    BASE_PARTS.forEach(output::accept);
                    ADVANCED_PARTS.forEach(output::accept);
                    MATERIALS.forEach(output::accept);
                    ORE_ITEMS.forEach(output::accept);
                    output.accept(PC_CASE_ITEM);
                    output.accept(KEYBOARD_ITEM);
                    output.accept(MOUSE_ITEM);
                    output.accept(POWER_GENERATOR_ITEM);
                    output.accept(POWER_OUTLET_ITEM);
        output.accept(CABLE_ITEM);
                    output.accept(MONITOR_ITEM);
                    output.accept(BIG_MONITOR_ITEM);
                    output.accept(TABLET);
                    output.accept(DOLLAR);
                })
                .build();
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, tabId, TAB);
    }

    private static void registerItem(String name, Item item) {
        Registry.register(BuiltInRegistries.ITEM, McComputer.id(name), item);
    }

    /** All parts (base and advanced) in slot order, used by the shop and by tooltips. */
    public static List<Item> allParts() {
        List<Item> list = new ArrayList<>(BASE_PARTS);
        list.addAll(ADVANCED_PARTS);
        return list;
    }
}
