package dev.skybloom.fabric.client;

import dev.skybloom.GuideBook;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.List;

/** Shows a {@link GuideBook}. */
final class GuideScreen extends Screen {
    private final GuideBook book = new GuideBook();

    GuideScreen() {
        super(Text.translatable("item.skybloom.guide"));
    }

    private int left() {
        return (width - GuideBook.WIDTH) / 2;
    }

    private int top() {
        return (height - GuideBook.HEIGHT) / 2;
    }

    @Override public void tick() {
        book.tick();
    }

    @Override public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.getMatrices().push();
        context.getMatrices().translate(left(), top(), 0);
        book.paint(new GameCanvas(context, textRenderer), mouseX - left(), mouseY - top(), client.getRenderTickCounter().getTickDelta(true));
        context.getMatrices().pop();
        List<Text> lines = book.tooltip(mouseX - left(), mouseY - top()).stream().<Text>map(GameCanvas::text).toList();
        if (!lines.isEmpty()) context.drawTooltip(textRenderer, lines, mouseX, mouseY);
    }

    private boolean play(GuideBook.Heard heard) {
        switch (heard) {
            case CLICK -> client.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1));
            case PAGE -> client.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.ITEM_BOOK_PAGE_TURN, 1));
            case NOTHING -> {
                return false;
            }
        }
        return true;
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        return button == 0 && play(book.press((int) Math.floor(x) - left(), (int) Math.floor(y) - top()));
    }

    @Override public boolean mouseScrolled(double x, double y, double across, double up) {
        return play(book.scroll(up));
    }

    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (play(book.key(key))) return true;
        // Closes as other screens opened from the hand do.
        if (client.options.inventoryKey.matchesKey(key, scan)) {
            close();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override public boolean shouldPause() {
        return false;
    }
}
