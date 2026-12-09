package com.hyrostudio.naves.japon;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Santuario sintoista: gran torii rojo, sendero de piedra, faroles y un pequeno templo con ofrendas. */
public class Santuario extends Feature<NoneFeatureConfiguration> {
    public Santuario(Codec<NoneFeatureConfiguration> c) { super(c); }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        BlockPos o = Japon.suelo(ctx.level(), ctx.origin());
        if (o == null) return false;
        Obra b = new Obra(ctx.level(), o, ctx.random());
        b.base(-6, -9, 6, 9, 10, Blocks.GRASS_BLOCK.defaultBlockState(), Blocks.DIRT.defaultBlockState());
        // sendero
        b.fill(-1, -1, -3, 1, -1, 9, Blocks.STONE_BRICKS);
        b.fill(0, -1, -3, 0, -1, 9, Blocks.CHISELED_STONE_BRICKS);
        // torii
        BlockState rojo = Blocks.RED_CONCRETE.defaultBlockState();
        b.fill(-3, 0, 7, -3, 5, 7, rojo);
        b.fill(3, 0, 7, 3, 5, 7, rojo);
        b.set(-3, 0, 7, Blocks.POLISHED_BLACKSTONE);
        b.set(3, 0, 7, Blocks.POLISHED_BLACKSTONE);
        b.fill(-4, 4, 7, 4, 4, 7, rojo);                    // nuki
        b.set(0, 5, 7, rojo);
        b.fill(-5, 6, 7, 5, 6, 7, rojo);                    // shimaki
        b.fill(-6, 7, 7, 6, 7, 7, Blocks.POLISHED_BLACKSTONE_BRICKS);   // kasagi
        b.set(-7, 8, 7, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB);
        b.set(7, 8, 7, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB);
        b.set(-6, 8, 7, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB);
        b.set(6, 8, 7, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB);
        b.set(0, 5, 8, Blocks.SPRUCE_WALL_SIGN.defaultBlockState().setValue(net.minecraft.world.level.block.WallSignBlock.FACING, Direction.SOUTH));
        // faroles
        b.toro(-3, 3);
        b.toro(3, 3);
        // templo (honden) elevado
        b.fill(-4, 0, -8, 4, 0, -2, Blocks.STONE_BRICKS);
        b.fill(-3, 1, -7, 3, 1, -3, Blocks.DARK_OAK_PLANKS);
        b.fill(-1, 0, -1, 1, 0, -1, Blocks.STONE_BRICK_STAIRS.defaultBlockState()
                .setValue(net.minecraft.world.level.block.StairBlock.FACING, Direction.NORTH));
        for (int x : new int[]{-3, 3}) for (int z : new int[]{-7, -3}) b.fill(x, 2, z, x, 4, z, rojo);
        b.fill(-3, 2, -7, 3, 4, -7, Blocks.DARK_OAK_PLANKS);
        b.fill(-3, 2, -7, -3, 4, -3, Blocks.DARK_OAK_PLANKS);
        b.fill(3, 2, -7, 3, 4, -3, Blocks.DARK_OAK_PLANKS);
        for (int x : new int[]{-3, 3}) for (int z : new int[]{-7, -3}) b.fill(x, 2, z, x, 4, z, rojo);
        b.fill(-3, 5, -7, 3, 5, -3, Blocks.DARK_OAK_PLANKS);
        b.tejado(-5, 5, -9, -1, 5, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILES.defaultBlockState());
        b.set(0, 10, -5, Blocks.GOLD_BLOCK);
        // ofrendas
        b.cofre(0, 2, -6, "santuario", Direction.SOUTH);
        b.set(-2, 2, -6, Blocks.CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 3));
        b.set(2, 2, -6, Blocks.CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 3));
        b.set(0, 2, -3, Blocks.BARREL);
        b.farolColgante(-2, 4, -4);
        b.farolColgante(2, 4, -4);
        b.cerezo(-5, 2);
        b.cerezo(5, -1);
        b.guia(-1, 2, -4);
        b.ronin(-5, 0, 5);
        b.ronin(5, 0, 5);
        return true;
    }
}
