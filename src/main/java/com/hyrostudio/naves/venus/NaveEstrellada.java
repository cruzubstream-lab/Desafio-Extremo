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

/** Restos de una nave estrellada medio enterrada, con fuego y cofres de suministros. */
public class NaveEstrellada extends Feature<NoneFeatureConfiguration> {
    public NaveEstrellada(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel l = ctx.level();
        BlockPos o = Estructuras.alSuelo(ctx.level(), ctx.origin());
        RandomSource r = ctx.random();
        if (!Estructuras.sueloFirme(l, o, 5)) return false;
        BlockState casco = Blocks.BLACK_CONCRETE.defaultBlockState();
        BlockState casco2 = Blocks.GRAY_CONCRETE.defaultBlockState();
        BlockState naranja = Blocks.ORANGE_CONCRETE.defaultBlockState();
        BlockState cristal = Blocks.CYAN_STAINED_GLASS.defaultBlockState();
        boolean ejeX = r.nextBoolean();
        // fuselaje inclinado y semienterrado
        for (int i = -9; i <= 9; i++) {
            int hundido = (i + 9) / 5;  // la punta esta mas enterrada
            for (int a = -2; a <= 2; a++) {
                for (int b = -2; b <= 2; b++) {
                    if (a * a + b * b > 6) continue;
                    if (r.nextFloat() < 0.12F) continue; // agujeros del choque
                    BlockPos p = ejeX ? o.offset(i, b + 1 - hundido, a) : o.offset(a, b + 1 - hundido, i);
                    boolean borde = a * a + b * b >= 4;
                    BlockState s = !borde ? Blocks.AIR.defaultBlockState()
                            : (b == 2 && Math.abs(i) < 3) ? cristal
                            : (Math.abs(i) % 4 == 0) ? naranja : (b < 0 ? casco2 : casco);
                    Estructuras.bloque(l, p, s);
                }
            }
        }
        // alas rotas
        for (int i = -3; i <= 3; i++) {
            for (int k = 3; k <= 7; k++) {
                if (r.nextFloat() < 0.25F) continue;
                BlockState s = k == 7 ? naranja : casco2;
                Estructuras.bloque(l, ejeX ? o.offset(i, 0, k) : o.offset(k, 0, i), s);
                if (k < 6) Estructuras.bloque(l, ejeX ? o.offset(i, -1, -k) : o.offset(-k, -1, i), s);
            }
        }
        // fuego y humo
        for (int i = 0; i < 6; i++) {
            BlockPos p = o.offset(r.nextInt(9) - 4, 1, r.nextInt(9) - 4);
            if (l.isEmptyBlock(p) && !l.isEmptyBlock(p.below())) {
                Estructuras.bloque(l, p.below(), Blocks.MAGMA_BLOCK.defaultBlockState());
                Estructuras.bloque(l, p, Blocks.FIRE.defaultBlockState());
            }
        }
        Estructuras.cofre(l, r, o.offset(0, 0, 0), Estructuras.botin("nave_estrellada"));
        return true;
    }
}
