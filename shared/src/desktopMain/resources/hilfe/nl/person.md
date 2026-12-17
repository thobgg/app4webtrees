# Persoonsblad en bewerken

Het persoonsblad opent met een **dubbelklik** op een persoon, met **Ctrl+E** of via het symbool **Bewerken**. Het toont alles over een persoon en is ook de plek om te bewerken.

## Opbouw

![](desktop-personenblatt.png)


Bovenaan naam, data en foto. Daaronder de tabbladen:

- **Gegevens:** alle gebeurtenissen als tabel (gebeurtenis, datum, plaats / beschrijving), plus de leeftijd bij overlijden.
- **Levensloop:** de tijdlijn met huwelijk, geboorten van de kinderen en de leeftijd bij elke gebeurtenis. Ook de gebeurtenissen waarbij de persoon doopgetuige of getuige was, staan erin („Doopgetuige bij: doop van …“); een klik leidt naar het kind of het paar.
- **Soort gebeurtenis wijzigen:** is een doop eigenlijk een geboorte of een begrafenis eigenlijk het overlijden, dan biedt de rechtermuisknop op de regel in het tabblad Gegevens **Wijzigen in: …**. Alleen de soort verandert; datum, plaats, bronnen, notities en peetouders blijven. Mogelijk binnen geboorte/doop, overlijden/begrafenis/crematie en huwelijk/verloving/ondertrouw; vereist api4webtrees 1.46 of nieuwer.
- **Taak bij een gebeurtenis:** de rechtermuisknop op een rij van het tabblad Gegevens biedt **Taak toevoegen …**; de gebeurtenis staat al in de tekst, bijvoorbeeld „Geboorte 1814: ” – schrijf daarachter wat er moet gebeuren.
- **Eigen gebeurtenis:** voor iets wat GEDCOM niet kent – een huwelijksdispensatie, een boedelscheiding – kiest u bij **Gebeurtenis toevoegen** het type **Gebeurtenis** en vult u in het veld **Benaming** de naam in. Zo heet de regel dan in de lijst; al gebruikte namen staan eronder om aan te klikken. Dit kan bij de persoon en, op het tabblad Partners/kinderen, bij het gezin.
- **Kolom Leeftijd:** de leeftijd wordt berekend uit geboorte en gebeurtenis. Ontbreekt de geboorte, dan staat er de leeftijd die bij de gebeurtenis is ingevuld.
- **Doopgetuigen en huwelijksgetuigen:** onder doop en huwelijk staat de regel „Doopgetuigen:“ of „Huwelijksgetuigen:“ – in de levensloop, in het detailgebied van de gegevenstabel, in de gezinsweergave en op persoonskaarten. Doopgetuigen met een eigen record zijn onderstreept en aanklikbaar, die zonder record (uit een notitie „Getuigen: …“ of uit het GEDCOM-L-veld _GODP) staan als tekst. ⓘ klapt een notitie over de doopgetuige open, het bronsymbool opent de bron. Levende doopgetuigen die u niet mag zien, verschijnen alleen als „Privé“. Onder de gegevenstabel somt het onderdeel **Doopgetuige- en huwelijksgetuigerollen** alle dopen en huwelijken op waarbij de persoon doopgetuige of getuige was; een klik op de kop klapt het dicht. Beide vereisen api4webtrees 1.11 of nieuwer; met een oudere module blijft de doopgetuigennotitie gewoon een notitie.
- **Soort huwelijk:** burgerlijk en kerkelijk huwelijk verschijnen als aparte gebeurtenissen met hun soort; lijsten en de controle gebruiken het burgerlijke als beide bestaan.
- **Ouders/broers/zussen**: ouders en broers en zussen, ook halfbroers en -zussen. Een klik wisselt naar die persoon.
- **Partners/kinderen**: links de relaties, rechts de kinderen van de geselecteerde relatie, daaronder haar gebeurtenissen (huwelijk, scheiding, woonplaats …) om toe te voegen, te bewerken en te verwijderen. Dubbelklik op een partner of kind toont diens blad; **+** voegt een partner of een kind van deze relatie toe. Boven de gebeurtenissen staan de **media van het gezin** (huwelijksakte, trouwfoto): **Scan of bestand toevoegen …** hangt een bestand aan het gezin, een klik op een afbeelding toont deze in de viewer. Moet de afbeelding als bewijs bij het huwelijk staan, kies dan het huwelijk en citeer de bron in het detailgedeelte – daar kunt u de scan meteen toevoegen. Afbeeldingen bij bronvermeldingen openen eveneens in de viewer van het venster. Staan kinderen niet in volgorde van geboorte, dan ordent u ze hier met de pijlen of in de controle (023) met **Kinderen op geboorte sorteren**. In de gezinsweergave opent **Media van het gezin …** naast **Ga naar** dezelfde media.
- **Naam**: voornamen, achternaam en naamtoevoeging hebben bij het bewerken elk een eigen veld. **Naamdelen tonen** (api4webtrees 1.29 of hoger) opent daaronder de opgeslagen delen – voorvoegsel, voornamen, roepnaam, tussenvoegsel, achternaam, naamtoevoeging en _ROEPNAAM – om ze afzonderlijk te bewerken. Voornamen, achternaam en toevoegsel volgen de velden hierboven zolang ze overeenkomen; afwijkende delen (bijvoorbeeld alle voornamen naast een korte weergegeven naam) blijven bij het opslaan behouden.
- **Eenvoudig / Volledig** (onderaan het blad): „Eenvoudig“ toont in het tabblad Gegevens een formulier met naam, geslacht, geboorte, doop, religie, beroep, huwelijk per relatie, overlijden en begrafenis om direct in te typen; „Volledig“ toont de tabel met alle gebeurtenissen, met leeftijd en markeringen voor notitie en bron (klik op een kolomkop om te sorteren).
  Alleen wat u gewijzigd hebt, wordt opgeslagen; bronnen, notities en andere details van de gebeurtenis blijven bewaard. Komt een gebeurtenis meer dan eens voor, dan bewerkt het formulier de eerste. Een datum die het programma niet kan interpreteren („voorjaar 1850“), wordt als datumtekst opgeslagen. Opslaan gebeurt bij het verlaten van een veld (Tab of ergens anders klikken), zoals overal in het programma. Een ongeldige datum blijft rood en wordt pas verzonden als u hem corrigeert of „Toch als tekst opslaan“ kiest; alleen dan vraagt het programma bij sluiten of afsluiten eerst om bevestiging. Datums van de Franse republikeinse kalender typt u zoals ze in de akte staan: „12 vendémiaire an III”.
