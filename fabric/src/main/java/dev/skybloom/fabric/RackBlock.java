package dev.skybloom.fabric;

import com.mojang.serialization.MapCodec;
import dev.skybloom.Rack;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.ActionResult;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Hand;
import net.minecraft.util.ItemActionResult;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldEvents;

/**
 * Nine tubes for rockets, fired by redstone. {@link Rack} has the rules. The right side is an output:
 * it gives a pulse when the rack is done and never lights the rack, so racks in a row fire in turn.
 */
final class RackBlock extends BlockWithEntity {
    private static final MapCodec<RackBlock> CODEC = createCodec(RackBlock::new);
    private static final VoxelShape SHAPE = createCuboidShape(0, 0, 0, 16, 11, 16);
    /** Where rockets leave. Low enough that a block on top does not swallow them. */
    static final double HEIGHT = 12.0 / 16;

    static final DirectionProperty FACING = HorizontalFacingBlock.FACING;
    static final BooleanProperty LIT = Properties.LIT;
    static final BooleanProperty POWERED = Properties.POWERED;
    static final BooleanProperty LOADED = MortarBlock.LOADED;
    /** Gives power to its right. */
    static final BooleanProperty PULSE = BooleanProperty.of("pulse");
    static final BooleanProperty WATERPROOF = BooleanProperty.of("waterproof");

    RackBlock(Settings settings) {
        super(settings);
        setDefaultState(getDefaultState().with(FACING, Direction.NORTH).with(LIT, false).with(POWERED, false)
            .with(LOADED, false).with(PULSE, false).with(WATERPROOF, false));
    }

    @Override protected MapCodec<RackBlock> getCodec() {
        return CODEC;
    }

