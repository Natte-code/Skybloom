package dev.skybloom.neoforge;

import com.mojang.serialization.MapCodec;
import dev.skybloom.Rack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Nine tubes for rockets, fired by redstone. {@link Rack} has the rules. The right side is an output:
 * it gives a pulse when the rack is done and never lights the rack, so racks in a row fire in turn.
 */
final class RackBlock extends FuseBlock {
    private static final MapCodec<RackBlock> CODEC = simpleCodec(RackBlock::new);
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 11, 16);
    /** Where rockets leave. Low enough that a block on top does not swallow them. */
    static final double HEIGHT = 12.0 / 16;

    static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    static final BooleanProperty LOADED = MortarBlock.LOADED;
    /** Gives power to its right. */
    static final BooleanProperty PULSE = BooleanProperty.create("pulse");
    static final BooleanProperty WATERPROOF = BooleanProperty.create("waterproof");

    RackBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false).setValue(POWERED, false)
                .setValue(LOADED, false).setValue(PULSE, false).setValue(WATERPROOF, false));
    }

    @Override
    protected MapCodec<RackBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT, POWERED, LOADED, PULSE, WATERPROOF);
    }

    /** Aims away from the player. Power that was there before the rack is not a signal. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState().setValue(FACING, context.getHorizontalDirection());
        return state.setValue(POWERED, power(context.getLevel(), context.getClickedPos(), state) > 0);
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
        return SHAPE;
    }

    private static Direction output(BlockState state) {
        return state.getValue(FACING).getClockWise();
    }

    /** The strongest signal from any side but the output. */
    static int power(Level level, BlockPos pos, BlockState state) {
        int power = 0;
        for (Direction side : Direction.values()) {
            if (side != output(state)) power = Math.max(power, level.getSignal(pos.relative(side), side));
        }
        return Math.min(power, 15);
    }

    /** Whether rain or water puts the fuse out. */
    static boolean wet(Level level, BlockPos pos, BlockState state) {
        return !state.getValue(WATERPROOF) && (level.isRainingAt(pos.above()) || level.getFluidState(pos.above()).is(FluidTags.WATER));
    }

    @Override
    boolean canLight(BlockState state) {
        return state.getValue(LOADED) && !state.getValue(LIT);
    }

    /** After it was placed, and at the end of a pulse. Power that was there already does not light it. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        boolean power = power(level, pos, state) > 0;
        if (power != state.getValue(POWERED)) {
            state = state.setValue(POWERED, power);
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        }
        if (level.getBlockEntity(pos) instanceof RackBlockEntity rack) rack.showLoaded();
        if (state.getValue(PULSE)) pulse(level, pos, false);
    }

    /** Turns the output on for a moment, or off. */
    void pulse(Level level, BlockPos pos, boolean on) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(this)) return;
        level.setBlock(pos, state.setValue(PULSE, on), Block.UPDATE_CLIENTS);
        if (on) level.scheduleTick(pos, this, Rack.PULSE_TICKS);
        updateOutput(level, pos, state);
    }

    private void updateOutput(Level level, BlockPos pos, BlockState state) {
        BlockPos next = pos.relative(output(state));
        level.neighborChanged(next, this, pos);
        level.updateNeighborsAtExceptFromFacing(next, this, output(state).getOpposite());
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    /** @param direction from the block that asks towards this one */
    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return state.getValue(PULSE) && direction == output(state).getOpposite() ? 15 : 0;
    }

    @Override
    protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return state.getSignal(level, pos, direction);
    }

    /** Lights when power arrives, never while it stays. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moved) {
        if (level.isClientSide) return;
        // Queued updates can carry an old state, and writing that back could undo a launch or a removal.
        state = level.getBlockState(pos);
        if (!state.is(this)) return;
        int power = power(level, pos, state);
        if (power > 0 == state.getValue(POWERED)) return;
        level.setBlock(pos, state.setValue(POWERED, power > 0), Block.UPDATE_CLIENTS);
        if (power > 0 && level.getBlockEntity(pos) instanceof RackBlockEntity rack) rack.signal(power);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Items.HONEYCOMB) || state.getValue(WATERPROOF)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (!level.isClientSide) level.setBlock(pos, state.setValue(WATERPROOF, true), Block.UPDATE_ALL);
        stack.consume(1, player);
        level.levelEvent(player, LevelEvent.PARTICLES_AND_SOUND_WAX_ON, pos, 0);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof RackBlockEntity rack) player.openMenu(rack);
        return InteractionResult.CONSUME;
    }

    /** Drops the rockets; the rack itself comes from the loot table. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        Containers.dropContentsOnDestroy(state, next, level, pos);
        super.onRemove(state, level, pos, next, moved);
        if (!level.isClientSide && !next.is(this) && state.getValue(PULSE)) updateOutput(level, pos, state);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /** As for every vanilla container. */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof Container rack ? AbstractContainerMenu.getRedstoneSignalFromContainer(rack) : 0;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RackBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || !state.getValue(LIT) ? null
                : createTickerHelper(type, SkybloomRack.ENTITY.get(), (l, pos, s, rack) -> rack.tick((ServerLevel) l));
    }
}
