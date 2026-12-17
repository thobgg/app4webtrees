# Personentabelle

Die **Personentabelle** zeigt alle Personen des Stammbaums in Spalten: ID, Name, Geschlecht, Geburt, Geburtsort, Tod, Sterbeort und Beruf. Du öffnest sie über **Ansicht › Personentabelle** (Strg+4) oder das Symbol **Liste**. Das Fenster kann neben dem Hauptfenster offen bleiben.

![](desktop-personentabelle.jpg)


## Sortieren

Ein Klick auf einen Spaltenkopf sortiert nach dieser Spalte, ein zweiter Klick dreht die Reihenfolge um. Daten werden nach dem Kalender sortiert, nicht nach dem Text; Personen ohne Angabe stehen immer unten.

## Filtern

Unter jedem Spaltenkopf steht ein Filterfeld. Mehrere Filter gelten zusammen.

- **Text:** findet Teile, ohne auf Groß- und Kleinschreibung zu achten – „hann“ findet Hannover.
- **1800-1850** unter Geburt oder Tod: Jahre von bis; auch **-1850** oder **1800-**.
- `!` – das Feld ist leer. So findest du Lücken, etwa alle Personen ohne Geburtsort.
- `*` – das Feld ist ausgefüllt.

**Filter leeren** setzt alle Felder zurück. Oben steht, wie viele Personen gerade passen.

Fehlt die Geburt, steht die Taufe da (mit ~); fehlt der Tod, das Begräbnis (mit □). Private Personen erscheinen nicht.

## Mit der Tabelle arbeiten

- **Klick:** wählt die Person; die Personentafel im Hauptfenster zeigt sie.
- **Doppelklick** oder **Eingabetaste:** die Person wird Proband.
- **Pfeiltasten, Bild auf/ab:** durch die Tabelle gehen.
- **Rechtsklick:** Als Proband, Personenblatt, In webtrees öffnen.
- **Als CSV speichern …** schreibt die gerade gezeigten Zeilen in eine Datei für Tabellenprogramme.
- **Nachname zuerst** schreibt die Spalte Name wie in der Personenliste: „Falkenrath, Jonas“. Im CSV stehen Nachname und Vornamen immer in zwei Spalten.

Die Tabelle braucht den Baum am Stück; dafür muss auf dem Server api4webtrees ab Version 1.9 laufen (siehe [Listen](hilfe:listen)).
