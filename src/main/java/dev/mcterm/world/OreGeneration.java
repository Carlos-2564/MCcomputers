package dev.mcterm.world;

import dev.mcterm.McComputer;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

/**
 * Injects the mod's ores into every overworld biome.
 *
 * <p>Done through Fabric's biome modification API so no vanilla biome JSON has to be overwritten:
 * the configured/placed feature JSONs live under {@code data/mccomputer/worldgen/}.
 */
public final class OreGeneration {
    private OreGeneration() {
    }

    public static void register() {
        add("ore_tin");
        add("ore_bauxite");
    }

    private static void add(String name) {
        ResourceKey<PlacedFeature> key =
                ResourceKey.create(Registries.PLACED_FEATURE, McComputer.id(name));
        BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(),
                GenerationStep.Decoration.UNDERGROUND_ORES, key);
    }
}
