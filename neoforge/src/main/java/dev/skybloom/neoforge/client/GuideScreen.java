package dev.skybloom.neoforge.client;

import dev.skybloom.GuideBook;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.util.List;

/** Shows a {@link GuideBook}. */
final class GuideScreen extends Screen {
    private final GuideBook book = new GuideBook();

    GuideScreen() {
        super(Component.translatable("item.skybloom.guide"));
    }

    private int left() {
        return (width - GuideBook.WIDTH) / 2;
    }

    private int top() {
        return (height - GuideBook.HEIGHT) / 2;
    }

    @Override
    public void tick() {
        book.tick();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.pose().pushPose();
        graphics.pose().translate(left(), top(), 0);
        book.paint(new Painter(graphics, font), mouseX - left(), mouseY - top(), minecraft.getTimer().getGameTimeDeltaPartialTick(true));
        graphics.pose().popPose();
        List<Component> lines = book.tooltip(mouseX - left(), mouseY - top()).stream()
                .<Component>map(line -> Painter.text(line).withColor(line.color() & 0xffffff)).toList();
        if (!lines.isEmpty()) graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
    }

    private boolean play(GuideBook.Heard heard) {
        switch (heard) {
            case CLICK -> minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            case PAGE -> minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F));
            case NOTHING -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        return button == 0 && play(book.press((int) Math.floor(x) - left(), (int) Math.floor(y) - top()));
    }

    @Override
    public boolean mouseScrolled(double x, double y, double across, double up) {
        return play(book.scroll(up));
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (play(book.key(key))) return true;
        // Closes as other screens opened from the hand do.
        if (minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
