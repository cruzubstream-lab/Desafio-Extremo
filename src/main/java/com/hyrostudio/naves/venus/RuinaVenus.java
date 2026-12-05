package com.hyrostudio.naves.venus;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Templo en ruinas de una civilizacion venusiana: cupula rota, pilares con lamparas y cofre con botin. */
public class RuinaVenus extends Feature<NoneFeatureConfiguration> {
    public RuinaVenus(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel l = ctx.level();
        BlockPos o = Estructuras.alSuelo(ctx.level(), ctx.origin());
        RandomSource r = ctx.random();
        if (!Estructuras.sueloFirme(l, o, 6)) return false;
        BlockState roca = Venus.ROCA.get().defaultBlockState();
        BlockState tablon = Venus.TABLONES.get().defaultBlockState();
        BlockState venusita = Venus.BLOQUE_VENUSITA.get().defaultBlockState();
        BlockState lampara = Venus.LAMPARA.get().defaultBlockState();
        int rad = 7;
        // base
        for (int dx = -rad; dx <= rad; dx++) {
            for (int dz = -rad; dz <= rad; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > rad + 0.5) continue;
                for (int dy = -4; dy < 0; dy++) Estructuras.bloque(l, o.offset(dx, dy, dz), roca);
                Estructuras.bloque(l, o.offset(dx, 0, dz), d < 3 ? venusita : (dx + dz) % 2 == 0 ? tablon : roca);
                for (int dy = 1; dy < 9; dy++) Estructuras.bloque(l, o.offset(dx, dy, dz), Blocks.AIR.defaultBlockState());
            }
        }
        // cupula rota
        for (int dx = -rad; dx <= rad; dx++) {
            for (int dz = -rad; dz <= rad; dz++) {
                for (int dy = 1; dy <= rad; dy++) {
                    double d = Math.sqrt(dx * dx + dy * dy * 1.3 + dz * dz);
                    if (d > rad - 0.6 && d < rad + 0.4 && r.nextFloat() < 0.62F - dy * 0.05F) {
                        Estructuras.bloque(l, o.offset(dx, dy, dz), r.nextFloat() < 0.15F ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState() : roca);
                    }
                }
            }
        }
        // pilares con lamparas
        int[][] pil = {{-4, -4}, {4, -4}, {-4, 4}, {4, 4}};
        for (int[] p : pil) {
            int h = 3 + r.nextInt(3);
            for (int dy = 1; dy <= h; dy++) Estructuras.bloque(l, o.offset(p[0], dy, p[1]), dy == h ? lampara : tablon);
        }
        // altar y cofre
        Estructuras.bloque(l, o.offset(0, 1, 0), venusita);
        Estructuras.cofre(l, r, o.offset(0, 2, 0), Estructuras.botin("ruina_venus"));
        if (r.nextBoolean()) Estructuras.cofre(l, r, o.offset(2, 1, -2), Estructuras.botin("ruina_venus"));
        return true;
    }
}
