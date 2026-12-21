package dev.skybloom.neoforge.client;

import dev.skybloom.Table;
import dev.skybloom.TablePreview;
import dev.skybloom.TableView;
import dev.skybloom.neoforge.TableMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Shows the Pyrotechnic Table; {@link TableView} decides what is where. */
public final class TableScreen extends AbstractContainerScreen<TableMenu> {
    private final TablePreview preview = new TablePreview();

    public TableScreen(TableMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = TableView.WIDTH;
        imageHeight = TableView.HEIGHT;
    }

    @Override
    protected void containerTick() {
        TableView.State state = menu.state();
        preview.show(Table.design(state.table(), state.settings()));
        preview.tick();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (!menu.getCarried().isEmpty() || hoveredSlot != null && hoveredSlot.hasItem()) return;
        List<Component> lines = TableView.tooltip(menu.state(), hoveredSlot == null ? -1 : hoveredSlot.index,
                mouseX - leftPos, mouseY - topPos).stream().<Component>map(line -> text(line).withColor(line.color() & 0xffffff)).toList();
        if (!lines.isEmpty()) graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.pose().pushPose();
        graphics.pose().translate(leftPos, topPos, 0);
        // The part of a game tick that has passed; the argument is the time since the last frame.
        TableView.paint(new Painter(graphics), menu.state(), preview, mouseX - leftPos, mouseY - topPos,
                minecraft.getTimer().getGameTimeDeltaPartialTick(true));
        graphics.pose().popPose();
    }

    /** The shared view writes its own labels. */
    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {}

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int pressed = button == 0
                ? TableView.buttonAt(menu.state().settings(), (int) Math.floor(mouseX - leftPos), (int) Math.floor(mouseY - topPos)) : -1;
        if (pressed < 0) return super.mouseClicked(mouseX, mouseY, button);
        if (menu.clickMenuButton(minecraft.player, pressed)) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, pressed);
        }
        return true;
    }

    /** Without the color, which only the outermost line decides. */
    private static MutableComponent text(TableView.Line line) {
        return Component.translatable(line.key(), line.args().stream()
                .map(arg -> arg instanceof TableView.Line inner ? text(inner) : String.valueOf(arg)).toArray());
    }

    private final class Painter implements TableView.Canvas {
        private final GuiGraphics graphics;

        Painter(GuiGraphics graphics) {
            this.graphics = graphics;
        }

        @Override
        public void fill(int x, int y, int width, int height, int color) {
            graphics.fill(x, y, x + width, y + height, color);
        }

        @Override
        public void text(TableView.Line line, int x, int y) {
            graphics.drawString(font, TableScreen.text(line), x, y, line.color(), false);
        }

        @Override
        public void wrapped(TableView.Line line, int x, int y, int width) {
            graphics.drawWordWrap(font, TableScreen.text(line), x, y, width, line.color());
        }

        @Override
        public int width(TableView.Line line) {
            return font.width(TableScreen.text(line));
        }

        @Override
        public void ghost(String id, int x, int y) {
            graphics.renderFakeItem(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id))), x, y);
            graphics.fill(RenderType.guiGhostRecipeOverlay(), x, y, x + 16, y + 16, 0x30ffffff);
        }

        @Override
        public void batch(Runnable fills) {
            graphics.drawManaged(fills);
        }
    }
}
