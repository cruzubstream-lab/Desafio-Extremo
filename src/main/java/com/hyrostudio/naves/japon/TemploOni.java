package com.hyrostudio.naves.japon;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Templo en ruinas de los Oni: pilares rotos, telaranas, estatua oni y una cripta con tesoro. */
public class TemploOni extends Feature<NoneFeatureConfiguration> {
    public TemploOni(Codec<NoneFeatureConfiguration> c) { super(c); }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        BlockPos o = Japon.suelo(ctx.level(), ctx.origin());
        if (o == null) return false;
        Obra b = new Obra(ctx.level(), o, ctx.random());
        var r = b.r;
        b.base(-6, -6, 6, 6, 9, Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState());
        for (int x = -6; x <= 6; x++)
            for (int z = -6; z <= 6; z++) {
                float f = r.nextFloat();
                BlockState s = f < 0.3F ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState() : f < 0.6F ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState()
                        : f < 0.9F ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.MOSS_BLOCK.defaultBlockState();
                b.set(x, 0, z, s);
            }
        // pilares rojos rotos
        int[][] pil = {{-5, -5}, {5, -5}, {-5, 5}, {5, 5}, {-5, 0}, {5, 0}, {0, -5}};
        for (int[] p : pil) {
            int h = 2 + r.nextInt(5);
            for (int y = 1; y <= h; y++) b.set(p[0], y, p[1], r.nextFloat() < 0.2F ? Blocks.CRACKED_STONE_BRICKS : Blocks.RED_TERRACOTTA);
            if (h >= 5) b.set(p[0], h + 1, p[1], Obra.escalon(Blocks.DEEPSLATE_TILE_STAIRS, Direction.NORTH, false));
        }
        // trozos del tejado caido
        for (int i = 0; i < 14; i++) {
            int x = r.nextInt(11) - 5, z = r.nextInt(11) - 5;
            b.set(x, 1, z, Obra.escalon(Blocks.DEEPSLATE_TILE_STAIRS, Direction.Plane.HORIZONTAL.getRandomDirection(r), false));
        }
        for (int i = 0; i < 8; i++) b.set(r.nextInt(11) - 5, 1 + r.nextInt(3), r.nextInt(11) - 5, Blocks.COBWEB);
        // estatua oni al fondo
        b.fill(-1, 1, -4, 1, 1, -4, Blocks.POLISHED_BLACKSTONE);
        b.fill(0, 2, -4, 0, 3, -4, Blocks.POLISHED_BLACKSTONE_BRICKS);
        b.set(0, 4, -4, Blocks.CARVED_PUMPKIN.defaultBlockState().setValue(net.minecraft.world.level.block.CarvedPumpkinBlock.FACING, Direction.SOUTH));
        b.set(-1, 4, -4, Blocks.POLISHED_BLACKSTONE_WALL);
        b.set(1, 4, -4, Blocks.POLISHED_BLACKSTONE_WALL);
        b.set(-1, 5, -4, Blocks.RED_CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.LIT, false));
        b.set(1, 5, -4, Blocks.RED_CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.LIT, false));
        b.set(-2, 1, -3, Blocks.SOUL_LANTERN);
        b.set(2, 1, -3, Blocks.SOUL_LANTERN);
        b.cofre(0, 1, -2, "templo_oni", Direction.SOUTH);
        // cripta secreta debajo (entrada por una trampilla)
        b.fill(-3, -6, -3, 3, -2, 3, Blocks.DEEPSLATE_BRICKS);
        b.fill(-2, -5, -2, 2, -3, 2, Blocks.AIR);
        for (int y = -5; y <= 0; y++) b.set(2, y, 2, y == 0 ? Blocks.SPRUCE_TRAPDOOR.defaultBlockState() : Blocks.LADDER.defaultBlockState()
                .setValue(net.minecraft.world.level.block.LadderBlock.FACING, Direction.NORTH));
        b.fill(2, -5, 3, 2, -1, 3, Blocks.DEEPSLATE_BRICKS);
        b.set(-2, -5, -2, Blocks.SOUL_LANTERN);
        b.set(2, -5, -2, Blocks.SOUL_LANTERN);
        b.cofre(0, -5, -2, "cripta_oni", Direction.SOUTH);
        b.set(-2, -5, 1, Blocks.COBWEB);
        b.guia(2, 1, 1);
        b.ronin(-3, 1, 3);
        b.arquero(3, 1, -2);
        b.arquero(-1, -5, 0);
        return true;
    }
}
