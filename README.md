# Kasyno - plugin na Paper 26.3

## Jak zbudowac plik .jar
Wymagane: JDK 25 i Maven. W folderze z pom.xml:

    mvn package

Wynik: target/Kasyno-1.9.0.jar -> wrzuc do folderu plugins/ i zrestartuj serwer.

Bez instalowania czegokolwiek: wrzuc zawartosc folderu (takze ukryty .github)
do repozytorium na GitHubie, wejdz w zakladke Actions i pobierz artefakt "Kasyno".

## Stoly i automaty
Stan w miejscu, patrz w wybrana strone i wpisz:
- /kasynoadmin postaw bj
- /kasynoadmin postaw ruletka
- /kasynoadmin postaw automat
- /kasynoadmin usun (najblizszy mebel)

Prawy klik na krzeslo lub mebel = siadasz i otwiera sie gra. Shift = wstajesz.
Stawiaj na plaskim, pustym terenie. Meble nie maja kolizji.

## Komendy
- /kasyno - menu gier
- /tokeny - stan konta
- /tokeny przelej <gracz> <ile>
- /kasynoadmin <daj|zabierz|ustaw> <gracz> <ile> (op)

Ustawienia: plugins/Kasyno/config.yml, salda: plugins/Kasyno/konta.yml.
Zetony sa wirtualne. Nie sprzedawaj ich za prawdziwe pieniadze (zasady Mojang/EULA).

Gotowka serwerowa wymaga Vault (lub VaultUnlocked) i pluginu ekonomii, np. EssentialsX.

## Tokeny
W grach uzywa sie tokenow. Kupno i sprzedaz: /kasynoadmin postaw kantor, potem prawy klik na stoisko.
Tokeny to przedmioty (100, 500, 1k, 5k, 10k, 50k, 100k). Nadmiar trafia do skrytki: /tokeny odbierz.
