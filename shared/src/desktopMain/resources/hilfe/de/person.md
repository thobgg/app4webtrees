# Personenblatt und Bearbeiten

Das Personenblatt öffnet sich mit **Doppelklick** auf eine Person, mit **Strg+E** oder über das Symbol **Bearbeiten**. Es zeigt alles zu einer Person und ist zugleich der Ort zum Bearbeiten.

## Aufbau

![](desktop-personenblatt.png)


Oben Name, Lebensdaten und Bild. Darunter die Reiter:

- **Daten:** alle Ereignisse als Tabelle (Ereignis, Datum, Ort / Beschreibung), dazu Alter beim Tod.
- **Lebenslauf:** die Zeitleiste mit Heirat, Geburten der Kinder und dem jeweiligen Alter. Dazu die Ereignisse, bei denen die Person selbst Pate oder Trauzeuge war („Patin bei: Taufe von …“); ein Klick führt zum Täufling bzw. zum Paar.
- **Ereignisart ändern:** Ist eine Taufe eigentlich eine Geburt oder ein Begräbnis eigentlich der Tod, zeigt die rechte Maustaste auf der Zeile im Reiter Daten **Ändern in: …**. Nur die Art wechselt; Datum, Ort, Quellen, Notizen und Paten bleiben. Möglich innerhalb von Geburt/Taufe, Tod/Begräbnis/Einäscherung und Heirat/Verlobung/Aufgebot; braucht api4webtrees ab 1.46.
- **Aufgabe am Ereignis:** Die rechte Maustaste auf einer Zeile im Reiter Daten bietet **Aufgabe hinzufügen …**; das Ereignis steht schon im Text, etwa „Geburt 1814: “ – dahinter schreibst du, was zu tun ist.
- **Eigenes Ereignis:** Für etwas, das GEDCOM nicht kennt – eine Ehedispens, eine Erbteilung –, wählst du bei **Ereignis hinzufügen** die Art **Ereignis** und gibst im Feld **Bezeichnung** den Namen ein. So heißt die Zeile dann in der Liste; schon benutzte Namen stehen darunter zum Anklicken. Das geht bei der Person und, im Reiter Partner/Kinder, bei der Familie.
- **Spalte Alter:** Das Alter wird aus Geburt und Ereignis errechnet. Fehlt die Geburt, steht dort das am Ereignis eingetragene Alter.
- **Paten und Trauzeugen:** unter Taufe und Heirat steht die Zeile „Paten:“ bzw. „Trauzeugen:“ – im Lebenslauf, im Detailbereich der Datentabelle, in der Familienansicht und auf Karteikarten. Paten mit eigenem Datensatz sind unterstrichen und anklickbar, Paten ohne Datensatz (aus einer Notiz „Paten: …“ oder dem GEDCOM-L-Feld _GODP) stehen als Text. ⓘ klappt eine Notiz zum Paten auf, das Quellensymbol öffnet die Quelle. Lebende Paten, die du nicht sehen darfst, erscheinen nur als „Privat“. Unter der Datentabelle listet der Abschnitt **Patenschaften und Trauzeugenschaften** alle Taufen und Heiraten auf, bei denen die Person Pate oder Zeuge war; ein Klick auf die Überschrift klappt ihn zu. Beides braucht api4webtrees ab 1.11; mit einem älteren Modul bleibt die Patennotiz einfach eine Notiz.
- **Heiratsart:** standesamtliche und kirchliche Trauung erscheinen als getrennte Ereignisse mit ihrer Art; Listen und Prüfung nehmen die standesamtliche, wenn es beide gibt.
- **Eltern/Geschwister**: Eltern und Geschwister, auch Halbgeschwister. Ein Klick wechselt zur Person.
- **Partner/Kinder**: links die Partnerschaften, rechts die Kinder der gewählten, darunter ihre Ereignisse (Heirat, Scheidung, Wohnort …) zum Anlegen, Bearbeiten und Löschen. Doppelklick auf Partner oder Kind zeigt dessen Blatt; **+** legt einen Partner bzw. ein Kind dieser Partnerschaft an. Über den Ereignissen stehen die **Medien der Familie** (Heiratseintrag, Hochzeitsfoto): **Scan oder Datei hinzufügen …** hängt eine Datei an die Familie, ein Klick auf ein Bild zeigt es im Betrachter. Soll das Bild als Beleg an der Heirat stehen, wähle die Heirat und zitiere im Detailbereich die Quelle – dort lässt sich der Scan gleich mit anhängen. Bilder an Quellenverweisen öffnen sich ebenfalls im Betrachter des Fensters. Stehen Kinder nicht in der Folge ihrer Geburt, ordnest du sie hier mit den Pfeilen oder in der Prüfung (023) mit **Kinder nach Geburt ordnen**. In der Familienansicht öffnet **Medien der Familie …** neben **Gehe zu** dieselben Medien.
- **Name**: Vornamen, Familienname und Namenszusatz stehen beim Bearbeiten in eigenen Feldern. **Namensteile anzeigen** (ab api4webtrees 1.29) öffnet darunter die gespeicherten Teile – Präfix, Vornamen, Spitzname, Vorsatzwort, Familienname, Namenszusatz und Rufname – zum einzelnen Bearbeiten. Vornamen, Familienname und Zusatz folgen den Feldern oben, solange sie übereinstimmen; abweichende Teile (etwa alle Vornamen neben einem kurzen Anzeigenamen) bleiben beim Speichern erhalten.
- **Einfach / Vollständig** (unten im Blatt): „Einfach“ zeigt im Reiter Daten ein Formular mit Name, Geschlecht, Geburt, Taufe, Religion, Beruf, Heirat je Partnerschaft, Tod und Begräbnis zum direkten Eintippen; „Vollständig“ die Tabelle aller Ereignisse mit Alter und Merkern für Notiz und Quelle (Klick auf den Spaltenkopf sortiert).
  Gespeichert wird nur, was du geändert hast; Quellen, Notizen und weitere Angaben am Ereignis bleiben erhalten. Gibt es ein Ereignis mehrfach, bearbeitet das Formular das erste. Ein Datum, das das Programm nicht deuten kann („Frühjahr 1850“), wird als Datumstext gespeichert. Gespeichert wird beim Verlassen eines Feldes (Tab oder Klick woandershin), wie überall im Programm. Ein ungültiges Datum bleibt rot stehen und geht nicht an den Server, bis du es korrigierst oder „Trotzdem als Text speichern“ wählst; nur dann fragt das Programm beim Schließen und Beenden nach. Daten des französischen Revolutionskalenders tippst du so ein, wie sie in der Urkunde stehen: „12 vendémiaire an III“.
