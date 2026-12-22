package dev.skybloom.fabric;

import dev.skybloom.Rack;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.resource.featuretoggle.FeatureFlags;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.sound.BlockSoundGroup;

/** Registers the Launch Rack. */
public final class SkybloomRack {
    static final Block BLOCK = Registry.register(Registries.BLOCK, SkybloomItems.id(Rack.ID),
        new RackBlock(AbstractBlock.Settings.create().strength(2.5f).sounds(BlockSoundGroup.WOOD).nonOpaque()));
    static final Item ITEM = Registry.register(Registries.ITEM, SkybloomItems.id(Rack.ID),
        new BlockItem(BLOCK, new Item.Settings()));
    static final BlockEntityType<RackBlockEntity> ENTITY = Registry.register(Registries.BLOCK_ENTITY_TYPE,
        SkybloomItems.id(Rack.ID), BlockEntityType.Builder.create(RackBlockEntity::new, BLOCK).build(null));
    public static final ScreenHandlerType<RackMenu> MENU = Registry.register(Registries.SCREEN_HANDLER,
        SkybloomItems.id(Rack.ID), new ScreenHandlerType<>(RackMenu::new, FeatureFlags.VANILLA_FEATURES));

    private SkybloomRack() {}

    /** Loads this class, which registers everything. */
    static void register() {}
}
