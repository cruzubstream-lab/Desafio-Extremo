package com.hyrostudio.hyromenus.client.screen;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.hyrostudio.hyromenus.client.ClientData;
import com.hyrostudio.hyromenus.client.ClientEvento;
import com.hyrostudio.hyromenus.evento.EventoAcciones;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Menu de bloqueos: dimensiones y objetos/crafteos bloqueados hasta cierto dia. */
public class BloqueosScreen extends Screen implements ClientEvento.Refrescable {
    private static final int POR_PAGINA = 8;
    private int pagina = 0;

    public BloqueosScreen() {
        super(Component.literal("Bloqueos"));
    }

    @Override
    public void refrescar() {
        rebuildWidgets();
    }

    private static void guardar(JsonObject o, int dia) {
        JsonObject n = o.deepCopy();
        n.addProperty("dia", Math.max(1, Math.min(99, dia)));
        HyroScreen.send(EventoAcciones.BLOQ_GUARDAR, n.toString());
    }

    private static String diaTxt(int d) {
        return d >= 99 ? "Nunca" : "Día " + d;
    }

    @Override
    protected void init() {
        JsonArray lista = ClientEvento.arr("desbloqueos");
        int paginas = Math.max(1, (lista.size() + POR_PAGINA - 1) / POR_PAGINA);
        if (pagina >= paginas) pagina = paginas - 1;
        int cx = width / 2, y = height / 2 - 90;
        for (int i = 0; i < POR_PAGINA; i++) {
            int idx = pagina * POR_PAGINA + i;
            if (idx >= lista.size()) break;
            JsonObject o = lista.get(idx).getAsJsonObject();
            int dia = o.has("dia") ? o.get("dia").getAsInt() : 99;
            int ry = y + 16 + i * 22;
            addRenderableWidget(Button.builder(Component.literal("-"), b -> guardar(o, dia >= 99 ? 7 : dia - 1)).bounds(cx + 40, ry, 20, 20).build());
            addRenderableWidget(Button.builder(Component.literal("+"), b -> guardar(o, dia >= 7 ? 99 : dia + 1)).bounds(cx + 112, ry, 20, 20).build());
            addRenderableWidget(Button.builder(Component.literal("§cX"), b -> HyroScreen.send(EventoAcciones.BLOQ_BORRAR, o.get("id").getAsString()))
                    .bounds(cx + 136, ry, 20, 20).build());
        }
        int by = y + 16 + POR_PAGINA * 22 + 6;
        addRenderableWidget(Button.builder(Component.literal("◀"), b -> { pagina = Math.max(0, pagina - 1); rebuildWidgets(); })
                .bounds(cx - 160, by, 20, 20).build());
        addRenderableWidget(Button.builder(Component.literal("▶"), b -> { pagina = Math.min(paginas - 1, pagina + 1); rebuildWidgets(); })
                .bounds(cx + 140, by, 20, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Bloquear objeto de la mano"), b -> {
            if (minecraft == null || minecraft.player == null) return;
            ItemStack mano = minecraft.player.getMainHandItem();
            if (mano.isEmpty()) return;
            JsonObject o = new JsonObject();
            o.addProperty("tipo", "item");
            o.addProperty("id", BuiltInRegistries.ITEM.getKey(mano.getItem()).toString());
            o.addProperty("nombre", mano.getHoverName().getString());
            guardar(o, 4);
        }).bounds(cx - 136, by, 136, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Bloquear esta dimensión"), b -> {
            if (minecraft == null || minecraft.level == null) return;
            JsonObject o = new JsonObject();
            o.addProperty("tipo", "dimension");
            o.addProperty("id", minecraft.level.dimension().location().toString());
            o.addProperty("nombre", minecraft.level.dimension().location().getPath());
            guardar(o, 4);
        }).bounds(cx + 2, by, 134, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Volver"), b -> HyroScreen.send(EventoAcciones.ABRIR, "staff"))
                .bounds(cx - 50, by + 24, 100, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        JsonArray lista = ClientEvento.arr("desbloqueos");
        int cx = width / 2, y = height / 2 - 90;
        g.fill(cx - 168, y - 14, cx + 168, y + 16 + POR_PAGINA * 22 + 54, 0x66000000);
        g.drawCenteredString(font, "§6§lBLOQUEOS §7— se desbloquean solos al llegar a su día (hoy: día "
                + ClientEvento.num("diaAlcanzado", 0) + ")", cx, y - 6, 0xFFFFFFFF);
        int alcanzado = ClientEvento.num("diaAlcanzado", 0);
        for (int i = 0; i < POR_PAGINA; i++) {
            int idx = pagina * POR_PAGINA + i;
            if (idx >= lista.size()) break;
            JsonObject o = lista.get(idx).getAsJsonObject();
            int ry = y + 16 + i * 22;
            boolean dim = "dimension".equals(o.has("tipo") ? o.get("tipo").getAsString() : "");
            String id = o.get("id").getAsString();
            if (!dim) g.renderItem(ClientData.icon(id, ""), cx - 160, ry + 2);
            String nombre = o.has("nombre") ? o.get("nombre").getAsString() : id;
            int dia = o.has("dia") ? o.get("dia").getAsInt() : 99;
            boolean abierto = dia <= alcanzado;
            g.drawString(font, (dim ? "§b[Dimensión] §f" : "§f") + nombre, cx - 140, ry + 6, 0xFFFFFFFF, true);
            g.drawCenteredString(font, (abierto ? "§a" : "§c") + diaTxt(dia), cx + 86, ry + 6, 0xFFFFFFFF);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
