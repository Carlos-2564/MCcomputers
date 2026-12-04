package dev.mcterm.compat;

import dev.mcterm.McComputer;
import dev.mcterm.block.MonitorBlock;
import dev.mcterm.block.MonitorBlockEntity;
import dev.mcterm.block.PcCaseBlock;
import dev.mcterm.block.PcCaseBlockEntity;
import dev.mcterm.block.PowerGeneratorBlock;
import dev.mcterm.block.PowerGeneratorBlockEntity;
import dev.mcterm.block.PowerOutletBlock;
import dev.mcterm.power.PowerGrid;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/**
 * Jade integration.
 *
 * <p>Jade has no way to guess what a modded block entity means (its built-in providers are keyed on
 * vanilla block types only), so every fact we want on the tooltip has to be handed over here. All
 * of it is already synced to the client for rendering - the providers only read, they never touch
 * the server.
 */
public final class JadeCompat implements IWailaPlugin {
    private static final Identifier UID_MONITOR = McComputer.id("monitor");
    private static final Identifier UID_CASE = McComputer.id("pc_case");
    private static final Identifier UID_GENERATOR = McComputer.id("generator");
    private static final Identifier UID_OUTLET = McComputer.id("outlet");

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(new MonitorProvider(), MonitorBlock.class);
        registration.registerBlockComponent(new CaseProvider(), PcCaseBlock.class);
        registration.registerBlockComponent(new GeneratorProvider(), PowerGeneratorBlock.class);
        registration.registerBlockComponent(new OutletProvider(), PowerOutletBlock.class);
    }

    private static Component signalText(MonitorBlockEntity monitor) {
        return switch (monitor.signal()) {
            case MonitorBlockEntity.SIGNAL_LIVE -> Component.translatable("jade.mccomputer.signal_live");
            case MonitorBlockEntity.SIGNAL_OFFLINE -> Component.translatable("jade.mccomputer.signal_offline");
            case MonitorBlockEntity.SIGNAL_UNPOWERED -> Component.translatable("jade.mccomputer.signal_unpowered");
            default -> Component.translatable("jade.mccomputer.signal_none");
        };
    }

    private static final class MonitorProvider implements IComponentProvider<BlockAccessor> {
        @Override
        public Identifier getUid() {
            return UID_MONITOR;
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            if (!(accessor.getBlockEntity() instanceof MonitorBlockEntity monitor)) {
                return;
            }
            tooltip.add(Component.translatable("jade.mccomputer.monitor", signalText(monitor)));
            if (!monitor.computerName().isEmpty() && monitor.signal() != MonitorBlockEntity.SIGNAL_NONE) {
                tooltip.add(Component.translatable("jade.mccomputer.computer", monitor.computerName()));
            }
        }
    }

    private static final class CaseProvider implements IComponentProvider<BlockAccessor> {
        @Override
        public Identifier getUid() {
            return UID_CASE;
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            if (!(accessor.getBlockEntity() instanceof PcCaseBlockEntity pcCase)) {
                return;
            }
            tooltip.add(Component.translatable("jade.mccomputer.case_parts", pcCase.filledCount(), PcCaseBlockEntity.SLOTS));
            tooltip.add(Component.translatable("jade.mccomputer.case_tier", pcCase.tierCount()));
            if (pcCase.assembled()) {
                // The advanced parts buy nothing but a lower fuel bill, so this is the only
                // number that tells the player what their money bought.
                tooltip.add(Component.translatable("jade.mccomputer.case_load",
                        String.format(java.util.Locale.ROOT, "%.2f", pcCase.loadFactor())));
            }
            tooltip.add(pcCase.assembled()
                    ? Component.translatable("jade.mccomputer.case_assembled")
                    : Component.translatable("jade.mccomputer.case_open"));
            if (pcCase.assembled()) {
                tooltip.add(pcCase.powered()
                        ? Component.translatable("jade.mccomputer.case_powered")
                        : Component.translatable("jade.mccomputer.case_unpowered"));
            }
        }
    }

    private static final class GeneratorProvider implements IComponentProvider<BlockAccessor> {
        @Override
        public Identifier getUid() {
            return UID_GENERATOR;
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            if (!(accessor.getBlockEntity() instanceof PowerGeneratorBlockEntity generator)) {
                return;
            }
            double load = PowerGrid.totalLoadNear(accessor.getLevel(), accessor.getPosition());
            tooltip.add(Component.translatable("jade.mccomputer.generator_load",
                    String.format(java.util.Locale.ROOT, "%.2f", load)));
            tooltip.add(generator.burning()
                    ? Component.translatable("jade.mccomputer.generator_burning", generator.fuelSeconds())
                    : Component.translatable("jade.mccomputer.generator_idle"));
            if (!generator.burning() && generator.fuelSeconds() > 0) {
                tooltip.add(Component.translatable("jade.mccomputer.generator_reserve", generator.fuelSeconds()));
            }
        }
    }

    private static final class OutletProvider implements IComponentProvider<BlockAccessor> {
        @Override
        public Identifier getUid() {
            return UID_OUTLET;
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            Level level = accessor.getLevel();
            BlockPos pos = accessor.getPosition();
            if (level == null) {
                return;
            }
            tooltip.add(PowerGrid.outletEnergised(level, pos)
                    ? Component.translatable("jade.mccomputer.outlet_live")
                    : Component.translatable("jade.mccomputer.outlet_off"));
        }
    }
}
