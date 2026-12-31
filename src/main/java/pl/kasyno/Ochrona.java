package pl.kasyno;

import java.util.Arrays;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareItemCraftEvent;

/** Tokenow nie da sie zuzyc w craftingu. */
public final class Ochrona implements Listener {
    private final Konta konta;

    public Ochrona(Konta konta) {
        this.konta = konta;
    }

    @EventHandler
    public void crafting(PrepareItemCraftEvent e) {
        if (Arrays.stream(e.getInventory().getMatrix()).anyMatch(s -> konta.nominal(s) > 0)) {
            e.getInventory().setResult(null);
        }
    }
}
