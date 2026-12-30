# The main window

Under **View › Layout** you choose between five layouts. All show the same tree, arranged differently.

## Navigator (default)

![](desktop-navigator.png)


The toolbar on top, below it the **central person** with partners and children, to the right their ancestors, generation by generation.

- **One click** on a person makes them the central person.
- **Double-click** opens the [person sheet](hilfe:person).
- **Right mouse button**: show as central person, edit, bookmark.
- **Siblings** are listed in the info box at the top left (half-siblings with ½); a click makes them the central person.
- **Keyboard:** right arrow to the father (with Shift to the mother), left to the child, up/down through the siblings, Enter opens the sheet (see [Keyboard shortcuts](hilfe:tasten)).
- **Generations** (2 to 7) and **zoom** (−, +, Ctrl+mouse wheel, fit) are in the navigator itself; the choice is remembered. Boxes get smaller towards the outside; with 7 generations the outermost row is staggered.
- A missing parent shows as "father unknown" or "mother unknown". With edit rights, **Add relative** creates the missing person.

**Toolbar:** Go to, Person sheet, Add relative, Bookmarks, Back, Forward, History, Start person, List, Chart, Print, Home, Tree (depending on the layout: Navigator, Family or Local heritage book), Photos, Archive, Check, Places, Sources, Research tasks, Recent changes, webtrees – Archive, Research tasks and Recent changes only if the server supports them. Language, Help and Quit are in the menu. The toolbar always stays on one line: if the width is not enough, the rarely used entries move into the **More** menu at the right edge, first webtrees, Recent changes and Research tasks; when the window gets wider, they come back. Switch the captions off under **View › Toolbar labels**.

## Tree in the centre

![](desktop-baum-mittelpunkt.jpg)
![](desktop-baum-vollbild.jpg)


Three columns: the **person list** with a search field on the left (Ctrl+F jumps into it), the **tree** as an hourglass around the central person in the middle (drag, zoom with the mouse wheel, expand branches upwards), the **person panel** with the selected person's details on the right.

When zooming out a card shows less rather than smaller: first without picture and years, then only the given name, finally a box in the sex colour. Right-click in the list: as central person, profile, bookmark.

If a living person has a birthday within the next seven days, **balloons** float above their card; for the wedding anniversary of a couple who are both living, a **heart** takes the place of the rings between the cards. Point at the sign to see when the day is and which anniversary it is. On the PC you switch the signs on under **View › Birthdays and wedding anniversaries in the tree**; by default they are off there.

## Family view

![](desktop-familienansicht.jpg)


The middle shows the central person's **family**, laid out like classic genealogy programs: at the top the ancestors of both partners over **2 to 4 generations** (− and + at the top right, remembered), below them the parents, in the middle the couple as large cards with portrait, born, died and occupation, between them the status line with all marriages and the number of children, at the bottom the **children with their spouses** and below them the **grandchildren**. Continuous lines connect the generations. If the central person has several marriages, each has its own **tab**.

- **Fit to window:** the family is enlarged until it fills the window (up to 180 %); the percentage is shown at the top right. **Ctrl+mouse wheel** changes the zoom, a click on the percentage fits again.
- **A click** selects a person; the person panel on the right shows them. **Double-click** makes them the central person – this is how you move through the families up (parents, grandparents) and down (children, grandchildren).
- **Buttons in the couple cards:** Person sheet, Photos, Add relative. **+ Son** and **+ Daughter** in the status line add a child of this partnership with the sex preset. Above the family: **+ Add person ▾** (father, mother, spouse, child or **link an existing person**, i.e. connect an existing record instead of creating a new one), **Go to** and the generations. When adding, the dialog warns if a person of the same name already exists and offers “Link instead”. On the PC the nickname stands below the name (from api4webtrees 1.31), and for a partner the other sex is preselected. The fields follow the course of life: birth, baptism, marriage, death. The dialog also has fields for occupation, for date and place of death and – once a death is entered – for burial or cremation; everything is saved together with the new person in one step.
- **Right mouse button** on any card: Show as focus, Person sheet, Bookmark, Add relative, Delete person (with edit rights, after confirmation).
- A missing parent shows "Father unknown" or "Mother unknown"; with edit rights, **+ add** creates them.
- The central person's **siblings** are shown above the couple. **Keyboard:** up arrow to the father (with Shift to the mother), down to the child, left/right through the siblings, Tab to the next tab.

