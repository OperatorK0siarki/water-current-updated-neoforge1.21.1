package dev.watercurrent;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.LinkedHashMap;
import java.util.Map;

public final class ModContent {
    private ModContent() {}

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks("watercurrent");
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, "watercurrent");

    /** Vanilla plant to its underwater copy. */
    public static final Map<Block, DeferredBlock<SunkenPlantBlock>> PLANTS = new LinkedHashMap<>();

    static {
        plant("short_grass", Blocks.SHORT_GRASS);
        plant("fern", Blocks.FERN);
        plant("dead_bush", Blocks.DEAD_BUSH);
        plant("dandelion", Blocks.DANDELION);
        plant("poppy", Blocks.POPPY);
        plant("blue_orchid", Blocks.BLUE_ORCHID);
        plant("allium", Blocks.ALLIUM);
        plant("azure_bluet", Blocks.AZURE_BLUET);
        plant("red_tulip", Blocks.RED_TULIP);
        plant("orange_tulip", Blocks.ORANGE_TULIP);
        plant("white_tulip", Blocks.WHITE_TULIP);
        plant("pink_tulip", Blocks.PINK_TULIP);
        plant("oxeye_daisy", Blocks.OXEYE_DAISY);
        plant("cornflower", Blocks.CORNFLOWER);
        plant("lily_of_the_valley", Blocks.LILY_OF_THE_VALLEY);
    }

    public static final DeferredBlock<BurntTorchBlock> BURNT_TORCH =
            BLOCKS.register("burnt_torch", () -> new BurntTorchBlock(torch()));
    public static final DeferredBlock<BurntTorchBlock.Wall> BURNT_WALL_TORCH =
            BLOCKS.register("burnt_wall_torch", () -> new BurntTorchBlock.Wall(torch()));

    public static final DeferredHolder<EntityType<?>, EntityType<FloatingPlant>> FLOATING_PLANT =
            ENTITIES.register("floating_plant", () -> EntityType.Builder
                    .<FloatingPlant>of(FloatingPlant::new, MobCategory.MISC)
                    .sized(0.4f, 0.1f).clientTrackingRange(6).updateInterval(1)
                    .build("floating_plant"));

    public static final DeferredHolder<EntityType<?>, EntityType<FallingTree>> FALLING_TREE =
            ENTITIES.register("falling_tree", () -> EntityType.Builder
                    .<FallingTree>of(FallingTree::new, MobCategory.MISC)
                    .sized(0.9f, 0.9f).clientTrackingRange(8).updateInterval(1)
                    .build("falling_tree"));

    private static void plant(String name, Block original) {
        PLANTS.put(original, BLOCKS.register("sunken_" + name, () -> new SunkenPlantBlock(original,
                BlockBehaviour.Properties.of().noCollission().instabreak().noOcclusion().replaceable()
                        .sound(SoundType.GRASS).offsetType(BlockBehaviour.OffsetType.XZ)
                        .pushReaction(PushReaction.DESTROY))));
    }

    private static BlockBehaviour.Properties torch() {
        return BlockBehaviour.Properties.of().noCollission().instabreak().noOcclusion()
                .sound(SoundType.WOOD).pushReaction(PushReaction.DESTROY);
    }

    static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ENTITIES.register(modBus);
    }
}
