<?php
// Den ganzen Stammbaum lesen, ohne den eingebauten PHP-Server (Issue 78): unter Windows brach dessen Antwort beim
// seitenweisen Abruf (Route Export von api4webtrees) mit "Connection reset" ab - wie zuvor beim GEDCOM-Export (Issue 90).
// Hier ruft das Skript dieselbe Funktion des Moduls direkt auf, als derselbe Benutzer: gleiche JSON-Seiten, gleiche
// Kennungen der Fakten (zum Bearbeiten aus der Pruefung), gleicher Datenschutz.
//
// Aufruf im webtrees-Ordner:  php baum-lesen.php BENUTZER BAUM ZIELDATEI ADRESSE SPRACHE
// SPRACHE: wie der Parameter lang der App (Bezeichnungen und Werte in der Sprache der App)
// ADRESSE: die des lokalen Servers (http://127.0.0.1:<port>) - Links und Bildadressen wie ueber HTTP
// Schreibt je Seite eine Zeile JSON in ZIELDATEI und auf die Ausgabe FORTSCHRITT <geladen> <alle>, am Ende FERTIG <Seiten>;
// ABBRUCH <Grund> mit Rueckgabewert 1.
declare(strict_types=1);

use Aura\Router\RouterContainer;
use Fisharebest\Webtrees\Auth;
use Fisharebest\Webtrees\Factories\CacheFactory;
use Fisharebest\Webtrees\Gedcom;
use Fisharebest\Webtrees\I18N;
use Fisharebest\Webtrees\Site;
use Fisharebest\Webtrees\Http\Routes\ApiRoutes;
use Fisharebest\Webtrees\Http\Routes\WebRoutes;
use Fisharebest\Webtrees\Module\ModuleThemeInterface;
use Fisharebest\Webtrees\Cli\Console;
use Fisharebest\Webtrees\Registry;
use Fisharebest\Webtrees\Services\ModuleService;
use Fisharebest\Webtrees\Services\TreeService;
use Fisharebest\Webtrees\Services\UserService;
use Fisharebest\Webtrees\Webtrees;
use Nyholm\Psr7\ServerRequest;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;
use Psr\Http\Server\RequestHandlerInterface;

require getcwd() . '/vendor/autoload.php';

Webtrees::new()->bootstrap();
(new Console())->bootstrap();

function abbruch(string $grund): never
{
    echo 'ABBRUCH ', trim((string) preg_replace('/\s+/', ' ', $grund)), PHP_EOL;
    exit(1);
}

[, $benutzer_name, $baum_name, $ziel, $adresse, $sprache] = $argv + [null, '', '', '', '', ''];

$user_service = Registry::container()->get(UserService::class);
$benutzer     = $user_service->findByUserName($benutzer_name) ?? $user_service->administrators()->first();
if ($benutzer === null) {
    abbruch('Kein Verwalter-Konto gefunden.');
}
Auth::login($benutzer);

$tree = Registry::container()->get(TreeService::class)->all()[$baum_name] ?? null;
if ($tree === null) {
    abbruch('Stammbaum "' . $baum_name . '" nicht gefunden.');
}

// Wie die Middleware von webtrees, in deren Reihenfolge (Webtrees.php): UseLanguage, LoadRoutes, RegisterGedcomTags,
// BootModules - Sprache der Seite (die Kommandozeile startet nur im Einrichtungsmodus auf en-US, ohne Uebersetzungen),
// Routen fuer Links und Bildadressen, Bezeichnungen der GEDCOM-Tags, dann die Module mit ihren eigenen Tags. Sonst
// sahen Fakten anders aus als ueber HTTP ("M" statt "Male"). Die Sprache der App stellt danach das Modul selbst ein.
I18N::init(Site::getPreference('LANGUAGE') ?: 'en-US');
// Basispfad genau wie LoadRoutes: aus base_url ohne Schraegstrich am Ende (hier: keiner)
$router = new RouterContainer(parse_url(rtrim($adresse, '/'), PHP_URL_PATH));
Registry::container()->get(ApiRoutes::class)->load($router->getMap());
Registry::container()->get(WebRoutes::class)->load($router->getMap());
Registry::container()->set(RouterContainer::class, $router);
(new Gedcom())->registerTags(Registry::elementFactory(), true);
$modul_dienst = Registry::container()->get(ModuleService::class);
$thema        = $modul_dienst->findByInterface(ModuleThemeInterface::class)->first();
if ($thema instanceof ModuleThemeInterface) {
    Registry::container()->set(ModuleThemeInterface::class, $thema);
    $modul_dienst->bootModules($thema);
}