- **Notizen**, **Quellen**, **Medien**.
- **Karte:** die Lebensstationen als Liste mit Links zu OpenStreetMap.

## Blättern

**Bild auf** und **Bild ab** wechseln zur vorigen bzw. nächsten Person der Liste, **Strg+Pos1** und **Strg+Ende** zur ersten und letzten. **Esc** schließt das Fenster.

## Bearbeiten

![](desktop-paten-dialog.jpg)


Bearbeiten geht nur mit Bearbeitungsrecht in webtrees. Änderungen landen sofort in webtrees; je nach Einstellung des Stammbaums gelten sie gleich oder warten auf die Freigabe durch einen Moderator.

- **Ereignis ändern:** Doppelklick auf die Zeile (oder Bearbeiten). Datum und Ort werden ausgewählt: genau, um, vor, nach, zwischen; Tag, Monat, Jahr. Den Monat können Sie auch tippen: als Zahl (3), als Kürzel (MAR) oder mit den ersten Buchstaben des Namens. Orte schlägt das Programm beim Tippen aus dem Stammbaum vor.
- **Ereignis hinzufügen**, auch Familienereignisse wie Heirat. Die Liste zeigt zuerst die häufigen Arten; unter **Weitere …** stehen alle übrigen, die webtrees kennt (Adoption, Erstkommunion, Testament, Besitz, Ehevertrag …). Beim Tod lässt sich die **Todesursache** eintragen, bei Ereignissen das **Alter** („72“ oder „72 J 3 M“).
- **Weiterer Name:** Hat eine Person mehrere Namen, etwa Geburtsname und Ehename, legt **Weiterer Name** in der Datentabelle einen zusätzlichen an. Die **Art des Namens** (Geburtsname, Ehename, auch bekannt als, Hofname …) lässt sich bei jedem Namen wählen, auch beim vorhandenen über Bearbeiten. Der Name an erster Stelle ist der Hauptname, den Listen und Tafeln zeigen: Beim Anlegen setzt der Haken **Als Hauptnamen an die erste Stelle setzen** den neuen Namen dorthin, bei einem vorhandenen der Knopf **Als Hauptnamen setzen** im Bearbeiten-Dialog. Ein weiterer Name lässt sich löschen, der letzte nicht.
- **Verhältnis zu den Eltern:** Im Reiter Eltern/Geschwister wählt **Ändern** zwischen leiblich, adoptiert und Pflegekind.
- **Verwandte hinzufügen** (Strg+N): Eltern, Partner, Kind oder Geschwister anlegen, mit Namen und den ersten Ereignissen. Im Navigator geht das auch über das Menü der rechten Maustaste. Ist das Geschlecht offen, schlägt das Programm es nach dem ersten Vornamen vor – danach, wie oft der Name in deinem Stammbaum bei Männern und bei Frauen vorkommt; ein Klick auf ein anderes Geschlecht geht immer vor.
- **Neue Person ohne Verbindung** (Menü Person): legt eine Person an, die zunächst an niemandem hängt – für einen Fund, der sich noch nicht einordnen lässt, oder einen Zweig in Wartestellung. Später verknüpfst du sie über **Vorhandene Person anfügen**.
- **Paten und Trauzeugen eintragen:** In der Datentabelle die Taufe oder Heirat wählen, im Detailbereich darunter **Paten bearbeiten …** bzw. **Trauzeugen bearbeiten …** (Heiraten auch im Reiter Partner/Kinder). Die Liste lässt sich mit den Pfeilen ordnen, ✕ entfernt einen Eintrag. **Person aus dem Baum …** sucht nach dem Namen und verknüpft die Person; **Nur als Text …** nimmt jemanden auf, der keinen eigenen Eintrag hat – so, wie er im Kirchenbuch steht: „Friedrich Plate, Anbauer zu Celle“. Die Rolle (Pate/Patin, Zeuge/Zeugin oder eine andere wie „Hebamme“) und eine Notiz zur Person stehen unter der Liste. Gespeichert wird wie in webtrees (verknüpfte Paten mit Rolle) und für Personen ohne Datensatz als GEDCOM-L-Feld _GODP bzw. _WITN; Quellen an einem Paten bleiben erhalten. Paten, die nur an der Person erfasst sind (ältere Exporte), übernimmt ein Haken in die Taufe. Braucht api4webtrees ab 1.12. An anderen Ereignissen (Geburt, Tod, Begräbnis …) heißt der Knopf **Beteiligte bearbeiten …**; dort trägst du Personen aus dem Baum als Zeugen oder in anderer Rolle ein.
- **Heiratsart:** Im Ereignisdialog einer Heirat wählt **Art** zwischen ohne Angabe, standesamtlich, kirchlich, eingetragener Partnerschaft und ohne Trauschein. Eine zweite Trauung (etwa die kirchliche nach der standesamtlichen) wird als weiteres Ereignis „Heirat“ der Partnerschaft angelegt.
- **Löschen:** ein Ereignis oder die ganze Person, nach Rückfrage.
- **Notizen und Medien:** Im Reiter **Notizen** legst du allgemeine Notizen zur Person an (**+ Neue Notiz**), änderst und löschst sie; Notizen an Ereignissen stehen darunter zum Lesen. Ist der Stammbaum in webtrees auf Markdown eingestellt (Voreinstellung von webtrees), zeigt das Programm Notizen wie webtrees: fett, kursiv, Überschriften, Aufzählungen und anklickbare Links; Personenblatt und Bücher drucken sie ebenso. Braucht api4webtrees mit API-Stufe 48, sonst erscheint der Text unverändert. Lange Notizen, etwa eine Biografie, schreibst du bequemer über **Großes Fenster …** unter dem Notizfeld, im Ereignisdialog wie bei allgemeinen Notizen: ein eigenes Fenster, das sich frei vergrößern lässt und seine Größe behält; **Übernehmen** setzt den Text ins Feld zurück, gespeichert wird wie gewohnt im Dialog. Im Reiter **Medien** hängst du Fotos und Scans an (Datei, vorhandenes Medium, aus dem Archiv oder einfach aus dem Dateimanager hineinziehen), änderst Titel und Art und löst Verknüpfungen; ein Klick auf ein Bild öffnet es. Braucht api4webtrees mit API-Stufe 23.
- **In webtrees bearbeiten:** alles, was das Programm nicht selbst kann (etwa gemeinsame Notiz-Datensätze), erledigst du auf der Personenseite im Browser. Siehe [webtrees im Browser](hilfe:webtrees).

