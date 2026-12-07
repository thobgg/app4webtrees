# Lijsten

Open het venster **Lijst maken** via **Maken › Voorouderlijst**, **Nakomelingenlijst**, **Gebeurtenissenlijst** of het symbool **Lijst**. Links de soort lijst met de instellingen, rechts de voorbeeldweergave van de voltooide pagina's; **Afdrukken** en **Opslaan als PDF …** onderaan.

## Vanuit de proband

![](liste-ahnen.jpg)
![](liste-stamm.jpg)
![](liste-taufpaten.jpg)
![](liste-ahnenwertung.jpg)


- **Voorouderlijst:** alle voorouders per generatie met Kekulé-nummers, tot 12 generaties; wie meer dan eens voorkomt, verwijst naar zijn eerste nummer (kwartierverlies).
- **Oudst bekende voorouders:** de voorouders bij wie het onderzoek eindigt, per grootouderlijn.
- **Stamreeks** en **Moederlijn:** de lijn van de vader of de moeder generatie voor generatie, met echtgenoten.
- **Volledigheid kwartierstaat:** hoe volledig elke generatie is onderzocht, als tabel met kwartierverlies.
- **Nakomelingenlijst:** alle nakomelingen met nummers, echtgenoten en huwelijken, tot 10 generaties. Nummering volgens Saragossa, d'Aboville, Henry of doorlopend.
- **Nakomelingen per generatie:** hoeveel nakomelingen er in elke generatie zijn: mannen, vrouwen, levenden, naamdragers.
- **Persoonsblad:** alle gegevens van de proband op één pagina. Notities met meerdere regels behouden hun regels; een gebeurtenis met alleen een notitie (zoals een biografie) staat alleen onder de notities. Bij de bronnen staat ook de tekst van de bronvermelding („Tekst: …”), net als op het tabblad Bronnen. Onder **Zichtbaarheid** kiest u, net als bij de boeken, voor wie het blad is: alles, wat leden mogen zien of wat bezoekers mogen zien; beperkte gebeurtenissen vallen dan weg met hun notities en bronnen, en de voettekst noemt de lezer. Afdrukken en pdf vanuit de persoon (Ctrl+P) gebruiken dezelfde keuze. Vereist api4webtrees 1.21 of later.

## Over de hele stamboom

![](liste-namen.jpg)
![](liste-orte.jpg)
![](liste-ereignisse.jpg)
![](liste-spitzenahnen.jpg)


- **Gebeurtenissenlijst:** geboorten en overlijdens van alle zichtbare personen in datumvolgorde; desgewenst als **gedenkdagenkalender** op maand en dag, met plaatsfilter, bijv. voor de familienieuwsbrief.
- **Achternamen:** alle achternamen met aantal, periode en de meest voorkomende plaatsen.
- **Plaatsen:** alle plaatsen zoals ze bij de gebeurtenissen staan – **alleen plaatsen** (gebeurtenissen, personen, periode), **met familienamen** of **met personen** en hun gebeurtenissen daar. **Plaatsdetails** voegt GOV-code en coördinaten uit het plaatsenbeheer toe, **Notities** en **Bronnen** die van het locatierecord.
- **Gezinnen:** alle huwelijken met trouwdatum en aantal kinderen, alfabetisch of chronologisch.
- **Gedocumenteerd met bronnen:** hoe goed de stamboom met bronnen is onderbouwd – personen en gebeurtenissen met een bron in procenten, foto's, per soort gebeurtenis, en wie nog helemaal geen bron heeft. Hét vergelijkingsgetal onder onderzoekers.
- **Beroepen en religies:** wie welk beroep had of tot welke religie behoorde.
- **Doopgetuigen:** alle dopen met hun doopgetuigen in datumvolgorde; met api4webtrees 1.11 of nieuwer uit de gekoppelde en de als vrije tekst ingevoerde doopgetuigen („gekoppeld: 2 van 3“ zegt hoeveel er een eigen record hebben), anders uit de notitie „Getuigen: …“.

Lijsten over de hele stamboom hebben de stamboom in één geheel nodig; op de server moet api4webtrees 1.9 of nieuwer draaien. Met de stamboom op deze pc is dat altijd het geval.

De voorbeeldweergave toont de eerste pagina's; zijn er meer, dan staat eronder „… en nog n pagina's in de PDF“. Elke pagina draagt onderaan „Gemaakt met wtWin op …“.

## DNA

**Maken › DNA …** opent de DNA-weergave van de uitgangspersoon met vier onderdelen. **Lijnen** toont van welke voorouders deze Y-DNA, mitochondriaal DNA (mtDNA) of X-DNA kan hebben en welke nakomelingen het van deze persoon kunnen hebben. Bovenaan kiest u de lijn, de richting en het aantal generaties.

- **Y-DNA:** van vader op zoon. Bij een vrouw staat de lijn van haar vader, met de opmerking dat zij zelf geen Y-chromosoom heeft.
- **mtDNA:** van de moeder op alle kinderen; alleen dochters geven het door.
- **X-DNA:** een man heeft zijn X van zijn moeder en geeft het door aan zijn dochters, een vrouw heeft er één van elke ouder en geeft X door aan alle kinderen. Per generatie staat hoeveel van de mogelijke X-voorouders in de stamboom staan.

Voorouders staan per generatie met hun kwartierstaatnummer, nakomelingen als ingesprongen lijst – dat zijn de personen die voor de lijn een test zouden kunnen doen. Een klik maakt de persoon in het hoofdvenster tot uitgangspersoon; **Uitgaan van …** berekent de lijnen opnieuw voor die persoon.

De lijnen zijn afgeleid van de vastgelegde verwantschappen en zijn geen testresultaat; bij X-DNA betekent „mogelijk“ niet dat er werkelijk X-DNA wordt gedeeld. Alleen biologische ouders tellen: bij een adoptie- of pleegkind en bij een persoon zonder vastgelegd geslacht eindigt de lijn met een opmerking. Het menu-item verschijnt alleen als op de server de webtrees-module dna4webtrees is geïnstalleerd; die berekent de lijnen.

**Tests** toont de vastgelegde DNA-tests en haplogroepen van de persoon en van de andere personen op dezelfde lijn, met een opmerking als haplogroepen van een lijn elkaar tegenspreken. **Matches** toont de vastgelegde DNA-matches: het gedeelde DNA in centimorgan, de verwantschap in de stamboom met de gemeenschappelijke voorouders, de daarvoor gebruikelijke hoeveelheid en opmerkingen, bijvoorbeeld als de waarde buiten het gebruikelijke bereik ligt. **Wie zou kunnen testen?** noemt de levende personen op de Y-lijn en de moederlijke lijn. **Hele stamboom** toont alle DNA-items van de stamboom die u mag zien. Wie mag bewerken, voert met **DNA-test invoeren …** en **DNA-match invoeren …** onder in het venster een test of match voor de persoon in; de module stelt de beperking van het item in volgens haar regel (bij levende personen alleen zichtbaar voor beheerders), en u kunt die in het formulier wijzigen. Items wijzigt en verwijdert u zoals elke andere gebeurtenis.
