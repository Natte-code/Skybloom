package dev.skybloom.fabric;

import dev.skybloom.Noise;
import com.mojang.serialization.MapCodec;
import dev.skybloom.Ignition;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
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
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.ItemActionResult;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

/** A steel tube for one shell at a time; only a large one takes the largest. Unlike a cake it is loaded again and again. */
final class MortarBlock extends BlockWithEntity {
    private static final VoxelShape SMALL = createCuboidShape(3, 0, 3, 13, 14, 13), LARGE = createCuboidShape(0, 0, 0, 16, 24, 16);

    static final BooleanProperty LIT = Properties.LIT;
    static final BooleanProperty POWERED = Properties.POWERED;
    static final BooleanProperty LOADED = BooleanProperty.of("loaded");

    private final boolean large;
    private final MapCodec<MortarBlock> codec;

    MortarBlock(boolean large, Settings settings) {
        super(settings);
        this.large = large;
        codec = createCodec(same -> new MortarBlock(large, same));
        setDefaultState(getDefaultState().with(LIT, false).with(POWERED, false).with(LOADED, false));
    }

    @Override protected MapCodec<MortarBlock> getCodec() {
        return codec;
    }

    /** Blocks from the ground to its mouth. */
    double height() {
        return large ? 1.5 : 14 / 16.0;
    }

    boolean takes(ItemStack stack) {
        return MortarBlockEntity.isShell(stack) && (large || !((SkybloomCakes.ShellItem) stack.getItem()).caliber.isLarge());
    }

    @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(LIT, POWERED, LOADED);
    }

    /** Power that was there before the mortar is not a signal. */
    @Override public BlockState getPlacementState(ItemPlacementContext context) {
        return getDefaultState().with(POWERED, context.getWorld().isReceivingRedstonePower(context.getBlockPos()));
    }

    @Override protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return large ? LARGE : SMALL;
    }

    @Override protected BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.MODEL;
    }

    @Override public void onPlaced(World world, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.onPlaced(world, pos, state, placer, stack);
        if (!world.isClient && world.getBlockEntity(pos) instanceof MortarBlockEntity mortar) {
            mortar.placed(placer instanceof PlayerEntity player ? player.getUuid() : null);
        }
    }

    /** A command sets the block without looking around, so that is done one tick later. */
    @Override protected void onBlockAdded(BlockState state, World world, BlockPos pos, BlockState oldState, boolean notify) {
        if (!oldState.isOf(this)) world.scheduleBlockTick(pos, this, 1);
    }

    /** Power that was there already does not fire it. */
    @Override protected void scheduledTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
        boolean power = world.isReceivingRedstonePower(pos);
        if (power != state.get(POWERED)) world.setBlockState(pos, state.with(POWERED, power), Block.NOTIFY_LISTENERS);
        if (world.getBlockEntity(pos) instanceof MortarBlockEntity mortar) mortar.showLoaded();
    }

    /** Fires when power arrives, never while it stays, so a reloaded mortar waits for the next signal. */
    @Override protected void neighborUpdate(BlockState state, World world, BlockPos pos, Block source, BlockPos from, boolean notify) {
        if (world.isClient) return;
        // Queued updates can carry an old state, and writing that back could undo a launch or a removal.
        state = world.getBlockState(pos);
        if (!state.isOf(this)) return;
        boolean power = world.isReceivingRedstonePower(pos);
        if (power == state.get(POWERED)) return;
        world.setBlockState(pos, state.with(POWERED, power), Block.NOTIFY_LISTENERS);
        if (power && world.getBlockEntity(pos) instanceof MortarBlockEntity mortar) {
            mortar.light(Ignition.Cause.REDSTONE, mortar.owner());
        }
    }

    @Override protected ItemActionResult onUseWithItem(ItemStack stack, BlockState state, World world, BlockPos pos,
                                                       PlayerEntity player, Hand hand, BlockHitResult hit) {
        if (Fuse.isLighter(stack)) {
            return Fuse.use(stack, world, pos, player, hand, state.get(LOADED) && !state.get(LIT));
        }
        if (MortarBlockEntity.isShell(stack) && !takes(stack)) {
            if (!world.isClient) player.sendMessage(Text.translatable("mortar.skybloom.too_small"), true);
            SkybloomSounds.play(world, pos, Noise.REFUSE, 1, 1);
            return ItemActionResult.CONSUME;
        }
        if (!MortarBlockEntity.isShell(stack) || state.get(LOADED) || state.get(LIT)) {
            return super.onUseWithItem(stack, state, world, pos, player, hand, hit);
        }
        if (!world.isClient && world.getBlockEntity(pos) instanceof MortarBlockEntity mortar && mortar.isValid(0, stack)) {
            mortar.setStack(stack.splitUnlessCreative(1, player));
            SkybloomSounds.play(world, pos, Noise.LOAD, 1, large ? 0.7f : 0.9f);
        }
        return ItemActionResult.success(world.isClient);
    }

    @Override protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (!state.get(LOADED) || state.get(LIT) || !player.getMainHandStack().isEmpty()) return ActionResult.PASS;
        if (!world.isClient && world.getBlockEntity(pos) instanceof MortarBlockEntity mortar) {
            player.setStackInHand(Hand.MAIN_HAND, mortar.removeStack(0));
            SkybloomSounds.play(world, pos, Noise.UNLOAD, 0.8f, large ? 0.8f : 1);
        }
        return ActionResult.success(world.isClient);
    }

    @Override protected void onProjectileHit(World world, BlockState state, BlockHitResult hit, ProjectileEntity projectile) {
        Fuse.hit(world, hit, projectile);
    }

    /** Drops the shell; the mortar itself comes from the loot table. */
    @Override protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        ItemScatterer.onStateReplaced(state, newState, world, pos);
        super.onStateReplaced(state, world, pos, newState, moved);
    }

    @Override protected boolean hasComparatorOutput(BlockState state) {
        return true;
    }

    @Override protected int getComparatorOutput(BlockState state, World world, BlockPos pos) {
        return state.get(LOADED) ? 15 : 0;
    }

    @Override public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new MortarBlockEntity(pos, state);
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
        return world.isClient || !state.get(LIT) ? null
            : validateTicker(type, SkybloomCakes.MORTAR_ENTITY, (w, pos, s, mortar) -> mortar.tick((ServerWorld) w));
    }
}