## Personen zusammenführen

![](desktop-zusammenfuehren.jpg)


Doppelte Personen entstehen beim Zusammenführen zweier Dateien oder beim Eingeben – derselbe Vorfahr zweimal, einmal als Kind, einmal als Ehemann. Unter **Extras › Personen zusammenführen …** (nur für Verwalter des Stammbaums, braucht api4webtrees ab 1.16) stehen alle Paare, die die Plausibilitätsprüfung für doppelt hält: gleicher Name und ein gleiches Ereignisdatum (Regel 219) oder ähnlicher Name mit nahem Geburtsjahr (Regel 228). Dieselben Paare haben in der Prüfung ein Symbol mit zwei zusammenlaufenden Linien. **Paar hinzufügen …** nimmt zwei beliebige Personen, etwa gleichnamige Kinder ohne Daten; in der Personentabelle geht das auch über die rechte Maustaste.

**Zusammenführen …** zeigt, wer bleibt und wer aufgeht, und darunter nur, was von der zweiten Person **dazukommt**, meist ein bis drei Zeilen mit Haken. Gleiche Angaben werden nicht doppelt übernommen, auch nicht, wenn eine Fassung weniger Einzelheiten hat (Geburt nur mit Datum neben Geburt mit Datum und Ort) oder ein „verstorben“ ohne Datum neben einem Tod mit Datum steht. **Alle Ereignisse anzeigen** klappt die vollständige Gegenüberstellung beider Personen auf, falls du auch aus der ersten Person etwas weglassen willst. Verknüpfungen zu Familien und Medien bleiben immer, Quellen und Notizen an den Ereignissen auch. Alles, was auf die zweite Person zeigte – Familien, Quellenverweise, Patenschaften – zeigt danach auf die erste. Darunter schlägt das Programm weitere Paare vor (Vater, Mutter, Partner und Kinder gleichen Namens); angehakte kommen nach dem Zusammenführen der Reihe nach dran. Hat eine Person zwei Geburten, weil sich die Angaben widersprechen, zeigt das die Prüfung an und du bereinigst es im Personenblatt.