$modul = $modul_dienst->all(true)
    ->first(static fn ($m): bool => method_exists($m, 'getExportAction') && str_contains(get_class($m), 'Api4Webtrees'));
if ($modul === null) {
    abbruch('api4webtrees nicht gefunden.');
}

$aus = fopen($ziel, 'wb');
if ($aus === false) {
    abbruch('Zieldatei nicht beschreibbar: ' . $ziel);
}
try {
    $seite = 1;
    $seiten = 0;
    while ($seite !== null) {
        $anfrage = (new ServerRequest('GET', rtrim($adresse, '/') . '/'))
            // Alle Angaben, die sonst die Middleware von webtrees setzt (ausser route: die Route selbst braucht niemand)
            ->withAttribute('base_url', rtrim($adresse, '/'))
            ->withAttribute('client-ip', '127.0.0.1')
            ->withAttribute('user', Auth::user())
            ->withAttribute('theme', $thema)
            ->withAttribute('tree', $tree)
            ->withAttribute('module', $modul->name())
            ->withAttribute('action', 'Export')
            ->withQueryParams(['page' => (string) $seite, 'lang' => $sprache]);
        // Wie webtrees selbst (Middleware): die laufende Anfrage im Container, Module und Hilfsfunktionen holen sie dort
        Registry::container()->set(ServerRequestInterface::class, $anfrage);
        // Durch die Middleware des Moduls wie ueber HTTP: Sprache (lang), Freigabe des Baums fuer Apps, Fehlerantworten
        $antwort = $modul->process($anfrage, new class ($modul) implements RequestHandlerInterface {
            public function __construct(private readonly object $modul)
            {
            }

            public function handle(ServerRequestInterface $request): ResponseInterface
            {
                return $this->modul->getExportAction($request);
            }
        });
        if ($antwort->getStatusCode() !== 200) {
            abbruch('Export, Seite ' . $seite . ': Status ' . $antwort->getStatusCode());
        }
        $text = (string) $antwort->getBody();
        $json = json_decode($text, true);
        if (!is_array($json)) {
            abbruch('Export, Seite ' . $seite . ': keine gueltige Antwort');
        }
        // Rohe Zeilenumbrueche gibt es in JSON nur als Leerraum (in Texten stehen sie als \n): eine Seite je Zeile
        fwrite($aus, str_replace(["\r", "\n"], ' ', $text) . "\n");
        $seiten++;
        $alle = (int) ($json['total']['individuals'] ?? 0) + (int) ($json['total']['families'] ?? 0);
        echo 'FORTSCHRITT ', min($alle, $seite * 250), ' ', $alle, PHP_EOL;
        $seite = isset($json['nextPage']) ? (int) $json['nextPage'] : null;
        // webtrees merkt sich jeden gelesenen Datensatz fuer die Dauer einer Anfrage. Hier laufen alle Seiten in einem
        // Zug: ohne frischen Merker wuchs der Speicher mit dem Baum, ab rund 100.000 Personen ueber die Grenze. Alle
        // 20 Seiten reicht - Verwandte der naechsten Seiten sind dann meist noch gemerkt.
        unset($antwort, $text, $json, $anfrage);
        if ($seiten % 20 === 0) {
            Registry::cache(new CacheFactory());
        }
    }
} catch (Throwable $e) {
    abbruch($e->getMessage());
} finally {
    fclose($aus);
}
echo 'FERTIG ', $seiten, PHP_EOL;
