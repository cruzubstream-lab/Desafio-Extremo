package hyro.desafio;

import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

/**
 * Jefes con modelos 3D propios (paquete de recursos) armados con ItemDisplay y animados por código.
 * El mob real queda invisible y sirve de "esqueleto": vida, IA y golpes.
 */
public class Modelos implements Listener {

    // CustomModelData de las piezas (deben coincidir con el paquete de recursos)
    static final int S_PIERNA = 6001, S_TORSO = 6002, S_CABEZA = 6003, S_BRAZO_I = 6004, S_BRAZO_D = 6005;
    static final int T_CUERPO = 6006, T_CABEZA = 6007, T_COLA = 6008;
    static final int J_ABDOMEN = 6009, J_TORSO = 6010, J_CABEZA = 6011, J_PATA = 6012;
    static final int O_CUERPO = 6013, O_SEGMENTO = 6014, O_CABEZA = 6015;

    /** Una pieza: modelo + posición local (bloques, +z = hacia delante) + escala + animación. */
    static class Pieza {
        final int cmd;
        final double x, y, z;
        final float escala;
        final String anim;
        final float fase, extra;
        ItemDisplay d;
        Pieza(int cmd, double x, double y, double z, float escala, String anim, float fase, float extra) {
            this.cmd = cmd; this.x = x; this.y = y; this.z = z; this.escala = escala; this.anim = anim; this.fase = fase; this.extra = extra;
        }
    }

    static class Rig {
        final String tipo;
        final LivingEntity base;
        final List<Pieza> piezas = new ArrayList<>();
        int tick = 0, ataque = 0, golpe = 0;
        Rig(String tipo, LivingEntity base) { this.tipo = tipo; this.base = base; }
    }

    private final DesafioExtremo pl;
    private final Map<UUID, Rig> rigs = new HashMap<>();

    public Modelos(DesafioExtremo pl) {
        this.pl = pl;
        Bukkit.getPluginManager().registerEvents(this, pl);
        DesafioExtremo.timer(this::tick, 2L, 2L);
    }

    private boolean girar() { return pl.getConfig().getBoolean("modelos.girar-180", false); }

    public boolean activo() { return pl.getConfig().getBoolean("modelos.activo", true); }

    private ItemStack pieza(int cmd) {
        ItemStack it = new ItemStack(Material.PAPER);
        ItemMeta m = it.getItemMeta();
        m.setCustomModelData(cmd);
        it.setItemMeta(m);
        return it;
    }

