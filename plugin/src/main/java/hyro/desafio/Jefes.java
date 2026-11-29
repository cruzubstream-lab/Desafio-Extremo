package hyro.desafio;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/** Jefes de mazmorra y jefe final. */
public class Jefes implements Listener {

    static class Activo {
        final String id;
        final LivingEntity e;
        final BossBar bar;
        final Set<Integer> fases = new HashSet<>();
        Activo(String id, LivingEntity e, BossBar bar) { this.id = id; this.e = e; this.bar = bar; }
    }

    private final DesafioExtremo pl;
    private final NamespacedKey KEY;
    private final Map<UUID, Activo> activos = new HashMap<>();
    private long orochiInicio = 0;

    public Jefes(DesafioExtremo pl) {
        this.pl = pl;
        KEY = DesafioExtremo.key("jefe");
        Bukkit.getPluginManager().registerEvents(this, pl);
        DesafioExtremo.timer(this::tickBarras, 10L, 10L);
        DesafioExtremo.timer(this::tickHabilidades, 60L, 60L);
        DesafioExtremo.later(() -> {
            for (World w : Bukkit.getWorlds()) for (LivingEntity e : w.getLivingEntities()) huerfano(e);
        }, 40L);
    }

    /** Tras un reinicio, un jefe que quedó en el mundo pierde su barra y habilidades: se retira. */
    private void huerfano(Entity e) {
        if (e instanceof LivingEntity && tipo(e) != null && !activos.containsKey(e.getUniqueId())) e.remove();
    }

    @EventHandler
    public void onLoad(org.bukkit.event.world.EntitiesLoadEvent e) {
        for (Entity en : e.getEntities()) huerfano(en);
    }

    public static String nombre(String id) {
        return switch (id) {
            case "shuten" -> "&4&lShuten-dōji, Rey de los Oni";
            case "tamamo" -> "&6&lTamamo-no-Mae, Kitsune de Nueve Colas";
            case "jorogumo" -> "&5&lJorōgumo, la Tejedora";
            case "orochi" -> "&2&lYamata-no-Orochi";
            default -> id;
        };
    }

    private final Map<UUID, String> delMod = new HashMap<>();

    public boolean vivo(String id) {
        for (Activo a : activos.values()) if (a.id.equals(id) && a.e.isValid()) return true;
        if (ModPuente.presente()) for (World w : Bukkit.getWorlds()) if (ModPuente.hayViva(w, id)) return true;
        return false;
    }

