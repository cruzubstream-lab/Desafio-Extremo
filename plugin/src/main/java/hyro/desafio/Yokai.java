package hyro.desafio;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/** Yōkai: monstruos personalizados de la leyenda japonesa. */
public class Yokai implements Listener {

    private final DesafioExtremo pl;
    private final NamespacedKey KEY;
    private boolean creando = false;
    private final Set<UUID> activos = new HashSet<>();

    public Yokai(DesafioExtremo pl) {
        this.pl = pl;
        KEY = DesafioExtremo.key("yokai");
        Bukkit.getPluginManager().registerEvents(this, pl);
        DesafioExtremo.timer(this::habilidades, 40L, 40L);
    }

    public String tipo(Entity e) {
        String t = e.getPersistentDataContainer().get(KEY, PersistentDataType.STRING);
        if (t != null) return t;
        String mod = ModPuente.tipo(e);
        return "hija_jorogumo".equals(mod) ? "jorogumo_cria" : mod;
    }

    public boolean esYokai(Entity e) { return tipo(e) != null; }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent e) {
        if (creando || ModPuente.presente() || !pl.getConfig().getBoolean("yokai.activo", true)) return;
        CreatureSpawnEvent.SpawnReason r = e.getSpawnReason();
        if (r != CreatureSpawnEvent.SpawnReason.NATURAL && r != CreatureSpawnEvent.SpawnReason.SPAWNER
                && r != CreatureSpawnEvent.SpawnReason.REINFORCEMENTS) return;
        double prob = pl.getConfig().getDouble("yokai.probabilidad", 0.25);
        if (r == CreatureSpawnEvent.SpawnReason.SPAWNER) prob = pl.getConfig().getDouble("yokai.probabilidad-spawner", 0.5);
        if (ThreadLocalRandom.current().nextDouble() > prob) return;
        LivingEntity en = e.getEntity();
        String t = switch (en.getType()) {
            case ZOMBIE -> ThreadLocalRandom.current().nextBoolean() ? "oni" : "yurei";
            case HUSK -> "gaki";
            case SKELETON, STRAY -> "tengu";
            case DROWNED -> "kappa";
            case SPIDER, CAVE_SPIDER -> "jorogumo_cria";
            default -> null;
        };
        if (t != null) DesafioExtremo.later(() -> { if (en.isValid()) convertir(en, t); }, 1L);
    }

    public LivingEntity spawn(String t, Location l) {
        if (ModPuente.presente()) return ModPuente.aparecer(t.equals("jorogumo_cria") ? "hija_jorogumo" : t, l);
        EntityType et = switch (t) {
            case "oni", "yurei" -> EntityType.ZOMBIE;
            case "gaki" -> EntityType.HUSK;
            case "tengu" -> EntityType.SKELETON;
            case "kappa" -> EntityType.DROWNED;
            case "jorogumo_cria" -> EntityType.SPIDER;
            default -> null;
        };
        if (et == null || l.getWorld() == null) return null;
        creando = true;
        try {
            LivingEntity en = (LivingEntity) l.getWorld().spawnEntity(l, et);
            convertir(en, t);
            return en;
        } finally {
            creando = false;
        }
    }

    public LivingEntity spawnAleatorio(Location l) {
        String[] ts = {"oni", "yurei", "gaki", "tengu", "jorogumo_cria"};
        return spawn(ts[ThreadLocalRandom.current().nextInt(ts.length)], l);
    }

    private void vida(LivingEntity en, double hp) {
        AttributeInstance a = en.getAttribute(Attribute.GENERIC_MAX_HEALTH);
        if (a != null) { a.setBaseValue(hp); en.setHealth(hp); }
    }

    private void atr(LivingEntity en, Attribute at, double v) {
        AttributeInstance a = en.getAttribute(at);
        if (a != null) a.setBaseValue(v);
    }

    private ItemStack cuero(Material m, Color c) {
        ItemStack it = new ItemStack(m);
        LeatherArmorMeta lm = (LeatherArmorMeta) it.getItemMeta();
        lm.setColor(c);
        it.setItemMeta(lm);
        return it;
    }

    private ItemStack mascara(int cmd) {
        ItemStack it = new ItemStack(Material.PAPER);
        org.bukkit.inventory.meta.ItemMeta m = it.getItemMeta();
        m.setCustomModelData(cmd);
        it.setItemMeta(m);
        return it;
    }

    public void convertir(LivingEntity en, String t) {
        en.getPersistentDataContainer().set(KEY, PersistentDataType.STRING, t);
        activos.add(en.getUniqueId());
        EntityEquipment eq = en.getEquipment();
        en.setCustomNameVisible(false);
        if (eq != null) {
            eq.setHelmetDropChance(0); eq.setChestplateDropChance(0); eq.setLeggingsDropChance(0);
            eq.setBootsDropChance(0); eq.setItemInMainHandDropChance(0); eq.setItemInOffHandDropChance(0);
        }
        if (en instanceof Ageable ag) ag.setAdult();
        switch (t) {
            case "oni" -> {
                en.setCustomName(Fx.c("&c&lOni"));
                vida(en, 40);
                atr(en, Attribute.GENERIC_ATTACK_DAMAGE, 7);
                atr(en, Attribute.GENERIC_SCALE, 1.3);
                atr(en, Attribute.GENERIC_KNOCKBACK_RESISTANCE, 0.6);
                if (eq != null) {
                    eq.setHelmet(mascara(5101));
                    eq.setChestplate(cuero(Material.LEATHER_CHESTPLATE, Color.fromRGB(170, 20, 20)));
                    eq.setLeggings(cuero(Material.LEATHER_LEGGINGS, Color.fromRGB(40, 20, 20)));
                    eq.setItemInMainHand(new ItemStack(Material.IRON_AXE));
                }
            }
            case "yurei" -> {
                en.setCustomName(Fx.c("&b&oYūrei"));
                vida(en, 24);
                atr(en, Attribute.GENERIC_MOVEMENT_SPEED, 0.3);
                en.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, PotionEffect.INFINITE_DURATION, 0, false, false));
                en.setSilent(true);
                if (eq != null) {
                    eq.setHelmet(mascara(5104));
                    eq.setChestplate(cuero(Material.LEATHER_CHESTPLATE, Color.WHITE));
                    eq.setLeggings(cuero(Material.LEATHER_LEGGINGS, Color.WHITE));
                }
            }
            case "gaki" -> {
                en.setCustomName(Fx.c("&6Gaki"));
                vida(en, 26);
                atr(en, Attribute.GENERIC_SCALE, 0.8);
                atr(en, Attribute.GENERIC_MOVEMENT_SPEED, 0.32);
                if (eq != null) eq.setHelmet(mascara(5105));
            }
            case "tengu" -> {
                en.setCustomName(Fx.c("&3&lTengu"));
                vida(en, 30);
                atr(en, Attribute.GENERIC_MOVEMENT_SPEED, 0.3);
                if (eq != null) {
                    eq.setHelmet(mascara(5102));
                    eq.setChestplate(cuero(Material.LEATHER_CHESTPLATE, Color.fromRGB(30, 30, 30)));
                    ItemStack arco = new ItemStack(Material.BOW);
                    arco.addUnsafeEnchantment(org.bukkit.enchantments.Enchantment.PUNCH, 1);
                    eq.setItemInMainHand(arco);
                }
            }
            case "kappa" -> {
                en.setCustomName(Fx.c("&2&lKappa"));
                vida(en, 34);
                atr(en, Attribute.GENERIC_ATTACK_DAMAGE, 6);
                if (eq != null) {
                    eq.setHelmet(mascara(5103));
                    eq.setItemInMainHand(new ItemStack(Material.TRIDENT));
                }
            }
            case "jorogumo_cria" -> {
                en.setCustomName(Fx.c("&5Hija de Jorōgumo"));
                vida(en, 26);
                atr(en, Attribute.GENERIC_SCALE, 1.4);
            }
            default -> {}
        }
    }

    public void spawnKitsuneDorado(Location l) {
        creando = true;
        try {
            Fox f = l.getWorld().spawn(l, Fox.class, x -> {
                x.setFoxType(Fox.Type.SNOW);
                x.setCustomName(Fx.c("&6&l✦ Kitsune Dorado ✦"));
                x.setCustomNameVisible(true);
                x.setGlowing(true);
                x.setRemoveWhenFarAway(false);
                x.getPersistentDataContainer().set(KEY, PersistentDataType.STRING, "kitsune_dorado");
            });
            vida(f, 40);
            atr(f, Attribute.GENERIC_MOVEMENT_SPEED, 0.45);
            activos.add(f.getUniqueId());
        } finally {
            creando = false;
        }
    }

    private void habilidades() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Iterator<UUID> it = activos.iterator();
        while (it.hasNext()) {
            Entity e = Bukkit.getEntity(it.next());
            if (e == null || !e.isValid()) { it.remove(); continue; }
            String t = tipo(e);
            if (t == null) continue;
            LivingEntity target = (e instanceof Mob m) ? m.getTarget() : null;
            switch (t) {
                case "tengu" -> {
                    if (target != null && r.nextInt(4) == 0 && e.isOnGround()) {
                        Vector v = target.getLocation().toVector().subtract(e.getLocation().toVector()).normalize().multiply(0.8).setY(0.9);
                        e.setVelocity(v);
                        e.getWorld().spawnParticle(Particle.CLOUD, e.getLocation(), 10, 0.3, 0.1, 0.3, 0.05);
                    }
                }
                case "yurei" -> {
                    e.getWorld().spawnParticle(Particle.SOUL, e.getLocation().add(0, 1, 0), 2, 0.2, 0.4, 0.2, 0.01);
                    if (target != null && r.nextInt(5) == 0 && target.getLocation().distanceSquared(e.getLocation()) > 16) {
                        Location l = target.getLocation().clone().add(target.getLocation().getDirection().setY(0).normalize().multiply(-2));
                        if (l.getBlock().isPassable()) {
                            e.teleport(l);
                            e.getWorld().playSound(l, Sound.ENTITY_ENDERMAN_TELEPORT, 0.6f, 0.5f);
                        }
                    }
                }
                case "jorogumo_cria" -> {
                    if (target != null && r.nextInt(6) == 0 && target.getLocation().distanceSquared(e.getLocation()) < 64) {
                        Block b = target.getLocation().getBlock();
                        if (b.getType() == Material.AIR) {
                            b.setType(Material.COBWEB);
                            DesafioExtremo.later(() -> { if (b.getType() == Material.COBWEB) b.setType(Material.AIR); }, 100L);
                        }
                    }
                }
                case "oni" -> {
                    if (target != null && r.nextInt(8) == 0 && target.getLocation().distanceSquared(e.getLocation()) < 9) {
                        e.getWorld().playSound(e.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 0.7f, 1.2f);
                        target.setVelocity(target.getVelocity().add(new Vector(0, 0.6, 0)));
                        target.damage(3, e);
                    }
                }
                default -> {}
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (ModPuente.tipo(e.getDamager()) != null) return;   // el mod ya aplica sus efectos
        String t = tipo(e.getDamager());
        if (t == null || !(e.getEntity() instanceof LivingEntity v)) return;
        switch (t) {
            case "yurei" -> v.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 100, 0));
            case "gaki" -> v.addPotionEffect(new PotionEffect(PotionEffectType.HUNGER, 160, 2));
            case "jorogumo_cria" -> v.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 80, 0));
            case "kappa" -> v.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 1));
            default -> {}
        }
    }

    @EventHandler
    public void onTarget(EntityTargetEvent e) {
        if ("kitsune_dorado".equals(tipo(e.getEntity()))) e.setCancelled(true);
    }

    @EventHandler
    public void onDeath(EntityDeathEvent e) {
        String t = tipo(e.getEntity());
        if (t == null) return;
        activos.remove(e.getEntity().getUniqueId());
        Player k = e.getEntity().getKiller();
        if (ModPuente.tipo(e.getEntity()) != null) {   // criatura del mod: el botín lo da el mod
            if (k != null) pl.misiones.progreso(k, "MATAR_YOKAI", t, 1);
            return;
        }
        ThreadLocalRandom r = ThreadLocalRandom.current();
        String drop = switch (t) {
            case "oni" -> "cuerno_oni";
            case "yurei" -> "esencia_yurei";
            case "gaki" -> "hueso_gaki";
            case "tengu" -> "pluma_tengu";
            case "kappa" -> "plato_kappa";
            case "jorogumo_cria" -> "seda_maldita";
            default -> null;
        };
        if (t.equals("kitsune_dorado")) {
            e.getDrops().add(pl.encantos.pergaminoAleatorio());
            e.getDrops().add(pl.items.crear("fragmento_kami", 2));
            e.getDrops().add(new ItemStack(Material.GOLDEN_APPLE, 2));
            if (k != null) {
                Fx.broadcast("&6" + k.getName() + " &ecazó al &6&lKitsune Dorado&e.");
                pl.misiones.progreso(k, "MATAR_YOKAI", "kitsune_dorado", 1);
            }
            return;
        }
        if (drop != null && r.nextDouble() < pl.getConfig().getDouble("yokai.prob-drop", 0.6)) {
            e.getDrops().add(pl.items.crear(drop, 1 + (r.nextInt(4) == 0 ? 1 : 0)));
        }
        if (r.nextDouble() < pl.getConfig().getDouble("yokai.prob-fragmento", 0.02)) e.getDrops().add(pl.items.crear("fragmento_kami", 1));
        if (r.nextDouble() < pl.getConfig().getDouble("yokai.prob-pergamino", 0.01)) e.getDrops().add(pl.encantos.pergaminoAleatorio());
        e.setDroppedExp(e.getDroppedExp() * 2 + 5);
        if (k != null) pl.misiones.progreso(k, "MATAR_YOKAI", t, 1);
    }
}
