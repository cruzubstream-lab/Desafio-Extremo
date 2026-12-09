package com.hyrostudio.naves.japon;

import com.hyrostudio.naves.NavesMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.storage.loot.LootTable;

/** Ayudante para levantar estructuras girables (coordenadas locales: +Z = frente). */
final class Obra {
    final WorldGenLevel l;
    final BlockPos o;
    final Rotation rot;
    final RandomSource r;

    Obra(WorldGenLevel l, BlockPos o, RandomSource r) {
        this.l = l;
        this.o = o;
        this.r = r;
        this.rot = Rotation.getRandom(r);
    }

    BlockPos p(int x, int y, int z) {
        return o.offset(new BlockPos(x, y, z).rotate(rot));
    }

    void set(int x, int y, int z, BlockState s) {
        l.setBlock(p(x, y, z), s.rotate(rot), 2);
    }

    void set(int x, int y, int z, Block b) {
        set(x, y, z, b.defaultBlockState());
    }

    void fill(int x1, int y1, int z1, int x2, int y2, int z2, BlockState s) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++)
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) set(x, y, z, s);
    }

    void fill(int x1, int y1, int z1, int x2, int y2, int z2, Block b) {
        fill(x1, y1, z1, x2, y2, z2, b.defaultBlockState());
    }

    /** Plataforma: limpia encima (alto) y rellena debajo hasta tocar suelo firme. */
    void base(int x1, int z1, int x2, int z2, int alto, BlockState arriba, BlockState relleno) {
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                for (int y = 0; y <= alto; y++) set(x, y, z, Blocks.AIR);
                set(x, -1, z, arriba);
                for (int y = -2; y > -10; y--) {
                    BlockPos q = p(x, y, z);
                    BlockState s = l.getBlockState(q);
                    if (!s.isAir() && s.getFluidState().isEmpty() && !s.canBeReplaced()) break;
                    l.setBlock(q, relleno, 2);
                }
            }
        }
    }

    static BlockState escalon(Block b, Direction mira, boolean arriba) {
        return b.defaultBlockState().setValue(StairBlock.FACING, mira).setValue(StairBlock.HALF, arriba ? Half.TOP : Half.BOTTOM);
    }

    /** Tejado a dos aguas: la cumbrera corre a lo largo de X, de z1 (atras) a z2 (frente). */
    void tejado(int x1, int x2, int z1, int z2, int y, Block tejas, BlockState cumbrera) {
        int filas = (z2 - z1) / 2;
        for (int i = 0; i <= filas; i++) {
            int za = z1 + i, zb = z2 - i, yy = y + i;
            for (int x = x1; x <= x2; x++) {
                boolean punta = (x == x1 || x == x2) && i == 0;
                int yp = punta ? yy + 1 : yy;           // esquinas levantadas (alero curvo)
                if (za == zb) set(x, yy, za, cumbrera);
                else {
                    set(x, yp, za, escalon(tejas, Direction.SOUTH, false));
                    set(x, yp, zb, escalon(tejas, Direction.NORTH, false));
                }
            }
        }
    }

    void cofre(int x, int y, int z, String botin, Direction mira) {
        set(x, y, z, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, mira));
        RandomizableContainer.setBlockEntityLootTable(l, r, p(x, y, z),
                ResourceKey.create(Registries.LOOT_TABLE, NavesMod.id("chests/" + botin)));
    }

    void puerta(int x, int y, int z, Block puerta, Direction mira) {
        set(x, y, z, puerta.defaultBlockState().setValue(DoorBlock.FACING, mira).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        set(x, y + 1, z, puerta.defaultBlockState().setValue(DoorBlock.FACING, mira).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    void farolColgante(int x, int y, int z) {
        set(x, y, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    /** Toro: farol de piedra japones. */
    void toro(int x, int z) {
        set(x, 0, z, Blocks.STONE_BRICK_WALL);
        set(x, 1, z, Blocks.STONE_BRICK_WALL);
        set(x, 2, z, Blocks.LANTERN);
        set(x, 3, z, Blocks.STONE_BRICK_SLAB);
    }

    /** Cerezo en flor. */
    void cerezo(int x, int z) {
        int h = 4 + r.nextInt(2);
        for (int y = 0; y < h; y++) set(x, y, z, Blocks.CHERRY_LOG);
        BlockState hoja = Blocks.CHERRY_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int dx = -3; dx <= 3; dx++)
            for (int dz = -3; dz <= 3; dz++)
                for (int dy = -1; dy <= 2; dy++) {
                    double d = dx * dx + dz * dz + dy * dy * 2.2;
                    if (d <= 10 && r.nextFloat() > 0.12F && !(dx == 0 && dz == 0 && dy < 0)) {
                        BlockPos q = p(x + dx, h + dy, z + dz);
                        if (l.getBlockState(q).isAir()) l.setBlock(q, hoja, 2);
                    }
                }
    }

    // ------------------------------------------------------------------ habitantes
    private <T extends net.minecraft.world.entity.Mob> T poner(net.minecraft.world.entity.EntityType<T> tipo, int x, int y, int z) {
        try {
            T m = tipo.create(l.getLevel());
            if (m == null) return null;
            BlockPos q = p(x, y, z);
            m.moveTo(q.getX() + 0.5, q.getY(), q.getZ() + 0.5, r.nextFloat() * 360F, 0F);
            m.finalizeSpawn(l, l.getCurrentDifficultyAt(q), net.minecraft.world.entity.MobSpawnType.STRUCTURE, null);
            m.setPersistenceRequired();
            return m;
        } catch (Exception ex) {
            return null;
        }
    }

    /** Guía de misiones de hyromenus (se le entregan las misiones globales). Uno por casa. */
    void guia(int x, int y, int z) {
        var v = poner(net.minecraft.world.entity.EntityType.VILLAGER, x, y, z);
        if (v == null) return;
        v.setVillagerData(v.getVillagerData().setType(net.minecraft.world.entity.npc.VillagerType.TAIGA)
                .setProfession(net.minecraft.world.entity.npc.VillagerProfession.LIBRARIAN).setLevel(5));
        v.setCustomName(net.minecraft.network.chat.Component.literal("§6§lGuía de misiones"));
        v.setCustomNameVisible(true);
        v.setNoAi(true);
        v.setInvulnerable(true);
        v.setSilent(true);
        v.addTag("hyro_guia_misiones");
        l.addFreshEntityWithPassengers(v);
    }

    /** Aldeano normal de la villa. */
    void aldeano(int x, int y, int z) {
        var v = poner(net.minecraft.world.entity.EntityType.VILLAGER, x, y, z);
        if (v == null) return;
        v.setVillagerData(v.getVillagerData().setType(net.minecraft.world.entity.npc.VillagerType.TAIGA));
        l.addFreshEntityWithPassengers(v);
    }

    /** Ronin: guerrero no-muerto con katana de hierro (no ataca a los aldeanos). */
    void ronin(int x, int y, int z) {
        var m = poner(net.minecraft.world.entity.EntityType.SKELETON, x, y, z);
        if (m == null) return;
        m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
        m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CHAINMAIL_HELMET));
        m.setDropChance(net.minecraft.world.entity.EquipmentSlot.MAINHAND, 0.05F);
        m.setDropChance(net.minecraft.world.entity.EquipmentSlot.HEAD, 0.05F);
        m.reassessWeaponGoal();
        m.setCustomName(net.minecraft.network.chat.Component.literal("§cRōnin"));
        l.addFreshEntityWithPassengers(m);
    }

    /** Arquero oni (esqueleto con arco). */
    void arquero(int x, int y, int z) {
        var m = poner(net.minecraft.world.entity.EntityType.SKELETON, x, y, z);
        if (m == null) return;
        m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BOW));
        m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CARVED_PUMPKIN));
        m.setDropChance(net.minecraft.world.entity.EquipmentSlot.HEAD, 0F);
        m.setCustomName(net.minecraft.network.chat.Component.literal("§4Arquero oni"));
        l.addFreshEntityWithPassengers(m);
    }
}