    public LivingEntity spawn(String id, Location l) {
        if (ModPuente.presente()) {
            LivingEntity e = ModPuente.aparecer(id, l);
            if (e != null) {
                delMod.put(e.getUniqueId(), id);
                l.getWorld().strikeLightningEffect(l);
                for (Player p : l.getWorld().getPlayers()) {
                    if (p.getLocation().distanceSquared(l) < 80 * 80) {
                        Fx.animate(List.of(p), List.of(new String[]{"&4⚠", ""}, new String[]{"&4&l⚠ JEFE ⚠", ""},
                                new String[]{Fx.c(nombre(id)), "&7Ha despertado..."}), 5, 60);
                        Fx.sound(p, "jefe_" + id, Sound.ENTITY_WITHER_SPAWN, 1f, id.equals("orochi") ? 0.5f : 0.8f);
                    }
                }
            }
            return e;
        }
        World w = l.getWorld();
        LivingEntity e;
        double hp;
        switch (id) {
            case "shuten" -> {
                Zombie z = w.spawn(l, Zombie.class, x -> x.setAdult());
                EntityEquipment eq = z.getEquipment();
                eq.setHelmet(cuero(Material.LEATHER_HELMET, Color.fromRGB(120, 0, 0)));
                eq.setChestplate(new ItemStack(Material.NETHERITE_CHESTPLATE));
                eq.setLeggings(cuero(Material.LEATHER_LEGGINGS, Color.fromRGB(60, 0, 0)));
                eq.setItemInMainHand(new ItemStack(Material.NETHERITE_AXE));
                atr(z, Attribute.GENERIC_SCALE, 2.4);
                atr(z, Attribute.GENERIC_ATTACK_DAMAGE, 14);
                atr(z, Attribute.GENERIC_KNOCKBACK_RESISTANCE, 1);
                atr(z, Attribute.GENERIC_MOVEMENT_SPEED, 0.27);
                e = z;
                hp = pl.getConfig().getDouble("jefes.vida.shuten", 450);
            }
            case "tamamo" -> {
                Evoker ev = w.spawn(l, Evoker.class);
                atr(ev, Attribute.GENERIC_SCALE, 1.7);
                atr(ev, Attribute.GENERIC_MOVEMENT_SPEED, 0.4);
                e = ev;
                hp = pl.getConfig().getDouble("jefes.vida.tamamo", 380);
            }
            case "jorogumo" -> {
                Spider s = w.spawn(l, Spider.class);
                atr(s, Attribute.GENERIC_SCALE, 3.5);
                atr(s, Attribute.GENERIC_ATTACK_DAMAGE, 10);
                atr(s, Attribute.GENERIC_KNOCKBACK_RESISTANCE, 1);
                e = s;
                hp = pl.getConfig().getDouble("jefes.vida.jorogumo", 420);
            }
            case "orochi" -> {
                Ravager rv = w.spawn(l, Ravager.class);
                atr(rv, Attribute.GENERIC_SCALE, 2.2);
                atr(rv, Attribute.GENERIC_KNOCKBACK_RESISTANCE, 1);
                atr(rv, Attribute.GENERIC_ATTACK_DAMAGE, 16);
                e = rv;
                hp = pl.getConfig().getDouble("jefes.vida.orochi", 1000);
            }
            default -> { return null; }
        }
        AttributeInstance mh = e.getAttribute(Attribute.GENERIC_MAX_HEALTH);
        if (mh != null) { mh.setBaseValue(Math.min(1024, hp)); e.setHealth(mh.getBaseValue()); }
        e.setCustomName(Fx.c(nombre(id)));
        e.setCustomNameVisible(true);
        e.setRemoveWhenFarAway(false);
        e.setPersistent(true);
        e.getPersistentDataContainer().set(KEY, PersistentDataType.STRING, id);
        if (e.getEquipment() != null) {
            EntityEquipment eq = e.getEquipment();
            eq.setHelmetDropChance(0); eq.setChestplateDropChance(0); eq.setLeggingsDropChance(0);
            eq.setBootsDropChance(0); eq.setItemInMainHandDropChance(0);
        }
        pl.modelos.montar(id, e);
        BarColor col = switch (id) {
            case "shuten" -> BarColor.RED;
            case "tamamo" -> BarColor.YELLOW;
            case "jorogumo" -> BarColor.PURPLE;
            default -> BarColor.GREEN;
        };
        BossBar bar = Bukkit.createBossBar(Fx.c(nombre(id)), col, BarStyle.SEGMENTED_10);
        activos.put(e.getUniqueId(), new Activo(id, e, bar));
        if (id.equals("orochi")) orochiInicio = System.currentTimeMillis();
        // animación de aparición
        w.strikeLightningEffect(l);
        w.spawnParticle(Particle.EXPLOSION_EMITTER, l, 3);
        for (Player p : w.getPlayers()) {
            if (p.getLocation().distanceSquared(l) < 80 * 80) {
                Fx.animate(List.of(p), List.of(
                        new String[]{"&4⚠", ""},
                        new String[]{"&4&l⚠ JEFE ⚠", ""},
                        new String[]{Fx.c(nombre(id)), "&7Ha despertado..."}), 5, 60);
                Fx.sound(p, "jefe_" + id, Sound.ENTITY_WITHER_SPAWN, 1f, id.equals("orochi") ? 0.5f : 0.8f);
            }
        }
        return e;
    }

    private ItemStack cuero(Material m, Color c) {
        ItemStack it = new ItemStack(m);
        LeatherArmorMeta lm = (LeatherArmorMeta) it.getItemMeta();
        lm.setColor(c);
        it.setItemMeta(lm);
        return it;
    }

    private void atr(LivingEntity en, Attribute at, double v) {
        AttributeInstance a = en.getAttribute(at);
        if (a != null) a.setBaseValue(v);
    }

