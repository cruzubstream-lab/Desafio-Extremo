package com.hyrostudio.hyromenus.staff;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Inventario de otro jugador en vivo (5 filas): filas 1-3 mochila, fila 4 barra rapida,
 * fila 5 armadura (casco, pechera, grebas, botas), mano izquierda y 4 huecos libres.
 */
public class InvSee implements Container {
    private final ServerPlayer objetivo;
    private final Inventory inv;
    private final ItemStack[] extra = {ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY};

    public InvSee(ServerPlayer objetivo) {
        this.objetivo = objetivo;
        this.inv = objetivo.getInventory();
    }

    /** hueco del menu -> hueco del inventario (-1 = libre) */
    private int mapa(int i) {
        if (i < 27) return i + 9;           // mochila
        if (i < 36) return i - 27;          // barra rapida
        if (i < 40) return 36 + (39 - i);   // armadura: casco(39) pechera(38) grebas(37) botas(36)
        if (i == 40) return 40;             // mano izquierda
        return -1;
    }

    @Override public int getContainerSize() { return 45; }

    @Override public boolean isEmpty() { return false; }

    @Override
    public ItemStack getItem(int i) {
        int m = mapa(i);
        return m < 0 ? extra[i - 41] : inv.getItem(m);
    }

    @Override
    public ItemStack removeItem(int i, int n) {
        int m = mapa(i);
        if (m < 0) {
            ItemStack s = extra[i - 41].split(n);
            return s;
        }
        return inv.removeItem(m, n);
    }

    @Override
    public ItemStack removeItemNoUpdate(int i) {
        int m = mapa(i);
        if (m < 0) {
            ItemStack s = extra[i - 41];
            extra[i - 41] = ItemStack.EMPTY;
            return s;
        }
        return inv.removeItemNoUpdate(m);
    }

    @Override
    public void setItem(int i, ItemStack s) {
        int m = mapa(i);
        if (m < 0) extra[i - 41] = s;
        else inv.setItem(m, s);
    }

    @Override public void setChanged() { inv.setChanged(); }

    @Override public boolean stillValid(Player p) { return !objetivo.isRemoved(); }

    @Override
    public void stopOpen(Player p) {
        // lo que el staff dejo en los huecos libres vuelve a su inventario
        for (int k = 0; k < extra.length; k++) {
            if (!extra[k].isEmpty()) {
                if (!p.getInventory().add(extra[k])) p.drop(extra[k], false);
                extra[k] = ItemStack.EMPTY;
            }
        }
    }

    @Override public void clearContent() {}
}
