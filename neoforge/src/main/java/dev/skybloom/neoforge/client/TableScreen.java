package dev.skybloom.neoforge.client;

import dev.skybloom.Table;
import dev.skybloom.TablePreview;
import dev.skybloom.TableView;
import dev.skybloom.neoforge.TableMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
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
                mouseX - leftPos, mouseY - topPos).stream().<Component>map(line -> Painter.text(line).withColor(line.color() & 0xffffff)).toList();
        if (!lines.isEmpty()) graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.pose().pushPose();
        graphics.pose().translate(leftPos, topPos, 0);
        // The part of a game tick that has passed; the argument is the time since the last frame.
        TableView.paint(new Painter(graphics, font), menu.state(), preview, mouseX - leftPos, mouseY - topPos,
                minecraft.getTimer().getGameTimeDeltaPartialTick(true));
        graphics.pose().popPose();
    }

    /** The shared view writes its own labels. */
    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {}

    /** Says what an item would do to a star. */
    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = new ArrayList<>(super.getTooltipFromContainerItem(stack));
        TableView.modifierTooltip(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString())
                .forEach(line -> lines.add(Painter.text(line).withColor(line.color() & 0xffffff)));
        return lines;
    }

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
}
