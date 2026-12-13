# Naturia – Citybuild-Plugin (Meilenstein 1)

Für **Paper 26.3**, **Java 25**. Gradle-Projekt, ein Plugin mit klar getrennten Paketen
(`db`, `economy`, `teleport`, `command`, `gui`, `util`).

> **Wichtiger Hinweis:** Dieser Stand wurde ohne Internetzugang geschrieben. Er wurde
> **nicht kompiliert und nicht auf einem Server getestet.** Beim ersten `gradle build` können
> kleine Fehler auftauchen (z. B. wegen API-Änderungen in 26.3). Schick mir die Fehlermeldung,
> dann behebe ich sie.

## Was in diesem Stand funktioniert (implementiert)

- **Datenbank:** SQLite (Standard) oder MySQL, alle Zugriffe über einen Hintergrund-Thread,
  Speichern beim Herunterfahren wird abgewartet.
- **Wirtschaft:** Coins, Startkapital, `/balance`, `/pay` (mit konfigurierbarer Gebühr und
  Mindestbetrag), `/baltop`, `/transactions` (Verlauf), `/eco give|take|set` (Admin).
  Beträge als ganze Cent-Werte, alle Änderungen unter einem Lock und atomar (Schutz vor Dupes
  durch parallele Zugriffe).
- **Vault:** Naturia registriert sich als Economy-Provider (ohne Bank-Funktionen).
- **Teleportation:** `/spawn`, `/setspawn`, `/sethome`, `/home`, `/homes`, `/delhome`,
  `/warp`, `/setwarp`, `/delwarp`, `/back`, `/tpa`, `/tpaccept`, `/tpdeny`
  mit Wartezeit, Abbruch bei Bewegung und Home-Limit per Permission.
- **Menü `/menu`:** Hauptmenü, Spielerprofil, Wirtschaft, Teleportation, Hilfe,
  Bestätigungsmenü (z. B. beim Löschen eines Homes).
- **Nachrichten:** alle Chat-Nachrichten in `messages.yml` (MiniMessage).

## Noch NICHT enthalten (kommt in späteren Meilensteinen)

Grundstücke (Plots), Shops und Marktplatz, Ränge, Quests/Erfolge, Events, Admin-Menü mit
Moderation, Scoreboard und Chat-System, Premium-Funktionen (Haustiere, Saisons, Schatzkisten,
Partikel, Titel), tägliche/wöchentliche Belohnungen, Kopfgelder.
Das Hauptmenü zeigt bewusst nur Bereiche, die schon fertig sind.
Texte der Menüs stehen noch im Code (nicht in `messages.yml`).

## Bauen

1. JDK 25 und Gradle 9.1 oder neuer installieren.
2. Im Projektordner: `gradle build`
3. Die Datei liegt danach unter `build/libs/Naturia-0.1.0.jar`.

## Installation

1. `Naturia-0.1.0.jar` in den Ordner `plugins` des Paper-26.3-Servers legen.
2. Optional **Vault** und **LuckPerms** installieren.
3. Server starten, `plugins/Naturia/config.yml` und `messages.yml` anpassen,
   danach `/naturia reload`.

Hinweis: SQLite und der Speicher im RAM sind für **einen** Server gedacht. Mehrere Server mit
gemeinsamer MySQL-Datenbank werden in diesem Stand nicht unterstützt.

## Befehle und Permissions

| Befehl | Permission | Standard |
|---|---|---|
| /menu | naturia.menu | alle |
| /balance [Spieler] | naturia.balance (andere: naturia.balance.others) | alle / OP |
| /pay, /baltop, /transactions | naturia.pay, naturia.baltop, naturia.transactions | alle |
| /eco | naturia.admin.eco | OP |
| /spawn | naturia.spawn | alle |
| /setspawn | naturia.admin.spawn | OP |
| /sethome, /home, /homes, /delhome | naturia.home | alle |
| /warp | naturia.warp | alle |
| /setwarp, /delwarp | naturia.admin.warp | OP |
| /back | naturia.back (nach Tod: naturia.back.death) | alle |
| /tpa, /tpaccept, /tpdeny | naturia.tpa | alle |
| /naturia reload | naturia.admin | OP |
| Teleport ohne Wartezeit | naturia.teleport.bypass | OP |
| Mehr Homes | naturia.homes.<Anzahl> (z. B. naturia.homes.10) | – |

## Geplante Meilensteine

1. Dieser Stand (Basis, Wirtschaft, Teleport, Menü)
2. Plots
3. Shops und Marktplatz
4. Ränge, Scoreboard und Chat
5. Quests, Erfolge und Belohnungen
6. Admin-Menü und Moderation
7. Events und Premium-Funktionen