The [person table](hilfe:tabelle) (Ctrl+4) shows everyone as a table.

## Local heritage book

![](desktop-ortsfamilienbuch.jpg)


The family book as a live view: on the left the **place filter** (empty = all families) and the numbered families, alphabetical or chronological, in the middle the entries exactly as in the printed family book – spouses with a pointer to their parents’ family, marriage, children with a pointer to their own family, sources, godparents, notes. The pointers <7>, [12] and H3 jump to the entry, a click on a name shows the person in the panel on the right, a double click opens the person sheet; after saving, the book is rebuilt. On screen, sources and godparents appear only on request (checkboxes above the family list); print always has them. The person list on the left stays hidden in this layout, the family list takes over. On the right the **houses and farms** of the place with history, residents and owners (api4webtrees 1.15 or later). So you read the local heritage book while entering data and see gaps before it is printed. Print and website: **Create › Create book › Family book**.

## Kinship diagram

The relatives of the focus person as a web, with time running from left to right: ancestors on the left, descendants on the right. Every marriage has its own field with date and place of the marriage; from there the lines lead to the children of that marriage, one below the other in order of birth. That keeps families with several marriages and many children readable at a glance: all marriages of the parents with the half-siblings, the siblings with their partners, the children with their partners. The cards show birth and death with full date and place. What a card shows depends on the zoom: zoomed in, baptism, burial, occupation and the full place name are added; zoomed out, first the name remains, then the given name, finally a box in the colour of the sex.

Above the diagram you set the scope: **Ancestors** and **Descendants** in generations. Under **Options** you find **Siblings and half-siblings**, the **further marriages of ancestors and step-parents**, **square lines** instead of curved ones and the direction **From top to bottom**. To the right of that: zoom in, zoom out with the scale in per cent between them (a click on it restores 100 %), **Show everything**, **Go to focus person** and **Full screen**; the mouse wheel zooms, dragging moves the diagram. A click on a card shows the person in the person panel on the right, a double click makes them the focus person, the right mouse button opens a menu with the person sheet and, for those who may edit, with “Add relative”. After saving, the diagram is rebuilt.

**Add person** puts the currently selected person into the same diagram as a further start person, with their ancestors and descendants in the same scope – for both sides of a couple, say, or two branches that only meet far up; the right mouse button on a card offers the same. Every further start person appears by name in the bar, a click on it removes them again. Under **Output** you save the whole diagram, regardless of the section on screen, as a picture (PNG) or as a PDF with one page the size of the diagram, as plotters and copy shops need it.

The further marriages of ancestors also show the children of those marriages, for step-parents the marriage alone. For this the program queries every ancestor separately; with many generations drawing takes correspondingly longer.

The **side lines** (under Options, from two generations of ancestors) show the descendants of the grandparents and older ancestors down to the generation of the start person: uncles and aunts with their partners, and cousins. If the diagram gets too large, **Stop here** in the right mouse button menu cuts off a branch: the person stays, with three dots after the name, and everything that can only be reached through them is dropped. **Continue here** brings it back.

The arrangement is computed by the bundled program Graphviz (Eclipse Public License 2.0); without it the layout is not in the menu.

## Sources

![](desktop-quellen.jpg)


**View › Sources** (Ctrl+5) or the **Sources** icon opens the source manager: all sources of the tree on the left with search and the number of citations, the selected source on the right with author, publication, repository and call number, text, notes, media and **Cited by** – every individual and family with the facts that carry the citation. A click selects the person, a double-click makes them the central person. **Repositories …** above the list shows all repositories of the tree with their number of sources, plus address, phone, e-mail, web address and notes of the selected one and its sources; a click on a source shows it in the source manager. With edit rights you add or change a repository there (address, phone, e-mail and web address need a current api4webtrees on the server). This is not the **Archive** window, which is the file store of the collections module.

A click on the **repository** of a source opens its entry with the address and all sources kept there.

