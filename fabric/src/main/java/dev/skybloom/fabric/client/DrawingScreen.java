package dev.skybloom.fabric.client;

import dev.skybloom.DrawingBoard;
import dev.skybloom.DrawingEdit;
import dev.skybloom.fabric.DrawingPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;

import java.util.List;

/** Shows a {@link DrawingBoard} and sends the drawing to the server when it closes, however it closes. */
final class DrawingScreen extends Screen {
    private final DrawingBoard board;
    private final String original;
    private final Hand hand;

    DrawingScreen(String drawing, Hand hand) {
        super(Text.translatable("drawing.skybloom.title"));
        board = new DrawingBoard(drawing);
        original = drawing;
        this.hand = hand;
    }

    private int left() {
        return (width - DrawingBoard.WIDTH) / 2;
    }

    private int top() {
        return (height - DrawingBoard.HEIGHT) / 2;
    }

    @Override public void tick() {
        board.tick();
    }

    @Override public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.getMatrices().push();
        context.getMatrices().translate(left(), top(), 0);
        board.paint(new GameCanvas(context, textRenderer), mouseX - left(), mouseY - top(), client.getRenderTickCounter().getTickDelta(true));
        context.getMatrices().pop();
        List<Text> lines = board.tooltip(mouseX - left(), mouseY - top()).stream().<Text>map(GameCanvas::text).toList();
        if (!lines.isEmpty()) context.drawTooltip(textRenderer, lines, mouseX, mouseY);
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (board.press((int) Math.floor(x) - left(), (int) Math.floor(y) - top(), button)) {
            client.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1));
        }
        if (board.done()) close();
        return true;
    }

    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        board.drag((int) Math.floor(x) - left(), (int) Math.floor(y) - top());
        return true;
    }

    @Override public boolean mouseReleased(double x, double y, int button) {
        board.release();
        return true;
    }

    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        return board.key(key, hasControlDown(), hasShiftDown()) || super.keyPressed(key, scan, modifiers);
    }

    @Override public boolean shouldPause() {
        return false;
    }

    @Override public void removed() {
        String drawing = board.drawing();
        if (drawing.equals(original) || client.getNetworkHandler() == null || !ClientPlayNetworking.canSend(DrawingPayload.ID)) return;
        ClientPlayNetworking.send(new DrawingPayload(new DrawingEdit(hand == Hand.OFF_HAND, drawing).encode()));
    }
}
