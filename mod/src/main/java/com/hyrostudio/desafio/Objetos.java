package com.hyrostudio.desafio;

import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.List;

/** Todos los objetos del mod. */
public final class Objetos {
    private Objetos() {}

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(DesafioMod.MODID);
    public static final DeferredRegister<ArmorMaterial> MATERIALES_ARMADURA = DeferredRegister.create(Registries.ARMOR_MATERIAL, DesafioMod.MODID);

    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> MATERIAL_TENGU = MATERIALES_ARMADURA.register("tengu", () -> new ArmorMaterial(
            Util.make(new EnumMap<>(ArmorItem.Type.class), m -> {
                m.put(ArmorItem.Type.BOOTS, 3); m.put(ArmorItem.Type.LEGGINGS, 6); m.put(ArmorItem.Type.CHESTPLATE, 8);
                m.put(ArmorItem.Type.HELMET, 3); m.put(ArmorItem.Type.BODY, 11);
            }), 18, SoundEvents.ARMOR_EQUIP_LEATHER, () -> Ingredient.of(Items.FEATHER),
            List.of(new ArmorMaterial.Layer(DesafioMod.id("tengu"))), 3.0F, 0.1F));

    // ------------------------------------------------------------------ materiales
    public static final DeferredItem<Item> CUERNO_ONI = material("cuerno_oni", Rarity.COMMON);
    public static final DeferredItem<Item> PLUMA_TENGU = material("pluma_tengu", Rarity.COMMON);
    public static final DeferredItem<Item> PLATO_KAPPA = material("plato_kappa", Rarity.COMMON);
    public static final DeferredItem<Item> SEDA_MALDITA = material("seda_maldita", Rarity.COMMON);
    public static final DeferredItem<Item> ESENCIA_YUREI = material("esencia_yurei", Rarity.UNCOMMON);
    public static final DeferredItem<Item> POLVO_GAKI = material("hueso_gaki", Rarity.COMMON);
    public static final DeferredItem<Item> FRAGMENTO_KAMI = material("fragmento_kami", Rarity.RARE);
    public static final DeferredItem<Item> CORAZON_SHUTEN = material("corazon_shuten", Rarity.EPIC);
    public static final DeferredItem<Item> COLA_KITSUNE = material("cola_kitsune", Rarity.EPIC);
    public static final DeferredItem<Item> OJO_JOROGUMO = material("ojo_jorogumo", Rarity.EPIC);
    public static final DeferredItem<Item> ESCAMA_OROCHI = material("escama_orochi", Rarity.EPIC);