With edit rights: **+ New source** (title, author, publication, abbreviation, repository with call number – also a new repository –, text, note; plus **What the source records**: which types of event it covers for which period and place, and which agency kept it), **Edit**, **Add scan or file …** (attaches the file to the source as a document) and **Delete** (with a warning if the source is still cited). **Remove unused …** lists all sources nobody cites, to tick and delete. In the citation dialog, **New source …** creates a source directly and **Source from file …** creates one from a scan: title from the file name, the file attached, the source selected right away.

**Documents** are attached in two places, as in webtrees: to the **source** (the digitised parish register) or to the single **citation** (the scan of exactly this baptism). In both places you can **upload a file** or choose **existing media** of the tree; “unlink” or ✕ only removes the link, media object and file are kept.

In the person sheet, the detail area below the event table (tab **Sources**) shows each citation with page, quality, date, quotation, notes and media; a click on the title opens the source here. A source without its own record ("according to Martha Meier") is shown in italics.

With edit rights, the buttons below are **+ Cite source** (search a source in the manager or enter it as text, plus page, quality, date, quotation and note), **Edit**, **Remove**, **▲ ▼** (order) and **Copy to …** – the same citation for further events of this person, for parents, partners and children (as a general citation on the record) or for the partnership. Only what you enter is changed; everything else on the citation and the event is kept.

In the layouts **Tree in the centre** and **Family view** the **Sources** button is in the bar at the top; in the person panel on the right (tab Events) every citation is clickable and opens the source.

Needs api4webtrees with API level 18; with older servers the icon opens the webtrees source list as before.


## Places

![](desktop-ortskarte.jpg)
![](desktop-hof-geschichte.jpg)


**View › Places** (Ctrl+6) or the **Places** icon opens the place manager (api4webtrees 1.13 or later): all places as written at the events on the left, with search, the number of events and ◉ for “coordinates known”. On the right the selected place in tabs: **People** (every individual and family with their events there – a click selects the person, a double-click makes them the central person), **History** (every event at the place in order of time – the place’s own events such as a fire or rebuilding highlighted, plus births, residences, marriages and deaths of the individuals and families here), **Details** (levels, type, the place above, places within, location record and GOV identifier), **Notes**, **Sources**, **Media** and **Coordinates** with a map. In webtrees a place’s note, GOV identifier and coordinates are kept in its location record (_LOC, GEDCOM-L); without one, wtWin takes the coordinates from webtrees’ geographic data or from an event. For a place with places below it (district, country) the figures of the place itself are joined by the figures including all places below (from api4webtrees 1.45). In the tree, pointing at the rings between two partners shows the date and place of their marriage.

**Houses and farms:** GEDCOM-L records buildings as location records of their own with a type (TYPE farm, house …) and a superior place (api4webtrees 1.15 or later). Such farms appear under their place as “places within” with their type, even before any event is recorded there; their **History** tab is the farm chronicle with residents and owners. The type can be set under **Edit**. Next to the type you can choose the **GOV type** (farm 24, mill 87 …); it is stored as `2 _GOVTYPE` in the location record and names the kind of place unambiguously, even if the text says “Bauernhof” or “farm” (api4webtrees 1.19 or later). Events that get a place receive the pointer `3 _LOC` to its location record when it is unambiguous – other programs such as the farm list of the Online-OFB find the farm only through it. If events at a place have no pointer yet, **Edit** offers to link them. Changing the superior place keeps earlier dated and church assignments.

The **Details** tab is the place page: at the top a picture (your own photo at the location record, otherwise a suggestion from Wikimedia Commons with credit), tiles for births, marriages, deaths and other events, the **hierarchy** from GOV (today and earlier, with years) and **Look up** with GOV, GenWiki, Wikipedia, Archion, Matricula, Archivportal-D and the German Digital Library. For this the place name and GOV identifier go to gov.genealogy.net and Wikimedia; the answers stay on this PC for 7 days. A Wikimedia picture is shown only if the match lies within 30 km of the place’s coordinates. Below it up to six more pictures from Wikimedia Commons; a click shows them large (arrow keys to browse), with author, licence and a link to the source. These pictures are only shown, not stored in the family tree. If a suggested picture does not belong to the place (a place of the same name elsewhere, for instance), **Don’t show this picture here** hides it – via the right mouse button or in the large view; this applies to this PC only, and **Show hidden pictures again** brings them back.

