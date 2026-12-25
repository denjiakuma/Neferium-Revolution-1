package doublee;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.GrindstoneBlock;
import net.minecraft.world.level.block.state.BlockState;

public class DoubleEBlock extends GrindstoneBlock {
    public DoubleEBlock(Properties properties) { super(properties); }

    @Override
    protected MenuProvider getMenuProvider(BlockState state, Level level, BlockPos pos) {
        return new SimpleMenuProvider(
            (id, inventory, player) -> new DoubleChantMenu(id, inventory, level, pos),
            Component.literal("Double Chant"));
    }
}