    // ------------------------------------------------------------------ legendarios
    public static final DeferredItem<Item> KUSANAGI = ITEMS.register("kusanagi", () -> new Kusanagi(leg().attributes(SwordItem.createAttributes(Tiers.NETHERITE, 5, -2.2F))));
    public static final DeferredItem<Item> MURAMASA = ITEMS.register("muramasa", () -> new Legendaria(leg().attributes(SwordItem.createAttributes(Tiers.NETHERITE, 4, -2.0F)),
            "Una hoja maldita sedienta de sangre.", "Pasiva: Sed de Sangre — roba 15% del daño como vida; +30% de daño con menos de 40% de vida."));
    public static final DeferredItem<Item> RAIJIN = ITEMS.register("raijin", () -> new Raijin(leg().attributes(SwordItem.createAttributes(Tiers.NETHERITE, 8, -3.1F))));
    public static final DeferredItem<Item> SUSANOO = ITEMS.register("susanoo", () -> new Susanoo(leg().attributes(SwordItem.createAttributes(Tiers.NETHERITE, 7, -3.0F))));
    public static final DeferredItem<Item> FUJIN = ITEMS.register("fujin", () -> new Fujin(leg()));
    public static final DeferredItem<Item> KAGAMI = ITEMS.register("kagami", () -> new Kagami(leg()));
    public static final DeferredItem<Item> MAGATAMA = ITEMS.register("magatama", () -> new Magatama(leg()));
    public static final DeferredItem<Item> HACHIMAN = ITEMS.register("hachiman", () -> new Hachiman(leg().durability(1200)));
    public static final DeferredItem<Item> MASCARA_ONI = ITEMS.register("mascara_oni", () -> new MascaraOni(leg().attributes(ItemAttributeModifiers.builder()
            .add(Attributes.ARMOR, new AttributeModifier(DesafioMod.id("mascara_armadura"), 4, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.HEAD)
            .add(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(DesafioMod.id("mascara_dureza"), 3, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.HEAD)
            .build())));
    public static final DeferredItem<Item> GETA_TENGU = ITEMS.register("geta_tengu", () -> new GetaTengu(MATERIAL_TENGU,
            leg().durability(ArmorItem.Type.BOOTS.getDurability(37))));
    public static final DeferredItem<Item> OFUDA = ITEMS.register("ofuda", () -> new Ofuda(new Item.Properties().rarity(Rarity.UNCOMMON).stacksTo(16)));

    private static Item.Properties leg() {
        return new Item.Properties().rarity(Rarity.EPIC).fireResistant().stacksTo(1);
    }

    private static DeferredItem<Item> material(String id, Rarity r) {
        return ITEMS.register(id, () -> new Item(new Item.Properties().rarity(r)));
    }

    static SoundEvent sonido(String id) {
        return SoundEvent.createVariableRangeEvent(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("desafio", id));
    }

    static void tip(List<Component> t, String... lineas) {
        for (int i = 0; i < lineas.length; i++) {
            t.add(Component.literal(lineas[i]).withStyle(i == 0 ? ChatFormatting.GRAY : ChatFormatting.GOLD));
        }
        t.add(Component.literal("✦ LEGENDARIO ✦").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
    }

    static boolean dañable(Player p, Entity e) {
        return e instanceof LivingEntity le && e != p && le.isAlive() && !(e instanceof Player o && (o.isSpectator() || o.isCreative()));
    }

    // ================================================================== clases

    /** Espada legendaria sin habilidad activa (la pasiva va en Combate). */
    public static class Legendaria extends SwordItem {
        private final String[] desc;
        public Legendaria(Item.Properties p, String... desc) { super(Tiers.NETHERITE, p); this.desc = desc; }
        @Override public void appendHoverText(ItemStack s, Item.TooltipContext c, List<Component> t, TooltipFlag f) { tip(t, desc); }
    }

    public static class Kusanagi extends Legendaria {
        public Kusanagi(Item.Properties p) { super(p, "La espada de Susanoo, cortadora de hierba.", "Clic derecho: Tajo del Huracán — te lanzas y cortas todo a tu paso (25s)."); }
        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
            ItemStack st = p.getItemInHand(hand);
            if (!level.isClientSide && level instanceof ServerLevel sl) {
                Vec3 dir = p.getLookAngle().multiply(1, 0, 1).normalize();
                p.setDeltaMovement(dir.x * 2.4, 0.25, dir.z * 2.4);
                p.hurtMarked = true;
                AABB zona = p.getBoundingBox().expandTowards(dir.scale(8)).inflate(1.5);
                for (Entity e : level.getEntities(p, zona, x -> dañable(p, x))) {
                    e.hurt(p.damageSources().playerAttack(p), 10);
                    sl.sendParticles(ParticleTypes.SWEEP_ATTACK, e.getX(), e.getY(0.5), e.getZ(), 2, 0.3, 0.3, 0.3, 0);
                }
                for (int i = 0; i < 8; i++) {
                    Vec3 v = p.position().add(dir.scale(i));
                    sl.sendParticles(ParticleTypes.CLOUD, v.x, v.y + 0.3, v.z, 3, 0.2, 0.1, 0.2, 0.02);
                    sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, v.x, v.y + 1, v.z, 4, 0.3, 0.3, 0.3, 0.1);
                }
                level.playSound(null, p.getX(), p.getY(), p.getZ(), sonido("kusanagi"), SoundSource.PLAYERS, 1f, 1f);
                level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1f, 0.6f);
                p.getCooldowns().addCooldown(this, 25 * 20);
            }
            return InteractionResultHolder.sidedSuccess(st, level.isClientSide());
        }
    }

