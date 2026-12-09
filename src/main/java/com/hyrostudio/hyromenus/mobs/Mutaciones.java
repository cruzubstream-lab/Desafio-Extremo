package com.hyrostudio.hyromenus.mobs;

import com.hyrostudio.hyromenus.HyroMenus;
import com.hyrostudio.hyromenus.network.MutacionPayload;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * Mutaciones: con ciertos cambios de dificultad un tipo de mob se TRANSFORMA (textura con venas brillantes,
 * aura de particulas, mas vida y velocidad) y su golpe tiene un efecto especial.
 * Los gorros de Navidad se siguen viendo encima.
 */
@EventBusSubscriber(modid = HyroMenus.MODID)
public final class Mutaciones {
    private Mutaciones() {}

    public static final String TAG = "hyro_mutado";
    private static final ResourceLocation MOD_VIDA = ResourceLocation.fromNamespaceAndPath(HyroMenus.MODID, "mutacion_vida");
    private static final ResourceLocation MOD_VEL = ResourceLocation.fromNamespaceAndPath(HyroMenus.MODID, "mutacion_velocidad");

    public record Def(String nombre, int color, String efecto, BiConsumer<LivingEntity, Mob> golpe) {}

    public static final Map<String, Def> DEFS = new LinkedHashMap<>();

    private static void def(String mob, String nombre, int color, String efecto, BiConsumer<LivingEntity, Mob> golpe) {
        DEFS.put("minecraft:" + mob, new Def(nombre, color, efecto, golpe));
    }

    private static MobEffectInstance fx(net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> e, int t, int lvl) {
        return new MobEffectInstance(e, t, lvl);
    }

    private static void congelar(LivingEntity v, int extra) {
        v.setTicksFrozen(Math.max(v.getTicksFrozen(), v.getTicksRequiredToFreeze() + extra));
    }

    static {
        def("zombie", "Zombi Abisal", 0x18C8B4, "te ahoga 10 s", (v, m) -> { if (!v.hasEffect(ModEfectos.AHOGO)) v.addEffect(fx(ModEfectos.AHOGO, 200, 0)); });
        def("husk", "Momia de Ceniza", 0xFF7A1A, "te quema y te da hambre", (v, m) -> { v.igniteForSeconds(5); v.addEffect(fx(MobEffects.HUNGER, 200, 1)); });
        def("drowned", "Ahogado Kappa", 0x2050FF, "te ahoga 10 s y te frena", (v, m) -> { if (!v.hasEffect(ModEfectos.AHOGO)) v.addEffect(fx(ModEfectos.AHOGO, 200, 0)); v.addEffect(fx(MobEffects.MOVEMENT_SLOWDOWN, 60, 0)); });
        def("zombie_villager", "Aldeano Maldito", 0x7CFF4D, "te marea y te debilita", (v, m) -> { v.addEffect(fx(MobEffects.CONFUSION, 200, 0)); v.addEffect(fx(MobEffects.WEAKNESS, 200, 0)); });
        def("skeleton", "Esqueleto Glacial", 0x9EE7FF, "te congela", (v, m) -> { congelar(v, 140); v.addEffect(fx(MobEffects.MOVEMENT_SLOWDOWN, 120, 2)); });
        def("stray", "Espectro de Hielo", 0xD8F6FF, "te congela y te ciega", (v, m) -> { congelar(v, 160); v.addEffect(fx(MobEffects.BLINDNESS, 50, 0)); });
        def("spider", "Tsuchigumo", 0x5BD14A, "veneno fuerte y ceguera", (v, m) -> { v.addEffect(fx(MobEffects.POISON, 120, 1)); v.addEffect(fx(MobEffects.BLINDNESS, 60, 0)); });
        def("cave_spider", "Araña Sombría", 0x7A2BDF, "te marchita en la oscuridad", (v, m) -> { v.addEffect(fx(MobEffects.WITHER, 100, 0)); v.addEffect(fx(MobEffects.DARKNESS, 140, 0)); });
        def("creeper", "Creeper Radiactivo", 0xB6FF2E, "deja una nube tóxica al explotar", (v, m) -> v.addEffect(fx(MobEffects.POISON, 100, 1)));
        def("enderman", "Enderman del Vacío", 0x9B4DFF, "te teletransporta y te deja a oscuras", (v, m) -> {
            v.addEffect(fx(MobEffects.DARKNESS, 160, 0));
            for (int i = 0; i < 12; i++) {
                double x = v.getX() + (v.getRandom().nextDouble() - 0.5) * 16, z = v.getZ() + (v.getRandom().nextDouble() - 0.5) * 16;
                if (v.randomTeleport(x, v.getY() + v.getRandom().nextInt(6) - 3, z, true)) break;
            }
        });
        def("witch", "Bruja Yamauba", 0xD040FF, "te hace flotar y te marchita", (v, m) -> { v.addEffect(fx(MobEffects.LEVITATION, 40, 0)); v.addEffect(fx(MobEffects.WITHER, 100, 0)); });
        def("slime", "Slime Corrosivo", 0x9CFF3A, "corroe tu armadura", (v, m) -> {
            v.addEffect(fx(MobEffects.WEAKNESS, 120, 0));
            for (EquipmentSlot s : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
                ItemStack st = v.getItemBySlot(s);
                if (!st.isEmpty() && st.isDamageableItem()) st.hurtAndBreak(6, v, s);
            }
        });
        def("pillager", "Ronin Maldito", 0xFF3030, "fatiga y debilidad", (v, m) -> { v.addEffect(fx(MobEffects.DIG_SLOWDOWN, 200, 1)); v.addEffect(fx(MobEffects.WEAKNESS, 200, 0)); });
        def("vindicator", "Verdugo Oni", 0xFF3030, "fatiga y debilidad", (v, m) -> { v.addEffect(fx(MobEffects.DIG_SLOWDOWN, 200, 1)); v.addEffect(fx(MobEffects.WEAKNESS, 200, 0)); });
        def("piglin", "Oni Infernal", 0xFFC21A, "te prende fuego", (v, m) -> v.igniteForSeconds(6));
        def("zombified_piglin", "Oni Podrido", 0xFFC21A, "te prende fuego y te da hambre", (v, m) -> { v.igniteForSeconds(5); v.addEffect(fx(MobEffects.HUNGER, 160, 1)); });
        def("piglin_brute", "Oni Brutal", 0xFF8A00, "te prende fuego y te aturde", (v, m) -> { v.igniteForSeconds(6); v.addEffect(fx(MobEffects.CONFUSION, 120, 0)); });
        def("phantom", "Pesadilla", 0x3A3AFF, "te eleva y te deja a oscuras", (v, m) -> { v.addEffect(fx(MobEffects.LEVITATION, 30, 1)); v.addEffect(fx(MobEffects.DARKNESS, 100, 0)); });
        def("blaze", "Blaze Solar", 0xFFF05A, "te ciega y te quema", (v, m) -> { v.addEffect(fx(MobEffects.BLINDNESS, 60, 0)); v.igniteForSeconds(8); });
        def("magma_cube", "Magma Fundido", 0xFF4A10, "te quema y te frena", (v, m) -> { v.igniteForSeconds(6); v.addEffect(fx(MobEffects.MOVEMENT_SLOWDOWN, 100, 1)); });
    }

