package dev.skybloom.neoforge.client;

import dev.skybloom.DrawingBoard;
import dev.skybloom.DrawingEdit;
import dev.skybloom.neoforge.DrawingPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/** Shows a {@link DrawingBoard} and sends the drawing to the server when it closes, however it closes. */
final class DrawingScreen extends Screen {
    private final DrawingBoard board;
    private final String original;
    private final InteractionHand hand;

    DrawingScreen(String drawing, InteractionHand hand) {
        super(Component.translatable("drawing.skybloom.title"));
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

    @Override
    public void tick() {
        board.tick();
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
        if (board.press((int) Math.floor(x) - left(), (int) Math.floor(y) - top(), button)) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
        if (board.done()) onClose();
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
    public boolean keyPressed(int key, int scan, int modifiers) {
        return board.key(key, hasControlDown(), hasShiftDown()) || super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        String drawing = board.drawing();
        var connection = minecraft.getConnection();
        if (drawing.equals(original) || connection == null || !connection.hasChannel(DrawingPayload.TYPE)) return;
        PacketDistributor.sendToServer(new DrawingPayload(new DrawingEdit(hand == InteractionHand.OFF_HAND, drawing).encode()));
    }
}