    public static class Raijin extends Legendaria {
        public Raijin(Item.Properties p) { super(p, "El martillo-tambor del dios del trueno.", "Clic derecho: Juicio del Trueno — rayo donde miras, hasta 30 bloques (20s)."); }
        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
            ItemStack st = p.getItemInHand(hand);
            if (!level.isClientSide && level instanceof ServerLevel sl) {
                HitResult hit = p.pick(30, 0, false);
                Vec3 pos = hit.getType() == HitResult.Type.BLOCK ? ((BlockHitResult) hit).getLocation() : p.getEyePosition().add(p.getLookAngle().scale(30));
                Entity objetivo = null;
                double mejor = 30 * 30;
                for (Entity e : level.getEntities(p, p.getBoundingBox().expandTowards(p.getLookAngle().scale(30)).inflate(1.5), x -> dañable(p, x))) {
                    Vec3 rel = e.position().subtract(p.getEyePosition());
                    double proy = rel.dot(p.getLookAngle());
                    if (proy > 0 && rel.subtract(p.getLookAngle().scale(proy)).lengthSqr() < 2.5 && proy * proy < mejor) { mejor = proy * proy; objetivo = e; }
                }
                if (objetivo != null) pos = objetivo.position();
                LightningBolt rayo = EntityType.LIGHTNING_BOLT.create(level);
                if (rayo != null) { rayo.moveTo(pos); rayo.setVisualOnly(true); level.addFreshEntity(rayo); }
                for (Entity e : level.getEntities(p, new AABB(pos, pos).inflate(3), x -> dañable(p, x))) {
                    e.hurt(p.damageSources().playerAttack(p), 9);
                    e.igniteForSeconds(3);
                }
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.x, pos.y + 1, pos.z, 60, 1.2, 1.2, 1.2, 0.3);
                level.playSound(null, pos.x, pos.y, pos.z, sonido("raijin"), SoundSource.PLAYERS, 1.5f, 1f);
                p.getCooldowns().addCooldown(this, 20 * 20);
            }
            return InteractionResultHolder.sidedSuccess(st, level.isClientSide());
        }
    }

    public static class Susanoo extends Legendaria {
        public Susanoo(Item.Properties p) { super(p, "El hacha de la tormenta y el mar.", "Clic derecho: Ola Divina — golpea y aturde a todos en 5 bloques (30s)."); }
        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
            ItemStack st = p.getItemInHand(hand);
            if (!level.isClientSide && level instanceof ServerLevel sl) {
                for (Entity e : level.getEntities(p, p.getBoundingBox().inflate(5, 3, 5), x -> dañable(p, x))) {
                    e.hurt(p.damageSources().playerAttack(p), 8);
                    if (e instanceof LivingEntity le) le.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 3));
                    e.setDeltaMovement(e.getDeltaMovement().add(0, 0.6, 0));
                    e.hurtMarked = true;
                }
                sl.sendParticles(ParticleTypes.SPLASH, p.getX(), p.getY() + 0.2, p.getZ(), 300, 3, 0.3, 3, 0.5);
                sl.sendParticles(ParticleTypes.BUBBLE_POP, p.getX(), p.getY() + 0.5, p.getZ(), 150, 3, 0.5, 3, 0.1);
                level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 1.5f, 0.5f);
                p.getCooldowns().addCooldown(this, 30 * 20);
            }
            return InteractionResultHolder.sidedSuccess(st, level.isClientSide());
        }
    }

    public static class Fujin extends Item {
        public Fujin(Item.Properties p) { super(p); }
        @Override public void appendHoverText(ItemStack s, Item.TooltipContext c, List<Component> t, TooltipFlag f) {
            tip(t, "El abanico del dios del viento.", "Clic derecho: Vendaval — empuja a todos y te eleva (15s)."); }
        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
            ItemStack st = p.getItemInHand(hand);
            if (!level.isClientSide && level instanceof ServerLevel sl) {
                p.setDeltaMovement(p.getDeltaMovement().x, 1.3, p.getDeltaMovement().z);
                p.hurtMarked = true;
                p.fallDistance = 0;
                for (Entity e : level.getEntities(p, p.getBoundingBox().inflate(6, 4, 6), x -> dañable(p, x))) {
                    Vec3 v = e.position().subtract(p.position()).normalize().scale(2.0);
                    e.setDeltaMovement(v.x, 0.7, v.z);
                    e.hurtMarked = true;
                }
                sl.sendParticles(ParticleTypes.GUST, p.getX(), p.getY(), p.getZ(), 6, 2, 0.5, 2, 0);
                level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BREEZE_WIND_CHARGE_BURST, SoundSource.PLAYERS, 1f, 0.8f);
                p.getCooldowns().addCooldown(this, 15 * 20);
            }
            return InteractionResultHolder.sidedSuccess(st, level.isClientSide());
        }
    }

    public static class Kagami extends Item {
        public Kagami(Item.Properties p) { super(p); }
        @Override public void appendHoverText(ItemStack s, Item.TooltipContext c, List<Component> t, TooltipFlag f) {
            tip(t, "El espejo sagrado de Amaterasu.", "Pasiva (en cualquier mano): devuelve 25% del daño cuerpo a cuerpo.",
                    "Clic derecho: Espejo Solar — 5s devolviendo el 100% (60s)."); }
        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
            ItemStack st = p.getItemInHand(hand);
            if (!level.isClientSide) {
                p.getPersistentData().putLong("desafio_espejo", level.getGameTime() + 100);
                level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1f, 1.5f);
                p.displayClientMessage(Component.literal("✦ Espejo Solar activo (5s)").withStyle(ChatFormatting.LIGHT_PURPLE), true);
                p.getCooldowns().addCooldown(this, 60 * 20);
            }
            return InteractionResultHolder.sidedSuccess(st, level.isClientSide());
        }
    }

    public static class Magatama extends Item {
        public Magatama(Item.Properties p) { super(p); }
        @Override public void appendHoverText(ItemStack s, Item.TooltipContext c, List<Component> t, TooltipFlag f) {
            tip(t, "La joya curva de los emperadores.", "Clic derecho: Aliento de Vida — cura 5 corazones y quita efectos negativos (90s)."); }
        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
            ItemStack st = p.getItemInHand(hand);
            if (!level.isClientSide && level instanceof ServerLevel sl) {
                p.heal(10);
                List<Holder<net.minecraft.world.effect.MobEffect>> malos = p.getActiveEffects().stream()
                        .map(MobEffectInstance::getEffect).filter(e -> e.value().getCategory() == MobEffectCategory.HARMFUL).toList();
                malos.forEach(p::removeEffect);
                sl.sendParticles(ParticleTypes.HEART, p.getX(), p.getY() + 2, p.getZ(), 12, 0.6, 0.4, 0.6, 0);
                sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 1, p.getZ(), 30, 0.6, 0.8, 0.6, 0);
                level.playSound(null, p.getX(), p.getY(), p.getZ(), sonido("magatama"), SoundSource.PLAYERS, 1f, 1f);
                p.getCooldowns().addCooldown(this, 90 * 20);
            }
            return InteractionResultHolder.sidedSuccess(st, level.isClientSide());
        }
    }

    public static class Ofuda extends Item {
        public Ofuda(Item.Properties p) { super(p); }
        @Override public void appendHoverText(ItemStack s, Item.TooltipContext c, List<Component> t, TooltipFlag f) {
            t.add(Component.literal("Talismán de papel sagrado (un solo uso).").withStyle(ChatFormatting.GRAY));
            t.add(Component.literal("Clic derecho: Resistencia II por 30s").withStyle(ChatFormatting.GOLD)); }
        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
            ItemStack st = p.getItemInHand(hand);
            if (!level.isClientSide) {
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 600, 1));
                st.consume(1, p);
                level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 0.8f);
            }
            return InteractionResultHolder.sidedSuccess(st, level.isClientSide());
        }
    }

    public static class Hachiman extends BowItem {
        public Hachiman(Item.Properties p) { super(p); }
        @Override public void appendHoverText(ItemStack s, Item.TooltipContext c, List<Component> t, TooltipFlag f) {
            tip(t, "El arco yumi del dios de la guerra.", "Pasiva: Lluvia de Flechas — dispara 3 flechas (cada 8s)."); }
        @Override
        public void releaseUsing(ItemStack stack, Level level, LivingEntity ent, int timeLeft) {
            super.releaseUsing(stack, level, ent, timeLeft);
            if (level.isClientSide || !(ent instanceof Player p)) return;
            float fuerza = getPowerForTime(getUseDuration(stack, ent) - timeLeft);
            if (fuerza < 0.3F) return;
            long ahora = level.getGameTime();
            if (p.getPersistentData().getLong("desafio_hachiman") > ahora) return;
            p.getPersistentData().putLong("desafio_hachiman", ahora + 160);
            for (int lado : new int[]{-1, 1}) {
                AbstractArrow a = ((ArrowItem) Items.ARROW).createArrow(level, new ItemStack(Items.ARROW), p, stack);
                a.shootFromRotation(p, p.getXRot(), p.getYRot() + 8 * lado, 0, fuerza * 3.0F, 1.0F);
                a.pickup = AbstractArrow.Pickup.DISALLOWED;
                a.setCritArrow(fuerza >= 1.0F);
                level.addFreshEntity(a);
            }
        }
    }

    public static class MascaraOni extends Item implements Equipable {
        public MascaraOni(Item.Properties p) { super(p); }
        @Override public EquipmentSlot getEquipmentSlot() { return EquipmentSlot.HEAD; }
        @Override public Holder<SoundEvent> getEquipSound() { return SoundEvents.ARMOR_EQUIP_NETHERITE; }
        @Override public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) { return swapWithEquipmentSlot(this, level, p, hand); }
        @Override public void appendHoverText(ItemStack s, Item.TooltipContext c, List<Component> t, TooltipFlag f) {
            tip(t, "El rostro de un demonio. Se lleva en la cabeza.", "Pasiva: Furia del Oni — resistencia al fuego y Fuerza I siempre; Fuerza II de noche o en el Nether."); }
        @Override
        public void inventoryTick(ItemStack st, Level level, Entity e, int slot, boolean sel) {
            if (level.isClientSide || !(e instanceof Player p) || p.getItemBySlot(EquipmentSlot.HEAD) != st || level.getGameTime() % 20 != 0) return;
            boolean noche = !level.isDay() || level.dimensionType().hasCeiling();
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 80, noche ? 1 : 0, true, false, true));
            p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 80, 0, true, false, true));
        }
    }

    public static class GetaTengu extends ArmorItem {
        public GetaTengu(Holder<ArmorMaterial> m, Item.Properties p) { super(m, ArmorItem.Type.BOOTS, p); }
        @Override public void appendHoverText(ItemStack s, Item.TooltipContext c, List<Component> t, TooltipFlag f) {
            tip(t, "Sandalias de los espíritus de la montaña.", "Pasiva: Alas de Tengu — Salto II y sin daño por caída."); }
        @Override
        public void inventoryTick(ItemStack st, Level level, Entity e, int slot, boolean sel) {
            if (level.isClientSide || !(e instanceof Player p) || p.getItemBySlot(EquipmentSlot.FEET) != st || level.getGameTime() % 40 != 0) return;
            p.addEffect(new MobEffectInstance(MobEffects.JUMP, 60, 1, true, false, true));
        }
    }
}
