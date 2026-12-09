package com.hyrostudio.hyromenus.client.screen;

import com.hyrostudio.hyromenus.ServerLogic;
import com.hyrostudio.hyromenus.client.ClientData;
import com.hyrostudio.hyromenus.client.ClientEvents;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import com.hyrostudio.hyromenus.HyroMenus;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** Menu principal (tecla G): Misiones y Cambios de dificultad (las recetas se quitaron en la 1.2.0). */
public class MainMenuScreen extends HyroScreen {
    private static final String[] NAMES = {"Misiones", "Cambios", "Calendario", "Vidas"};
    /** Iconos dibujados por HyroStudio (textures/gui/icon_*.png, 256x256). */
    private static final ResourceLocation[] ICONS = {
            ResourceLocation.fromNamespaceAndPath(HyroMenus.MODID, "textures/gui/icon_misiones.png"),
            ResourceLocation.fromNamespaceAndPath(HyroMenus.MODID, "textures/gui/icon_cambios.png"),
            ResourceLocation.fromNamespaceAndPath(HyroMenus.MODID, "textures/gui/icon_calendario.png"),
            ResourceLocation.fromNamespaceAndPath(HyroMenus.MODID, "textures/gui/icon_vidas.png")};

    public MainMenuScreen() {
        super(Component.literal("Menú"), null);
    }

    @Override
    protected void init() {
        super.init();
        send(ServerLogic.ACTION_SYNC, "");
    }

    @Override protected String titleText() { return ClientData.text("main_title", "Menú"); }
    @Override protected String subtitle() { return ClientData.text("main_subtitle", "Elige una categoría"); }
    @Override protected String footer() {
        return ClientData.op ? "" : ClientData.text("main_footer", "Selecciona una categoría para abrirla");
    }

    // ---- interruptores solo para admins (OP)
    private static final String[] TOGGLE_KEYS = {"auto", "missions", "lives", "pvp"};

    private Rect toggleRect(int i) {
        int[][] x = {{200, 500}, {520, 820}, {840, 1140}, {1160, 1460}};
        return rect(x[i][0], 868, x[i][1], 935);
    }

    private boolean toggleOn(int i) {
        return switch (i) {
            case 0 -> ClientData.changesAuto;
            case 1 -> ClientData.missionsEnabled;
            case 2 -> ClientData.livesEnabled;
            default -> ClientData.pvpAuto;
        };
    }

