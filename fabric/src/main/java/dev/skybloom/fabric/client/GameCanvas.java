package dev.skybloom.fabric.client;

import dev.skybloom.DrawingBoard;
import dev.skybloom.TableView;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** The game's drawing for {@link TableView} and {@link DrawingBoard}. */
final class GameCanvas implements TableView.Canvas {
    private final DrawContext context;
    private final TextRenderer textRenderer;

    GameCanvas(DrawContext context, TextRenderer textRenderer) {
        this.context = context;
        this.textRenderer = textRenderer;
    }

    @Override public void fill(int x, int y, int width, int height, int color) {
        context.fill(x, y, x + width, y + height, color);
    }

    @Override public void text(TableView.Line line, int x, int y) {
        context.drawText(textRenderer, text(line), x, y, line.color(), false);
    }

    @Override public void wrapped(TableView.Line line, int x, int y, int width) {
        context.drawTextWrapped(textRenderer, text(line), x, y, width, line.color());
    }

    @Override public int width(TableView.Line line) {
        return textRenderer.getWidth(text(line));
    }

    @Override public void ghost(String id, int x, int y) {
        context.drawItemWithoutEntity(new ItemStack(Registries.ITEM.get(Identifier.of(id))), x, y);
        // As the recipe book does for the items a recipe still needs.
        context.fill(RenderLayer.getGuiGhostRecipeOverlay(), x, y, x + 16, y + 16, 0x30ffffff);
    }

    @Override public void item(String id, int count, int x, int y) {
        ItemStack stack = new ItemStack(Registries.ITEM.get(Identifier.of(id)), count);
        context.drawItemWithoutEntity(stack, x, y);
        context.drawItemInSlot(textRenderer, stack, x, y);
    }

    @Override public int height(TableView.Line line, int width) {
        return textRenderer.getWrappedLinesHeight(text(line), width);
    }

    @Override public void batch(Runnable fills) {
        context.draw(fills);
    }

    static MutableText text(TableView.Line line) {
        Object[] args = line.args().stream()
            .map(arg -> arg instanceof TableView.Line inner ? text(inner) : String.valueOf(arg)).toArray();
        return Text.translatable(line.key(), args).withColor(line.color() & 0xffffff);
    }
}
