package pl.kasyno;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Czysta logika gier, bez zaleznosci od Minecrafta. */
public final class Gry {
    private Gry() {}

    // ---------- Sloty ----------
    // Indeksy: wisnia, zelazo, zloto, szmaragd, diament, gwiazda
    static final int[] WAGI = {30, 25, 20, 13, 8, 4};
    static final int[] TROJKA = {5, 8, 12, 30, 80, 250};

    public static int losujSymbol(Random r) {
        int los = r.nextInt(100);
        for (int i = 0; i < WAGI.length; i++) {
            los -= WAGI[i];
            if (los < 0) return i;
        }
        throw new IllegalStateException("Wagi musza sumowac sie do 100");
    }

    /** Mnoznik calej wyplaty (ze stawka). Para zwraca stawke. */
    public static int mnoznikSlotow(int a, int b, int c) {
        if (a == b && b == c) return TROJKA[a];
        return (a == b || b == c || a == c) ? 1 : 0;
    }

    // ---------- Ruletka europejska (0-36) ----------
    private static final List<Integer> CZERWONE =
            List.of(1, 3, 5, 7, 9, 12, 14, 16, 18, 19, 21, 23, 25, 27, 30, 32, 34, 36);

    public static boolean czerwona(int n) { return CZERWONE.contains(n); }

    public enum Zaklad {
        CZERWONE_POLE(2), CZARNE_POLE(2), PARZYSTE(2), NIEPARZYSTE(2), NISKIE(2), WYSOKIE(2),
        TUZIN_1(3), TUZIN_2(3), TUZIN_3(3), ZERO(36);

        public final int mnoznik;
        Zaklad(int mnoznik) { this.mnoznik = mnoznik; }

        public boolean wygrywa(int n) {
            if (this == ZERO) return n == 0;
            if (n == 0) return false;
            return switch (this) {
                case CZERWONE_POLE -> czerwona(n);
                case CZARNE_POLE -> !czerwona(n);
                case PARZYSTE -> n % 2 == 0;
                case NIEPARZYSTE -> n % 2 == 1;
                case NISKIE -> n <= 18;
                case WYSOKIE -> n >= 19;
                case TUZIN_1 -> n <= 12;
                case TUZIN_2 -> n >= 13 && n <= 24;
                case TUZIN_3 -> n >= 25;
                case ZERO -> false;
            };
        }
    }

    // ---------- Blackjack ----------
    /** Karta to liczba 0-51. */
    public static int punkty(List<Integer> reka) {
        int suma = 0, asy = 0;
        for (int karta : reka) {
            int figura = karta % 13; // 0 = as, 10-12 = J, Q, K
            if (figura == 0) { asy++; suma += 11; }
            else suma += Math.min(figura + 1, 10);
        }
        while (suma > 21 && asy > 0) { suma -= 10; asy--; }
        return suma;
    }

    public static String nazwaKarty(int karta) {
        String[] figury = {"A", "2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K"};
        String[] kolory = {"\u2660", "\u2665", "\u2666", "\u2663"};
        return figury[karta % 13] + kolory[karta / 13];
    }

    public static final class Blackjack {
        public final List<Integer> gracz = new ArrayList<>();
        public final List<Integer> krupier = new ArrayList<>();
        private final List<Integer> talia = new ArrayList<>();
        public long stawka;
        public boolean koniec;
        public long wyplata;

        public Blackjack(long stawka, Random r) {
            this.stawka = stawka;
            for (int i = 0; i < 52; i++) talia.add(i);
            Collections.shuffle(talia, r);
            gracz.add(dobierzKarte());
            krupier.add(dobierzKarte());
            gracz.add(dobierzKarte());
            krupier.add(dobierzKarte());
            if (punkty(gracz) == 21 || punkty(krupier) == 21) rozlicz();
        }

        private int dobierzKarte() { return talia.remove(talia.size() - 1); }

        public void dobierz() {
            if (koniec) return;
            gracz.add(dobierzKarte());
            if (punkty(gracz) > 21) rozlicz();
            else if (punkty(gracz) == 21) stoj();
        }

        public void stoj() {
            if (koniec) return;
            while (punkty(krupier) < 17) krupier.add(dobierzKarte());
            rozlicz();
        }

        /** Dodatkowa stawke trzeba pobrac PRZED wywolaniem. */
        public void podwoj() {
            if (koniec || gracz.size() != 2) return;
            stawka *= 2;
            gracz.add(dobierzKarte());
            if (punkty(gracz) > 21) rozlicz();
            else stoj();
        }

        private void rozlicz() {
            koniec = true;
            int g = punkty(gracz), k = punkty(krupier);
            boolean bjGracza = g == 21 && gracz.size() == 2;
            boolean bjKrupiera = k == 21 && krupier.size() == 2;
            if (g > 21) wyplata = 0;
            else if (bjGracza && bjKrupiera) wyplata = stawka;
            else if (bjGracza) wyplata = stawka * 5 / 2;
            else if (bjKrupiera) wyplata = 0;
            else if (k > 21 || g > k) wyplata = stawka * 2;
            else if (g == k) wyplata = stawka;
            else wyplata = 0;
        }
    }
}
