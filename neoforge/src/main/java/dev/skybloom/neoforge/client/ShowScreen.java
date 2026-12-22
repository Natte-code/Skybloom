package dev.skybloom.neoforge.client;

import dev.skybloom.ShowBoard;
import dev.skybloom.ShowMessage;
import dev.skybloom.neoforge.ShowPayload;
import dev.skybloom.neoforge.Shows;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** Shows a {@link ShowBoard} and passes its messages to and from the server. */
final class ShowScreen extends Screen {
    private final ShowBoard board;

    private ShowScreen(ShowMessage open) {
        super(Component.translatable("show.skybloom.title", open.show()));
        board = new ShowBoard(open, () -> Minecraft.getInstance().player == null ? null : Shows.held(Minecraft.getInstance().player));
    }

    static void receive(Minecraft client, ShowPayload payload) {
        ShowMessage message;
        try {
            message = ShowMessage.decode(payload.data(), ShowMessage.MAX_FROM_SERVER);
        } catch (IllegalArgumentException e) {
            return;
        }
        // Opened again while it is open: closing the old one would tell the server that the player left.
        if (client.screen instanceof ShowScreen screen && screen.board.name().equals(message.show())) screen.board.receive(message);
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
        var connection = minecraft.getConnection();
        if (connection != null && connection.hasChannel(ShowPayload.EDIT)) PacketDistributor.sendToServer(new ShowPayload(ShowPayload.EDIT, message.encode()));
    }

    @Override
    public void tick() {
        board.tick();
        send();
        if (board.closed()) onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.pose().pushPose();
        graphics.pose().translate(left(), top(), 0);
        board.paint(new Painter(graphics, font), mouseX - left(), mouseY - top(), minecraft.getTimer().getGameTimeDeltaPartialTick(true));
        graphics.pose().popPose();
        List<Component> lines = board.tooltip(mouseX - left(), mouseY - top()).stream().<Component>map(Painter::text).toList();
        if (!lines.isEmpty()) graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (board.press((int) Math.floor(x) - left(), (int) Math.floor(y) - top(), button, hasShiftDown())) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        board.drag((int) Math.floor(x) - left(), (int) Math.floor(y) - top());
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        board.release();
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double sideways, double up) {
        // Shift turns the wheel sideways on some systems.
        board.scroll((int) Math.floor(x) - left(), (int) Math.floor(y) - top(), up != 0 ? up : sideways, hasControlDown(), hasShiftDown());
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        String name = GLFW.glfwGetKeyName(key, scan);
        boolean letter = name != null && name.length() == 1 && name.charAt(0) >= 'a' && name.charAt(0) <= 'z';
        return board.key(letter ? Character.toUpperCase(name.charAt(0)) : key, hasControlDown(), hasShiftDown()) || super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        return board.type(c);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        send();
        send(new ShowMessage(ShowMessage.Kind.CLOSE, board.name()));
    }
}
