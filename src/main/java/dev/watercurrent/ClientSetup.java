package dev.watercurrent;

import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.minecraft.world.level.GrassColor;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

@EventBusSubscriber(modid = "watercurrent", value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public class ClientSetup {
    @SubscribeEvent
    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModContent.FLOATING_PLANT.get(), FloatingPlantRenderer::new);
        event.registerEntityRenderer(ModContent.FALLING_TREE.get(), FallingTreeRenderer::new);
    }

    /** Wraps the models of everything that can sway. */
    @SubscribeEvent
    static void models(ModelEvent.ModifyBakingResult event) {
        for (Block block : BuiltInRegistries.BLOCK) {
            String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
            boolean sways = block instanceof BushBlock || block instanceof SunkenPlantBlock
                    || block instanceof LeavesBlock || block instanceof LanternBlock
                    || block == Blocks.BAMBOO || block == Blocks.KELP || block == Blocks.KELP_PLANT
                    || name.endsWith("_log") || name.endsWith("_wood");
            if (!sways) continue;
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state),
                        (key, model) -> model instanceof SwayModel ? model : new SwayModel(model));
            }
        }
    }

    /** Grass and ferns need the biome's green tint. */
    @SubscribeEvent
    static void colors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, index) -> level != null && pos != null
                        ? BiomeColors.getAverageGrassColor(level, pos)
                        : GrassColor.get(0.5, 1.0),
                ModContent.PLANTS.get(Blocks.SHORT_GRASS).get(),
                ModContent.PLANTS.get(Blocks.FERN).get());
    }
}
