package com.hyrostudio.hyromenus.client.screen;

import com.hyrostudio.hyromenus.HyroMenus;
import com.hyrostudio.hyromenus.client.ClientData;
import com.hyrostudio.hyromenus.network.ActionPayload;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * Base de todos los menus: dibuja el marco de la imagen (textura frame.png), el titulo en la placa,
 * la caja de informacion, la X de cerrar, las tarjetas y la paginacion.
 * Las coordenadas de diseno estan en pixeles de la imagen original (1661 x 978).
 */
public abstract class HyroScreen extends Screen {
    public static final ResourceLocation FRAME = ResourceLocation.fromNamespaceAndPath(HyroMenus.MODID, "textures/gui/frame.png");
    protected static final int TEX_FILE_W = 1024, TEX_FILE_H = 603;
    protected static final float DW = 1661f, DH = 978f;

    // colores sacados de la imagen
    public static final int C_BORDER = 0xFFB7BED2, C_BORDER_DARK = 0xFF383E51, C_CARD = 0xFF171C20, C_ART = 0xFF1B2126,
            C_CYAN = 0xFF22E5E8, C_TEXT = 0xFFEFEFEF, C_SUB = 0xFFABB5BC, C_GREEN = 0xFF55FF7F, C_RED = 0xFFFF5555,
            C_GOLD = 0xFFFFC94A, C_GRAY = 0xFF6E7780;

    // columnas y filas de las tarjetas de la imagen
    protected static final int[][] COLS = {{85, 563}, {587, 1065}, {1090, 1568}};
    protected static final int[][] ROWS = {{233, 523}, {551, 841}};
    protected static final int PER_PAGE = 6;
    /** Tamaño del menú respecto a la pantalla: 0.65 (35 % más pequeño) y otro 30 % menos = 0.455. */
    public static final float SIZE = 0.455f;

    // zona visible de las tarjetas (en unidades de la imagen) y salto entre filas
    protected static final float VIEW_TOP = 233, VIEW_BOT = 841, ROW_STEP = 318, CARD_H = 290;
    protected static final float BAR_X0 = 1577, BAR_X1 = 1585;

    protected final Screen parent;
    protected int px, py, pw, ph;
    /** Desplazamiento actual (animado) y al que se quiere llegar, en unidades de la imagen. */
    protected float scroll = 0, scrollTarget = 0;
    private long lastFrame = 0;
    private boolean draggingBar = false;
    private final List<Component> tooltip = new ArrayList<>();

    protected HyroScreen(Component title, Screen parent) {
        super(title);
        this.parent = parent;
    }

    public record Rect(int x, int y, int w, int h) {
        public boolean contains(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
        public int cx() { return x + w / 2; }
        public int cy() { return y + h / 2; }
    }

    @Override
    protected void init() {
        float aspect = DW / DH;
        // 35 % + 30 % más pequeño que la pantalla completa
        pw = (int) (Math.min(width - 8, (height - 8) * aspect) * SIZE);
        pw = Math.max(pw, Math.min(width - 8, 260)); // nunca tan pequeño que no se pueda leer
        ph = (int) (pw / aspect);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
    }

    public void onDataUpdated() {
        scrollTarget = clampScroll(scrollTarget);
        scroll = Math.min(scroll, maxScroll());
    }

    // ------------------------------------------------------------------ desplazamiento suave

    public float debugScroll() { return scroll; }
    public float debugMaxScroll() { return maxScroll(); }

    protected int rows() { return (itemCount() + 2) / 3; }

    protected float maxScroll() { return Math.max(0, (rows() - 2) * ROW_STEP); }

    protected float clampScroll(float v) { return Math.max(0, Math.min(maxScroll(), v)); }

    /** Mueve la lista hasta que se vea la tarjeta index (instant = sin animación). */
    protected void scrollTo(int index, boolean instant) {
        scrollTarget = clampScroll((index / 3) * ROW_STEP);
        if (instant) scroll = scrollTarget;
    }