    /** Crea el modelo del jefe y oculta el mob base. */
    public void montar(String tipo, LivingEntity base) {
        if (!activo() || ModPuente.presente()) return;
        Rig r = new Rig(tipo, base);
        switch (tipo) {
            case "shuten" -> {
                float s = 2.0f;
                r.piezas.add(new Pieza(S_PIERNA, -0.5, 2.75, 0, s, "pierna", 0, 0));
                r.piezas.add(new Pieza(S_PIERNA, 0.5, 2.75, 0, s, "pierna", (float) Math.PI, 0));
                r.piezas.add(new Pieza(S_TORSO, 0, 2.75, 0, s, "respira", 0, 0));
                r.piezas.add(new Pieza(S_CABEZA, 0, 5.5, 0, s, "cabeza", 0, 0));
                r.piezas.add(new Pieza(S_BRAZO_I, -1.75, 5.0, 0, s, "brazo", (float) Math.PI, 0));
                r.piezas.add(new Pieza(S_BRAZO_D, 1.75, 5.0, 0, s, "ataque", 0, 0));
            }
            case "tamamo" -> {
                float s = 1.6f;
                r.piezas.add(new Pieza(T_CUERPO, 0, 2.0, 0, s, "respira", 0, 0));
                r.piezas.add(new Pieza(T_CABEZA, 0, 2.6, 1.5, s, "cabeza", 0, 0));
                for (int i = 0; i < 9; i++) {
                    float abanico = (float) Math.toRadians(-60 + i * 15);
                    r.piezas.add(new Pieza(T_COLA, 0, 2.5, -1.4, s, "cola", i * 0.7f, abanico));
                }
            }
            case "jorogumo" -> {
                float s = 1.5f;
                r.piezas.add(new Pieza(J_ABDOMEN, 0, 1.0, -0.3, s, "respira", 0, 0));
                r.piezas.add(new Pieza(J_TORSO, 0, 1.0, 0.6, s, "respira", 1, 0));
                r.piezas.add(new Pieza(J_CABEZA, 0, 2.9, 1.44, s, "cabeza", 0, 0));
                for (int i = 0; i < 4; i++) {
                    double z = 0.9 - i * 0.6;
                    r.piezas.add(new Pieza(J_PATA, 0.4, 1.9, z, s, "pata_d", i * 1.6f, 0));
                    r.piezas.add(new Pieza(J_PATA, -0.4, 1.9, z, s, "pata_i", i * 1.6f + 0.8f, 0));
                }
            }
            case "orochi" -> {
                float s = 1.8f;
                r.piezas.add(new Pieza(O_CUERPO, 0, 1.7, 0, s, "respira", 0, 0));
                for (int i = 0; i < 8; i++) {
                    for (int j = 0; j < 3; j++) r.piezas.add(new Pieza(O_SEGMENTO, i, j, 0, s, "cuello", i, j));
                    r.piezas.add(new Pieza(O_CABEZA, i, 3, 0, s, "cabeza_orochi", i, 3));
                }
            }
            default -> { return; }
        }
        base.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, PotionEffect.INFINITE_DURATION, 0, false, false, false));
        base.setCustomNameVisible(false);
        if (base.getEquipment() != null) base.getEquipment().clear();
        for (Pieza p : r.piezas) {
            p.d = base.getWorld().spawn(base.getLocation(), ItemDisplay.class, d -> {
                d.setItemStack(pieza(p.cmd));
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                d.setPersistent(false);
                d.setViewRange(3f);
                d.setTeleportDuration(2);
                d.setInterpolationDuration(2);
                d.setBrightness(null);
            });
        }
        rigs.put(base.getUniqueId(), r);
    }

    public void desmontar(UUID id) {
        Rig r = rigs.remove(id);
        if (r != null) for (Pieza p : r.piezas) if (p.d != null) p.d.remove();
    }

    public void limpiar() {
        for (UUID id : new ArrayList<>(rigs.keySet())) desmontar(id);
    }

    private void tick() {
        Iterator<Map.Entry<UUID, Rig>> it = rigs.entrySet().iterator();
        while (it.hasNext()) {
            Rig r = it.next().getValue();
            if (!r.base.isValid()) {
                for (Pieza p : r.piezas) if (p.d != null) p.d.remove();
                it.remove();
                continue;
            }
            r.tick += 2;
            if (r.ataque > 0) r.ataque -= 2;
            if (r.golpe > 0) {
                r.golpe -= 2;
                if (r.golpe <= 0) for (Pieza p : r.piezas) p.d.setGlowing(false);
            }
            animar(r);
        }
    }

    private void animar(Rig r) {
        Location b = r.base.getLocation();
        float yaw = b.getYaw();
        double rad = Math.toRadians(yaw);
        Vector fwd = new Vector(-Math.sin(rad), 0, Math.cos(rad));
        Vector der = new Vector(-Math.cos(rad), 0, -Math.sin(rad));
        Vector vel = r.base.getVelocity();
        double mov = Math.min(1, Math.sqrt(vel.getX() * vel.getX() + vel.getZ() * vel.getZ()) * 8);
        double t = r.tick / 20.0;
        float yawDisp = yaw + (girar() ? 180 : 0);
        for (Pieza p : r.piezas) {
            if (p.d == null || !p.d.isValid()) continue;
            Location l;
            Quaternionf q = new Quaternionf();
            float esc = p.escala;
            if (r.tipo.equals("orochi") && (p.anim.equals("cuello") || p.anim.equals("cabeza_orochi"))) {
                // cuellos procedurales: 8 cabezas en abanico que se balancean
                int i = (int) p.fase, j = (int) p.extra;
                double ang = rad + Math.PI * 2 * i / 8.0 + Math.sin(t * 0.8 + i) * 0.15;
                Vector dir = new Vector(-Math.sin(ang), 0, Math.cos(ang));
                double radio = 1.6 + 1.35 * j;
                double alto = 2.4 + 1.3 * j + Math.sin(t * 1.6 + i * 0.9 + j * 0.6) * 0.35 * (j + 1);
                l = b.clone().add(dir.clone().multiply(radio)).add(0, alto, 0);
                // dirección hacia el siguiente punto
                double radio2 = 1.6 + 1.35 * (j + 1);
                double alto2 = 2.4 + 1.3 * (j + 1) + Math.sin(t * 1.6 + i * 0.9 + (j + 1) * 0.6) * 0.35 * (j + 2);
                Vector sig = dir.clone().multiply(radio2).add(new Vector(0, alto2, 0)).subtract(dir.clone().multiply(radio).add(new Vector(0, alto, 0)));
                if (p.anim.equals("cabeza_orochi")) {
                    LivingEntity obj = (r.base instanceof Mob m) ? m.getTarget() : null;
                    if (obj != null) sig = obj.getEyeLocation().toVector().subtract(l.toVector());
                    else sig = dir.clone().setY(-0.3);
                }
                Vector3f v = new Vector3f((float) sig.getX(), (float) sig.getY(), (float) sig.getZ()).normalize();
                Vector3f desde = p.anim.equals("cabeza_orochi") ? new Vector3f(0, 0, -1) : new Vector3f(0, 0, 1);
                if (girar()) v.rotateY((float) Math.PI);
                q.rotationTo(desde, v);
                l.setYaw(0);
                l.setPitch(0);
            } else {
                l = b.clone().add(der.clone().multiply(p.x)).add(fwd.clone().multiply(p.z)).add(0, p.y, 0);
                l.setYaw(yawDisp);
                l.setPitch(0);
                switch (p.anim) {
                    case "pierna" -> q.rotateX((float) (Math.sin(t * 6 + p.fase) * 0.55 * mov));
                    case "brazo" -> q.rotateX((float) (Math.sin(t * 6 + p.fase) * 0.45 * mov + Math.sin(t * 1.5) * 0.05));
                    case "ataque" -> {
                        float golpe = r.ataque > 0 ? (float) Math.sin((10 - r.ataque) / 10.0 * Math.PI) * 1.8f : 0;
                        q.rotateX((float) (Math.sin(t * 6) * 0.45 * mov) - golpe);
                    }
                    case "respira" -> esc = (float) (p.escala * (1 + Math.sin(t * 2 + p.fase) * 0.015));
                    case "cabeza" -> q.rotateY((float) (Math.sin(t * 0.9) * 0.25)).rotateX((float) (Math.sin(t * 1.3) * 0.08));
                    case "cola" -> q.rotateY(p.extra + (float) (Math.sin(t * 2.2 + p.fase) * 0.18))
                            .rotateX((float) (-0.55 + Math.sin(t * 1.7 + p.fase) * 0.2));
                    case "pata_d" -> q.rotateZ((float) (Math.sin(t * 7 + p.fase) * 0.25 * (0.3 + mov)));
                    case "pata_i" -> q.rotateY((float) Math.PI).rotateZ((float) (Math.sin(t * 7 + p.fase) * 0.25 * (0.3 + mov)));
                    default -> {}
                }
            }
            p.d.teleport(l);
            p.d.setInterpolationDelay(0);
            p.d.setTransformation(new Transformation(new Vector3f(), q, new Vector3f(esc, esc, esc), new Quaternionf()));
        }
    }

    @EventHandler
    public void onAtaque(EntityDamageByEntityEvent e) {
        Rig r = rigs.get(e.getDamager().getUniqueId());
        if (r != null) r.ataque = 10;
    }

    @EventHandler
    public void onDaño(EntityDamageEvent e) {
        Rig r = rigs.get(e.getEntity().getUniqueId());
        if (r == null || e.isCancelled()) return;
        r.golpe = 4;
        for (Pieza p : r.piezas) {
            if (p.d == null) continue;
            p.d.setGlowColorOverride(Color.RED);
            p.d.setGlowing(true);
        }
    }

    public void ataque(LivingEntity base) {
        Rig r = rigs.get(base.getUniqueId());
        if (r != null) r.ataque = 10;
    }
}
