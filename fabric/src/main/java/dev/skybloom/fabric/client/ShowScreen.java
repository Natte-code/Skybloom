package dev.skybloom.fabric.client;

import dev.skybloom.ShowBoard;
import dev.skybloom.ShowMessage;
import dev.skybloom.fabric.ShowPayload;
import dev.skybloom.fabric.Shows;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** Shows a {@link ShowBoard} and passes its messages to and from the server. */
final class ShowScreen extends Screen {
    private final ShowBoard board;

    private ShowScreen(ShowMessage open) {
        super(Text.translatable("show.skybloom.title", open.show()));
        board = new ShowBoard(open, () -> MinecraftClient.getInstance().player == null ? null : Shows.held(MinecraftClient.getInstance().player));
    }

    static void receive(MinecraftClient client, ShowPayload payload) {
        ShowMessage message;
        try {
            message = ShowMessage.decode(payload.data(), ShowMessage.MAX_FROM_SERVER);
        } catch (IllegalArgumentException e) {
            return;
        }
        // Opened again while it is open: closing the old one would tell the server that the player left.
        if (client.currentScreen instanceof ShowScreen screen && screen.board.name().equals(message.show())) screen.board.receive(message);
        else if (message.kind() == ShowMessage.Kind.OPEN) client.setScreen(new ShowScreen(message));
    }

    private int left() {
        return (width - ShowBoard.WIDTH) / 2;
    }

    private int top() {
        return (height - ShowBoard.HEIGHT) / 2;
    }

    private void send() {
        for (ShowMessage message : board.outbox()) send(message);
    }

    private void send(ShowMessage message) {
        if (client.getNetworkHandler() != null && ClientPlayNetworking.canSend(ShowPayload.EDIT)) {
            ClientPlayNetworking.send(new ShowPayload(ShowPayload.EDIT, message.encode()));
        }
    }

    @Override public void tick() {
        board.tick();
        send();
        if (board.closed()) close();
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
        if (board.press((int) Math.floor(x) - left(), (int) Math.floor(y) - top(), button, hasShiftDown())) {
            client.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1));
        }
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

    @Override public boolean mouseScrolled(double x, double y, double sideways, double up) {
        // Shift turns the wheel sideways on some systems.
        board.scroll((int) Math.floor(x) - left(), (int) Math.floor(y) - top(), up != 0 ? up : sideways, hasControlDown(), hasShiftDown());
        return true;
    }

    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        String name = GLFW.glfwGetKeyName(key, scan);
        boolean letter = name != null && name.length() == 1 && name.charAt(0) >= 'a' && name.charAt(0) <= 'z';
        return board.key(letter ? Character.toUpperCase(name.charAt(0)) : key, hasControlDown(), hasShiftDown()) || super.keyPressed(key, scan, modifiers);
    }

    @Override public boolean charTyped(char c, int modifiers) {
        return board.type(c);
    }

    @Override public boolean shouldPause() {
        return false;
    }

    @Override public void removed() {
        send();
        send(new ShowMessage(ShowMessage.Kind.CLOSE, board.name()));
    }
}
