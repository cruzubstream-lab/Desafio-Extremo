package com.hyrostudio.naves.japon;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Villa japonesa: plaza con fuente y toros, 4 casitas (cada una con su cofre y su Guía de misiones),
 * aldeanos, y rōnin y arqueros oni rondando.
 */
public class VillaJaponesa extends Feature<NoneFeatureConfiguration> {
    public VillaJaponesa(Codec<NoneFeatureConfiguration> c) { super(c); }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        BlockPos o = Japon.suelo(ctx.level(), ctx.origin());
        if (o == null) return false;
        Obra b = new Obra(ctx.level(), o, ctx.random());
        b.base(-15, -15, 15, 15, 11, Blocks.GRASS_BLOCK.defaultBlockState(), Blocks.DIRT.defaultBlockState());
        // calles de grava y plaza central
        b.fill(-15, -1, -2, 15, -1, 2, Blocks.GRAVEL);
        b.fill(-2, -1, -15, 2, -1, 15, Blocks.GRAVEL);
        b.fill(-5, -1, -5, 5, -1, 5, Blocks.STONE_BRICKS);
        b.fill(-4, -1, -4, 4, -1, 4, Blocks.MOSSY_STONE_BRICKS);
        // fuente
        b.fill(-2, 0, -2, 2, 0, 2, Blocks.STONE_BRICK_WALL);
        b.fill(-1, 0, -1, 1, 0, 1, Blocks.AIR);
        b.fill(-1, -1, -1, 1, -1, 1, Blocks.WATER);
        b.set(0, -2, 0, Blocks.STONE_BRICKS);
        for (int[] t : new int[][]{{-4, -4}, {4, -4}, {-4, 4}, {4, 4}}) b.toro(t[0], t[1]);
        // 4 casitas mirando a las calles
        casita(b, -9, -9, true);
        casita(b, 9, -9, true);
        casita(b, -9, 9, false);
        casita(b, 9, 9, false);
        // cerezos en el centro de los lados
        b.cerezo(-13, 0);
        b.cerezo(13, 0);
        // gente
        b.aldeano(-3, 0, 6);
        b.aldeano(3, 0, -6);
        if (b.r.nextBoolean()) b.aldeano(6, 0, 3);
        b.ronin(-6, 0, 0);
        b.ronin(6, 0, 0);
        b.ronin(0, 0, 8);
        b.arquero(0, 0, -8);
        if (b.r.nextBoolean()) b.arquero(-12, 0, 0);
        return true;
    }

    /** Casita de 7x7 con tejado curvo; frenteSur = la puerta da a +Z. */
    private static void casita(Obra b, int cx, int cz, boolean frenteSur) {
        int x1 = cx - 3, x2 = cx + 3, z1 = cz - 3, z2 = cz + 3;
        b.fill(x1, 0, z1, x2, 0, z2, Blocks.SPRUCE_PLANKS);
        b.fill(x1 + 1, 0, z1 + 1, x2 - 1, 0, z2 - 1, Blocks.BAMBOO_MOSAIC);
        b.fill(x1, 1, z1, x2, 1, z2, Blocks.SPRUCE_PLANKS);
        b.fill(x1, 2, z1, x2, 3, z2, Blocks.WHITE_TERRACOTTA);
        b.fill(x1 + 1, 1, z1 + 1, x2 - 1, 4, z2 - 1, Blocks.AIR);
        BlockState poste = Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState();
        for (int x : new int[]{x1, x2}) for (int z : new int[]{z1, z2}) b.fill(x, 1, z, x, 4, z, poste);
        b.fill(x1, 4, z1, x2, 4, z1, poste.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        b.fill(x1, 4, z2, x2, 4, z2, poste.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        b.fill(x1, 4, z1, x1, 4, z2, poste.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
        b.fill(x2, 4, z1, x2, 4, z2, poste.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
        for (int y = 5; y <= 7; y++) {
            int a = 7 - y;
            b.fill(x1, y, cz - a, x1, y, cz + a, Blocks.DARK_OAK_PLANKS);
            b.fill(x2, y, cz - a, x2, y, cz + a, Blocks.DARK_OAK_PLANKS);
        }
        b.tejado(x1 - 1, x2 + 1, z1 - 1, z2 + 1, 4, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILES.defaultBlockState());
        int zp = frenteSur ? z2 : z1, zt = frenteSur ? z1 + 1 : z2 - 1;
        b.puerta(cx, 1, zp, Blocks.SPRUCE_DOOR, frenteSur ? Direction.SOUTH : Direction.NORTH);
        BlockState celosia = Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.OPEN, true);
        b.set(x1, 2, cz, celosia.setValue(TrapDoorBlock.FACING, Direction.EAST));
        b.set(x2, 2, cz, celosia.setValue(TrapDoorBlock.FACING, Direction.WEST));
        b.farolColgante(cx, 3, cz);
        b.cofre(x1 + 1, 1, zt, "casa_leyenda", frenteSur ? Direction.SOUTH : Direction.NORTH);
        b.set(x2 - 1, 1, zt, b.r.nextBoolean() ? Blocks.BARREL : Blocks.SMOKER);
        b.guia(cx + 1, 1, cz);
    }
}
