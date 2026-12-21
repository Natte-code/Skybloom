package dev.skybloom.neoforge;

import com.mojang.serialization.MapCodec;
import dev.skybloom.Cake;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** A box of tubes. It faces the way the player looked, and its fans open across that direction. */
final class CakeBlock extends FuseBlock {
    static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    final Cake.Size size;
    private final MapCodec<CakeBlock> codec;
    private final VoxelShape shape;

    CakeBlock(Cake.Size size, Properties properties) {
        super(properties);
        this.size = size;
        codec = simpleCodec(p -> new CakeBlock(size, p));
        shape = Block.box(2, 0, 2, 14, pixels(), 14);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    private int pixels() {
        return 6 + 2 * size.ordinal();
    }

    /** In blocks. */
    double height() {
        return pixels() / 16.0;
    }

    @Override
    protected MapCodec<CakeBlock> codec() {
        return codec;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape;
    }

    @Override
    boolean canLight(BlockState state) {
        return !state.getValue(LIT);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (!old.is(this)) feel(state, level, pos);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moved) {
        feel(state, level, pos);
    }

    /**
     * Power can be felt before the design and the placer have reached the block entity, so the
     * fuse is lit one tick later. It is lit even if the pulse is over by then.
     */
    private void feel(BlockState state, Level level, BlockPos pos) {
        if (!level.isClientSide && !state.getValue(LIT) && level.hasNeighborSignal(pos)) level.scheduleTick(pos, this, 1);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        lightByRedstone(level, pos);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        ItemStack stack = super.getCloneItemStack(level, pos, state);
        if (level.getBlockEntity(pos) instanceof CakeBlockEntity cake) stack.applyComponents(cake.collectComponents());
        return stack;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CakeBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || !state.getValue(LIT) ? null
                : createTickerHelper(type, SkybloomCakes.CAKE_ENTITY.get(), (l, pos, s, cake) -> cake.tick((ServerLevel) l));
    }
}
