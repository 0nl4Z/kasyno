package pl.kasyno;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.YamlConfiguration;

/** Tokeny kasyna (przedmioty) oraz wymiana ich na gotowke serwerowa przez Vault. */
public final class Konta {
    private final KasynoPlugin plugin;
    private final File plik;
    private final YamlConfiguration dane;
    private boolean zmienione;

    public Konta(KasynoPlugin plugin) {
        this.plugin = plugin;
        this.plik = new File(plugin.getDataFolder(), "tokeny.yml");
        this.dane = YamlConfiguration.loadConfiguration(plik);
    }

    // ---------- Tokeny jako przedmioty ----------

    private static final long[] NOMINALY = {100_000, 50_000, 10_000, 5_000, 1_000, 500, 100};
    private static final String[] WYGLAD = {"red_dye", "orange_dye", "yellow_dye", "purple_dye", "light_blue_dye", "lime_dye", "white_dye"};

    private NamespacedKey klucz() {
        return new NamespacedKey(plugin, "token");
    }

    /** Baza bez zastosowan w grze, wyglad podmieniony; o byciu tokenem decyduje tylko ukryty znacznik. */
    private ItemStack token(int i, int ile) {
        ItemStack stos = new ItemStack(Material.DISC_FRAGMENT_5, ile);
        ItemMeta meta = stos.getItemMeta();
        meta.displayName(Menu.tekst("Token " + NOMINALY[i]));
        meta.lore(List.of(Menu.tekst("Waluta kasyna")));
        meta.setItemModel(NamespacedKey.minecraft(WYGLAD[i]));
        meta.setEnchantmentGlintOverride(true);
        meta.getPersistentDataContainer().set(klucz(), PersistentDataType.LONG, NOMINALY[i]);
        stos.setItemMeta(meta);
        return stos;
    }

    /** Wartosc jednej sztuki, 0 gdy to nie token. */
    long nominal(ItemStack stos) {
        if (stos == null || !stos.hasItemMeta()) return 0;
        Long n = stos.getItemMeta().getPersistentDataContainer().get(klucz(), PersistentDataType.LONG);
        return n == null ? 0 : n;
    }

    /** Nadmiar ponad miejsce w ekwipunku oraz koncowki ponizej 100. */
    public long skrytka(UUID id) {
        return dane.getLong(id + ".tokeny", 0);
    }

    private void ustawSkrytke(UUID id, long ile) {
        dane.set(id + ".tokeny", Math.max(0, ile));
        zmienione = true;
        zapisz();
    }

    public long saldo(UUID id) {
        long suma = skrytka(id);
        Player p = Bukkit.getPlayer(id);
        if (p != null) {
            for (ItemStack stos : p.getInventory().getContents()) {
                if (nominal(stos) > 0) suma += nominal(stos) * stos.getAmount();
            }
        }
        return suma;
    }

    private void wydaj(Player p, long ile) {
        long bezMiejsca = 0;
        for (int i = 0; i < NOMINALY.length; i++) {
            long sztuk = ile / NOMINALY[i];
            ile %= NOMINALY[i];
            while (sztuk > 0) {
                int porcja = (int) Math.min(sztuk, 64);
                sztuk -= porcja;
                for (ItemStack nadmiar : p.getInventory().addItem(token(i, porcja)).values()) {
                    bezMiejsca += nadmiar.getAmount() * NOMINALY[i];
                }
            }
        }
        // po petli w "ile" zostaje koncowka mniejsza niz najmniejszy token
        long doSkrytki = bezMiejsca + ile;
        if (doSkrytki > 0) ustawSkrytke(p.getUniqueId(), skrytka(p.getUniqueId()) + doSkrytki);
        if (bezMiejsca > 0) {
            p.sendMessage(Menu.tekst("Brak miejsca: " + bezMiejsca + " tokenów czeka w skrytce (/tokeny odbierz)."));
        }
    }

    /** Ustawia dokladny stan: zabiera wszystkie tokeny i wydaje na nowo w najwiekszych nominalach. */
    public void ustaw(UUID id, long ile) {
        Player p = Bukkit.getPlayer(id);
        if (p == null) {
            ustawSkrytke(id, ile);
            return;
        }
        ItemStack[] sloty = p.getInventory().getContents();
        for (int i = 0; i < sloty.length; i++) {
            if (nominal(sloty[i]) > 0) p.getInventory().setItem(i, null);
        }
        ustawSkrytke(id, 0);
        wydaj(p, Math.max(0, ile));
    }

