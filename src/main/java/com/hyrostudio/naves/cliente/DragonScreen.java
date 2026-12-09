package com.hyrostudio.naves.cliente;

import com.hyrostudio.naves.dragon.DragonAccionPayload;
import com.hyrostudio.naves.dragon.DragonEntity;
import com.hyrostudio.naves.dragon.TipoDragon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

/** Menú RPG del dragón (Shift + clic derecho, solo el dueño). Se actualiza en vivo con los datos del dragón. */
public class DragonScreen extends Screen {
    private static final int W = 380, H = 236;
    private static final int FONDO = 0xF0140A0C, BORDE = 0xFF8B1A1A, ORO = 0xFFF2C21A, TEXTO = 0xFFE8DCC8, GRIS = 0xFF9A8A80;
    private static final String[] PESTANAS = {"General", "Habilidades", "Sig. nivel", "Alimentación", "Comportamiento"};
    public static int pestana = 0;

    private final DragonEntity d;
    private int x0, y0;
    private EditBox nombre;

    public DragonScreen(DragonEntity d) {
        super(Component.literal("Dragón"));
        this.d = d;
    }

    public static void abrir(DragonEntity d) {
        Minecraft.getInstance().setScreen(new DragonScreen(d));
    }

    public DragonEntity dragon() { return d; }

    private void enviar(int accion, String texto) {
        PacketDistributor.sendToServer(new DragonAccionPayload(d.getId(), accion, texto == null ? "" : texto));
    }

    @Override
    protected void init() {
        x0 = (width - W) / 2;
        y0 = (height - H) / 2;
        int bx = x0 + 128;
        for (int i = 0; i < PESTANAS.length; i++) {
            final int idx = i;
            int w = i == 4 ? 60 : i == 3 ? 52 : 46;
            addRenderableWidget(Button.builder(Component.literal((pestana == i ? "§6" : "§7") + PESTANAS[i]), b -> {
                pestana = idx;
                rebuildWidgets();
            }).bounds(bx, y0 + 22, w, 16).build());
            bx += w + 2;
        }
        int cx = x0 + 130, cy = y0 + 44;
        if (pestana == 3) {
            addRenderableWidget(Button.builder(Component.literal("§aEntregar del inventario"), b -> enviar(0, ""))
                    .bounds(cx, cy + 100, 150, 18).build());
        } else if (pestana == 4) {
            addRenderableWidget(Button.builder(Component.literal(d.isOrderedToSit() ? "Levantarse y seguirme" : "Sentarse aquí"), b -> {
                enviar(1, "");
                rebuildWidgetsLuego = 4;
            }).bounds(cx, cy, 120, 18).build());
            addRenderableWidget(Button.builder(Component.literal("Pasajeros: " + (d.aceptaPasajeros() ? "§aSí" : "§cNo")), b -> {
                enviar(2, "");
                rebuildWidgetsLuego = 4;
            }).bounds(cx + 124, cy, 110, 18).build());
            nombre = new EditBox(font, cx, cy + 24, 150, 18, Component.literal("Nombre"));
            nombre.setMaxLength(24);
            nombre.setValue(d.nombre());
            addRenderableWidget(nombre);
            addRenderableWidget(Button.builder(Component.literal("Renombrar"), b -> enviar(3, nombre.getValue()))
                    .bounds(cx + 154, cy + 24, 80, 18).build());
        }
        addRenderableWidget(Button.builder(Component.literal("Cerrar"), b -> onClose()).bounds(x0 + W - 58, y0 + H - 22, 50, 16).build());
    }

    private int rebuildWidgetsLuego = 0;

    @Override
    public void tick() {
        if (!d.isAlive() || d.isRemoved() || minecraft.player == null || minecraft.player.distanceToSqr(d) > 40 * 40) {
            onClose();
            return;
        }
        if (rebuildWidgetsLuego > 0 && --rebuildWidgetsLuego == 0) {
            String n = nombre != null ? nombre.getValue() : null;
            rebuildWidgets();
            if (n != null && nombre != null) nombre.setValue(n);
        }
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        super.renderBackground(g, mx, my, pt);
        g.fill(x0, y0, x0 + W, y0 + H, FONDO);
        g.renderOutline(x0, y0, W, H, BORDE);
        g.renderOutline(x0 + 1, y0 + 1, W - 2, H - 2, 0x80F2C21A);
        g.fill(x0 + 6, y0 + 22, x0 + 122, y0 + H - 6, 0xC0200C10);
        g.renderOutline(x0 + 6, y0 + 22, 116, H - 28, BORDE);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        TipoDragon t = d.tipo();
        g.drawString(font, "§l" + d.nombre(), x0 + 8, y0 + 7, 0xFF000000 | t.color);
        String sub = t.raza + " · Nivel " + d.nivel();
        g.drawString(font, sub, x0 + W - 8 - font.width(sub), y0 + 7, ORO);
        // modelo 3D
        InventoryScreen.renderEntityInInventoryFollowsMouse(g, x0 + 8, y0 + 26, x0 + 120, y0 + H - 34, 26, 0.0625F, mx, my, d);
        g.drawCenteredString(font, d.isOrderedToSit() ? "§7(sentado)" : d.volando() ? "§b(volando)" : "§7(siguiéndote)", x0 + 64, y0 + H - 18, TEXTO);
        int cx = x0 + 130, cy = y0 + 44;
        switch (pestana) {
            case 0 -> general(g, cx, cy);
            case 1 -> habilidades(g, cx, cy);
            case 2 -> siguiente(g, cx, cy);
            case 3 -> alimentacion(g, cx, cy);
            default -> comportamiento(g, cx, cy);
        }
    }

