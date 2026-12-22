package dev.skybloom.fabric.client;

import dev.skybloom.Table;
import dev.skybloom.TablePreview;
import dev.skybloom.TableView;
import dev.skybloom.fabric.TableMenu;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.ArrayList;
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
        TableView.paint(new GameCanvas(context, textRenderer), handler.state(), preview, mouseX - x, mouseY - y,
            client.getRenderTickCounter().getTickDelta(false));
        context.getMatrices().pop();
    }

    /** The view labels everything itself. */
    @Override protected void drawForeground(DrawContext context, int mouseX, int mouseY) {}

    @Override protected void drawMouseoverTooltip(DrawContext context, int mouseX, int mouseY) {
        super.drawMouseoverTooltip(context, mouseX, mouseY);
        if (!handler.getCursorStack().isEmpty() || focusedSlot != null && focusedSlot.hasStack()) return;
        List<Text> lines = TableView.tooltip(handler.state(), focusedSlot == null ? -1 : focusedSlot.id, mouseX - x, mouseY - y)
            .stream().<Text>map(GameCanvas::text).toList();
        if (!lines.isEmpty()) context.drawTooltip(textRenderer, lines, mouseX, mouseY);
    }

    /** Says what an item would do to a star. */
    @Override protected List<Text> getTooltipFromItem(ItemStack stack) {
        List<Text> lines = new ArrayList<>(super.getTooltipFromItem(stack));
        TableView.modifierTooltip(Registries.ITEM.getId(stack.getItem()).toString()).forEach(line -> lines.add(GameCanvas.text(line)));
        return lines;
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
}
