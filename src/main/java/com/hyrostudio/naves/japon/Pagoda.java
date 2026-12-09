package com.hyrostudio.naves.japon;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Pagoda de tres pisos con aleros curvos; el mejor botin esta arriba del todo. */
public class Pagoda extends Feature<NoneFeatureConfiguration> {
    public Pagoda(Codec<NoneFeatureConfiguration> c) { super(c); }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        BlockPos o = Japon.suelo(ctx.level(), ctx.origin());
        if (o == null) return false;
        Obra b = new Obra(ctx.level(), o, ctx.random());
        b.base(-7, -7, 7, 7, 22, Blocks.STONE_BRICKS.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState());
        b.fill(-6, 0, -6, 6, 0, 6, Blocks.POLISHED_ANDESITE);
        BlockState rojo = Blocks.RED_CONCRETE.defaultBlockState();
        int[] tam = {4, 3, 2};
        for (int piso = 0; piso < 3; piso++) {
            int s = tam[piso], y = 1 + piso * 6;
            b.fill(-s, y, -s, s, y, s, Blocks.DARK_OAK_PLANKS);                       // suelo
            b.fill(-s, y + 1, -s, s, y + 3, s, Blocks.WHITE_TERRACOTTA);              // paredes
            b.fill(-s + 1, y + 1, -s + 1, s - 1, y + 4, s - 1, Blocks.AIR);
            for (int x : new int[]{-s, s}) for (int z : new int[]{-s, s}) b.fill(x, y + 1, z, x, y + 4, z, rojo);
            b.fill(-s, y + 4, -s, s, y + 4, s, Blocks.DARK_OAK_PLANKS);                // techo
            b.fill(-s + 1, y + 4, -s + 1, s - 1, y + 4, s - 1, Blocks.AIR);
            // balcon de entrada y ventanas
            b.set(0, y + 1, s, Blocks.AIR);
            b.set(0, y + 2, s, Blocks.AIR);
            b.set(-s, y + 2, 0, Blocks.RED_STAINED_GLASS_PANE);
            b.set(s, y + 2, 0, Blocks.RED_STAINED_GLASS_PANE);
            b.set(0, y + 2, -s, Blocks.RED_STAINED_GLASS_PANE);
            // alero: anillo de tejas mirando hacia dentro y esquinas levantadas
            int a = s + 2, ya = y + 4;
            for (int i = -a; i <= a; i++) {
                b.set(i, ya, -a, Obra.escalon(Blocks.DEEPSLATE_TILE_STAIRS, Direction.SOUTH, false));
                b.set(i, ya, a, Obra.escalon(Blocks.DEEPSLATE_TILE_STAIRS, Direction.NORTH, false));
                b.set(-a, ya, i, Obra.escalon(Blocks.DEEPSLATE_TILE_STAIRS, Direction.EAST, false));
                b.set(a, ya, i, Obra.escalon(Blocks.DEEPSLATE_TILE_STAIRS, Direction.WEST, false));
            }
            for (int x : new int[]{-a, a}) for (int z : new int[]{-a, a}) b.set(x, ya + 1, z, Blocks.DEEPSLATE_TILE_SLAB);
            b.fill(-a + 1, ya + 1, -a + 1, a - 1, ya + 1, a - 1, Blocks.DEEPSLATE_TILE_SLAB);
            b.fill(-s, ya + 1, -s, s, ya + 1, s, Blocks.DEEPSLATE_TILES);
            b.farolColgante(s - 1, y + 3, s - 1);
            b.farolColgante(-s + 1, y + 3, -s + 1);
        }
        // escalera interior por el centro
        for (int y = 1; y <= 13; y++) {
            b.set(0, y, 0, Blocks.STRIPPED_DARK_OAK_LOG);
            b.set(0, y + 1, 1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
        }
        for (int piso = 1; piso < 3; piso++) {
            int y = 1 + piso * 6;
            b.set(0, y, 1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
            b.set(0, y - 2, 1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
            b.set(0, y - 1, 1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
            b.set(0, y - 2, 0, Blocks.STRIPPED_DARK_OAK_LOG);
            b.set(0, y - 1, 0, Blocks.STRIPPED_DARK_OAK_LOG);
        }
        // aguja (sorin)
        b.fill(0, 19, 0, 0, 21, 0, Blocks.IRON_BARS);
        b.set(0, 22, 0, Blocks.GOLD_BLOCK);
        b.set(0, 23, 0, Blocks.LIGHTNING_ROD);
        // botin: un cofre por piso, el mejor arriba
        b.cofre(-3, 2, -3, "pagoda_baja", Direction.EAST);
        b.cofre(2, 8, -2, "pagoda_baja", Direction.WEST);
        b.cofre(-1, 14, -1, "pagoda_cima", Direction.EAST);
        b.toro(-5, 6);
        b.toro(5, 6);
        b.guia(2, 2, 2);
        b.ronin(-3, 0, 7);
        b.arquero(1, 8, -1);
        b.ronin(-1, 14, 0);
        return true;
    }
}