    private void animateScroll() {
        long now = Util.getNanos();
        float dt = lastFrame == 0 ? 0 : Math.min(0.1f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        scrollTarget = clampScroll(scrollTarget);
        float diff = scrollTarget - scroll;
        if (Math.abs(diff) < 0.5f) scroll = scrollTarget;
        else scroll += diff * (1f - (float) Math.exp(-dt * 14f));
    }

    /** Tarjeta index en su posición actual de la lista (con el desplazamiento aplicado). */
    protected Rect listCardRect(int index) {
        if (!paged()) return cardRect(index);
        int c = index % 3, r = index / 3;
        float y0 = VIEW_TOP + r * ROW_STEP - scroll;
        return rect(COLS[c][0], y0, COLS[c][1], y0 + CARD_H);
    }

    protected Rect viewRect() { return rect(COLS[0][0] - 4, VIEW_TOP - 4, COLS[2][1] + 4, VIEW_BOT + 4); }

    private boolean cardVisible(Rect r) {
        Rect v = viewRect();
        return r.y() + r.h() > v.y() && r.y() < v.y() + v.h();
    }

    private boolean mouseOnCard(int index, double mx, double my) {
        Rect r = listCardRect(index);
        return r.contains(mx, my) && (!paged() || viewRect().contains(mx, my));
    }

    protected Rect barTrack() { return rect(BAR_X0, VIEW_TOP, BAR_X1, VIEW_BOT); }

    private Rect barThumb() {
        Rect t = barTrack();
        float view = VIEW_BOT - VIEW_TOP, content = view + maxScroll();
        int h = Math.max(8, Math.round(t.h() * view / content));
        int y = t.y() + Math.round((t.h() - h) * (maxScroll() == 0 ? 0 : scroll / maxScroll()));
        return new Rect(t.x(), y, t.w(), h);
    }

    private void dragBarTo(double my) {
        Rect t = barTrack(), th = barThumb();
        float f = (float) ((my - t.y() - th.h() / 2.0) / Math.max(1, t.h() - th.h()));
        scrollTarget = clampScroll(f * maxScroll());
        scroll = scrollTarget;
    }

    // ------------------------------------------------------------------ geometria

    protected int sx(float x) { return px + Math.round(x * pw / DW); }
    protected int sy(float y) { return py + Math.round(y * ph / DH); }

    protected Rect rect(float x0, float y0, float x1, float y1) {
        return new Rect(sx(x0), sy(y0), sx(x1) - sx(x0), sy(y1) - sy(y0));
    }

    protected Rect cardRect(int slot) {
        int c = slot % 3, r = slot / 3;
        return rect(COLS[c][0], ROWS[r][0], COLS[c][1], ROWS[r][1]);
    }

    protected Rect infoBox() { return rect(1135, 100, 1553, 141); }
    protected Rect closeBox() { return rect(1576, 100, 1630, 141); }
    protected Rect backBox() { return rect(125, 100, 360, 141); }
    protected Rect prevBox() { return rect(95, 880, 330, 925); }
    protected Rect nextBox() { return rect(1335, 880, 1570, 925); }

    // ------------------------------------------------------------------ lo que define cada pantalla

    protected abstract String subtitle();
    protected abstract String footer();
    protected abstract String info();
    protected abstract int itemCount();
    protected abstract void renderCard(GuiGraphics g, int index, Rect r, boolean hovered);
    protected abstract void clickCard(int index, int button);
    protected void cardTooltip(int index, List<Component> lines) {}
    protected boolean showBack() { return parent != null; }
    protected boolean paged() { return true; }
    protected void clickInfo() {}

    // ------------------------------------------------------------------ dibujo

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        RenderSystem.enableBlend();
        g.blit(FRAME, px, py, pw, ph, 0, 0, TEX_FILE_W, TEX_FILE_H, TEX_FILE_W, TEX_FILE_H);
        RenderSystem.disableBlend();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        tooltip.clear();

        // titulo en la placa
        Rect plate = rect(600, 40, 1050, 107);
        float ts = Math.max(1f, Math.min(3f, plate.h() * 0.55f / 9f));
        drawCentered(g, titleText(), plate.cx(), plate.cy(), ts, C_TEXT);

        // caja de informacion (como "Saldo")
        Rect info = infoBox();
        String infoText = info();
        boolean infoHover = info.contains(mouseX, mouseY) && isInfoClickable();
        drawLeft(g, infoText, info.x() + Math.max(4, info.h() / 3), info.cy(), boxScale(info), infoHover ? C_CYAN : C_TEXT,
                info.w() - info.h() / 2);

        // X de cerrar
        Rect close = closeBox();
        drawCentered(g, "x", close.cx(), close.cy() - 1, boxScale(close), close.contains(mouseX, mouseY) ? C_CYAN : C_TEXT);

        // volver
        if (showBack()) {
            Rect back = backBox();
            boolean hov = back.contains(mouseX, mouseY);
            drawBox(g, back, hov ? C_CYAN : C_BORDER, C_CARD);
            drawCentered(g, "◀ Volver", back.cx(), back.cy(), boxScale(back), hov ? C_CYAN : C_TEXT);
        }

        // subtitulo o mensaje del servidor
        long age = Util.getMillis() - ClientData.messageTime;
        float subScale = Math.max(1f, Math.min(2f, ph / 330f));
        if (!ClientData.message.isEmpty() && age < 3500) {
            drawCentered(g, ClientData.message, sx(824), sy(185), subScale, ClientData.messageOk ? C_GREEN : C_RED);
        } else {
            drawCentered(g, subtitle(), sx(824), sy(185), subScale, C_SUB);
        }

        // tarjetas
        if (!ClientData.loaded) {
            drawCentered(g, "Cargando...", sx(824), sy(530), subScale, C_SUB);
        } else if (!paged()) {
            for (int index = 0; index < Math.min(itemCount(), PER_PAGE); index++) {
                Rect r = cardRect(index);
                boolean hov = r.contains(mouseX, mouseY);
                renderCard(g, index, r, hov);
                if (hov) cardTooltip(index, tooltip);
            }
        } else {
            animateScroll();
            Rect v = viewRect();
            g.enableScissor(v.x(), v.y(), v.x() + v.w(), v.y() + v.h());
            for (int index = 0; index < itemCount(); index++) {
                Rect r = listCardRect(index);
                if (!cardVisible(r)) continue;
                boolean hov = mouseOnCard(index, mouseX, mouseY);
                renderCard(g, index, r, hov);
                if (hov) cardTooltip(index, tooltip);
            }
            g.disableScissor();
            // barra de desplazamiento
            if (maxScroll() > 0) {
                Rect t = barTrack(), th = barThumb();
                g.fill(t.x(), t.y(), t.x() + t.w(), t.y() + t.h(), 0x66000000);
                boolean hb = draggingBar || t.contains(mouseX, mouseY);
                g.fill(th.x(), th.y(), th.x() + th.w(), th.y() + th.h(), hb ? C_CYAN : C_BORDER);
            }
        }

        // botones para subir / bajar
        int pages = pages();
        if (paged() && maxScroll() > 0) {
            Rect prev = prevBox(), next = nextBox();
            if (scrollTarget > 0) {
                boolean h = prev.contains(mouseX, mouseY);
                drawBox(g, prev, h ? C_CYAN : C_BORDER, C_CARD);
                drawCentered(g, "▲ Subir", prev.cx(), prev.cy(), boxScale(prev), h ? C_CYAN : C_TEXT);
            }
            if (scrollTarget < maxScroll()) {
                boolean h = next.contains(mouseX, mouseY);
                drawBox(g, next, h ? C_CYAN : C_BORDER, C_CARD);
                drawCentered(g, "Bajar ▼", next.cx(), next.cy(), boxScale(next), h ? C_CYAN : C_TEXT);
            }
        }

        // pie
        String foot = footer();
        if (paged() && pages > 1) foot = "Página " + currentPage() + "/" + pages + "  ·  " + foot;
        float fs = Math.max(0.75f, Math.min(1.5f, ph / 420f));
        drawCentered(g, fit(foot, (int) ((sx(1320) - sx(345)) / fs)), sx(824), sy(903), fs, C_SUB);

        if (!tooltip.isEmpty()) g.renderComponentTooltip(font, tooltip, mouseX, mouseY);
    }