    private String toggleText(int i) {
        // el color ya dice si esta encendido (verde) o apagado (rojo)
        String name = switch (i) { case 0 -> "Cambios"; case 1 -> "Misiones"; case 2 -> "Vidas"; default -> "PvP"; };
        return name + (toggleOn(i) ? " ✔" : " ✘");
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        if (!ClientData.op || !ClientData.loaded) return;
        for (int i = 0; i < 4; i++) {
            Rect r = toggleRect(i);
            boolean on = toggleOn(i), hov = r.contains(mouseX, mouseY);
            drawBox(g, r, hov ? C_CYAN : on ? C_GREEN : C_RED, C_CARD);
            drawCentered(g, toggleText(i), r.cx(), r.cy(), boxScale(r), hov ? C_CYAN : on ? C_GREEN : C_RED);
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (ClientData.op && ClientData.loaded) {
            for (int i = 0; i < 4; i++) {
                if (toggleRect(i).contains(mx, my)) {
                    click();
                    send(ServerLogic.ACTION_TOGGLE, TOGGLE_KEYS[i]);
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }
    /** true mientras se espera a que el jugador pulse la nueva tecla. */
    private boolean waitingKey = false;

    @Override protected String info() {
        if (waitingKey) return "Pulsa cualquier tecla...  (ESC = cancelar)";
        return "Tecla: " + ClientEvents.OPEN_MENU.getTranslatedKeyMessage().getString() + " (clic para cambiar)";
    }

    @Override protected boolean isInfoClickable() { return true; }

    @Override protected void clickInfo() { waitingKey = true; }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (waitingKey) {
            waitingKey = false;
            if (keyCode != GLFW.GLFW_KEY_ESCAPE) {
                ClientEvents.OPEN_MENU.setKey(InputConstants.getKey(keyCode, scanCode));
                KeyMapping.resetMapping();
                minecraft.options.save();
                ClientData.message = "Ahora el menú se abre con: " + ClientEvents.OPEN_MENU.getTranslatedKeyMessage().getString();
                ClientData.messageOk = true;
                ClientData.messageTime = net.minecraft.Util.getMillis();
            }
            return true;
        }
        // la misma tecla del menu tambien lo cierra
        if (ClientEvents.OPEN_MENU.matches(keyCode, scanCode)) {
            minecraft.setScreen(null);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
    @Override protected int itemCount() { return 4; }
    @Override protected boolean paged() { return false; }

    @Override
    protected Rect cardRect(int slot) {
        // tres tarjetas: misiones, cambios y calendario
        int[][] x = {{160, 460}, {480, 780}, {800, 1100}, {1120, 1420}};
        return rect(x[slot][0], 260, x[slot][1], 820);
    }

    @Override
    protected Rect artRect(Rect r) {
        int x0 = r.x() + Math.round(r.w() * 0.08f), x1 = r.x() + Math.round(r.w() * 0.92f);
        int y0 = r.y() + Math.round(r.h() * 0.04f), y1 = r.y() + Math.round(r.h() * 0.80f);
        return new Rect(x0, y0, x1 - x0, y1 - y0);
    }

    @Override
    protected float labelScale(Rect r) {
        return Math.max(1f, Math.min(3f, r.w() * 0.10f / 9f));
    }

    @Override
    protected void drawLabel(GuiGraphics g, Rect r, String text, int color) {
        float s = labelScale(r);
        drawCenteredFit(g, text, r.cx(), r.y() + Math.round(r.h() * 0.90f), s, Math.round(r.w() * 0.88f), color);
    }

    private String stat(int i) {
        if (!ClientData.loaded) return "";
        return switch (i) {
            case 0 -> {
                if (!ClientData.missionsEnabled) yield "Desactivadas";
                long ready = ClientData.MISSIONS.stream().filter(m -> m.complete() && !m.claimed()).count();
                long done = ClientData.MISSIONS.stream().filter(ClientData.Mission::claimed).count();
                yield ready > 0 ? "¡" + ready + " listas!" : done + "/" + ClientData.MISSIONS.size() + " hechas";
            }
            case 1 -> ClientData.changesActive + " activos";
            case 2 -> {
                int dia = com.hyrostudio.hyromenus.client.ClientEvento.num("dia", 0);
                yield dia > 0 ? "Día " + dia + " de 7" : "Los 7 días";
            }
            default -> {
                int v = com.hyrostudio.hyromenus.client.ClientEvento.num("vidas", 3);
                yield v + (v == 1 ? " vida" : " vidas");
            }
        };
    }

    @Override
    protected void renderCard(GuiGraphics g, int i, Rect r, boolean hovered) {
        drawCardFrame(g, r, hovered ? C_CYAN : C_BORDER);
        Rect art = artRect(r);
        // icono: ocupa casi todo el panel; al pasar el raton crece un poco
        int size = Math.round(Math.min(art.w() * 0.94f, art.h() * 0.80f) * (hovered ? 1.04f : 1f));
        int ix = art.cx() - size / 2, iy = art.y() + Math.round(art.h() * 0.40f) - size / 2;
        RenderSystem.enableBlend();
        g.blit(ICONS[i], ix, iy, size, size, 0, 0, 256, 256, 256, 256);
        RenderSystem.disableBlend();
        String st = stat(i);
        int color = i == 0 && st.startsWith("¡") ? C_GREEN : i == 1 ? C_RED : i >= 2 ? 0xFFFFC21A : C_SUB;
        float ss = Math.max(0.75f, Math.min(1.6f, art.w() / 130f));
        drawCenteredFit(g, st, art.cx(), art.y() + art.h() - Math.round(art.h() * 0.1f), ss, Math.round(art.w() * 0.92f), color);
        drawLabel(g, r, NAMES[i], hovered ? C_CYAN : C_TEXT);
    }

    @Override
    protected void cardTooltip(int i, List<Component> lines) {
        switch (i) {
            case 0 -> lines.add(Component.literal(ClientData.missionsEnabled ? "Completa misiones y gana recompensas" : "§cLas misiones están desactivadas"));
            case 1 -> lines.add(Component.literal("§cCambios de dificultad activos"));
            case 2 -> lines.add(Component.literal("§6Calendario del evento: los 7 días"));
            default -> lines.add(Component.literal("§6Vidas de todos: quién sigue vivo y quién está eliminado"));
        }
    }

    @Override
    protected void clickCard(int i, int button) {
        switch (i) {
            case 0 -> minecraft.setScreen(new MissionsScreen(this));
            case 1 -> minecraft.setScreen(new ChangesScreen(this));
            case 2 -> send(com.hyrostudio.hyromenus.evento.EventoAcciones.ABRIR, "calendario");
            default -> send(com.hyrostudio.hyromenus.evento.EventoAcciones.ABRIR, "vidas");
        }
    }

    @Override
    public void onClose() {
        minecraft.setScreen(null);
    }
}
