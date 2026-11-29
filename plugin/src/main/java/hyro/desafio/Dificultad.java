package hyro.desafio;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

/** Cambios de dificultad acumulables que salen en la ruleta naranja. */
public class Dificultad implements Listener {

    public static final LinkedHashMap<String, String[]> MODS = new LinkedHashMap<>();
    static {
        MODS.put("creepers_cargados", new String[]{"Los creepers aparecen CARGADOS", "Raijin bendijo a las bestias verdes"});
        MODS.put("sin_aire", new String[]{"Ya NO se puede respirar bajo el agua", "El mar pertenece a Ryūjin"});
        MODS.put("caida_doble", new String[]{"El daño por caída es DOBLE", "La tierra os reclama"});
        MODS.put("zombis_veloces", new String[]{"Los zombis son más RÁPIDOS", "Los muertos tienen prisa"});
        MODS.put("aranas_veneno", new String[]{"Las arañas ENVENENAN", "Las hijas de Jorōgumo despiertan"});
        MODS.put("flechas_fuego", new String[]{"Los esqueletos disparan flechas de FUEGO", "Kagutsuchi arde en sus arcos"});
        MODS.put("mobs_fuertes", new String[]{"Los monstruos tienen +50% de VIDA", "El Yomi los fortalece"});
        MODS.put("hambre_voraz", new String[]{"El hambre baja el DOBLE de rápido", "La maldición de los Gaki"});
        MODS.put("noche_oscura", new String[]{"Las noches traen OSCURIDAD", "Tsukuyomi apaga la luna"});
    }

    private final DesafioExtremo pl;

    public Dificultad(DesafioExtremo pl) {
        this.pl = pl;
        Bukkit.getPluginManager().registerEvents(this, pl);
        DesafioExtremo.timer(this::tick, 40L, 20L);
    }

    public boolean on(String id) { return pl.data.modificadores.contains(id); }

    /** Activa un modificador al azar que no esté activo. Devuelve su id o null. */
    public String activarAleatorio() {
        List<String> libres = new ArrayList<>();
        List<String> permitidos = pl.getConfig().getStringList("ruleta.modificadores-permitidos");
        for (String k : MODS.keySet()) if (!on(k) && (permitidos.isEmpty() || permitidos.contains(k))) libres.add(k);
        if (libres.isEmpty()) return null;
        String id = libres.get(new Random().nextInt(libres.size()));
        pl.data.modificadores.add(id);
        pl.data.save();
        return id;
    }

