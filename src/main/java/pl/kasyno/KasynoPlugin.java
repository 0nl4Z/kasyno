package pl.kasyno;

import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class KasynoPlugin extends JavaPlugin {
    private Konta konta;
    private Menu menu;
    private Stoly stoly;
    private Kantor kantor;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        konta = new Konta(this);
        menu = new Menu(this, konta);
        stoly = new Stoly(this, menu);
        menu.stoly = stoly;
        kantor = new Kantor(konta);
        stoly.kantor = kantor;
        getServer().getPluginManager().registerEvents(kantor, this);
        getServer().getPluginManager().registerEvents(new Ochrona(konta), this);
        getServer().getPluginManager().registerEvents(menu, this);
        getServer().getPluginManager().registerEvents(stoly, this);
        // po starcie wszystkich pluginow sprawdz ekonomie
        getServer().getScheduler().runTask(this, () -> {
            if (!konta.gotowkaSerwerowa()) getLogger().warning("Brak Vault lub ekonomii! Kantor nie dziala.");
        });
        // zapis co 30 sekund
        getServer().getScheduler().runTaskTimer(this, () -> {
            konta.zapisz();
        }, 600L, 600L);
    }

    @Override
    public void onDisable() {
        if (menu != null) menu.zamknijWszystko();
        if (stoly != null) stoly.wstanWszyscy();
        if (konta != null) konta.zapisz();
    }

    @Override
    public boolean onCommand(CommandSender nadawca, Command komenda, String label, String[] args) {
        if (komenda.getName().equals("kasynoadmin")) return admin(nadawca, args);

        if (!(nadawca instanceof Player gracz)) {
            nadawca.sendMessage("Ta komenda jest tylko dla graczy.");
            return true;
        }
        if (komenda.getName().equals("kasyno")) {
            if (!getConfig().getBoolean("komenda-kasyno", true)) {
                gracz.sendMessage(Menu.tekst("Usiądź przy stole lub automacie w kasynie."));
                return true;
            }
            menu.otworzGlowne(gracz);
            return true;
        }

        // /zetony
        if (args.length == 0) {
            gracz.sendMessage(Menu.tekst("Masz " + konta.saldo(gracz.getUniqueId()) + " tokenów."));
        } else if (args[0].equalsIgnoreCase("odbierz")) {
            konta.odbierzSkrytke(gracz);
        } else if (args[0].equalsIgnoreCase("przelej") && args.length == 3) {
            Player cel = Bukkit.getPlayerExact(args[1]);
            long ile = liczba(args[2]);
            if (cel == null || cel.equals(gracz)) {
                gracz.sendMessage(Menu.tekst("Nie ma takiego gracza online."));
            } else if (ile <= 0 || !konta.pobierz(gracz.getUniqueId(), ile)) {
                gracz.sendMessage(Menu.tekst("Zła kwota lub za mało tokenów."));
            } else {
                konta.dodaj(cel.getUniqueId(), ile);
                gracz.sendMessage(Menu.tekst("Przelano " + ile + " tokenów do " + cel.getName() + "."));
                cel.sendMessage(Menu.tekst(gracz.getName() + " przelał Ci " + ile + " tokenów."));
            }
        } else {
            return false;
        }
        return true;
    }

    private boolean admin(CommandSender nadawca, String[] args) {
        if (args.length >= 1 && (args[0].equalsIgnoreCase("postaw") || args[0].equalsIgnoreCase("usun"))) {
            return meble(nadawca, args);
        }
        if (args.length != 3) return false;
        if (!List.of("daj", "zabierz", "ustaw").contains(args[0].toLowerCase())) return false;
        OfflinePlayer cel = Bukkit.getOfflinePlayerIfCached(args[1]);
        long ile = liczba(args[2]);
        if (cel == null || ile < 0) {
            nadawca.sendMessage(Menu.tekst("Nieznany gracz lub zła kwota (0 - 1000000000)."));
            return true;
        }
        if (!args[0].equalsIgnoreCase("daj") && cel.getPlayer() == null) {
            nadawca.sendMessage(Menu.tekst("Zabrać lub ustawić tokeny można tylko graczowi online."));
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "daj" -> konta.dodaj(cel.getUniqueId(), ile);
            case "zabierz" -> konta.ustaw(cel.getUniqueId(), konta.saldo(cel.getUniqueId()) - ile);
            default -> konta.ustaw(cel.getUniqueId(), ile);
        }
        nadawca.sendMessage(Menu.tekst("Tokeny " + args[1] + ": " + konta.saldo(cel.getUniqueId())));
        return true;
    }

    private boolean meble(CommandSender nadawca, String[] args) {
        if (!(nadawca instanceof Player gracz)) {
            nadawca.sendMessage("Ta komenda jest tylko dla graczy.");
            return true;
        }
        if (args[0].equalsIgnoreCase("usun")) {
            gracz.sendMessage(Menu.tekst(stoly.usun(gracz) ? "Usunięto." : "Nie ma mebla w pobliżu."));
            return true;
        }
        if (args.length != 2) return false;
        Stoly.Rodzaj rodzaj = switch (args[1].toLowerCase()) {
            case "bj", "blackjack" -> Stoly.Rodzaj.BJ;
            case "ruletka" -> Stoly.Rodzaj.RULETKA;
            case "automat" -> Stoly.Rodzaj.AUTOMAT;
            case "kantor", "stoisko" -> Stoly.Rodzaj.KANTOR;
            default -> null;
        };
        if (rodzaj == null) return false;
        stoly.postaw(gracz, rodzaj);
        return true;
    }

    /** -1 dla blednej lub zbyt duzej wartosci. */
    private static long liczba(String s) {
        try {
            long n = Long.parseLong(s);
            return n >= 0 && n <= 1_000_000_000L ? n : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
