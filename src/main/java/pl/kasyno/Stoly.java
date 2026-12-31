package pl.kasyno;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Stoly i automaty w swiecie. Kazdy mebel to grupa encji (Display + Interaction)
 * z tym samym identyfikatorem. Lokalne osie: +z od gracza stawiajacego, +x w bok.
 */
public final class Stoly implements Listener {
    public enum Rodzaj { BJ, RULETKA, AUTOMAT, KANTOR }

    private record Siedzenie(ArmorStand stojak, UUID krzeslo, String grupa) {}

    private final KasynoPlugin plugin;
    private final Menu menu;
    Kantor kantor;
    private final NamespacedKey kGrupa, kRodzaj, kRola;
    private final Map<UUID, Siedzenie> siedzacy = new HashMap<>();

    public Stoly(KasynoPlugin plugin, Menu menu) {
        this.plugin = plugin;
        this.menu = menu;
        kGrupa = new NamespacedKey(plugin, "grupa");
        kRodzaj = new NamespacedKey(plugin, "rodzaj");
        kRola = new NamespacedKey(plugin, "rola");
    }

    // ---------- Budowanie ----------

    public void postaw(Player p, Rodzaj rodzaj) {
        float yaw = Math.floorMod(Math.round(p.getLocation().getYaw() / 90f), 4) * 90f;
        Location o = p.getLocation().getBlock().getLocation().add(0.5, 0, 0.5);
        o.setYaw(yaw);
        o.setPitch(0);
        o = przesun(o, 0, 0, rodzaj == Rodzaj.AUTOMAT ? 2 : 3);
        Budowa b = new Budowa(o, UUID.randomUUID().toString(), rodzaj);

        switch (rodzaj) {
            case BJ -> {
                stol(b, Material.GREEN_WOOL);
                // karty i zetony na blacie
                for (int i = -1; i <= 1; i++) {
                    b.blok(Material.SMOOTH_QUARTZ, i * 0.8 - 0.1, 0.91, -0.45, 0.2, 0.02, 0.3);
                    b.blok(Material.GOLD_BLOCK, i * 0.8 + 0.18, 0.91, -0.4, 0.12, 0.08, 0.12);
                }
                b.blok(Material.RED_CONCRETE, -0.3, 0.91, 0.3, 0.6, 0.12, 0.25); // shoe z kartami
                for (int i = -1; i <= 1; i++) krzeslo(b, i * 0.9, -1.35);
                b.postac(1.15, "Krupier", "Blackjack");
                b.napis("BLACKJACK", 0, 2.45, 0);
                b.klik(0, 0, 0, 1.6f, 1.0f, "stol");
            }
            case RULETKA -> {
                stol(b, Material.GREEN_WOOL);
                // kolo ruletki: 37 pol w kregu
                for (int i = 0; i < 37; i++) {
                    double kat = 2 * Math.PI * i / 37;
                    int n = KOLEJNOSC[i];
                    Material m = n == 0 ? Material.LIME_CONCRETE
                            : Gry.czerwona(n) ? Material.RED_CONCRETE : Material.BLACK_CONCRETE;
                    b.blok(m, -0.7 + Math.cos(kat) * 0.45 - 0.04, 0.91, Math.sin(kat) * 0.45 - 0.04,
                            0.08, 0.06, 0.08);
                }
                b.blok(Material.GOLD_BLOCK, -0.8, 0.91, -0.1, 0.2, 0.18, 0.2);
                // plansza zakladow
                for (int x = 0; x < 6; x++) {
                    for (int z = 0; z < 3; z++) {
                        b.blok((x + z) % 2 == 0 ? Material.RED_CONCRETE : Material.BLACK_CONCRETE,
                                0.05 + x * 0.2, 0.91, -0.33 + z * 0.22, 0.18, 0.02, 0.2);
                    }
                }
                for (int i = -1; i <= 1; i++) krzeslo(b, i * 0.9, -1.35);
                b.postac(1.15, "Krupier", "Ruletka");
                b.napis("RULETKA", 0, 2.45, 0);
                b.klik(0, 0, 0, 1.6f, 1.0f, "stol");
            }
            case KANTOR -> {
                // lada
                b.blok(Material.DARK_OAK_PLANKS, -1.2, 0, -0.35, 2.4, 0.9, 0.5);
                b.blok(Material.SMOOTH_QUARTZ, -1.3, 0.9, -0.45, 2.6, 0.08, 0.7);
                // stosy tokenow na ladzie
                for (int i = 0; i < 3; i++) {
                    b.blok(Material.GOLD_BLOCK, -0.9 + i * 0.22, 0.98, -0.25, 0.16, 0.1 + i * 0.07, 0.16);
                }
                b.blok(Material.IRON_BLOCK, 0.45, 0.98, -0.2, 0.45, 0.25, 0.3); // kasa
                // slupki i daszek w paski
                for (double x : new double[]{-1.3, 1.2}) {
                    b.blok(Material.STRIPPED_DARK_OAK_LOG, x, 0, 0.9, 0.1, 2.4, 0.1);
                    b.blok(Material.STRIPPED_DARK_OAK_LOG, x, 0.98, -0.4, 0.1, 1.42, 0.1);
                }
                for (int i = 0; i < 7; i++) {
                    b.blok(i % 2 == 0 ? Material.RED_WOOL : Material.SMOOTH_QUARTZ,
                            -1.4 + i * 0.4, 2.4, -0.6, 0.4, 0.12, 1.7);
                }
                b.postac(0.6, "Kasjer", "Tokeny");
                b.napis("KANTOR TOKENÓW", 0, 2.85, 0);
                b.klik(0, 0, -0.1, 2.4f, 1.2f, "stol");
            }
            case AUTOMAT -> {
                b.blok(Material.POLISHED_BLACKSTONE, -0.45, 0, -0.3, 0.9, 0.8, 0.7);
                b.blok(Material.RED_CONCRETE, -0.45, 0.8, -0.2, 0.9, 1.0, 0.6);
                b.blok(Material.SMOOTH_QUARTZ, -0.35, 1.05, -0.23, 0.7, 0.45, 0.04); // ekran
                b.blok(Material.GOLD_BLOCK, -0.5, 1.8, -0.25, 1.0, 0.15, 0.7);
                b.blok(Material.SEA_LANTERN, -0.2, 1.95, -0.05, 0.4, 0.2, 0.3);
                b.blok(Material.GOLD_BLOCK, -0.35, 0.8, -0.45, 0.7, 0.08, 0.25);      // polka
                b.blok(Material.IRON_BLOCK, 0.47, 1.0, 0, 0.08, 0.6, 0.08);           // dzwignia
                b.blok(Material.RED_CONCRETE, 0.43, 1.58, -0.04, 0.16, 0.16, 0.16);
                krzeslo(b, 0, -1.0);
                b.napis("AUTOMAT", 0, 2.4, 0);
                b.klik(0, 0, 0, 1.0f, 2.0f, "stol");
            }
        }
    }