    private void fila(GuiGraphics g, int x, int y, String k, String v) {
        g.drawString(font, k, x, y, GRIS);
        g.drawString(font, v, x + 70, y, TEXTO);
    }

    private void barra(GuiGraphics g, int x, int y, int w, float f, int color) {
        f = Math.max(0, Math.min(1, f));
        g.fill(x, y, x + w, y + 6, 0xFF2A1A1A);
        g.fill(x, y, x + (int) (w * f), y + 6, color);
        g.renderOutline(x - 1, y - 1, w + 2, 8, 0xFF5A2A2A);
    }

    private void general(GuiGraphics g, int x, int y) {
        TipoDragon t = d.tipo();
        int n = d.nivel();
        fila(g, x, y, "Nombre", d.nombre());
        fila(g, x, y + 12, "Raza", t.raza);
        fila(g, x, y + 24, "Tipo", t.tipo);
        fila(g, x, y + 36, "Género", d.hembra() ? "Hembra ♀" : "Macho ♂");
        fila(g, x, y + 48, "Nivel", n + " / " + TipoDragon.NIVEL_MAX);
        int desde = TipoDragon.XP_NIVEL[n - 1];
        int hasta = n < TipoDragon.NIVEL_MAX ? TipoDragon.XP_NIVEL[n] : desde;
        fila(g, x, y + 60, "Experiencia", n < TipoDragon.NIVEL_MAX ? d.xp() + " / " + hasta : d.xp() + " (máximo)");
        barra(g, x + 70, y + 71, 160, n < TipoDragon.NIVEL_MAX ? (d.xp() - desde) / (float) Math.max(1, hasta - desde) : 1F, 0xFF4AD04A);
        fila(g, x, y + 80, "Vida", (int) Math.ceil(d.getHealth()) + " / " + (int) d.getMaxHealth());
        barra(g, x + 70, y + 91, 160, d.getHealth() / d.getMaxHealth(), 0xFFD03A3A);
        fila(g, x, y + 100, "Hambre", d.hambre() + " / " + DragonEntity.HAMBRE_MAX);
        barra(g, x + 70, y + 111, 160, d.hambre() / (float) DragonEntity.HAMBRE_MAX, 0xFFE8A040);
        fila(g, x, y + 120, "Dueño", d.duenoNombre());
        g.drawString(font, "§6Mientras estés a su lado §7(" + TipoDragon.radioAura(n) + " bloques):", x, y + 136, TEXTO);
        g.drawString(font, "§a✦ " + t.efecto1Nombre + (n >= 7 ? " II" : " I") + "  §a✦ " + t.efecto2Nombre + (n >= 11 ? " II" : " I"), x, y + 148, TEXTO);
        if (d.hambre() <= 0) g.drawString(font, "§c¡Tiene hambre! Sin comida no da efectos.", x, y + 160, TEXTO);
    }

    private record Hab(int nivel, ItemStack icono, String nombre, String desc) {}

    private Hab[] habs() {
        TipoDragon t = d.tipo();
        int n = d.nivel();
        return new Hab[]{
                new Hab(1, new ItemStack(Items.GOLDEN_APPLE), "Aura de " + t.tipo, t.efecto1Nombre + " + " + t.efecto2Nombre + " infinitos cerca"),
                new Hab(2, new ItemStack(Items.SADDLE), "Montura y vuelo", "2 jinetes · Espacio sube · Ctrl baja"),
                new Hab(3, new ItemStack(Items.BLAZE_POWDER), "Aliento " + t.tipo, String.format("%.1f", TipoDragon.alientoDanio(Math.max(3, n))) + " daño, " + t.alientoTexto + " · 3 s"),
                new Hab(5, new ItemStack(Items.SHIELD), "Escamas duras", "-20% de daño recibido"),
                new Hab(7, new ItemStack(Items.GLOWSTONE_DUST), "Aura potenciada", t.efecto1Nombre + " sube a nivel II"),
                new Hab(10, new ItemStack(Items.GOAT_HORN), "Rugido", "Debilita a quien te ataque · 20 s"),
                new Hab(11, new ItemStack(Items.NETHER_STAR), "Aura máxima", t.efecto2Nombre + " sube a nivel II"),
                new Hab(13, new ItemStack(Items.DRAGON_HEAD), "Forma legendaria", "+30% de daño del aliento"),
        };
    }

