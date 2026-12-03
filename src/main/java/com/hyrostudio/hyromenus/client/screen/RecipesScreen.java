package com.hyrostudio.hyromenus.client.screen;

import com.hyrostudio.hyromenus.ServerLogic;
import com.hyrostudio.hyromenus.client.ClientData;
import com.hyrostudio.hyromenus.client.ClientData.Recipe;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Recetas especiales: se craftean con un clic si tienes los ingredientes. */
public class RecipesScreen extends HyroScreen {
    public RecipesScreen(Screen parent) {
        super(Component.literal("Recetas"), parent);
    }

    @Override
    protected void init() {
        super.init();
        send(ServerLogic.ACTION_SYNC, "");
    }

    @Override protected int itemCount() { return ClientData.RECIPES.size(); }
    @Override protected String subtitle() { return ClientData.RECIPES.isEmpty() ? "No hay recetas" : "Elige una receta"; }
    @Override protected String footer() {
        return ClientData.op ? "OP: clic derecho en una receta para borrarla" : "Haz clic en una receta para craftearla";
    }

    @Override protected String info() {
        long can = ClientData.RECIPES.stream().filter(Recipe::affordable).count();
        return "Puedes craftear: " + can + "/" + ClientData.RECIPES.size();
    }

    @Override
    protected void renderCard(GuiGraphics g, int index, Rect r, boolean hovered) {
        Recipe rec = ClientData.RECIPES.get(index);
        drawCardFrame(g, r, hovered ? C_CYAN : rec.affordable() ? C_GREEN : C_BORDER);
        Rect art = artRect(r);

        int cell = Math.max(8, Math.min(art.h() * 28 / 100, art.w() * 18 / 100));
        int gridW = cell * 3;
        int gx = art.x() + Math.round(art.w() * 0.08f);
        int gy = art.cy() - gridW / 2;
        for (int i = 0; i < 9; i++) {
            int cx = gx + (i % 3) * cell, cy = gy + (i / 3) * cell;
            drawBox(g, new Rect(cx, cy, cell - 1, cell - 1), 0xFF2A3138, 0xFF12161A);
            drawItem(g, rec.grid().get(i), cx + 1, cy + 1, cell - 3);
        }
        float arrowScale = Math.max(1f, cell / 9f);
        int ax = gx + gridW + Math.round((art.w() * 0.84f - gridW - cell * 1.6f) / 2);
        drawCentered(g, "→", ax, art.cy(), arrowScale, C_CYAN);

        float size = cell * 1.6f;
        int rx = art.x() + art.w() - Math.round(art.w() * 0.08f) - Math.round(size);
        drawBox(g, new Rect(rx - 2, art.cy() - Math.round(size / 2) - 2, Math.round(size) + 4, Math.round(size) + 4),
                rec.affordable() ? C_GREEN : 0xFF2A3138, 0xFF12161A);
        drawItem(g, rec.result(), rx, art.cy() - Math.round(size / 2), size);

        drawLabel(g, r, rec.name(), hovered ? C_CYAN : rec.affordable() ? C_GREEN : C_TEXT);
    }

    @Override
    protected void cardTooltip(int index, List<Component> lines) {
        Recipe rec = ClientData.RECIPES.get(index);
        lines.add(Component.literal("§f§l" + rec.name()));
        lines.add(Component.literal("§bResultado: §f" + rec.result().getCount() + "x " + rec.result().getHoverName().getString()));
        lines.add(Component.literal("§6Ingredientes:"));
        Map<String, Integer> need = new LinkedHashMap<>();
        for (ItemStack s : rec.grid()) if (!s.isEmpty()) need.merge(s.getHoverName().getString(), 1, Integer::sum);
        need.forEach((name, count) -> lines.add(Component.literal("§e  " + count + "x " + name)));
        lines.add(Component.literal(rec.affordable() ? "§a¡Haz clic para craftear!" : "§cTe faltan ingredientes"));
        if (ClientData.op) lines.add(Component.literal("§8Clic derecho: borrar receta (OP)"));
    }

    @Override
    protected void clickCard(int index, int button) {
        if (button == 1 && ClientData.op) {
            send(ServerLogic.ACTION_DELETE_RECIPE, ClientData.RECIPES.get(index).id());
            return;
        }
        send(ServerLogic.ACTION_CRAFT, ClientData.RECIPES.get(index).id());
    }
}
