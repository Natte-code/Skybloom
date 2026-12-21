package dev.skybloom.neoforge;

import com.mojang.serialization.MapCodec;
import dev.skybloom.Table;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** The Pyrotechnic Table. Like the crafting table it stores nothing; every player has their own menu. */
public final class TableBlock extends Block {
    private static final MapCodec<TableBlock> CODEC = simpleCodec(TableBlock::new);
    private static final Component TITLE = Component.translatable("container.skybloom." + Table.ID);

    TableBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<TableBlock> codec() {
        return CODEC;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        player.openMenu(state.getMenuProvider(level, pos));
        return InteractionResult.CONSUME;
    }

    @Override
    protected MenuProvider getMenuProvider(BlockState state, Level level, BlockPos pos) {
        return new SimpleMenuProvider((id, inventory, player) ->
                new TableMenu(id, inventory, ContainerLevelAccess.create(level, pos)), TITLE);
    }
}