    private void tick() {
        if (pl.data.modificadores.isEmpty()) return;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR) continue;
            if (on("sin_aire") && p.getEyeLocation().getBlock().getType() == Material.WATER) {
                boolean protegido = p.hasPotionEffect(PotionEffectType.WATER_BREATHING) || p.hasPotionEffect(PotionEffectType.CONDUIT_POWER)
                        || pl.encantos.nivel(p.getInventory().getHelmet(), "suijin") > 0;
                if (!protegido) {
                    p.setRemainingAir(0);
                    p.damage(2.0);
                }
            }
            if (on("noche_oscura") && esNoche(p.getWorld()) && p.getWorld().getEnvironment() == World.Environment.NORMAL) {
                p.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 60, 0, true, false, false));
            }
        }
    }

    private boolean esNoche(World w) {
        long t = w.getTime();
        return t > 13000 && t < 23000;
    }

    // ------------------------------------------------------------------ dificultad que sube cada día

    private static final String[][] DIAS = {
            {"El Despertar", "Los yōkai observan desde las sombras"},
            {"La Primera Sangre", "Los monstruos son más fuertes"},
            {"Las Puertas del Infierno", "Algunos monstruos llevan armadura · el Nether se abre"},
            {"La Furia de los Oni", "Algunos monstruos nacen con Fuerza"},
            {"El Día del Gulag", "Tu regeneración natural se reduce a la mitad"},
            {"La Tormenta de Susanoo", "Los creepers explotan antes y más fuerte"},
            {"El Fin de los Dioses", "Todo es más rápido. Orochi despierta a las 7 PM"}};

    public double mult(String que) {
        int d = Math.max(1, pl.dia());
        return 1 + pl.getConfig().getDouble("dificultad-diaria." + que + "-por-dia", que.equals("vida") ? 0.2 : que.equals("daño") ? 0.12 : 0.025) * (d - 1);
    }

    public void anunciarDia(int d) {
        if (d < 1 || d > DIAS.length) return;
        String[] t = DIAS[d - 1];
        java.util.List<String[]> f = new java.util.ArrayList<>();
        f.add(new String[]{"&4&l" + d, ""});
        f.add(new String[]{"&4&lDÍA " + d, ""});
        f.add(new String[]{"&4&lDÍA " + d, "&c" + t[0]});
        f.add(new String[]{"&c&lDÍA " + d, "&7" + t[1]});
        Fx.animate(Bukkit.getOnlinePlayers(), f, 15, 80);
        Fx.soundAll("dificultad", org.bukkit.Sound.ENTITY_ELDER_GUARDIAN_CURSE, 1f, 0.6f);
        Fx.broadcast("&4&lDÍA " + d + " — " + t[0] + "&7: " + t[1] + ". &8(Monstruos: vida x" + String.format("%.2f", mult("vida"))
                + ", daño x" + String.format("%.2f", mult("daño")) + ")");
    }

    private void escalar(LivingEntity en) {
        if (!en.isValid() || en.getPersistentDataContainer().has(DesafioExtremo.key("escalado"), org.bukkit.persistence.PersistentDataType.BYTE)) return;
        if ("orochi".equals(pl.jefes.tipo(en)) || "orochi".equals(ModPuente.tipo(en))) return;
        en.getPersistentDataContainer().set(DesafioExtremo.key("escalado"), org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);
        int d = Math.max(1, pl.dia());
        AttributeInstance hp = en.getAttribute(Attribute.GENERIC_MAX_HEALTH);
        if (hp != null) { hp.setBaseValue(Math.min(1024, hp.getBaseValue() * mult("vida"))); en.setHealth(hp.getBaseValue()); }
        AttributeInstance dmg = en.getAttribute(Attribute.GENERIC_ATTACK_DAMAGE);
        if (dmg != null) dmg.setBaseValue(dmg.getBaseValue() * mult("daño"));
        AttributeInstance spd = en.getAttribute(Attribute.GENERIC_MOVEMENT_SPEED);
        if (spd != null) spd.setBaseValue(spd.getBaseValue() * mult("velocidad"));
        java.util.concurrent.ThreadLocalRandom r = java.util.concurrent.ThreadLocalRandom.current();
        if (d >= 3 && (en instanceof Zombie || en instanceof AbstractSkeleton) && en.getEquipment() != null) {
            ItemStack pecho = en.getEquipment().getChestplate();
            if ((pecho == null || pecho.getType() == Material.AIR) && r.nextDouble() < 0.15 + 0.08 * d) {
                en.getEquipment().setChestplate(new ItemStack(d >= 6 ? Material.DIAMOND_CHESTPLATE : Material.IRON_CHESTPLATE));
                en.getEquipment().setChestplateDropChance(0.02f);
            }
        }
        if (d >= 4 && r.nextDouble() < 0.1 + 0.05 * d)
            en.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, PotionEffect.INFINITE_DURATION, 0, true, false));
        if (d >= 6 && en instanceof Creeper c) { c.setMaxFuseTicks(18); c.setExplosionRadius(4); }
        if (d >= 7) en.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION, 0, true, false));
    }

    @EventHandler(ignoreCancelled = true)
    public void onRegen(org.bukkit.event.entity.EntityRegainHealthEvent e) {
        if (!(e.getEntity() instanceof Player) || pl.dia() < pl.getConfig().getInt("dificultad-diaria.dia-regeneracion-reducida", 5)) return;
        if (e.getRegainReason() == org.bukkit.event.entity.EntityRegainHealthEvent.RegainReason.SATIATED) e.setAmount(e.getAmount() * 0.5);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent e) {
        LivingEntity en = e.getEntity();
        if (pl.data.iniciado && en instanceof Monster && pl.getConfig().getBoolean("dificultad-diaria.activa", true)) {
            DesafioExtremo.later(() -> escalar(en), 3L);
        }
        if (on("creepers_cargados") && en instanceof Creeper) ((Creeper) en).setPowered(true);
        if (on("zombis_veloces") && en instanceof Zombie) {
            AttributeInstance a = en.getAttribute(Attribute.GENERIC_MOVEMENT_SPEED);
            if (a != null) a.setBaseValue(a.getBaseValue() * 1.35);
        }
        if (on("mobs_fuertes") && en instanceof Monster) {
            AttributeInstance a = en.getAttribute(Attribute.GENERIC_MAX_HEALTH);
            if (a != null) {
                a.setBaseValue(a.getBaseValue() * 1.5);
                en.setHealth(a.getBaseValue());
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onFall(EntityDamageEvent e) {
        if (on("caida_doble") && e.getEntity() instanceof Player && e.getCause() == EntityDamageEvent.DamageCause.FALL) {
            e.setDamage(e.getDamage() * 2);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (on("aranas_veneno") && e.getDamager() instanceof Spider && e.getEntity() instanceof LivingEntity) {
            ((LivingEntity) e.getEntity()).addPotionEffect(new PotionEffect(PotionEffectType.POISON, 100, 0));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent e) {
        if (on("flechas_fuego") && e.getEntity() instanceof AbstractSkeleton) e.getProjectile().setFireTicks(200);
    }

    @EventHandler(ignoreCancelled = true)
    public void onFood(FoodLevelChangeEvent e) {
        if (on("hambre_voraz") && e.getEntity() instanceof Player) {
            Player p = (Player) e.getEntity();
            int diff = p.getFoodLevel() - e.getFoodLevel();
            if (diff > 0) e.setFoodLevel(Math.max(0, p.getFoodLevel() - diff * 2));
        }
    }

    @SuppressWarnings("unused")
    private static ItemStack nada() { return null; }
}
