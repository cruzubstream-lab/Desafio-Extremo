package com.hyrostudio.naves.cliente;

import com.hyrostudio.naves.NaveEntity;
import com.hyrostudio.naves.NavesMod;
import com.hyrostudio.naves.red.DespegarPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

/** Panel de vuelo: estado de la nave, pasajeros y boton de despegue (solo el piloto). */
public class PanelNave extends Screen {
    private final NaveEntity nave;

    public PanelNave(NaveEntity nave) {
        super(Component.literal("Panel de vuelo"));
        this.nave = nave;
    }

    private boolean enTierra() {
        return nave.level().dimension() == Level.OVERWORLD;
    }

    @Override
    protected void init() {
        int cx = width / 2, y = height / 2 + 42;
        boolean piloto = minecraft != null && nave.getFirstPassenger() == minecraft.player;
        boolean puede = piloto && !nave.volando() && (enTierra() || nave.level().dimension() == NavesMod.VENUS);
        Button despegar = Button.builder(Component.literal(enTierra() ? "DESPEGAR → VENUS" : "DESPEGAR → TIERRA"), b -> {
            PacketDistributor.sendToServer(new DespegarPayload(nave.getId()));
            onClose();
        }).bounds(cx - 100, y, 200, 20).build();
        despegar.active = puede;
        addRenderableWidget(despegar);
        addRenderableWidget(Button.builder(Component.literal("Cerrar"), b -> onClose()).bounds(cx - 50, y + 26, 100, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        int cx = width / 2, top = height / 2 - 92;
        g.fill(cx - 130, top - 8, cx + 130, height / 2 + 98, 0xCC0B1418);
        g.fill(cx - 130, top - 8, cx + 130, top - 7, 0xFF62F3FF);
        g.drawCenteredString(font, "§b§lPANEL DE VUELO  ·  " + nave.tipo.nombre.toUpperCase(), cx, top, 0xFFFFFFFF);

        int fuel = nave.fuel();
        g.drawString(font, "Combustible: " + fuel + "%", cx - 115, top + 18, fuel >= NaveEntity.COSTE_VUELO ? 0xFFFFFFFF : 0xFFFF6464, true);
        g.fill(cx - 115, top + 30, cx + 115, top + 35, 0xFF1A2A30);
        g.fill(cx - 115, top + 30, cx - 115 + 230 * fuel / 100, top + 35, fuel >= 25 ? 0xFF62F3FF : 0xFFFF6464);
        g.drawString(font, "§7Cada vuelo gasta §f25%§7. Recarga con §fBidón de combustible§7 (+25%).", cx - 115, top + 40, 0xFFFFFFFF, false);

        g.drawString(font, "Destino: §f" + (enTierra() ? "Venus" : "la Tierra"), cx - 115, top + 56, 0xFF62F3FF, true);
        g.drawString(font, "Tripulación (" + nave.getPassengers().size() + "/" + nave.tipo.asientos() + "):", cx - 115, top + 70, 0xFF62F3FF, true);
        int i = 0;
        for (Entity e : nave.getPassengers()) {
            g.drawString(font, (i == 0 ? "§e★ Piloto: §f" : "§7• §f") + e.getName().getString(), cx - 108, top + 82 + i * 10, 0xFFFFFFFF, false);
            i++;
        }
        String aviso = null;
        if (minecraft != null && nave.getFirstPassenger() != minecraft.player) aviso = "Solo el piloto puede despegar.";
        else if (fuel < NaveEntity.COSTE_VUELO) aviso = "No hay combustible suficiente.";
        else if (enTierra()) aviso = "Debe estar sobre una Plataforma de despegue.";
        if (aviso != null) g.drawCenteredString(font, "§8" + aviso, cx, height / 2 + 30, 0xFFFFFFFF);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