    private static final int[] KOLEJNOSC = {0, 32, 15, 19, 4, 21, 2, 25, 17, 34, 6, 27, 13, 36, 11, 30, 8,
            23, 10, 5, 24, 16, 33, 1, 20, 14, 31, 9, 22, 18, 29, 7, 28, 12, 35, 3, 26};

    private void stol(Budowa b, Material blat) {
        b.blok(Material.STRIPPED_DARK_OAK_LOG, -0.9, 0, -0.2, 0.3, 0.75, 0.4);
        b.blok(Material.STRIPPED_DARK_OAK_LOG, 0.6, 0, -0.2, 0.3, 0.75, 0.4);
        b.blok(Material.DARK_OAK_PLANKS, -1.5, 0.75, -0.75, 3.0, 0.1, 1.5);
        b.blok(blat, -1.4, 0.85, -0.65, 2.8, 0.06, 1.3);
    }

    private void krzeslo(Budowa b, double x, double z) {
        b.blok(Material.STRIPPED_DARK_OAK_LOG, x - 0.06, 0, z - 0.06, 0.12, 0.4, 0.12);
        b.blok(Material.RED_WOOL, x - 0.25, 0.4, z - 0.25, 0.5, 0.1, 0.5);
        b.blok(Material.DARK_OAK_PLANKS, x - 0.25, 0.5, z - 0.3, 0.5, 0.6, 0.08); // oparcie
        b.klik(x, 0, z, 0.6f, 0.7f, "krzeslo");
    }

    private static Location przesun(Location o, double x, double y, double z) {
        double r = Math.toRadians(o.getYaw());
        return o.clone().add(x * Math.cos(r) - z * Math.sin(r), y, x * Math.sin(r) + z * Math.cos(r));
    }

    private final class Budowa {
        private final Location srodek;
        private final String grupa;
        private final Rodzaj rodzaj;

        Budowa(Location srodek, String grupa, Rodzaj rodzaj) {
            this.srodek = srodek;
            this.grupa = grupa;
            this.rodzaj = rodzaj;
        }