    protected boolean isInfoClickable() { return false; }

    protected String titleText() { return title.getString(); }

    protected int pages() {
        return Math.max(1, (itemCount() + PER_PAGE - 1) / PER_PAGE);
    }

    protected int currentPage() {
        if (scrollTarget >= maxScroll() && maxScroll() > 0) return pages();
        return Math.min(pages(), (int) (scrollTarget / (ROW_STEP * 2) + 0.5f) + 1);
    }

    protected float boxScale(Rect r) {
        return Math.max(0.75f, Math.min(2f, r.h() * 0.55f / 9f));
    }

    // ------------------------------------------------------------------ helpers de dibujo

    /** Marco de tarjeta igual al de la imagen: sombra, borde claro, fondo oscuro, panel de arte y esquina cian. */
    protected void drawCardFrame(GuiGraphics g, Rect r, int border) {
        g.fill(r.x() - 1, r.y() - 1, r.x() + r.w() + 1, r.y() + r.h() + 1, C_BORDER_DARK);
        g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), border);
        g.fill(r.x() + 1, r.y() + 1, r.x() + r.w() - 1, r.y() + r.h() - 1, C_CARD);
        Rect art = artRect(r);
        g.fill(art.x(), art.y(), art.x() + art.w(), art.y() + art.h(), C_ART);
        int k = Math.max(3, r.w() / 40);
        g.fill(art.x(), art.y(), art.x() + k * 2, art.y() + 1, C_CYAN);
        g.fill(art.x(), art.y(), art.x() + 1, art.y() + k, C_CYAN);
    }

    protected Rect artRect(Rect r) {
        int x0 = r.x() + Math.round(r.w() * 0.08f), x1 = r.x() + Math.round(r.w() * 0.92f);
        int y0 = r.y() + Math.round(r.h() * 0.045f), y1 = r.y() + Math.round(r.h() * 0.76f);
        return new Rect(x0, y0, x1 - x0, y1 - y0);
    }

    /** Escala del texto del nombre de la tarjeta (como "Bloques" en la imagen). */
    protected float labelScale(Rect r) {
        return Math.max(1f, Math.min(2.5f, r.h() * 0.11f / 9f));
    }

    protected void drawLabel(GuiGraphics g, Rect r, String text, int color) {
        float s = labelScale(r);
        int w = font.width(text), max = r.w() - 6;
        if (w > 0 && w * s > max) s = Math.max(s * 0.55f, max / (float) w);
        drawCentered(g, fit(text, (int) (max / s)), r.cx(), r.y() + Math.round(r.h() * 0.88f), s, color);
    }

    protected void drawBox(GuiGraphics g, Rect r, int border, int fill) {
        g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), border);
        g.fill(r.x() + 1, r.y() + 1, r.x() + r.w() - 1, r.y() + r.h() - 1, fill);
    }

    protected String fit(String text, int maxWidth) {
        if (font.width(text) <= maxWidth) return text;
        return font.plainSubstrByWidth(text, Math.max(0, maxWidth - font.width("..."))) + "...";
    }

    /** Centrado que se encoge para no pasar de maxWidth. */
    protected void drawCenteredFit(GuiGraphics g, String text, int cx, int cy, float scale, int maxWidth, int color) {
        int w = font.width(text);
        if (w > 0 && w * scale > maxWidth) scale = maxWidth / (float) w;
        drawCentered(g, text, cx, cy, scale, color);
    }

    protected void drawCentered(GuiGraphics g, String text, int cx, int cy, float scale, int color) {
        g.pose().pushPose();
        g.pose().translate(cx, cy - 4 * scale, 200);
        g.pose().scale(scale, scale, 1f);
        g.drawString(font, text, -font.width(text) / 2, 0, color, true);
        g.pose().popPose();
    }

    protected void drawLeft(GuiGraphics g, String text, int x, int cy, float scale, int color, int maxWidth) {
        // si no cabe, primero se encoge (hasta el 55%) y solo despues se recorta
        int w = font.width(text);
        if (w * scale > maxWidth && w > 0) scale = Math.max(scale * 0.55f, maxWidth / (float) w);
        String t = fit(text, (int) (maxWidth / scale));
        g.pose().pushPose();
        g.pose().translate(x, cy - 4 * scale, 200);
        g.pose().scale(scale, scale, 1f);
        g.drawString(font, t, 0, 0, color, true);
        g.pose().popPose();
    }

    /** Texto partido en varias lineas, centrado. Devuelve la altura usada. */
    /** Texto partido que cabe en un alto maximo: encoge la letra (hasta 0.45) antes de cortar lineas. */
    protected int drawWrappedFit(GuiGraphics g, String text, int cx, int y, int maxWidth, float scale, int color, int maxHeight) {
        if (maxHeight <= 0) return 0;
        float s = scale;
        while (s > 0.45f) {
            int n = font.split(Component.literal(text), (int) (maxWidth / s)).size();
            if (n * Math.round(10 * s) <= maxHeight) break;
            s -= 0.05f;
        }
        int lh = Math.max(1, Math.round(10 * s));
        return drawWrapped(g, text, cx, y, maxWidth, s, color, Math.max(1, maxHeight / lh));
    }

    protected int drawWrapped(GuiGraphics g, String text, int cx, int y, int maxWidth, float scale, int color, int maxLines) {
        var lines = font.split(Component.literal(text), (int) (maxWidth / scale));
        int lh = Math.round(10 * scale);
        int n = Math.min(maxLines, lines.size());
        for (int i = 0; i < n; i++) {
            var line = lines.get(i);
            g.pose().pushPose();
            g.pose().translate(cx, y + i * lh, 200);
            g.pose().scale(scale, scale, 1f);
            g.drawString(font, line, -font.width(line) / 2, 0, color, true);
            g.pose().popPose();
        }
        return n * lh;
    }

    /** Dibuja un item escalado (con su cantidad). size = tamaño final en pixeles de GUI. */
    protected void drawItem(GuiGraphics g, ItemStack stack, int x, int y, float size) {
        if (stack.isEmpty()) return;
        float s = size / 16f;
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(s, s, 1f);
        g.renderItem(stack, 0, 0);
        g.renderItemDecorations(font, stack, 0, 0);
        g.pose().popPose();
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        if (closeBox().contains(mx, my)) { click(); minecraft.setScreen(null); return true; }
        if (showBack() && backBox().contains(mx, my)) { click(); onClose(); return true; }
        if (isInfoClickable() && infoBox().contains(mx, my)) { click(); clickInfo(); return true; }
        if (paged() && maxScroll() > 0) {
            if (scrollTarget > 0 && prevBox().contains(mx, my)) { click(); scrollTarget = clampScroll(scrollTarget - ROW_STEP * 2); return true; }
            if (scrollTarget < maxScroll() && nextBox().contains(mx, my)) { click(); scrollTarget = clampScroll(scrollTarget + ROW_STEP * 2); return true; }
            if (barTrack().contains(mx, my) && button == 0) { draggingBar = true; dragBarTo(my); return true; }
        }
        if (ClientData.loaded) {
            int n = paged() ? itemCount() : Math.min(itemCount(), PER_PAGE);
            for (int index = 0; index < n; index++) {
                if (mouseOnCard(index, mx, my)) { click(); clickCard(index, button); return true; }
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (draggingBar) { dragBarTo(my); return true; }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        draggingBar = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        if (paged() && maxScroll() > 0) {
            // cada "clic" de la rueda baja media fila, con animación suave
            scrollTarget = clampScroll(scrollTarget - (float) scrollY * ROW_STEP * 0.5f);
            return true;
        }
        return super.mouseScrolled(mx, my, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (paged() && maxScroll() > 0) {
            if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN) { scrollTarget = clampScroll(scrollTarget + ROW_STEP * 0.5f); return true; }
            if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_UP) { scrollTarget = clampScroll(scrollTarget - ROW_STEP * 0.5f); return true; }
            if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_DOWN) { scrollTarget = clampScroll(scrollTarget + ROW_STEP * 2); return true; }
            if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_UP) { scrollTarget = clampScroll(scrollTarget - ROW_STEP * 2); return true; }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    protected void click() {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    public static void send(int action, String id) {
        PacketDistributor.sendToServer(new ActionPayload(action, id));
    }
}