    private void tickBarras() {
        Iterator<Map.Entry<UUID, Activo>> it = activos.entrySet().iterator();
        while (it.hasNext()) {
            Activo a = it.next().getValue();
            if (!a.e.isValid()) {
                a.bar.removeAll();
                if (a.e.isDead()) it.remove();
                continue;
            }
            double max = a.e.getAttribute(Attribute.GENERIC_MAX_HEALTH).getValue();
            a.bar.setProgress(Math.max(0, Math.min(1, a.e.getHealth() / max)));
            String extra = "";
            if (a.id.equals("orochi")) {
                long dur = duracionOrochi();
                long trans = System.currentTimeMillis() - orochiInicio;
                extra = trans < dur ? " &8| &e⏳ " + Fx.time((dur - trans) / 1000) : " &8| &c¡VULNERABLE!";
                if (trans > dur + pl.getConfig().getLong("final.minutos-extra-antes-de-derrumbe", 10) * 60_000L) {
                    Fx.broadcast("&2Yamata-no-Orochi &7se derrumba agotado...");
                    a.e.setHealth(0);
                }
            }
            a.bar.setTitle(Fx.c(nombre(a.id) + " &f" + (int) a.e.getHealth() + "&7/&f" + (int) max + extra));
            Set<Player> cerca = new HashSet<>();
            for (Player p : a.e.getWorld().getPlayers())
                if (p.getLocation().distanceSquared(a.e.getLocation()) < 60 * 60) cerca.add(p);
            for (Player p : new ArrayList<>(a.bar.getPlayers())) if (!cerca.contains(p)) a.bar.removePlayer(p);
            for (Player p : cerca) if (!a.bar.getPlayers().contains(p)) a.bar.addPlayer(p);
        }
    }

    private List<Player> objetivos(LivingEntity e, double r) {
        List<Player> l = new ArrayList<>();
        for (Player p : e.getWorld().getPlayers()) {
            if (p.getGameMode() == GameMode.SPECTATOR || p.getGameMode() == GameMode.CREATIVE) continue;
            if (p.getLocation().distanceSquared(e.getLocation()) < r * r) l.add(p);
        }
        return l;
    }