        private void oznacz(Entity e, String rola) {
            var dane = e.getPersistentDataContainer();
            dane.set(kGrupa, PersistentDataType.STRING, grupa);
            dane.set(kRodzaj, PersistentDataType.STRING, rodzaj.name());
            dane.set(kRola, PersistentDataType.STRING, rola);
        }

        void blok(Material m, double x, double y, double z, double sx, double sy, double sz) {
            srodek.getWorld().spawn(srodek, BlockDisplay.class, d -> {
                d.setBlock(m.createBlockData());
                d.setTransformation(new Transformation(
                        new Vector3f((float) x, (float) y, (float) z), new Quaternionf(),
                        new Vector3f((float) sx, (float) sy, (float) sz), new Quaternionf()));
                oznacz(d, "model");
            });
        }

        void napis(String s, double x, double y, double z) {
            srodek.getWorld().spawn(przesun(srodek, x, y, z), TextDisplay.class, t -> {
                t.text(Menu.tekst(s));
                t.setBillboard(Display.Billboard.CENTER);
                oznacz(t, "ekran");
            });
        }

        /** Postac w czarnym stroju za stolem, zwrocona do graczy. */
        void postac(double z, String imie, String stol) {
            Location l = przesun(srodek, 0, 0, z);
            l.setYaw(srodek.getYaw() + 180);
            srodek.getWorld().spawn(l, Mannequin.class, m -> {
                m.setImmovable(true);
                m.setInvulnerable(true);
                m.setGravity(false);
                m.setSilent(true);
                m.customName(Menu.tekst(imie));
                m.setCustomNameVisible(true);
                m.setDescription(Menu.tekst(stol));
                m.getEquipment().setChestplate(ubranie(Material.LEATHER_CHESTPLATE, 0x151515));
                m.getEquipment().setLeggings(ubranie(Material.LEATHER_LEGGINGS, 0x151515));
                m.getEquipment().setBoots(ubranie(Material.LEATHER_BOOTS, 0x301010));
                m.getEquipment().setItemInMainHand(new ItemStack(Material.PAPER));
                oznacz(m, "krupier");
            });
        }

        void klik(double x, double y, double z, float szer, float wys, String rola) {
            srodek.getWorld().spawn(przesun(srodek, x, y, z), Interaction.class, i -> {
                i.setInteractionWidth(szer);
                i.setInteractionHeight(wys);
                i.setResponsive(true);
                oznacz(i, rola);
            });
        }
    }

    private static ItemStack ubranie(Material m, int kolor) {
        ItemStack stos = new ItemStack(m);
        LeatherArmorMeta meta = (LeatherArmorMeta) stos.getItemMeta();
        meta.setColor(Color.fromRGB(kolor));
        stos.setItemMeta(meta);
        return stos;
    }

    /** Krupier macha reka przy rozdaniu i zakreceniu. */
    void gestKrupiera(Location blisko, String grupa) {
        for (Entity e : blisko.getWorld().getNearbyEntities(blisko, 6, 4, 6)) {
            if (e instanceof Mannequin m && grupa.equals(dana(e, kGrupa))) m.swingMainHand();
        }
    }

    @EventHandler
    public void ochrona(EntityDamageEvent e) {
        if ("krupier".equals(dana(e.getEntity(), kRola))) e.setCancelled(true);
    }

    // ---------- Usuwanie i ekran ----------

    private String dana(Entity e, NamespacedKey k) {
        return e.getPersistentDataContainer().get(k, PersistentDataType.STRING);
    }

    /** Usuwa mebel najblizej gracza. */
    public boolean usun(Player p) {
        Location l = p.getLocation();
        Entity najblizsza = null;
        double min = Double.MAX_VALUE;
        for (Entity e : l.getWorld().getNearbyEntities(l, 4, 3, 4)) {
            if (e instanceof Interaction && dana(e, kGrupa) != null) {
                double d = e.getLocation().distanceSquared(l);
                if (d < min) { min = d; najblizsza = e; }
            }
        }
        if (najblizsza == null) return false;
        String grupa = dana(najblizsza, kGrupa);
        for (UUID id : siedzacy.keySet().toArray(new UUID[0])) {
            Player g = plugin.getServer().getPlayer(id);
            if (g != null && siedzacy.get(id).grupa().equals(grupa)) wstan(g);
        }
        for (Entity e : l.getWorld().getNearbyEntities(najblizsza.getLocation(), 6, 4, 6)) {
            if (grupa.equals(dana(e, kGrupa))) e.remove();
        }
        return true;
    }

