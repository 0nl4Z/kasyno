package pl.kasyno;

import java.security.SecureRandom;
import java.util.List;
import java.util.Random;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** Wszystkie okna GUI kasyna. */
public final class Menu implements Listener {
    static final int MAX_STAWKA = 500_000;
    private enum Typ { GLOWNE, SLOTY, RULETKA, BLACKJACK, MONETA }

    private static final class Okno implements InventoryHolder {
        final Typ typ;
        Inventory inv;
        int stawka;          // indeks na liscie stawek
        boolean kreci;       // trwa animacja
        Gry.Blackjack bj;
        String grupa;        // mebel, przy ktorym siedzi gracz (null = z komendy)
        Okno(Typ typ) { this.typ = typ; }
        @Override public Inventory getInventory() { return inv; }
    }

    private static final Material[] SYMBOLE = {
            Material.SWEET_BERRIES, Material.IRON_INGOT, Material.GOLD_INGOT,
            Material.EMERALD, Material.DIAMOND, Material.NETHER_STAR};
    private static final String[] NAZWY = {"Wiśnia", "Żelazo", "Złoto", "Szmaragd", "Diament", "Gwiazda"};

    private final KasynoPlugin plugin;
    private final Konta konta;
    private final Random random = new SecureRandom();

    Stoly stoly;

    public Menu(KasynoPlugin plugin, Konta konta) {
        this.plugin = plugin;
        this.konta = konta;
    }

    static Component tekst(String s) {
        return Component.text(s, NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false);
    }

    private static ItemStack item(Material m, String nazwa, String... opis) {
        ItemStack stos = new ItemStack(m);
        ItemMeta meta = stos.getItemMeta();
        meta.displayName(tekst(nazwa));
        meta.lore(java.util.Arrays.stream(opis).map(Menu::tekst).toList());
        stos.setItemMeta(meta);
        return stos;
    }

    private List<Integer> stawki() {
        List<Integer> lista = plugin.getConfig().getIntegerList("stawki").stream().filter(n -> n > 0 && n <= MAX_STAWKA).toList();
        return lista.isEmpty() ? List.of(100, 500, 1000) : lista;
    }

    private long stawka(Okno o) {
        return stawki().get(o.stawka % stawki().size());
    }

    // ---------- Otwieranie i rysowanie ----------

    void otworzGlowne(Player p) {
        otworz(p, Typ.GLOWNE, "Kasyno", 0);
    }

    void otworzStol(Player p, Stoly.Rodzaj rodzaj, String grupa) {
        switch (rodzaj) {
            case BJ -> otworz(p, Typ.BLACKJACK, "Blackjack", 0, grupa);
            case RULETKA -> otworz(p, Typ.RULETKA, "Ruletka", 0, grupa);
            case AUTOMAT -> otworz(p, Typ.SLOTY, "Automat", 0, grupa);
        }
    }

    void zamknij(Player p) {
        if (p.getOpenInventory().getTopInventory().getHolder() instanceof Okno o) {
            dokoncz(p, o);
            p.closeInventory();
        }
    }

    private void otworz(Player p, Typ typ, String tytul, int stawka) {
        otworz(p, typ, tytul, stawka, null);
    }

    private void otworz(Player p, Typ typ, String tytul, int stawka, String grupa) {
        Okno o = new Okno(typ);
        o.grupa = grupa;
        o.stawka = stawka;
        o.inv = Bukkit.createInventory(o, typ == Typ.GLOWNE ? 27 : 54, tekst(tytul));
        rysuj(p, o);
        p.openInventory(o.inv);
    }