- **Notities**, **Bronnen**, **Media**.
- **Kaart:** de levensplaatsen als lijst met links naar OpenStreetMap.

## Bladeren

**Page Up** en **Page Down** gaan naar de vorige of volgende persoon in de lijst, **Ctrl+Home** en **Ctrl+End** naar de eerste en laatste. **Esc** sluit het venster.

## Bewerken

![](desktop-paten-dialog.jpg)


Bewerken vereist bewerkingsrechten in webtrees. Wijzigingen gaan direct naar webtrees; afhankelijk van de instellingen van de stamboom gelden ze meteen of wachten ze op goedkeuring door een moderator.

- **Gebeurtenis wijzigen:** dubbelklik op de rij (of Bewerken). Datum en plaats worden gekozen: exact, omstreeks, voor, na, tussen; dag, maand, jaar. De maand kunt u ook typen: als getal (3), als afkorting (mrt, MAR) of met de eerste letters van de naam. Plaatsen worden tijdens het typen uit de stamboom voorgesteld.
- **Gebeurtenis toevoegen**, ook gezinsgebeurtenissen zoals een huwelijk. De lijst toont eerst de gangbare soorten; onder **Meer …** staan alle andere die webtrees kent (adoptie, eerste communie, testament, bezit, huwelijkscontract …). Bij een overlijden kunt u de **doodsoorzaak** invullen, bij gebeurtenissen de **leeftijd** (“72” of “72 jaar 3 maanden”).
- **Extra naam:** heeft een persoon meerdere namen, bijvoorbeeld geboortenaam en huwelijksnaam, dan voegt **Extra naam** in de gegevenstabel er een toe. De **soort naam** (geboortenaam, huwelijksnaam, ook bekend als, boerderijnaam …) kunt u bij elke naam kiezen, ook bij de bestaande via Bewerken. De eerste naam is de hoofdnaam die lijsten en schema’s tonen: bij het toevoegen zet het vakje **Vooraan zetten als hoofdnaam** de nieuwe naam daar; bij een bestaande naam gebruikt u **Als hoofdnaam instellen** in het bewerkvenster. Een extra naam kunt u verwijderen, de laatste niet.
- **Relatie tot de ouders:** in het tabblad Ouders/broers/zussen kiest **Wijzigen** tussen biologisch, geadopteerd en pleegkind.
- **Verwant toevoegen** (Ctrl+N): ouders, partner, kind of broer/zus aanmaken met naam en eerste gebeurtenissen. In de navigator staat dit ook in het menu van de rechtermuisknop. Is het geslacht nog open, dan stelt het programma het voor op basis van de eerste voornaam – naar hoe vaak de naam in uw stamboom bij mannen en bij vrouwen voorkomt; een klik op een ander geslacht gaat altijd voor.
- **Nieuwe persoon zonder koppeling** (menu Persoon): maakt een persoon aan die nog aan niemand is gekoppeld – voor een vondst die nog niet te plaatsen is, of een tak in afwachting. Later koppelt u deze via **Bestaande persoon koppelen**.
- **Doopgetuigen en huwelijksgetuigen invoeren:** selecteer de doop of het huwelijk in de gegevenstabel en klik in het detailgebied eronder op **Doopgetuigen bewerken …** of **Huwelijksgetuigen bewerken …** (huwelijken ook in het tabblad Partners/kinderen). De lijst ordent u met de pijlen, ✕ verwijdert een vermelding. **Persoon uit de stamboom …** zoekt op naam en koppelt de persoon; **Alleen als tekst …** voegt iemand toe die geen eigen vermelding heeft – zoals in het kerkboek staat: „Friedrich Plate, landbouwer te Celle“. De rol (doopgetuige, getuige of een andere zoals „vroedvrouw“) en een notitie over de persoon staan onder de lijst. Opgeslagen wordt zoals in webtrees (gekoppelde getuigen met rol) en voor personen zonder record als GEDCOM-L-veld _GODP resp. _WITN; bronnen bij een doopgetuige blijven bewaard. Doopgetuigen die alleen bij de persoon zijn vastgelegd (oudere exports), worden met een vinkje naar de doop overgebracht. Vereist api4webtrees 1.12 of nieuwer. Bij andere gebeurtenissen (geboorte, overlijden, begrafenis …) heet de knop **Betrokkenen bewerken …**; daar voert u personen uit de stamboom in als getuige of in een andere rol.
- **Soort huwelijk:** in het gebeurtenisvenster van een huwelijk kiest **Soort** tussen niet opgegeven, burgerlijk, kerkelijk, geregistreerd partnerschap en samenwonend. Een tweede plechtigheid (zoals de kerkelijke na de burgerlijke) voegt u toe als nog een gebeurtenis „Huwelijk“ van de relatie.
- **Verwijderen:** een gebeurtenis of de hele persoon, na bevestiging.
- **Notities en media:** In het tabblad **Notities** maakt u algemene notities over de persoon aan (**+ Nieuwe notitie**), wijzig en verwijdert u ze; notities bij gebeurtenissen staan eronder om te lezen. Staat de stamboom in webtrees op Markdown (standaard in webtrees), dan toont het programma notities zoals webtrees: vet, cursief, koppen, opsommingen en klikbare links; het persoonsblad en de boeken drukken ze op dezelfde manier af. Vereist api4webtrees met API-niveau 48, anders verschijnt de tekst ongewijzigd. Lange notities, zoals een biografie, schrijft u gemakkelijker via **Groot venster …** onder het notitieveld, in het gebeurtenisvenster en bij algemene notities: een eigen venster dat vrij te vergroten is en zijn grootte onthoudt; **Overnemen** zet de tekst terug in het veld, dat zoals gewoonlijk in het venster wordt opgeslagen. In het tabblad **Media** voegt u foto’s en scans toe (bestand, bestaand medium, uit het archief of gewoon uit de bestandsbeheerder slepen), wijzigt u titel en soort en verwijdert u koppelingen; een klik op een afbeelding opent die. Vereist api4webtrees met API-niveau 23.
- **Bewerken in webtrees:** alles wat het programma zelf niet kan (zoals gedeelde notities), doet u op de persoonspagina in de browser. Zie [webtrees in de browser](hilfe:webtrees).