**Map** (switch above the list) shows every place with coordinates: size and colour by the number of events, nearby places as a grey group with their count – a click zooms in. A click on a place selects it, **Show** switches to its data. The search also filters the map; how many places still lack coordinates is shown top left. Zoom with the mouse wheel, a double click (with Shift to zoom out) or the **+** and **−** buttons at the top right; this works on every map in wtWin.

With edit rights **Edit** opens the place data: GOV identifier (with **Search GOV**), note and coordinates. **Find coordinates …** asks OpenStreetMap for the place name; a click on a result takes latitude and longitude. Everything is saved in the location record (_LOC), which wtWin creates when needed; if the place name occurs more than once in the tree, the events at the place get a pointer to it. Administrators can also write the coordinates to webtrees’ geographic data – the maps in the browser read only those. From api4webtrees 1.34 the **administrative ID** with its type is there as well, for example the German municipality key (AGS) or the French INSEE code. Under **Further names** you enter earlier names of the place with their period, for example “from 1816 to 1945”.

**Rename and merge:** the place name at the top is an input field. Change it and confirm with the tick (or Enter) – before that wtWin tells you how many events will be changed and which places below move along (“Kortau, Allenstein” → “Kortau, Olsztyn”). If the new name already exists, both places are merged: notes, sources and media of the location records are kept; if GOV identifier or coordinates differ, those of the target apply. Locked or confidential events you may not change keep the old name. Without automatic acceptance the changes wait for a moderator as usual. Tip: rename typing errors, but leave historical names (Allenstein/Olsztyn) as they are and connect them through the GOV identifier.

**Clean up places:** “Clean up …” above the place list, **Tools › Clean up places …** (or “Clean up places …” in the plausibility check at rule 510) shows place names that probably mean the same place: same GOV ID, spelling apart from case and spaces, the same place without hierarchy (“Hermannsburg” next to “Hermannsburg, Celle, …”), spelling variants (“Bienenbuettel”/“Bienenbüttel”) and places of the same name less than 2 km apart. The suggestion is to merge the rarer one into the more frequent one; ⇅ reverses the direction. “Merge …” asks with the numbers, as when renaming. “Keep separate” remembers the pair for this family tree – for example historical names with the same GOV ID. At the top it shows how many places with a location record have events without a pointer; **Link events** links them all (api4webtrees 1.19 or later). **Addresses to houses …** (api4webtrees 1.20 or later) collects events that carry a place and an address – that is how many programs keep the farm under the residence – and turns every address into a place of its own under the previous one (“Klosterstraße 3, Mengen”) with location record, type and pointer; the address line goes, date, sources and notes stay.

Place names in the person panel and on the person sheet can be clicked, and every filled place field has a place icon – both open the place directly in the place manager.

With edit rights you write the note directly in the **Notes** tab, attach photos and documents in the **Media** tab (upload a file, an existing media object or one from the archive; **unlink** only removes the link) and cite a source for the place in the **Sources** tab. Everything goes into the location record; if there is none yet, wtWin creates it. The first photo at the location record becomes the picture at the top of the place page.

Coordinates can be typed as decimals or in degrees, minutes, seconds; **From clipboard** takes a copied pair, for example from Wikipedia. With **Find coordinates …** two ticks decide whether a result supplies the coordinates and/or postal code, region and country. In the **Coordinates** tab buttons open the place in OpenStreetMap, Bing Maps or Google Maps; **Centre map** brings it back to the middle. In the **People** tab the mouse pointer shows life dates and events; a double-click opens the person sheet.

**Edit** also takes a **short name** (GEDCOM-L: abbreviation of the place name). Books with “Shorten place names” use it instead of the full name; without one they take the first part of the name as before.

In the **Media** tab the mouse pointer over a picture shows title, file name, format, type, size and dimensions; **edit** changes title and type (photo, document, postcard …). Files can also simply be dragged from the file manager onto the tab.

## Tasks, bookmarks and recent changes

Needs api4webtrees 1.18 or newer on the server; the family tree on this PC includes it.

