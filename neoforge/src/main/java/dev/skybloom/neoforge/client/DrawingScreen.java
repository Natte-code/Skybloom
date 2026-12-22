package dev.skybloom.neoforge.client;

import dev.skybloom.DrawingBoard;
import dev.skybloom.DrawingEdit;
import dev.skybloom.neoforge.DrawingPayload;
import dev.skybloom.neoforge.SkybloomItems;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** Shows a {@link DrawingBoard} and sends the drawing to the server when it closes, however it closes. */
final class DrawingScreen extends Screen {
    private final DrawingBoard board;
    /** Saved now and then, since dying or losing the connection closes the screen too late to do it. */
    private static final int SAVE_TICKS = 20;
    private String saved;
    private int ticks;
    private final InteractionHand hand;

    DrawingScreen(String drawing, InteractionHand hand) {
        super(Component.translatable("drawing.skybloom.title"));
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

    @Override
    public void tick() {
        board.tick();
        if (++ticks % SAVE_TICKS == 0 && board.changed(saved)) save();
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
        String name = GLFW.glfwGetKeyName(key, scan);
        boolean letter = name != null && name.length() == 1 && name.charAt(0) >= 'a' && name.charAt(0) <= 'z';
        return board.key(letter ? Character.toUpperCase(name.charAt(0)) : key, hasControlDown(), hasShiftDown()) || super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        save();
    }

    private void save() {
        String drawing = board.drawing();
        var connection = minecraft.getConnection();
        if (drawing.equals(saved) || minecraft.player == null || connection == null || !connection.hasChannel(DrawingPayload.TYPE)) return;
        DrawingEdit edit = new DrawingEdit(hand == InteractionHand.OFF_HAND, drawing);
        // Here too, so that nothing on this side still sees the old one until the server answers.
        SkybloomItems.draw(minecraft.player, edit);
        PacketDistributor.sendToServer(new DrawingPayload(edit.encode()));
        saved = drawing;
    }
}
