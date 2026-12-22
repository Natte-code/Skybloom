package dev.skybloom.neoforge;

import com.mojang.serialization.MapCodec;
import dev.skybloom.Noise;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** A tube for one shell at a time; only a large one takes the largest. Redstone lights it when the power comes on, not while it stays on. */
final class MortarBlock extends FuseBlock {
    static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    static final BooleanProperty LOADED = BooleanProperty.create("loaded");
    private static final VoxelShape SMALL = Block.box(3, 0, 3, 13, 14, 13), LARGE = Block.box(0, 0, 0, 16, 24, 16);

    private final boolean large;
    private final MapCodec<MortarBlock> codec;

    MortarBlock(boolean large, Properties properties) {
        super(properties);
        this.large = large;
        codec = simpleCodec(same -> new MortarBlock(large, same));
        registerDefaultState(stateDefinition.any().setValue(LIT, false).setValue(POWERED, false).setValue(LOADED, false));
    }

    @Override
    protected MapCodec<MortarBlock> codec() {
        return codec;
    }

    /** Blocks from the ground to its mouth. */
    double height() {
        return large ? 1.5 : 14 / 16.0;
    }

    boolean takes(ItemStack stack) {
        return MortarBlockEntity.isShell(stack) && (large || !((SkybloomCakes.ShellItem) stack.getItem()).caliber.isLarge());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT, POWERED, LOADED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(POWERED, context.getLevel().hasNeighborSignal(context.getClickedPos()));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return large ? LARGE : SMALL;
    }

    @Override
    boolean canLight(BlockState state) {
        return state.getValue(LOADED) && !state.getValue(LIT);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moved) {
        if (level.isClientSide) return;
        // Queued updates can carry an old state, and writing that back could undo a launch or a removal.
        state = level.getBlockState(pos);
        if (!state.is(this)) return;
        boolean power = level.hasNeighborSignal(pos);
        if (power == state.getValue(POWERED)) return;
        level.setBlock(pos, state.setValue(POWERED, power), Block.UPDATE_CLIENTS);
        if (power) lightByRedstone(level, pos);
    }

    /** Once, after it was placed: power that was there already does not fire it. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        boolean power = level.hasNeighborSignal(pos);
        if (power != state.getValue(POWERED)) level.setBlock(pos, state.setValue(POWERED, power), Block.UPDATE_CLIENTS);
        if (level.getBlockEntity(pos) instanceof MortarBlockEntity mortar) mortar.showLoaded();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (MortarBlockEntity.isShell(stack) && !takes(stack)) {
            if (!level.isClientSide) player.displayClientMessage(Component.translatable("mortar.skybloom.too_small"), true);
            SkybloomSounds.play(level, pos, Noise.REFUSE, 1, 1);
            return ItemInteractionResult.CONSUME;
        }
        if (!MortarBlockEntity.isShell(stack) || state.getValue(LOADED) || state.getValue(LIT)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof MortarBlockEntity mortar && mortar.canPlaceItem(0, stack)) {
            mortar.setTheItem(stack.consumeAndReturn(1, player));
            SkybloomSounds.play(level, pos, Noise.LOAD, 1, large ? 0.7f : 0.9f);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Also asked when the item in hand did nothing, but only an empty hand takes the shell out. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || !canLight(state)) return InteractionResult.PASS;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof MortarBlockEntity mortar) {
            player.setItemInHand(InteractionHand.MAIN_HAND, mortar.removeTheItem());
            SkybloomSounds.play(level, pos, Noise.UNLOAD, 0.8f, large ? 0.8f : 1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        Containers.dropContentsOnDestroy(state, next, level, pos);
        super.onRemove(state, level, pos, next, moved);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof MortarBlockEntity mortar && !mortar.isEmpty() ? 15 : 0;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MortarBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || !state.getValue(LIT) ? null
                : createTickerHelper(type, SkybloomCakes.MORTAR_ENTITY.get(), (l, pos, s, mortar) -> mortar.tick((ServerLevel) l));
    }
}