**Rückgängig:** Jedes Zusammenführen steht im Reiter **Protokoll** mit Zeit und Benutzer. **Rückgängig** stellt beide Personen und alle Verweise so wieder her, wie sie waren – auch Tage später, solange seitdem niemand an den betroffenen Datensätzen gearbeitet hat; sonst nennt das Programm die geänderten Datensätze und lässt alles stehen. Ohne Sofortfreigabe warten Zusammenführen und Rückgängig wie jede Änderung auf einen Moderator.

## Fotos

![](desktop-gesichter.jpg)


**Foto hinzufügen** wählt eine Datei vom PC und hängt sie an die Person; das Bild wird passend zum Upload-Limit des Servers verkleinert. Ein Klick auf ein Bild öffnet den Betrachter.

## Drucken und Weitergeben

- **Datei › Personenblatt drucken …** (Strg+P) und **Personenblatt als PDF …**
- **Person › Personentext kopieren** (Strg+Umschalt+C) legt alle Angaben als Text in die Zwischenablage, etwa für eine E-Mail oder die Textverarbeitung.
- **Person › GEDCOM-Text anzeigen …** (auch per Rechtsklick auf eine Person) zeigt den Datensatz so, wie webtrees ihn speichert – zum Prüfen, etwa nach einem Import. Der Text lässt sich markieren und kopieren, ändern nicht; wer den Datensatz bearbeiten darf, öffnet mit **In webtrees bearbeiten** die Rohtext-Seite von webtrees im Browser (dort ggf. anmelden; nicht beim Stammbaum auf diesem PC). Den Menüpunkt sehen Verwalter der Website; andere Bearbeiter nur, wenn im Stammbaum die Einstellung zum Anzeigen der GEDCOM-Datensätze eingeschaltet ist (braucht api4webtrees ab 1.41).
- **Person › Im Netz suchen …** (auch per Rechtsklick auf eine Person) sucht den Familiennamen in den Datenbanken des Vereins für Computergenealogie: GEDBAS, Adressbücher, Online-Ortsfamilienbücher, Verlustlisten und weitere. Ein kleines Fenster zeigt, was gesendet wird – nur der Familienname ohne Zusatz wie „von“, auf Wunsch ein Ort der Person, nie Vornamen oder Daten –, die Ergebnisse öffnen sich im Browser. Ohne Ort findet die Suche meist mehr. Im selben Fenster lässt sich statt CompGen auch **FamilySearch**, **MyHeritage** oder **Geneanet** wählen: Das Programm öffnet deren Suche im Browser, ausgefüllt mit Vornamen, Familienname, Geburts- und Sterbejahr (Geneanet: nur der Name). Angemeldet wirst du dort im Browser, im Programm wird kein Konto eingegeben. Für lebende Personen sind diese drei gesperrt.
- Mehr Ausgaben: [Listen](hilfe:listen) (Personenblatt als Liste), [Tafeln](hilfe:tafeln), [Bücher](hilfe:buecher).