    private void rysuj(Player p, Okno o) {
        Inventory inv = o.inv;
        inv.clear();
        ItemStack tlo = item(Material.GRAY_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < inv.getSize(); i++) inv.setItem(i, tlo);
        String saldo = "Tokeny: " + konta.saldo(p.getUniqueId());

        if (o.typ == Typ.GLOWNE) {
            inv.setItem(4, item(Material.SUNFLOWER, saldo, "Tokeny kupisz w kantorze"));
            inv.setItem(10, item(Material.LEVER, "Sloty"));
            inv.setItem(12, item(Material.CLOCK, "Ruletka"));
            inv.setItem(14, item(Material.PAPER, "Blackjack"));
            inv.setItem(16, item(Material.GOLD_NUGGET, "Rzut monetą"));
            return;
        }

        inv.setItem(45, item(Material.ARROW, o.grupa == null ? "Powrót" : "Zamknij"));
        inv.setItem(49, item(Material.SUNFLOWER, saldo));
        inv.setItem(53, item(Material.GOLD_BLOCK, "Stawka: " + stawka(o), "Lewy klik: więcej, prawy: mniej"));

        switch (o.typ) {
            case SLOTY -> {
                for (int i = 0; i < 3; i++) inv.setItem(21 + i, item(SYMBOLE[i], "?"));
                String[] tabela = new String[SYMBOLE.length + 1];
                for (int i = 0; i < SYMBOLE.length; i++) tabela[i] = "3x " + NAZWY[i] + " = x" + Gry.TROJKA[i];
                tabela[SYMBOLE.length] = "Dowolna para = zwrot stawki";
                inv.setItem(4, item(Material.BOOK, "Wypłaty", tabela));
                inv.setItem(40, item(Material.LIME_CONCRETE, "ZAKRĘĆ"));
            }
            case RULETKA -> {
                inv.setItem(13, item(Material.CLOCK, "Wybierz zakład"));
                inv.setItem(28, item(Material.RED_WOOL, "Czerwone x2"));
                inv.setItem(29, item(Material.BLACK_WOOL, "Czarne x2"));
                inv.setItem(30, item(Material.IRON_NUGGET, "Parzyste x2"));
                inv.setItem(31, item(Material.GOLD_NUGGET, "Nieparzyste x2"));
                inv.setItem(32, item(Material.OAK_SLAB, "1-18 x2"));
                inv.setItem(33, item(Material.OAK_PLANKS, "19-36 x2"));
                inv.setItem(34, item(Material.LIME_WOOL, "Zero x36"));
                inv.setItem(39, item(Material.COPPER_INGOT, "1-12 x3"));
                inv.setItem(40, item(Material.IRON_INGOT, "13-24 x3"));
                inv.setItem(41, item(Material.GOLD_INGOT, "25-36 x3"));
            }
            case MONETA -> {
                inv.setItem(13, item(Material.GOLD_NUGGET, "Orzeł czy reszka?", "Wygrana: x1.95"));
                inv.setItem(30, item(Material.GOLD_INGOT, "Orzeł"));
                inv.setItem(32, item(Material.IRON_INGOT, "Reszka"));
            }
            case BLACKJACK -> rysujBlackjacka(o);
            default -> { }
        }
    }

    private void rysujBlackjacka(Okno o) {
        Gry.Blackjack bj = o.bj;
        if (bj == null) {
            o.inv.setItem(31, item(Material.LIME_CONCRETE, "ROZDAJ", "Blackjack płaci 3:2", "Krupier stoi na 17"));
            return;
        }
        for (int i = 0; i < bj.krupier.size() && i < 9; i++) {
            boolean zakryta = !bj.koniec && i == 1;
            o.inv.setItem(9 + i, zakryta
                    ? item(Material.MAP, "Zakryta karta")
                    : item(Material.PAPER, Gry.nazwaKarty(bj.krupier.get(i)),
                            bj.koniec ? "Krupier: " + Gry.punkty(bj.krupier) : "Karta krupiera"));
        }
        for (int i = 0; i < bj.gracz.size() && i < 9; i++) {
            o.inv.setItem(27 + i, item(Material.PAPER, Gry.nazwaKarty(bj.gracz.get(i)),
                    "Twoje punkty: " + Gry.punkty(bj.gracz)));
        }
        if (bj.koniec) {
            String wynik = bj.wyplata > bj.stawka ? "Wygrana: " + bj.wyplata
                    : bj.wyplata == bj.stawka ? "Remis - zwrot stawki" : "Przegrana";
            o.inv.setItem(22, item(Material.NETHER_STAR, wynik));
            o.inv.setItem(40, item(Material.LIME_CONCRETE, "Nowe rozdanie"));
        } else {
            o.inv.setItem(39, item(Material.LIME_CONCRETE, "Dobierz"));
            o.inv.setItem(40, item(Material.RED_CONCRETE, "Stój"));
            if (bj.gracz.size() == 2 && bj.stawka * 2 <= MAX_STAWKA) o.inv.setItem(41, item(Material.GOLD_INGOT, "Podwój"));
        }
    }

    // ---------- Zdarzenia ----------

