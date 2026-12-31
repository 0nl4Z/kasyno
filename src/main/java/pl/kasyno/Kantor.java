package pl.kasyno;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** GUI stoiska: gora kupno tokenow, dol sprzedaz. */
public final class Kantor implements Listener {
    private static final class Okno implements InventoryHolder {
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    private static final long[] KUPNO = {100, 500, 1_000, 5_000, 10_000, 50_000, 100_000};
    private static final long[] SPRZEDAZ = {1_000, 5_000, 10_000, 50_000, 100_000}; // obok: wszystko

    private final Konta konta;

    public Kantor(Konta konta) {
        this.konta = konta;
    }

    void otworz(Player p) {
        konta.odbierzSkrytke(p);
        Okno o = new Okno();
        o.inv = Bukkit.createInventory(o, 36, Menu.tekst("Kantor tokenów"));
        rysuj(p, o.inv);
        p.openInventory(o.inv);
    }

    private static ItemStack item(Material m, String nazwa, String opis) {
        ItemStack stos = new ItemStack(m);
        ItemMeta meta = stos.getItemMeta();
        meta.displayName(Menu.tekst(nazwa));
        meta.lore(java.util.List.of(Menu.tekst(opis)));
        stos.setItemMeta(meta);
        return stos;
    }

    private void rysuj(Player p, Inventory inv) {
        inv.clear();
        long tokeny = konta.saldo(p.getUniqueId());
        inv.setItem(4, item(Material.SUNFLOWER, "Twoje tokeny: " + tokeny,
                "Sprzedaż od " + konta.minSprzedaz() + " tokenów"));
        for (int i = 0; i < KUPNO.length; i++) {
            inv.setItem(11 + i, item(Material.LIME_CONCRETE, "Kup " + KUPNO[i] + " tokenów",
                    "Cena: " + KUPNO[i] * konta.cenaTokena() + "$"));
        }
        for (int i = 0; i < SPRZEDAZ.length; i++) {
            inv.setItem(20 + i, item(Material.RED_CONCRETE, "Sprzedaj " + SPRZEDAZ[i] + " tokenów",
                    "Dostaniesz: " + konta.wartoscSprzedazy(SPRZEDAZ[i]) + "$"));
        }
        inv.setItem(25, item(Material.GOLD_BLOCK, "Sprzedaj wszystko",
                tokeny + " tokenów za " + konta.wartoscSprzedazy(tokeny) + "$"));
    }

    @EventHandler
    public void klik(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Okno o)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (!e.isLeftClick() && !e.isRightClick()) return;
        int slot = e.getRawSlot();
        String blad;
        if (slot >= 11 && slot < 11 + KUPNO.length) {
            blad = konta.kup(p.getUniqueId(), KUPNO[slot - 11]);
        } else if (slot >= 20 && slot < 20 + SPRZEDAZ.length) {
            blad = konta.sprzedaj(p.getUniqueId(), SPRZEDAZ[slot - 20]);
        } else if (slot == 25) {
            blad = konta.sprzedaj(p.getUniqueId(), konta.saldo(p.getUniqueId()));
        } else {
            return;
        }
        if (blad == null) {
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.5f);
        } else {
            p.sendMessage(Menu.tekst(blad));
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
        }
        rysuj(p, o.inv);
    }

    @EventHandler
    public void przeciaganie(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Okno) e.setCancelled(true);
    }
}
