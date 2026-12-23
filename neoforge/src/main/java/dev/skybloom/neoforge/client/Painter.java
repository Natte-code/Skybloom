package dev.skybloom.neoforge.client;

import dev.skybloom.DrawingBoard;
import dev.skybloom.TableView;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** The game's drawing for {@link TableView} and {@link DrawingBoard}. */
final class Painter implements TableView.Canvas {
    private final GuiGraphics graphics;
    private final Font font;

    Painter(GuiGraphics graphics, Font font) {
        this.graphics = graphics;
        this.font = font;
    }

    @Override
    public void fill(int x, int y, int width, int height, int color) {
        graphics.fill(x, y, x + width, y + height, color);
    }

    @Override
    public void text(TableView.Line line, int x, int y) {
        graphics.drawString(font, text(line), x, y, line.color(), false);
    }

    @Override
    public void wrapped(TableView.Line line, int x, int y, int width) {
        graphics.drawWordWrap(font, text(line), x, y, width, line.color());
    }

    @Override
    public int width(TableView.Line line) {
        return font.width(text(line));
    }

    @Override
    public void ghost(String id, int x, int y) {
        graphics.renderFakeItem(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id))), x, y);
        graphics.fill(RenderType.guiGhostRecipeOverlay(), x, y, x + 16, y + 16, 0x30ffffff);
    }

    @Override
    public void item(String id, int count, int x, int y) {
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)), count);
        graphics.renderFakeItem(stack, x, y);
        graphics.renderItemDecorations(font, stack, x, y);
    }

    @Override
    public int height(TableView.Line line, int width) {
        return font.wordWrapHeight(text(line), width);
    }

    @Override
    public void batch(Runnable fills) {
        graphics.drawManaged(fills);
    }

    /** Without the color of the outermost line, which is up to whoever draws it. */
    static MutableComponent text(TableView.Line line) {
        return Component.translatable(line.key(), line.args().stream()
                .map(arg -> arg instanceof TableView.Line inner ? text(inner).withColor(inner.color() & 0xffffff) : String.valueOf(arg)).toArray());
    }
}