    /** Pokazuje wynik nad meblem, przy ktorym siedzi gracz. */
    void ekran(World swiat, Location blisko, String grupa, String napis) {
        for (Entity e : swiat.getNearbyEntities(blisko, 6, 4, 6)) {
            if (e instanceof TextDisplay t && grupa.equals(dana(e, kGrupa))) t.text(Menu.tekst(napis));
        }
    }

    // ---------- Siadanie ----------

    @EventHandler
    public void klik(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Entity cel = e.getRightClicked();
        String grupa = dana(cel, kGrupa);
        if (grupa == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (!p.hasPermission("kasyno.graj") || p.isSneaking()) return;
        Rodzaj rodzaj = Rodzaj.valueOf(dana(cel, kRodzaj));

        if (rodzaj == Rodzaj.KANTOR) { // przy stoisku sie nie siada
            kantor.otworz(p);
            return;
        }

        Siedzenie s = siedzacy.get(p.getUniqueId());
        if (s != null && s.grupa().equals(grupa)) { // juz siedzi - otworz gre
            menu.otworzStol(p, rodzaj, grupa);
            return;
        }
        if (p.getVehicle() != null) return;

        Entity krzeslo = "krzeslo".equals(dana(cel, kRola)) ? cel : wolneKrzeslo(p, cel, grupa);
        if (krzeslo == null || zajete(krzeslo.getUniqueId())) {
            p.sendMessage(Menu.tekst("Brak wolnego miejsca."));
            return;
        }
        usiadz(p, krzeslo, grupa);
        if (siedzacy.containsKey(p.getUniqueId())) menu.otworzStol(p, rodzaj, grupa);
    }

    private boolean zajete(UUID krzeslo) {
        return siedzacy.values().stream().anyMatch(s -> s.krzeslo().equals(krzeslo));
    }

    private Entity wolneKrzeslo(Player p, Entity stol, String grupa) {
        Entity wynik = null;
        double min = Double.MAX_VALUE;
        for (Entity e : stol.getWorld().getNearbyEntities(stol.getLocation(), 4, 2, 4)) {
            if (e instanceof Interaction && grupa.equals(dana(e, kGrupa))
                    && "krzeslo".equals(dana(e, kRola)) && !zajete(e.getUniqueId())) {
                double d = e.getLocation().distanceSquared(p.getLocation());
                if (d < min) { min = d; wynik = e; }
            }
        }
        return wynik;
    }

    private void usiadz(Player p, Entity krzeslo, String grupa) {
        Location l = krzeslo.getLocation().add(0, plugin.getConfig().getDouble("wysokosc-siedzenia", 0.5), 0);
        // gracz patrzy w strone stolu
        ArmorStand stojak = l.getWorld().spawn(l, ArmorStand.class, a -> {
            a.setInvisible(true);
            a.setMarker(true);
            a.setGravity(false);
            a.setPersistent(false);
        });
        if (!stojak.addPassenger(p)) {
            stojak.remove();
            return;
        }
        siedzacy.put(p.getUniqueId(), new Siedzenie(stojak, krzeslo.getUniqueId(), grupa));
        p.sendActionBar(Menu.tekst("Kliknij stół, aby grać. Shift, aby wstać."));
    }

    @EventHandler
    public void zsiadanie(EntityDismountEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Siedzenie s = siedzacy.get(p.getUniqueId());
        if (s == null || !e.getDismounted().equals(s.stojak())) return;
        siedzacy.remove(p.getUniqueId());
        // zmiany w encjach dopiero po zdarzeniu
        Location nad = s.stojak().getLocation().add(0, 0.6, 0);
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            s.stojak().remove();
            if (p.isOnline() && !p.isDead()) {
                nad.setYaw(p.getLocation().getYaw());
                nad.setPitch(p.getLocation().getPitch());
                p.teleport(nad);
                menu.zamknij(p);
            }
        });
    }

    @EventHandler
    public void wyjscie(PlayerQuitEvent e) {
        wstan(e.getPlayer());
    }

    private void wstan(Player p) {
        Siedzenie s = siedzacy.remove(p.getUniqueId());
        if (s == null) return;
        menu.zamknij(p);
        p.leaveVehicle();
        s.stojak().remove();
    }

    void wstanWszyscy() {
        for (Player p : plugin.getServer().getOnlinePlayers()) wstan(p);
    }
}
