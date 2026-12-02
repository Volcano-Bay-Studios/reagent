package xyz.volcanobay.reagent.core;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import xyz.volcanobay.empiric.api.part.PartOctBlock;
import xyz.volcanobay.empiric.api.registry.NoItem;
import xyz.volcanobay.empiric.core.registry.Ref;
import xyz.volcanobay.empiric.core.registry.Register;

public final class ReagentBlocks {

    @Register("glassware")
    @NoItem
    public static final Ref<PartOctBlock> GLASSWARE = Ref.of(() -> new PartOctBlock(BlockBehaviour.Properties.of()
            .noOcclusion()
            .strength(0.3f)
            .sound(SoundType.GLASS)
            .noLootTable()));

    @Register("equipment")
    @NoItem
    public static final Ref<PartOctBlock> EQUIPMENT = Ref.of(() -> new PartOctBlock(BlockBehaviour.Properties.of()
            .noOcclusion()
            .strength(0.5f)
            .sound(SoundType.METAL)
            .noLootTable()));

    private ReagentBlocks() {
    }
}