    @EventHandler
    public void przeciaganie(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Okno) e.setCancelled(true);
    }

    @EventHandler
    public void klik(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Okno o)) return;
        e.setCancelled(true); // nie da sie wyjac ani wlozyc przedmiotow
        if (!(e.getWhoClicked() instanceof Player p)) return;
        int slot = e.getRawSlot();
        if (slot < 0 || slot >= o.inv.getSize() || o.kreci) return;
        if (!e.isLeftClick() && !e.isRightClick()) return;
        boolean wstecz = e.isRightClick();
        // otwieranie okien w trakcie zdarzenia jest niebezpieczne, wiec tick pozniej
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (p.getOpenInventory().getTopInventory().getHolder() == o && !o.kreci) obsluz(p, o, slot, wstecz);
        });
    }

    private void obsluz(Player p, Okno o, int slot, boolean wstecz) {
        if (o.typ == Typ.GLOWNE) {
            switch (slot) {
                case 10 -> otworz(p, Typ.SLOTY, "Sloty", 0);
                case 12 -> otworz(p, Typ.RULETKA, "Ruletka", 0);
                case 14 -> otworz(p, Typ.BLACKJACK, "Blackjack", 0);
                case 16 -> otworz(p, Typ.MONETA, "Rzut monetą", 0);
                default -> { }
            }
            return;
        }
        boolean rozdanieTrwa = o.bj != null && !o.bj.koniec;
        if (slot == 45) {
            // zamkniecie okna samo rozliczy blackjacka
            if (o.grupa == null) otworzGlowne(p);
            else p.closeInventory();
        } else if (slot == 53 && !rozdanieTrwa) {
            o.stawka = Math.floorMod(o.stawka + (wstecz ? -1 : 1), stawki().size());
            o.bj = null;
            rysuj(p, o);
        } else {
            switch (o.typ) {
                case SLOTY -> { if (slot == 40) sloty(p, o); }
                case RULETKA -> ruletka(p, o, slot);
                case MONETA -> { if (slot == 30 || slot == 32) moneta(p, o, slot == 30); }
                case BLACKJACK -> blackjack(p, o, slot);
                default -> { }
            }
        }
    }

    @EventHandler
    public void zamkniecie(InventoryCloseEvent e) {
        if (e.getInventory().getHolder() instanceof Okno o && e.getPlayer() instanceof Player p) dokoncz(p, o);
    }

    /** Wyjscie w trakcie rozdania = "stoj", zeby stawka nie przepadla. */
    private void dokoncz(Player p, Okno o) {
        if (o.bj == null || o.bj.koniec) return;
        o.bj.stoj();
        konta.dodaj(p.getUniqueId(), o.bj.wyplata);
        p.sendMessage(tekst("Rozdanie dokończone (stój). Wypłata: " + o.bj.wyplata));
    }

    void zamknijWszystko() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof Okno o) {
                dokoncz(p, o);
                p.closeInventory();
            }
        }
    }

    // ---------- Gry ----------

    private boolean pobierz(Player p, long ile) {
        if (konta.pobierz(p.getUniqueId(), ile)) return true;
        p.sendMessage(tekst("Za mało tokenów! Kup je w kantorze."));
        p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
        return false;
    }

    /**
     * Wynik jest losowany i wyplacany od razu, animacja to tylko efekt.
     * Dzieki temu wyjscie z gry lub restart nie gubi zetonow.
     */
    private void animuj(Player p, Okno o, long wyplata, String wynik, Runnable klatka, Runnable finisz) {
        o.kreci = true;
        int[] tick = {0};
        Bukkit.getScheduler().runTaskTimer(plugin, zadanie -> {
            if (!p.isOnline() || p.getOpenInventory().getTopInventory().getHolder() != o) {
                zadanie.cancel();
                return;
            }
            if (++tick[0] <= 15) {
                klatka.run();
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 0.6f, 1.2f);
                return;
            }
            zadanie.cancel();
            o.kreci = false;
            rysuj(p, o);
            finisz.run();
            if (o.grupa != null) stoly.ekran(p.getWorld(), p.getLocation(), o.grupa, wynik);
            p.sendMessage(tekst(wyplata > 0 ? "Wypłata: " + wyplata + " tokenów" : "Tym razem przegrana."));
            p.playSound(p.getLocation(), wyplata > 0 ? Sound.ENTITY_PLAYER_LEVELUP : Sound.ENTITY_VILLAGER_NO, 1f, 1f);
        }, 1L, 2L);
    }

    private void sloty(Player p, Okno o) {
        long stawka = stawka(o);
        if (!pobierz(p, stawka)) return;
        int a = Gry.losujSymbol(random), b = Gry.losujSymbol(random), c = Gry.losujSymbol(random);
        long wyplata = stawka * Gry.mnoznikSlotow(a, b, c);
        konta.dodaj(p.getUniqueId(), wyplata);
        int[] wynik = {a, b, c};
        animuj(p, o, wyplata, NAZWY[a] + " | " + NAZWY[b] + " | " + NAZWY[c], () -> {
            for (int i = 0; i < 3; i++) {
                int s = random.nextInt(SYMBOLE.length);
                o.inv.setItem(21 + i, item(SYMBOLE[s], NAZWY[s]));
            }
        }, () -> {
            for (int i = 0; i < 3; i++) o.inv.setItem(21 + i, item(SYMBOLE[wynik[i]], NAZWY[wynik[i]]));
        });
    }

    private void ruletka(Player p, Okno o, int slot) {
        Gry.Zaklad zaklad = switch (slot) {
            case 28 -> Gry.Zaklad.CZERWONE_POLE;
            case 29 -> Gry.Zaklad.CZARNE_POLE;
            case 30 -> Gry.Zaklad.PARZYSTE;
            case 31 -> Gry.Zaklad.NIEPARZYSTE;
            case 32 -> Gry.Zaklad.NISKIE;
            case 33 -> Gry.Zaklad.WYSOKIE;
            case 34 -> Gry.Zaklad.ZERO;
            case 39 -> Gry.Zaklad.TUZIN_1;
            case 40 -> Gry.Zaklad.TUZIN_2;
            case 41 -> Gry.Zaklad.TUZIN_3;
            default -> null;
        };
        long stawka = stawka(o);
        if (zaklad == null || !pobierz(p, stawka)) return;
        if (o.grupa != null) stoly.gestKrupiera(p.getLocation(), o.grupa);
        int liczba = random.nextInt(37);
        long wyplata = zaklad.wygrywa(liczba) ? stawka * zaklad.mnoznik : 0;
        konta.dodaj(p.getUniqueId(), wyplata);
        animuj(p, o, wyplata, "Wypadło: " + liczba,
                () -> o.inv.setItem(13, pole(random.nextInt(37))),
                () -> o.inv.setItem(13, pole(liczba)));
    }

    private ItemStack pole(int n) {
        Material m = n == 0 ? Material.LIME_WOOL : Gry.czerwona(n) ? Material.RED_WOOL : Material.BLACK_WOOL;
        return item(m, "Wypadło: " + n);
    }

    private void moneta(Player p, Okno o, boolean wyborOrzel) {
        long stawka = stawka(o);
        if (!pobierz(p, stawka)) return;
        boolean orzel = random.nextBoolean();
        long wyplata = orzel == wyborOrzel ? stawka * 195 / 100 : 0;
        konta.dodaj(p.getUniqueId(), wyplata);
        animuj(p, o, wyplata, orzel ? "Orzeł" : "Reszka",
                () -> o.inv.setItem(13, item(random.nextBoolean() ? Material.GOLD_INGOT : Material.IRON_INGOT, "..."))
                , () -> o.inv.setItem(13, item(orzel ? Material.GOLD_INGOT : Material.IRON_INGOT,
                        orzel ? "Orzeł!" : "Reszka!")));
    }

    private void blackjack(Player p, Okno o, int slot) {
        Gry.Blackjack bj = o.bj;
        if (bj == null) {
            if (slot != 31 || !pobierz(p, stawka(o))) return;
            o.bj = new Gry.Blackjack(stawka(o), random);
        } else if (bj.koniec) {
            if (slot != 40) return;
            o.bj = null;
            rysuj(p, o);
            return;
        } else if (slot == 39) {
            bj.dobierz();
        } else if (slot == 40) {
            bj.stoj();
        } else if (slot == 41 && bj.gracz.size() == 2 && bj.stawka * 2 <= MAX_STAWKA) {
            if (!pobierz(p, bj.stawka)) return;
            bj.podwoj();
        } else {
            return;
        }
        if (o.grupa != null) stoly.gestKrupiera(p.getLocation(), o.grupa);
        // kazde rozdanie konczy sie tu dokladnie raz
        if (o.bj.koniec) konta.dodaj(p.getUniqueId(), o.bj.wyplata);
        rysuj(p, o);
        p.playSound(p.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 1f, 1f);
    }
}