## Personen samenvoegen

![](desktop-zusammenfuehren.jpg)


Dubbele personen ontstaan bij het samenvoegen van twee bestanden of bij het invoeren – dezelfde voorouder twee keer, eens als kind, eens als echtgenoot. Onder **Extra › Personen samenvoegen …** (alleen voor beheerders van de stamboom, vereist api4webtrees 1.16 of nieuwer) staan alle paren die de plausibiliteitscontrole voor dubbel houdt: dezelfde naam en één gelijke gebeurtenisdatum (regel 219) of een vergelijkbare naam met een geboortejaar dichtbij (regel 228). In de controle dragen dezelfde paren een symbool met twee samenkomende lijnen. **Paar toevoegen …** neemt twee willekeurige personen, bijvoorbeeld gelijknamige kinderen zonder gegevens; in de personentabel kan dat ook met de rechtermuisknop.

**Samenvoegen …** toont wie blijft en wie opgaat, en daaronder alleen wat van de tweede persoon **erbij komt**, meestal een tot drie regels met vinkjes. Gelijke gegevens worden niet dubbel overgenomen, ook niet als een versie minder details heeft (geboorte met alleen datum naast geboorte met datum en plaats) of een „overleden“ zonder datum naast een overlijden met datum staat. **Alle gebeurtenissen tonen** klapt de volledige vergelijking van beide personen open, voor het geval je ook iets van de eerste persoon wilt weglaten. Koppelingen naar gezinnen en media blijven altijd, bronnen en notities bij de gebeurtenissen ook. Alles wat naar de tweede persoon wees – gezinnen, bronverwijzingen, peetschappen – wijst daarna naar de eerste. Daaronder stelt het programma verdere paren voor (vader, moeder, partners en kinderen met dezelfde naam); aangevinkte komen na het samenvoegen aan de beurt. Heeft een persoon daarna twee geboorten omdat de gegevens elkaar tegenspreken, dan toont de controle dat en ruim je het op in het persoonsblad.

