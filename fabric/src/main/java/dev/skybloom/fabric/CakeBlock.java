package dev.skybloom.fabric;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.skybloom.Cake;
import dev.skybloom.Ignition;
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
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Hand;
import net.minecraft.util.ItemActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;

/** A firework cake. Lit once by hand, projectile or redstone; its {@link CakeBlockEntity} plays the show. */
final class CakeBlock extends BlockWithEntity {
    private static final MapCodec<CakeBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        Codec.STRING.xmap(Cake.Size::valueOf, Cake.Size::name).fieldOf("size").forGetter(block -> block.size),
        createSettingsCodec()).apply(i, CakeBlock::new));

    static final DirectionProperty FACING = HorizontalFacingBlock.FACING;
    static final BooleanProperty LIT = Properties.LIT;

    final Cake.Size size;
    private final VoxelShape shape;

    CakeBlock(Cake.Size size, Settings settings) {
        super(settings);
        this.size = size;
        shape = createCuboidShape(2, 0, 2, 14, pixels(), 14);
        setDefaultState(getDefaultState().with(FACING, Direction.NORTH).with(LIT, false));
    }

    private int pixels() {
        return 6 + 2 * size.ordinal();
    }

    /** Height of the box in blocks. */
    double height() {
        return pixels() / 16.0;
    }

    @Override protected MapCodec<CakeBlock> getCodec() {
        return CODEC;
    }

    @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    /** Faces the way the player looks, so a fan opens to the player's left and right. */
    @Override public BlockState getPlacementState(ItemPlacementContext context) {
        return getDefaultState().with(FACING, context.getHorizontalPlayerFacing());
    }

    @Override protected BlockState rotate(BlockState state, BlockRotation rotation) {
        return state.with(FACING, rotation.rotate(state.get(FACING)));
    }

    @Override protected BlockState mirror(BlockState state, BlockMirror mirror) {
        return state.rotate(mirror.getRotation(state.get(FACING)));
    }

    @Override protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return shape;
    }

    @Override protected BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.MODEL;
    }

    @Override public void onPlaced(World world, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.onPlaced(world, pos, state, placer, stack);
        if (!world.isClient && world.getBlockEntity(pos) instanceof CakeBlockEntity cake) {
            cake.placed(placer instanceof PlayerEntity player ? player.getUuid() : null);
        }
    }

    @Override protected void onBlockAdded(BlockState state, World world, BlockPos pos, BlockState oldState, boolean notify) {
        if (!oldState.isOf(this)) feel(state, world, pos);
    }

    @Override protected void neighborUpdate(BlockState state, World world, BlockPos pos, Block source, BlockPos from, boolean notify) {
        feel(state, world, pos);
    }

    /**
     * Power is felt before the item's design and the placer have reached the block entity, so the
     * fuse is lit one tick later. It is lit even if the pulse is over by then.
     */
    private void feel(BlockState state, World world, BlockPos pos) {
        if (!world.isClient && !state.get(LIT) && world.isReceivingRedstonePower(pos)) world.scheduleBlockTick(pos, this, 1);
    }

    @Override protected void scheduledTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
        if (world.getBlockEntity(pos) instanceof CakeBlockEntity cake) cake.light(Ignition.Cause.REDSTONE, cake.owner());
    }

    @Override protected ItemActionResult onUseWithItem(ItemStack stack, BlockState state, World world, BlockPos pos,
                                                       PlayerEntity player, Hand hand, BlockHitResult hit) {
        return Fuse.isLighter(stack) ? Fuse.use(stack, world, pos, player, hand, !state.get(LIT))
            : super.onUseWithItem(stack, state, world, pos, player, hand, hit);
    }

    @Override protected void onProjectileHit(World world, BlockState state, BlockHitResult hit, ProjectileEntity projectile) {
        Fuse.hit(world, hit, projectile);
    }

    @Override public ItemStack getPickStack(WorldView world, BlockPos pos, BlockState state) {
        ItemStack stack = super.getPickStack(world, pos, state);
        if (world.getBlockEntity(pos) instanceof CakeBlockEntity cake) stack.applyComponentsFrom(cake.createComponentMap());
        return stack;
    }

    @Override public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new CakeBlockEntity(pos, state);
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
        return world.isClient || !state.get(LIT) ? null
            : validateTicker(type, SkybloomCakes.CAKE_ENTITY, (w, pos, s, cake) -> cake.tick((ServerWorld) w));
    }
}