    private void habilidades(GuiGraphics g, int x, int y) {
        int n = d.nivel();
        int yy = y - 2;
        for (Hab h : habs()) {
            boolean ok = n >= h.nivel();
            g.renderItem(h.icono(), x, yy);
            g.drawString(font, (ok ? "§6" : "§8") + h.nombre(), x + 20, yy, TEXTO);
            String est = ok ? "§a✔ Activa" : "§c✖ Nivel " + h.nivel();
            g.drawString(font, est, x + 240 - font.width(est), yy, TEXTO);
            g.drawString(font, (ok ? "§7" : "§8") + h.desc(), x + 20, yy + 9, TEXTO);
            yy += 21;
        }
    }

    private void siguiente(GuiGraphics g, int x, int y) {
        int n = d.nivel();
        if (n >= TipoDragon.NIVEL_MAX) {
            g.drawString(font, "§6§l¡Nivel máximo alcanzado!", x, y, TEXTO);
            g.drawString(font, "§7Tu dragón está en su forma legendaria.", x, y + 14, TEXTO);
            return;
        }
        int m = n + 1;
        g.drawString(font, "§6§lNivel " + n + " → " + m, x, y, TEXTO);
        fila(g, x, y + 16, "Vida", (int) TipoDragon.vida(n) + " → §a" + (int) TipoDragon.vida(m));
        fila(g, x, y + 28, "Daño", String.format("%.1f → §a%.1f", TipoDragon.danio(n), TipoDragon.danio(m)));
        fila(g, x, y + 40, "Tamaño", String.format("x%.2f → §ax%.2f", TipoDragon.ESCALA[n - 1], TipoDragon.ESCALA[m - 1]));
        fila(g, x, y + 52, "Radio aura", TipoDragon.radioAura(n) + " → §a" + TipoDragon.radioAura(m) + " bloques");
        fila(g, x, y + 64, "XP que falta", String.valueOf(Math.max(0, TipoDragon.XP_NIVEL[n] - d.xp())));
        String nueva = DragonEntity.habilidadNueva(m);
        g.drawString(font, nueva != null ? "§eDesbloquea: §f" + nueva : "§7Sin habilidad nueva en este nivel.", x, y + 82, TEXTO);
        g.drawString(font, "§7Gana XP completando sus pedidos de comida", x, y + 100, TEXTO);
        g.drawString(font, "§7y derrotando monstruos con él.", x, y + 110, TEXTO);
    }

    private void alimentacion(GuiGraphics g, int x, int y) {
        DragonEntity.Pedido p = d.pedido();
        ItemStack st = new ItemStack(p.item());
        g.drawString(font, "§6§lPedido #" + (d.pedidoIndice() + 1), x, y, TEXTO);
        g.pose().pushPose();
        g.pose().translate(x, y + 14, 0);
        g.pose().scale(2F, 2F, 1F);
        g.renderItem(st, 0, 0);
        g.pose().popPose();
        g.drawString(font, "§f" + p.cantidad() + "x " + st.getHoverName().getString(), x + 40, y + 16, TEXTO);
        g.drawString(font, "§7Recompensa: §e+" + p.xp() + " XP", x + 40, y + 28, TEXTO);
        int tiene = 0;
        if (minecraft.player != null) {
            var inv = minecraft.player.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(p.item())) tiene += inv.getItem(i).getCount();
        }
        fila(g, x, y + 52, "Entregado", d.entregado() + " / " + p.cantidad());
        barra(g, x + 70, y + 63, 160, d.entregado() / (float) p.cantidad(), 0xFF4AD04A);
        fila(g, x, y + 74, "En tu inventario", String.valueOf(tiene));
        g.drawString(font, "§7Comida favorita: §f" + d.tipo().comidaNombre, x, y + 88, TEXTO);
        g.drawString(font, "§7Hambre " + d.hambre() + "/100 · cualquier comida con clic derecho", x, y + 124, TEXTO);
    }

    private void comportamiento(GuiGraphics g, int x, int y) {
        int n = d.nivel();
        String[][] acc = {
                {"1", "Seguir al dueño"}, {"1", "Sentarse y esperar"}, {"1", "Defenderte y atacar a tus objetivos"},
                {"2", "Montar (tú pilotas, 1 pasajero)"}, {"2", "Volar (Espacio sube, Ctrl baja)"}, {"3", "Aliento elemental automático"},
                {"10", "Rugido al defenderte"}};
        int yy = y + 52;
        for (String[] a : acc) {
            int req = Integer.parseInt(a[0]);
            boolean ok = n >= req;
            g.drawString(font, (ok ? "§a✔ §f" : "§c✖ §8") + a[1] + (ok ? "" : " §8(nivel " + req + ")"), x, yy, TEXTO);
            yy += 11;
        }
        g.drawString(font, "§8Solo tú puedes pilotarlo. Si bajas, baja todo el mundo.", x, yy + 4, TEXTO);
    }
}