**Ongedaan maken:** elke samenvoeging staat in het tabblad **Logboek** met tijd en gebruiker. **Ongedaan maken** herstelt beide personen en alle verwijzingen zoals ze waren – ook dagen later, zolang niemand de betrokken records sindsdien heeft bewerkt; anders noemt het programma de gewijzigde records en laat alles staan. Zonder automatische goedkeuring wachten samenvoegen en ongedaan maken net als elke wijziging op een moderator.

## Foto's

![](desktop-gesichter.jpg)


**Foto toevoegen** kiest een bestand op de pc en hangt het aan de persoon; de afbeelding wordt verkleind tot de uploadlimiet van de server. Een klik op een afbeelding opent de viewer.

## Afdrukken en delen

- **Bestand › Persoonsblad afdrukken …** (Ctrl+P) en **Persoonsblad als PDF …**
- **Persoon › Persoonstekst kopiëren** (Ctrl+Shift+C) zet alle gegevens als tekst op het klembord, bijv. voor een e-mail of een tekstverwerker.
- **Persoon › GEDCOM-tekst tonen …** (ook via rechtsklikken op een persoon) toont het record zoals webtrees het opslaat – ter controle, bijvoorbeeld na een import. De tekst kunt u selecteren en kopiëren, niet wijzigen; mag u het record bewerken, dan opent **Bewerken in webtrees** de pagina met de ruwe GEDCOM-tekst van webtrees in de browser (daar moet u zich mogelijk aanmelden; niet bij een stamboom op deze pc). Beheerders van de website zien dit menu-item; andere bewerkers alleen als in de stamboom de voorkeur voor het tonen van GEDCOM-records is ingeschakeld (vereist api4webtrees 1.41 of nieuwer).
- **Persoon › Zoeken in de CompGen-metazoekmachine …** (ook via rechtsklik op een persoon) zoekt de achternaam in de databanken van de Duitse vereniging voor computergenealogie: GEDBAS, adresboeken, online dorpsfamilieboeken, verlieslijsten en meer. Een klein venster toont wat wordt verzonden – alleen de achternaam zonder voorvoegsel zoals „von”, desgewenst een plaats van de persoon, nooit voornamen of data – en de resultaten openen in de browser. Zonder plaats vindt de zoekopdracht meestal meer.
- Meer uitvoer: [Lijsten](hilfe:listen) (persoonsblad als lijst), [Schema's](hilfe:tafeln), [Boeken](hilfe:buecher).

![](desktop-metasuche.jpg)

## GEDCOM-L

wtWin toont alle gegevens uit het GEDCOM-L-addendum die een stamboom bevat (vanaf api4webtrees 1.21): in het detailgedeelte van een gebeurtenis het adres, de GOV-code, de postcode (met datum) en de Maidenhead-locator van de plaats en de geadresseerde; in de kop van het persoonsblad, bij aanwijzen van de ID, de unieke identificatie (_UID); op het tabblad **Media** een ster bij de uitgelichte afbeelding (_PRIM); in het takenvenster beschrijving, categorie, prioriteit, soort, status, herinnering, afrondingsdatum, oplossing en archief van een onderzoekstaak; in het plaatsbeheer onder **Gegevens** eerdere namen en soorten met datum, postcodes met datum, officiële code (bijv. gemeentecode), bevolkingsaantallen, Maidenhead-locator, religie en unieke identificatie. Bij bewerken blijven alle GEDCOM-L-gegevens behouden. Bewerkbaar zijn de **gezinsstatus** van een relatie (tabblad Partners/Kinderen, keuze boven de gebeurtenissen), de **hoofdafbeelding** (tabblad Media, „Als hoofdafbeelding” – zet haar vooraan en markeert haar met _PRIM) en alle velden van een **onderzoekstaak** in het takenvenster (vanaf api4webtrees 1.21).
