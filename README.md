# Kasyno - plugin na Paper 26.3

## Jak zbudowac plik .jar
Wymagane: JDK 25 i Maven. W folderze z pom.xml:

    mvn package

Wynik: target/Kasyno-1.0.0.jar -> wrzuc do folderu plugins/ i zrestartuj serwer.

Bez instalowania czegokolwiek: wrzuc zawartosc folderu (takze ukryty .github)
do repozytorium na GitHubie, wejdz w zakladke Actions i pobierz artefakt "Kasyno".

## Komendy
- /kasyno - menu gier
- /zetony - stan konta
- /zetony bonus - bonus co 24 h
- /zetony przelej <gracz> <ile>
- /kasynoadmin <daj|zabierz|ustaw> <gracz> <ile> (op)

Ustawienia: plugins/Kasyno/config.yml, salda: plugins/Kasyno/konta.yml.
Zetony sa wirtualne. Nie sprzedawaj ich za prawdziwe pieniadze (zasady Mojang/EULA).
