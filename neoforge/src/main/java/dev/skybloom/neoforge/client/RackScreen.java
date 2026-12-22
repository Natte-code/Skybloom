package dev.skybloom.neoforge.client;

import dev.skybloom.RackView;
import dev.skybloom.neoforge.RackMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

/** Shows the Launch Rack; {@link RackView} decides what is where. */
public final class RackScreen extends AbstractContainerScreen<RackMenu> {
    public RackScreen(RackMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = RackView.WIDTH;
        imageHeight = RackView.HEIGHT;
        titleLabelX = inventoryLabelX = RackView.LABEL_X;
        titleLabelY = RackView.TITLE_Y;
        inventoryLabelY = RackView.INVENTORY_LABEL_Y;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (!menu.getCarried().isEmpty() || hoveredSlot != null && hoveredSlot.hasItem()) return;
        List<Component> lines = RackView.tooltip(hoveredSlot == null ? -1 : hoveredSlot.index, mouseX - leftPos, mouseY - topPos)
                .stream().<Component>map(line -> Painter.text(line).withColor(line.color() & 0xffffff)).toList();
        if (!lines.isEmpty()) graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.pose().pushPose();
        graphics.pose().translate(leftPos, topPos, 0);
        RackView.paint(new Painter(graphics, font), menu.state(), mouseX - leftPos, mouseY - topPos);
        graphics.pose().popPose();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int pressed = button == 0 ? RackView.buttonAt((int) Math.floor(mouseX - leftPos), (int) Math.floor(mouseY - topPos)) : -1;
        if (pressed < 0) return super.mouseClicked(mouseX, mouseY, button);
        if (menu.clickMenuButton(minecraft.player, pressed)) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, pressed);
        }
        return true;
    }
}
