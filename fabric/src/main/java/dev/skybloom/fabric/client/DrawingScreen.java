package dev.skybloom.fabric.client;

import dev.skybloom.DrawingBoard;
import dev.skybloom.DrawingEdit;
import dev.skybloom.fabric.DrawingPayload;
import dev.skybloom.fabric.SkybloomItems;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** Shows a {@link DrawingBoard} and sends the drawing to the server when it closes, however it closes. */
final class DrawingScreen extends Screen {
    private final DrawingBoard board;
    /** Saved now and then, since dying or losing the connection closes the screen too late to do it. */
    private static final int SAVE_TICKS = 20;
    private String saved;
    private int ticks;
    private final Hand hand;

    DrawingScreen(String drawing, Hand hand) {
        super(Text.translatable("drawing.skybloom.title"));
        board = new DrawingBoard(drawing);
        saved = drawing;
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
        if (++ticks % SAVE_TICKS == 0 && board.changed(saved)) save();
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
        String name = GLFW.glfwGetKeyName(key, scan);
        boolean letter = name != null && name.length() == 1 && name.charAt(0) >= 'a' && name.charAt(0) <= 'z';
        return board.key(letter ? Character.toUpperCase(name.charAt(0)) : key, hasControlDown(), hasShiftDown()) || super.keyPressed(key, scan, modifiers);
    }

    @Override public boolean shouldPause() {
        return false;
    }

    @Override public void removed() {
        save();
    }

    private void save() {
        String drawing = board.drawing();
        if (drawing.equals(saved) || client.player == null || client.getNetworkHandler() == null || !ClientPlayNetworking.canSend(DrawingPayload.ID)) return;
        DrawingEdit edit = new DrawingEdit(hand == Hand.OFF_HAND, drawing);
        // Here too, so that nothing on this side still sees the old one until the server answers.
        SkybloomItems.draw(client.player, edit);
        ClientPlayNetworking.send(new DrawingPayload(edit.encode()));
        saved = drawing;
    }
}
