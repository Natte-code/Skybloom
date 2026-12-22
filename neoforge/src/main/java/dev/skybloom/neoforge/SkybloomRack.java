package dev.skybloom.neoforge;

import dev.skybloom.Rack;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.wrapper.SidedInvWrapper;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registers the Launch Rack. */
public final class SkybloomRack {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks("skybloom");
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems("skybloom");
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, "skybloom");
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, "skybloom");

    static final DeferredBlock<RackBlock> BLOCK = BLOCKS.register(Rack.ID, () -> new RackBlock(
            BlockBehaviour.Properties.of().strength(2.5f).sound(SoundType.WOOD).noOcclusion()));
    static final DeferredItem<BlockItem> ITEM = ITEMS.registerSimpleBlockItem(BLOCK);
    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RackBlockEntity>> ENTITY = ENTITIES.register(Rack.ID,
            () -> BlockEntityType.Builder.of(RackBlockEntity::new, BLOCK.get()).build(null));
    public static final DeferredHolder<MenuType<?>, MenuType<RackMenu>> MENU =
            MENUS.register(Rack.ID, () -> new MenuType<>(RackMenu::new, FeatureFlags.VANILLA_SET));

    private SkybloomRack() {}

    static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        ENTITIES.register(modEventBus);
        MENUS.register(modEventBus);
        // Other mods' pipes follow the same rules as hoppers.
        modEventBus.addListener(RegisterCapabilitiesEvent.class, event -> event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK, ENTITY.get(), SidedInvWrapper::new));
    }
}
