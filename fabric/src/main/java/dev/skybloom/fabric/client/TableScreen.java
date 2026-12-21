package dev.skybloom.fabric.client;

import dev.skybloom.Table;
import dev.skybloom.TablePreview;
import dev.skybloom.TableView;
import dev.skybloom.fabric.TableMenu;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.List;

/** Lends the game's drawing to {@link TableView} and passes clicks on. */
final class TableScreen extends HandledScreen<TableMenu> {
    private final TablePreview preview = new TablePreview();

    TableScreen(TableMenu menu, PlayerInventory inventory, Text title) {
        super(menu, inventory, title);
        backgroundWidth = TableView.WIDTH;
        backgroundHeight = TableView.HEIGHT;
    }

    @Override protected void handledScreenTick() {
        TableView.State state = handler.state();
        preview.show(Table.design(state.table(), state.settings()));
        preview.tick();
    }

    @Override public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        drawMouseoverTooltip(context, mouseX, mouseY);
    }

    @Override protected void drawBackground(DrawContext context, float delta, int mouseX, int mouseY) {
        context.getMatrices().push();
        context.getMatrices().translate(x, y, 0);
        TableView.paint(new GameCanvas(context), handler.state(), preview, mouseX - x, mouseY - y,
            client.getRenderTickCounter().getTickDelta(false));
        context.getMatrices().pop();
    }

    /** The view labels everything itself. */
    @Override protected void drawForeground(DrawContext context, int mouseX, int mouseY) {}

    @Override protected void drawMouseoverTooltip(DrawContext context, int mouseX, int mouseY) {
        super.drawMouseoverTooltip(context, mouseX, mouseY);
        if (!handler.getCursorStack().isEmpty() || focusedSlot != null && focusedSlot.hasStack()) return;
        List<Text> lines = TableView.tooltip(handler.state(), focusedSlot == null ? -1 : focusedSlot.id, mouseX - x, mouseY - y)
            .stream().<Text>map(TableScreen::text).toList();
        if (!lines.isEmpty()) context.drawTooltip(textRenderer, lines, mouseX, mouseY);
    }

    @Override public boolean mouseClicked(double mouseX, double mouseY, int mouse) {
        int button = mouse == 0 ? TableView.buttonAt(handler.state().settings(),
            (int) Math.floor(mouseX - x), (int) Math.floor(mouseY - y)) : -1;
        if (button < 0) return super.mouseClicked(mouseX, mouseY, mouse);
        if (handler.onButtonClick(client.player, button)) {
            client.interactionManager.clickButton(handler.syncId, button);
            client.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1));
        }
        return true;
    }

    private static MutableText text(TableView.Line line) {
        Object[] args = line.args().stream()
            .map(arg -> arg instanceof TableView.Line inner ? text(inner) : String.valueOf(arg)).toArray();
        return Text.translatable(line.key(), args).withColor(line.color() & 0xffffff);
    }

    private final class GameCanvas implements TableView.Canvas {
        private final DrawContext context;

        GameCanvas(DrawContext context) {
            this.context = context;
        }

        @Override public void fill(int x, int y, int width, int height, int color) {
            context.fill(x, y, x + width, y + height, color);
        }

        @Override public void text(TableView.Line line, int x, int y) {
            context.drawText(textRenderer, TableScreen.text(line), x, y, line.color(), false);
        }

        @Override public void wrapped(TableView.Line line, int x, int y, int width) {
            context.drawTextWrapped(textRenderer, TableScreen.text(line), x, y, width, line.color());
        }

        @Override public int width(TableView.Line line) {
            return textRenderer.getWidth(TableScreen.text(line));
        }

        @Override public void ghost(String id, int x, int y) {
            context.drawItemWithoutEntity(new ItemStack(Registries.ITEM.get(Identifier.of(id))), x, y);
            // As the recipe book does for the items a recipe still needs.
            context.fill(RenderLayer.getGuiGhostRecipeOverlay(), x, y, x + 16, y + 16, 0x30ffffff);
        }

        @Override public void batch(Runnable fills) {
            context.draw(fills);
        }
    }
}