![](desktop-metasuche.jpg)

## GEDCOM-L

wtWin zeigt alle Angaben des GEDCOM-L-Addendums, die ein Stammbaum enthält (ab api4webtrees 1.21): im Detailbereich eines Ereignisses die Adresse, die GOV-Kennung, die Postleitzahl (mit Datum) und den Maidenhead-Locator des Orts sowie den Empfänger an der Adresse; im Kopf des Personenblatts beim Darüberfahren über die Kennung die eindeutige Kennung (_UID); im Reiter **Medien** einen Stern am hervorgehobenen Bild (_PRIM); im Aufgabenfenster Beschreibung, Kategorie, Priorität, Art, Status, Erinnerung, Erledigt-Datum, Lösung und Archiv einer Forschungsaufgabe; in der Ortsverwaltung unter **Daten** frühere Namen und Arten mit Datum, Postleitzahlen mit Datum, amtliche Kennung (z. B. Gemeindeschlüssel), Bevölkerungszahlen, Maidenhead-Locator, Religion und eindeutige Kennung. Beim Bearbeiten bleiben alle GEDCOM-L-Angaben erhalten. Bearbeiten lassen sich der **Familienstand** einer Partnerschaft (Reiter Partner/Kinder, Auswahl über den Ereignissen), das **Hauptbild** (Reiter Medien, „Als Hauptbild“ – setzt es an die erste Stelle und markiert es mit _PRIM) und alle Felder einer **Forschungsaufgabe** im Aufgaben-Dialog (ab api4webtrees 1.21).