    @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT, POWERED, LOADED, PULSE, WATERPROOF);
    }

    /** Aims away from the player. Power that was there before the rack is not a signal. */
    @Override public BlockState getPlacementState(ItemPlacementContext context) {
        BlockState state = getDefaultState().with(FACING, context.getHorizontalPlayerFacing());
        return state.with(POWERED, power(context.getWorld(), context.getBlockPos(), state) > 0);
    }

    @Override protected BlockState rotate(BlockState state, BlockRotation rotation) {
        return state.with(FACING, rotation.rotate(state.get(FACING)));
    }

    @Override protected BlockState mirror(BlockState state, BlockMirror mirror) {
        return state.rotate(mirror.getRotation(state.get(FACING)));
    }

    @Override protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return SHAPE;
    }

    @Override protected BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.MODEL;
    }

    private static Direction output(BlockState state) {
        return state.get(FACING).rotateYClockwise();
    }

    /** The strongest signal from any side but the output. */
    static int power(World world, BlockPos pos, BlockState state) {
        int power = 0;
        for (Direction side : Direction.values()) {
            if (side != output(state)) power = Math.max(power, world.getEmittedRedstonePower(pos.offset(side), side));
        }
        return Math.min(power, 15);
    }

    /** Whether rain or water puts the fuse out. */
    static boolean wet(World world, BlockPos pos, BlockState state) {
        return !state.get(WATERPROOF) && (world.hasRain(pos.up()) || world.getFluidState(pos.up()).isIn(FluidTags.WATER));
    }

    @Override public void onPlaced(World world, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.onPlaced(world, pos, state, placer, stack);
        if (!world.isClient && world.getBlockEntity(pos) instanceof RackBlockEntity rack) {
            rack.placed(placer instanceof PlayerEntity player ? player.getUuid() : null);
        }
    }

    /** A command sets the block without looking around, so that is done one tick later. */
    @Override protected void onBlockAdded(BlockState state, World world, BlockPos pos, BlockState oldState, boolean notify) {
        if (!oldState.isOf(this)) world.scheduleBlockTick(pos, this, 1);
    }

    /** After it was placed, and at the end of a pulse. Power that was there already does not light it. */
    @Override protected void scheduledTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
        boolean power = power(world, pos, state) > 0;
        if (power != state.get(POWERED)) {
            state = state.with(POWERED, power);
            world.setBlockState(pos, state, Block.NOTIFY_LISTENERS);
        }
        if (world.getBlockEntity(pos) instanceof RackBlockEntity rack) rack.showLoaded();
        if (state.get(PULSE)) pulse(world, pos, false);
    }

    /** Turns the output on for a moment, or off. */
    void pulse(World world, BlockPos pos, boolean on) {
        BlockState state = world.getBlockState(pos);
        if (!state.isOf(this)) return;
        world.setBlockState(pos, state.with(PULSE, on), Block.NOTIFY_LISTENERS);
        if (on) world.scheduleBlockTick(pos, this, Rack.PULSE_TICKS);
        updateOutput(world, pos, state);
    }

    private void updateOutput(World world, BlockPos pos, BlockState state) {
        BlockPos next = pos.offset(output(state));
        world.updateNeighbor(next, this, pos);
        world.updateNeighborsExcept(next, this, output(state).getOpposite());
    }

    @Override protected boolean emitsRedstonePower(BlockState state) {
        return true;
    }

    /** @param direction from the block that asks towards this one */
    @Override protected int getWeakRedstonePower(BlockState state, BlockView world, BlockPos pos, Direction direction) {
        return state.get(PULSE) && direction == output(state).getOpposite() ? 15 : 0;
    }

    @Override protected int getStrongRedstonePower(BlockState state, BlockView world, BlockPos pos, Direction direction) {
        return state.getWeakRedstonePower(world, pos, direction);
    }

    /** Lights when power arrives, never while it stays. */
    @Override protected void neighborUpdate(BlockState state, World world, BlockPos pos, Block source, BlockPos from, boolean notify) {
        if (world.isClient) return;
        // Queued updates can carry an old state, and writing that back could undo a launch or a removal.
        state = world.getBlockState(pos);
        if (!state.isOf(this)) return;
        int power = power(world, pos, state);
        if (power > 0 == state.get(POWERED)) return;
        world.setBlockState(pos, state.with(POWERED, power > 0), Block.NOTIFY_LISTENERS);
        if (power > 0 && world.getBlockEntity(pos) instanceof RackBlockEntity rack) rack.signal(power);
    }

    @Override protected ItemActionResult onUseWithItem(ItemStack stack, BlockState state, World world, BlockPos pos,
                                                       PlayerEntity player, Hand hand, BlockHitResult hit) {
        if (Fuse.isLighter(stack)) {
            boolean ready = state.get(LOADED) && !state.get(LIT);
            // In the rain the server only hisses, and the lighter is not worn.
            if (ready && !world.isClient && wet(world, pos, state)) RackBlockEntity.fizzle(world, pos);
            return Fuse.use(stack, world, pos, player, hand, ready && !wet(world, pos, state));
        }
        if (stack.isOf(Items.HONEYCOMB) && !state.get(WATERPROOF)) {
            if (!world.isClient) world.setBlockState(pos, state.with(WATERPROOF, true));
            stack.decrementUnlessCreative(1, player);
            world.syncWorldEvent(player, WorldEvents.BLOCK_WAXED, pos, 0);
            return ItemActionResult.success(world.isClient);
        }
        return super.onUseWithItem(stack, state, world, pos, player, hand, hit);
    }

    @Override protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (world.isClient) return ActionResult.SUCCESS;
        if (world.getBlockEntity(pos) instanceof RackBlockEntity rack) player.openHandledScreen(rack);
        return ActionResult.CONSUME;
    }

    @Override protected void onProjectileHit(World world, BlockState state, BlockHitResult hit, ProjectileEntity projectile) {
        Fuse.hit(world, hit, projectile);
    }

    /** Drops the rockets; the rack itself comes from the loot table. */
    @Override protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        ItemScatterer.onStateReplaced(state, newState, world, pos);
        super.onStateReplaced(state, world, pos, newState, moved);
        if (!world.isClient && !newState.isOf(this) && state.get(PULSE)) updateOutput(world, pos, state);
    }

    @Override protected boolean hasComparatorOutput(BlockState state) {
        return true;
    }

    /** As for every vanilla container. */
    @Override protected int getComparatorOutput(BlockState state, World world, BlockPos pos) {
        return world.getBlockEntity(pos) instanceof Inventory rack ? ScreenHandler.calculateComparatorOutput(rack) : 0;
    }

    @Override public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new RackBlockEntity(pos, state);
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
        return world.isClient || !state.get(LIT) ? null
            : validateTicker(type, SkybloomRack.ENTITY, (w, pos, s, rack) -> rack.tick((ServerWorld) w));
    }
}
