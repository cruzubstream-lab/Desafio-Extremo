package com.hyrostudio.naves.venus;

import com.hyrostudio.naves.NavesMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;

/** Utilidades para construir estructuras con bloques. */
final class Estructuras {
    private Estructuras() {}

    static ResourceKey<LootTable> botin(String nombre) {
        return ResourceKey.create(Registries.LOOT_TABLE, NavesMod.id("chests/" + nombre));
    }

    static void bloque(WorldGenLevel l, BlockPos p, BlockState s) {
        l.setBlock(p, s, 2);
    }

    static void cofre(WorldGenLevel l, RandomSource r, BlockPos p, ResourceKey<LootTable> botin) {
        l.setBlock(p, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, net.minecraft.core.Direction.Plane.HORIZONTAL.getRandomDirection(r)), 2);
        RandomizableContainer.setBlockEntityLootTable(l, r, p, botin);
    }

    /** Ajusta la posicion al primer bloque solido de abajo (o sale de dentro del terreno). */
    static BlockPos alSuelo(WorldGenLevel l, BlockPos o) {
        BlockPos p = o;
        for (int i = 0; i < 40 && !l.isEmptyBlock(p) && p.getY() < l.getMaxBuildHeight() - 2; i++) p = p.above();
        for (int i = 0; i < 60 && l.isEmptyBlock(p.below()) && p.getY() > l.getMinBuildHeight() + 2; i++) p = p.below();
        return p;
    }

    /** true si hay suelo bajo el centro y no hay lava alrededor. */
    static boolean sueloFirme(WorldGenLevel l, BlockPos o, int r) {
        if (l.isEmptyBlock(o.below()) || !l.getFluidState(o.below()).isEmpty()) return false;
        for (int dx = -r; dx <= r; dx += r) {
            for (int dz = -r; dz <= r; dz += r) {
                if (!l.getFluidState(o.offset(dx, -1, dz)).isEmpty()) return false;
            }
        }
        return true;
    }
}