- **Research tasks** (View › Research tasks, Ctrl+7): all research tasks of the tree – the same ones webtrees shows in the browser in the block “Research tasks”, stored in the GEDCOM field `_TODO` at an individual or family. Each with text, date, assignee and note. **New task …** adds one for the central person, as does Individual › **Add task …**; in the plausibility check the task symbol turns a finding into a task with the check text. A date in the future is a reminder and drops out of the list with “due only”. **Done** deletes the task, as webtrees does. Above the list you can narrow it down by type, status, category, priority and assignee – the choices are the values that occur in the tasks.
- **Bookmarks** (Ctrl+B): since 1.37 these are webtrees’ favourites, also visible in the browser under “My page › My favourites”. An old bookmark list is taken over on first use. Managers can set favourites for everyone with Individual › **Bookmark for the tree**; they appear in the bookmarks as a second group.
- **Recent changes** (View › Recent changes, Ctrl+8): who created, changed or deleted which record and when, including changes not yet approved. A click makes the person the central person, a double-click opens the person sheet.
- **Order:** in the person sheet, tab Partners/children, the arrows ▲▼ move partnerships and children up or down. Only the order of the lines in the GEDCOM changes.

## Sections: Home, Tree, Photos

- **Home** (Ctrl+1): greeting, upcoming anniversaries, recent changes in the tree, the start person. Moderators see pending changes here and accept or reject them.
- **Tree** (Ctrl+2): navigator, tree view or family.
- **Photos** (Ctrl+3): all pictures of the tree; a click opens the viewer. If the Collections module runs on the server, its archive appears here too. In the viewer, **R** or ↻ turns the picture; with the right to upload files, **Save rotation** stores it that way in the family tree (api4webtrees 1.50 or later). Marked image sections turn with it.

## View

- **Language:** like the system or fixed to German, English, French, Dutch or Spanish. Takes effect at once; labels from the server (event types, places) arrive in the new language with the next reload. Help and plausibility check switch as well.
- **Place display …:** how place names appear in views, lists and charts: full, city and country, city and country code (NL or NLD), city and next level (“Fillièvres, Pas-de-Calais”, so places with the same name stay apart). With a home country, places in it show the city name only, with “city and next level” the level above it as well (“Amsterdam” instead of “Amsterdam, Noord-Holland, Nederland”), places elsewhere follow the chosen format. The country is the last part of the place name; country names in the five languages and the codes themselves are recognised. Input fields, place management and books keep the full name.
- **Colour coding:** colours the start person's ancestors by the four grandparent lines and their descendants in a fifth colour (after Mary Hill). Needs a start person.
- **Show siblings and partners**, **Show cousins**, **Show cousins’ partners**: for the tree view; the cousins’ partners only when the cousins are shown.
- **Generations:** how many ancestor generations the tree loads.

## Back, forward, history

Every change of the central person goes into the history. **Alt+Left** goes back, **Alt+Right** forward again; the **History** icon lists the last persons. **Alt+Home** jumps to the start person webtrees knows for your account.

## Status bar

At the bottom: server, account (or "guest") and program version. **F5** reloads the tree, e.g. after changes in the browser.

## Tools (Tools menu)

**Tools › Date calculator** works out the difference between two dates in years, months and days, the date of birth from the date of death and age (“aged 63 y. 4 m. 2 d.”), and converts a date between the Julian and Gregorian calendars, with weekday and day in the church year. **Tools › Church year and feast days** shows Easter and all Sundays and feasts of a year (German and Latin names, Protestant or Catholic, Gregorian or Julian), finds the date for “Laetare 1734” or “Dom. III p. Trin.” and tells which Sunday or feast a given date was. Both calculate on this PC without a server; results can be copied as GEDCOM dates.

If the death entry gives only the age in years, the date calculator names the year of birth and the span in which the birth lies (“Born about 1775”), to be copied as a calculated date. The field for a single date also takes the French Republican calendar (“23 prairial an VIII”); for every day between 22 September 1792 and 31 December 1805 the Republican date is shown as well.

**Legal notice and privacy policy of the operator:** if the website offers such pages, they appear in the **Help** menu as “Operator of this website: …” and on the sign-in page; they open in the browser (api4webtrees 1.50 or later).