    public void dodaj(UUID id, long ile) {
        if (ile <= 0) return;
        Player p = Bukkit.getPlayer(id);
        if (p == null) ustawSkrytke(id, skrytka(id) + ile);
        else wydaj(p, ile);
    }

    public boolean pobierz(UUID id, long ile) {
        long mam = saldo(id);
        if (ile <= 0 || mam < ile) return false;
        ustaw(id, mam - ile);
        return true;
    }

    public void odbierzSkrytke(Player p) {
        long ile = skrytka(p.getUniqueId());
        if (ile <= 0) return;
        ustawSkrytke(p.getUniqueId(), 0);
        wydaj(p, ile);
    }

    // ---------- Kantor ----------

    public long cenaTokena() {
        return Math.max(1, plugin.getConfig().getLong("cena-tokena", 1));
    }

    public long minSprzedaz() {
        return Math.max(1, plugin.getConfig().getLong("min-sprzedaz", 1000));
    }

    /** Ile kasy dostanie gracz: wartosc tokenow minus jedna stala prowizja od sprzedazy. */
    public long wartoscSprzedazy(long tokeny) {
        long prowizja = Math.max(0, plugin.getConfig().getLong("prowizja", 250));
        return Math.max(0, tokeny * cenaTokena() - prowizja);
    }

    /** Zwraca null przy sukcesie, inaczej powod odmowy. */
    public String kup(UUID id, long tokeny) {
        Vault v = vault();
        if (v == null) return "Ekonomia serwera nie działa.";
        OfflinePlayer g = Bukkit.getOfflinePlayer(id);
        long cena = tokeny * cenaTokena();
        if (v.saldo(g) < cena || !v.transakcja("withdrawPlayer", g, cena)) return "Za mało kasy.";
        dodaj(id, tokeny);
        zapisz();
        return null;
    }

    public String sprzedaj(UUID id, long tokeny) {
        Vault v = vault();
        if (v == null) return "Ekonomia serwera nie działa.";
        if (tokeny < minSprzedaz()) return "Sprzedaż od " + minSprzedaz() + " tokenów.";
        if (!pobierz(id, tokeny)) return "Za mało tokenów.";
        if (!v.transakcja("depositPlayer", Bukkit.getOfflinePlayer(id), wartoscSprzedazy(tokeny))) {
            dodaj(id, tokeny); // wyplata sie nie udala, oddaj tokeny
            return "Nie udało się wypłacić kasy.";
        }
        zapisz();
        return null;
    }

    /** Ekonomia z Vaulta przez refleksje, wiec build nie wymaga VaultAPI. */
    private Vault vault() {
        try {
            var vaultPlugin = Bukkit.getPluginManager().getPlugin("Vault");
            if (vaultPlugin == null) return null;
            Class<?> typ = Class.forName("net.milkbowl.vault.economy.Economy", true,
                    vaultPlugin.getClass().getClassLoader());
            var rejestracja = Bukkit.getServicesManager().getRegistration(typ);
            return rejestracja == null ? null : new Vault(typ, rejestracja.getProvider());
        } catch (ClassNotFoundException e) {
            return null;
        }
    }

    private record Vault(Class<?> typ, Object ekonomia) {
        private Object wywolaj(String metoda, Class<?>[] typy, Object... args) {
            try {
                return typ.getMethod(metoda, typy).invoke(ekonomia, args);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Blad Vault: " + metoda, e);
            }
        }

        double saldo(OfflinePlayer g) {
            return ((Number) wywolaj("getBalance", new Class<?>[]{OfflinePlayer.class}, g)).doubleValue();
        }

        /** metoda: depositPlayer lub withdrawPlayer. */
        boolean transakcja(String metoda, OfflinePlayer g, double ile) {
            Object wynik = wywolaj(metoda, new Class<?>[]{OfflinePlayer.class, double.class}, g, ile);
            try {
                return (boolean) wynik.getClass().getMethod("transactionSuccess").invoke(wynik);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Blad Vault: transactionSuccess", e);
            }
        }
    }

    public boolean gotowkaSerwerowa() {
        return vault() != null;
    }

    public void zapisz() {
        if (!zmienione) return;
        try {
            File tmp = new File(plik.getPath() + ".tmp");
            dane.save(tmp);
            Files.move(tmp.toPath(), plik.toPath(), StandardCopyOption.REPLACE_EXISTING);
            zmienione = false;
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Nie mozna zapisac tokeny.yml", e);
        }
    }
}