    private void tickHabilidades() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (Activo a : new ArrayList<>(activos.values())) {
            LivingEntity e = a.e;
            if (!e.isValid()) continue;
            List<Player> ps = objetivos(e, 30);
            if (ps.isEmpty()) continue;
            double frac = e.getHealth() / e.getAttribute(Attribute.GENERIC_MAX_HEALTH).getValue();
            if (frac < 0.5 && a.fases.add(50)) {
                e.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, PotionEffect.INFINITE_DURATION, 1));
                e.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION, 0));
                for (Player p : ps) Fx.title(p, "", Fx.c(nombre(a.id)) + " &centra en &4&lFURIA", 5, 40, 10);
                e.getWorld().playSound(e.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 2f, 0.5f);
            }
            Player t = ps.get(r.nextInt(ps.size()));
            if (e instanceof Mob m && (m.getTarget() == null || !m.getTarget().isValid())) m.setTarget(t);
            int hab = r.nextInt(3);
            switch (a.id) {
                case "shuten" -> {
                    if (hab == 0) golpeSuelo(e, 7, 9);
                    else if (hab == 1) invocar(e, "oni", 3);
                    else carga(e, t);
                }
                case "tamamo" -> {
                    if (hab == 0) bolasFuego(e, ps);
                    else if (hab == 1) {
                        Location l = t.getLocation().clone().add(r.nextInt(-5, 6), 0, r.nextInt(-5, 6));
                        if (l.getBlock().isPassable()) {
                            e.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, e.getLocation(), 60, 0.5, 1, 0.5, 0.05);
                            e.teleport(l);
                            e.getWorld().playSound(l, Sound.ENTITY_FOX_SCREECH, 2f, 0.6f);
                        }
                    } else {
                        for (Player p : ps) {
                            p.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, 120, 0));
                            p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 40, 0));
                        }
                        e.getWorld().playSound(e.getLocation(), Sound.ENTITY_EVOKER_PREPARE_SUMMON, 2f, 0.8f);
                    }
                }
                case "jorogumo" -> {
                    if (hab == 0) telarana(ps);
                    else if (hab == 1) invocar(e, "jorogumo_cria", 4);
                    else {
                        AreaEffectCloud c = e.getWorld().spawn(t.getLocation(), AreaEffectCloud.class);
                        c.setRadius(3.5f);
                        c.setDuration(120);
                        c.setColor(Color.fromRGB(80, 160, 40));
                        c.addCustomEffect(new PotionEffect(PotionEffectType.POISON, 80, 1), true);
                        c.setSource(e);
                        e.getWorld().playSound(e.getLocation(), Sound.ENTITY_SPIDER_AMBIENT, 2f, 0.4f);
                    }
                }
                case "orochi" -> orochi(a, ps, frac);
                default -> {}
            }
        }
    }

    private void orochi(Activo a, List<Player> ps, double frac) {
        LivingEntity e = a.e;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int umbral : new int[]{75, 50, 25}) {
            if (frac * 100 < umbral && a.fases.add(umbral)) {
                for (Player p : ps) Fx.title(p, "&2&l🐍", "&aOrochi hace brotar nuevas cabezas", 5, 40, 10);
                for (int i = 0; i < 4; i++) {
                    Location l = e.getLocation().clone().add(r.nextInt(-8, 9), 0, r.nextInt(-8, 9));
                    Blaze b = e.getWorld().spawn(l, Blaze.class);
                    b.setCustomName(Fx.c("&2Cabeza de Orochi"));
                    b.getAttribute(Attribute.GENERIC_MAX_HEALTH).setBaseValue(40);
                    b.setHealth(40);
                }
            }
        }
        int hab = r.nextInt(4);
        switch (hab) {
            case 0 -> { for (Player p : ps) if (r.nextBoolean()) { p.getWorld().strikeLightning(p.getLocation()); } }
            case 1 -> {
                for (Player p : ps) {
                    AreaEffectCloud c = e.getWorld().spawn(p.getLocation(), AreaEffectCloud.class);
                    c.setRadius(3f);
                    c.setDuration(100);
                    c.setColor(Color.fromRGB(30, 120, 30));
                    c.addCustomEffect(new PotionEffect(PotionEffectType.POISON, 100, 1), true);
                    c.setSource(e);
                }
                e.getWorld().playSound(e.getLocation(), Sound.ENTITY_ENDER_DRAGON_SHOOT, 2f, 0.5f);
            }
            case 2 -> golpeSuelo(e, 10, 10);
            default -> bolasFuego(e, ps);
        }
    }

    private void golpeSuelo(LivingEntity e, double radio, double dmg) {
        e.getWorld().spawnParticle(Particle.EXPLOSION, e.getLocation(), 12, radio / 2, 0.2, radio / 2, 0);
        e.getWorld().playSound(e.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 1.5f, 0.6f);
        for (Player p : objetivos(e, radio)) {
            p.damage(dmg, e);
            Vector v = p.getLocation().toVector().subtract(e.getLocation().toVector()).setY(0);
            if (v.lengthSquared() < 0.01) v = new Vector(1, 0, 0);
            p.setVelocity(v.normalize().multiply(1.2).setY(0.8));
        }
    }

    private void carga(LivingEntity e, Player t) {
        Vector v = t.getLocation().toVector().subtract(e.getLocation().toVector()).normalize().multiply(1.8).setY(0.3);
        e.setVelocity(v);
        e.getWorld().playSound(e.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 1.5f, 1f);
    }

    private void invocar(LivingEntity e, String tipo, int n) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < n; i++) {
            Location l = e.getLocation().clone().add(r.nextInt(-4, 5), 0.5, r.nextInt(-4, 5));
            if (!l.getBlock().isPassable()) l = e.getLocation();
            pl.yokai.spawn(tipo, l);
        }
        e.getWorld().spawnParticle(Particle.LARGE_SMOKE, e.getLocation(), 40, 2, 1, 2, 0.02);
    }

    private void bolasFuego(LivingEntity e, List<Player> ps) {
        for (Player p : ps) {
            Location from = e.getEyeLocation();
            Vector dir = p.getEyeLocation().toVector().subtract(from.toVector()).normalize();
            SmallFireball f = e.getWorld().spawn(from.add(dir), SmallFireball.class);
            f.setDirection(dir.multiply(0.8));
            f.setShooter(e);
        }
        e.getWorld().playSound(e.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 1.5f, 0.7f);
    }

    private void telarana(List<Player> ps) {
        for (Player p : ps) {
            Block b = p.getLocation().getBlock();
            for (Block x : new Block[]{b, b.getRelative(0, 1, 0)}) {
                if (x.getType() == Material.AIR) {
                    x.setType(Material.COBWEB);
                    DesafioExtremo.later(() -> { if (x.getType() == Material.COBWEB) x.setType(Material.AIR); }, 80L);
                }
            }
        }
    }

    @EventHandler
    public void onExplode(EntityExplodeEvent e) {
        if (e.getEntity() instanceof WitherSkull || e.getEntity() instanceof Wither) e.blockList().clear();
    }

    private long duracionOrochi() {
        return pl.getConfig().getLong("final.minutos-jefe", 60) * 60_000L;
    }

    /**
     * Orochi está pensado para durar ~1 hora: su vida no puede bajar más rápido que una línea
     * de tiempo (al minuto 30 como mucho le queda el 50%, al minuto 60 ya puede morir).
     */
    @EventHandler(priority = org.bukkit.event.EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamageOrochi(EntityDamageEvent e) {
        Activo a = activos.get(e.getEntity().getUniqueId());
        if (a == null || !a.id.equals("orochi")) return;
        double max = a.e.getAttribute(Attribute.GENERIC_MAX_HEALTH).getValue();
        double frac = Math.min(1, (System.currentTimeMillis() - orochiInicio) / (double) duracionOrochi());
        double piso = frac >= 1 ? 0 : Math.max(1, max * (1 - frac));
        if (piso <= 0) return;
        double hp = a.e.getHealth();
        if (hp <= piso) {
            e.setCancelled(true);
            a.e.getWorld().spawnParticle(Particle.ENCHANTED_HIT, a.e.getLocation().add(0, 2, 0), 10, 1, 1, 1, 0.1);
        } else if (hp - e.getFinalDamage() < piso) {
            e.setDamage(Math.max(0, hp - piso));
        }
    }

    @EventHandler
    public void onDamage(EntityDamageEvent e) {
        Activo a = activos.get(e.getEntity().getUniqueId());
        if (a == null) return;
        // los jefes no mueren por caída, asfixia ni lava
        switch (e.getCause()) {
            case FALL, SUFFOCATION, LAVA, DROWNING, FIRE, FIRE_TICK, CRAMMING -> e.setCancelled(true);
            default -> {}
        }
    }

    @EventHandler
    public void onDeath(EntityDeathEvent e) {
        String mod = ModPuente.tipo(e.getEntity());
        if (mod != null && List.of("shuten", "tamamo", "jorogumo", "orochi").contains(mod)) {
            delMod.remove(e.getEntity().getUniqueId());
            celebrar(mod, e.getEntity());   // el botín, la barra y las habilidades son del mod
            return;
        }
        Activo a = activos.remove(e.getEntity().getUniqueId());
        if (a == null) return;
        a.bar.removeAll();
        pl.modelos.desmontar(e.getEntity().getUniqueId());
        e.getDrops().clear();
        e.setDroppedExp(500);
        Location l = e.getEntity().getLocation();
        String drop = switch (a.id) {
            case "shuten" -> "corazon_shuten";
            case "tamamo" -> "cola_kitsune";
            case "jorogumo" -> "ojo_jorogumo";
            case "orochi" -> "escama_orochi";
            default -> null;
        };
        if (drop != null) e.getDrops().add(pl.items.crear(drop, 1));
        e.getDrops().add(pl.items.crear("fragmento_kami", pl.getConfig().getInt("jefes.fragmentos", 3)));
        e.getDrops().add(pl.encantos.pergaminoAleatorio());
        e.getDrops().add(pl.encantos.pergaminoAleatorio());
        e.getDrops().add(new ItemStack(Material.DIAMOND, 4));
        e.getDrops().add(new ItemStack(Material.GOLDEN_APPLE, 3));
        celebrar(a.id, e.getEntity());
    }

    private void celebrar(String id, LivingEntity muerto) {
        Location l = muerto.getLocation();
        l.getWorld().strikeLightningEffect(l);
        l.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, l.clone().add(0, 2, 0), 150, 1, 2, 1, 0.4);
        Player k = muerto.getKiller();
        Fx.broadcast(Fx.c(nombre(id)) + " &7ha sido derrotado" + (k != null ? " por &e" + k.getName() : "") + "&7.");
        for (Player p : l.getWorld().getPlayers()) {
            if (p.getLocation().distanceSquared(l) < 50 * 50) {
                pl.misiones.progreso(p, "MATAR_JEFE", id, 1);
                Fx.title(p, "&6&l✦ VICTORIA ✦", Fx.c(nombre(id)) + " &7ha caído", 10, 60, 20);
                Fx.sound(p, "jefe_derrotado", Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 0.8f);
            }
        }
        pl.data.jefeCooldown.put(id, System.currentTimeMillis());
        if (id.equals("orochi")) pl.fin.orochiMuere();
    }

    @EventHandler
    public void onFuego(org.bukkit.event.entity.EntityCombustEvent e) {
        if (activos.containsKey(e.getEntity().getUniqueId())) e.setCancelled(true);
    }

    public void limpiar() {
        pl.modelos.limpiar();
        for (Activo a : activos.values()) {
            a.bar.removeAll();
            if (a.id.equals("orochi")) a.e.remove();
        }
    }

    public String tipo(Entity e) {
        return e.getPersistentDataContainer().get(KEY, PersistentDataType.STRING);
    }
}
