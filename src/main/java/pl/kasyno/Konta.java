package pl.kasyno;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.configuration.file.YamlConfiguration;

/** Salda zetonow zapisywane w konta.yml. */
public final class Konta {
    private final KasynoPlugin plugin;
    private final File plik;
    private final YamlConfiguration dane;
    private boolean zmienione;

    public Konta(KasynoPlugin plugin) {
        this.plugin = plugin;
        this.plik = new File(plugin.getDataFolder(), "konta.yml");
        this.dane = YamlConfiguration.loadConfiguration(plik);
    }

    public long saldo(UUID id) {
        return dane.getLong(id + ".saldo", plugin.getConfig().getLong("start", 1000));
    }

    public void ustaw(UUID id, long ile) {
        dane.set(id + ".saldo", Math.max(0, ile));
        zmienione = true;
    }

    public void dodaj(UUID id, long ile) {
        ustaw(id, saldo(id) + ile);
    }

    public boolean pobierz(UUID id, long ile) {
        if (ile <= 0 || saldo(id) < ile) return false;
        ustaw(id, saldo(id) - ile);
        return true;
    }

    /** Zwraca 0, gdy bonus przyznany, w przeciwnym razie minuty do nastepnego. */
    public long odbierzBonus(UUID id) {
        long teraz = System.currentTimeMillis();
        long nastepny = dane.getLong(id + ".bonus", 0) + 86_400_000L;
        if (teraz < nastepny) return (nastepny - teraz) / 60_000 + 1;
        dane.set(id + ".bonus", teraz);
        dodaj(id, plugin.getConfig().getLong("bonus", 250));
        return 0;
    }

    public void zapisz() {
        if (!zmienione) return;
        try {
            File tmp = new File(plik.getPath() + ".tmp");
            dane.save(tmp);
            Files.move(tmp.toPath(), plik.toPath(), StandardCopyOption.REPLACE_EXISTING);
            zmienione = false;
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Nie mozna zapisac konta.yml", e);
        }
    }
}