    public static Def def(Mob m) {
        return DEFS.get(BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).toString());
    }

    public static boolean mutado(Entity e) {
        return e.getTags().contains(TAG);
    }

    /** La llama DifficultyManager al aplicar los cambios a un mob. */
    public static void aplicar(Mob mob, Set<String> activas, boolean fresco) {
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString();
        Def d = DEFS.get(id);
        boolean debe = d != null && activas.contains(id);
        if (debe == mutado(mob)) return;
        if (debe) {
            mob.addTag(TAG);
            mod(mob, Attributes.MAX_HEALTH, MOD_VIDA, 0.5);
            mod(mob, Attributes.MOVEMENT_SPEED, MOD_VEL, 0.15);
            if (fresco) mob.setHealth(mob.getMaxHealth());
        } else {
            mob.removeTag(TAG);
            mod(mob, Attributes.MAX_HEALTH, MOD_VIDA, 0);
            mod(mob, Attributes.MOVEMENT_SPEED, MOD_VEL, 0);
            if (mob.getHealth() > mob.getMaxHealth()) mob.setHealth(mob.getMaxHealth());
        }
        PacketDistributor.sendToPlayersTrackingEntity(mob, new MutacionPayload(mob.getId(), debe ? d.color() : 0));
    }

    private static void mod(Mob m, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a, ResourceLocation id, double v) {
        AttributeInstance inst = m.getAttribute(a);
        if (inst == null) return;
        inst.removeModifier(id);
        if (v != 0) inst.addTransientModifier(new AttributeModifier(id, v, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }

    // ------------------------------------------------------------------ eventos

    @SubscribeEvent
    public static void tracking(PlayerEvent.StartTracking e) {
        if (e.getTarget() instanceof Mob m && mutado(m) && e.getEntity() instanceof ServerPlayer p) {
            Def d = def(m);
            if (d != null) PacketDistributor.sendToPlayer(p, new MutacionPayload(m.getId(), d.color()));
        }
    }

    @SubscribeEvent
    public static void golpe(LivingDamageEvent.Post e) {
        LivingEntity v = e.getEntity();
        if (v.level().isClientSide || e.getNewDamage() <= 0) return;
        if (!(e.getSource().getEntity() instanceof Mob m) || !mutado(m) || m == v) return;
        Def d = def(m);
        if (d != null) d.golpe().accept(v, m);
    }

    @SubscribeEvent
    public static void explosion(ExplosionEvent.Detonate e) {
        if (!(e.getExplosion().getDirectSourceEntity() instanceof Creeper c) || !mutado(c)) return;
        var lvl = e.getLevel();
        AreaEffectCloud nube = new AreaEffectCloud(lvl, c.getX(), c.getY(), c.getZ());
        nube.setRadius(4F);
        nube.setDuration(200);
        nube.setRadiusPerTick(-4F / 200);
        nube.setPotionContents(new PotionContents(Optional.empty(), Optional.of(0xB6FF2E),
                List.of(new MobEffectInstance(MobEffects.POISON, 120, 1), new MobEffectInstance(MobEffects.WITHER, 80, 0))));
        lvl.addFreshEntity(nube);
    }

    @SubscribeEvent
    public static void aura(EntityTickEvent.Post e) {
        Entity en = e.getEntity();
        if (en.tickCount % 8 != 0 || !(en.level() instanceof ServerLevel sl) || !(en instanceof Mob m) || !mutado(m)) return;
        Def d = def(m);
        if (d == null) return;
        int c = d.color();
        sl.sendParticles(new DustParticleOptions(new Vector3f(((c >> 16) & 255) / 255F, ((c >> 8) & 255) / 255F, (c & 255) / 255F), 1.3F),
                m.getX(), m.getY() + m.getBbHeight() * 0.6, m.getZ(), 3, m.getBbWidth() * 0.4, m.getBbHeight() * 0.35, m.getBbWidth() * 0.4, 0);
    }
}
