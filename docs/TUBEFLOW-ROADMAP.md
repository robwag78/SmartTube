# TubeFlow TV — Roadmap

TubeFlow TV ist der Android-TV-Fork von SmartTube für die Fernbedienung. Firefox und Chrome verwalten Gruppen und Kanäle. Der TV nutzt diese Struktur zum Entdecken und Abspielen. Bestehende SmartTube-Wiedergabe, Empfehlungen, SponsorBlock und native Navigation bleiben Grundlage.

## Verifizierter Ausgangsstand am 2. Dezember 2026

- Der [TubeFlow-Workflow](../.github/workflows/tubeflow-build.yml) baute [Commit `5d0bfba`](https://github.com/robwag78/SmartTube/commit/5d0bfba1f18c167bf605bfa28507832409cd6771) erfolgreich. Der [CI-Lauf](https://github.com/robwag78/SmartTube/actions/runs/46893387953) meldet Paket `org.tubeflow.tv`, Version `0.1.1`, VersionCode `2` und eine gültige Debug-Signatur. Das [Artefakt](https://github.com/robwag78/SmartTube/actions/runs/46893387953/artifacts/15610337239) heißt historisch `TubeFlow-TV-0.1.0-test`. Für die Version gelten die APK-Metadaten. Im Lauf war die optionale dauerhafte CI-Signierung nicht konfiguriert. Ob ein Schlüssel außerhalb von CI existiert, ist offen.
- Ein TV-Gruppenimport ist im Quellcode vorhanden. Der geprüfte Commit zeigt gepinnte Importgruppen mit vollständigem Hierarchiepfad an. Verhalten auf dem Gerät und Kompatibilität mit Exporten aus beiden Browsern stehen noch zur Prüfung aus.
- Der lokale ADB-Check meldete den Google TV Streamer als autorisiertes Gerät. Installations- und Laufzeittests sind offen.

## Vorhandene Dokumente

- [README](../README.md) beschreibt SmartTube und dessen allgemeine Installation und Build-Schritte. Für Builds von TubeFlow gilt der eigene Workflow.
- [Datenschutzerklärung](../PRIVACY.md) gilt für die SmartTube-F-Droid-Variante. Für TubeFlow sind tatsächliche Datenflüsse vor einer Veröffentlichung gesondert zu dokumentieren.
- [Browser-Port 1.0.20](TUBEFLOW-BROWSER-1.0.20-TV-PORT.md) enthält die Browser-Erkenntnisse und die TV-Port-Vorschläge. Die dort referenzierten Logik- und statischen Tests ersetzen keine Browser- oder TV-Tests auf echten Geräten.
- [TubeFlow Sync](TUBEFLOW-SYNC.md) ist der Entwurf für browser- und geräteübergreifende Gruppen. Der Entwurf dokumentiert offene OAuth-, Drive- und Konflikttests.
- [Installationsskript](../tools/Install-TubeFlow.ps1) und [Schlüsselskript](../tools/New-TubeFlowSigningKey.ps1) sind PowerShell-Hilfen. Das Installationsskript prüft den angegebenen Hash und fragt vor dem Installieren nach Zustimmung. Paket und Signatur separat vorab prüfen.

## 0.1 — Signierung und erster TV-Test

1. Prüfen, ob ein dauerhafter TubeFlow-Schlüssel existiert. Vor dem Einrichten oder Rotieren die Eigentümerschaft und eine sichere Sicherung klären. Für aufeinanderfolgende Testversionen dieselbe dauerhafte Signatur verwenden.
2. In der lokalen Codex-Sitzung das aktuelle erfolgreiche Artefakt nach Commit auswählen, APK und mitgelieferte SHA-256-Datei vergleichen, Paket und Zertifikat mit Android Build Tools prüfen. `adb devices -l` erneut ausführen und den Google TV Streamer eindeutig auswählen. Für einen lokalen Quell-Build JDK 17, Android SDK und rekursive Submodule bereitstellen.
3. Erst nach ausdrücklicher Zustimmung installieren. Bei Signaturkonflikten anhalten. SmartTube samt Daten erhalten. Anschließend TubeFlow starten und Startbild, Fernbedienungsfokus, Wiedergabe sowie Import mit Testdaten prüfen. Einen Screenshot des Ergebnisses in der lokalen Sitzung erfassen.

## Nächstes gebündeltes TV-Update

Ziel ist eine klar erkennbare, ruhige TV-Oberfläche mit direktem Zugriff auf importierte Gruppen und gut lesbarer Versionsanzeige. Die vorhandene Navigation mit der Fernbedienung bleibt die Grundlage.

| Bereich | Änderung | Abnahme am Google TV Streamer |
| --- | --- | --- |
| Gruppen | Bereich „Meine Gruppen“ direkt unter „Start“. Haupt- und Untergruppen zusammen anzeigen und Untergruppen sichtbar einrücken. Gleichnamige Untergruppen über ihre Eltern unterscheidbar halten. | Bestehende Testgruppen nach dem Update oben finden. Beide Ebenen öffnen und prüfen, ob der Fokus beim Zurückgehen sinnvoll landet. Ohne Gruppen bleibt die Navigation übersichtlich. |
| Startansicht | Dunkle Oberfläche, klarere Schrift, mehr Abstand zwischen Kacheln und Türkis als Akzent. Fokus mit gut sichtbarem Rahmen und nur leichter Vergrößerung. | Aus Sofadistanz lesen, mehrere Reihen hoch und runter navigieren und Menüs öffnen. Auswahl muss jederzeit erkennbar sein. Ein Video starten und mit „Zurück“ zur vorherigen Kachel wechseln. |
| Version | Installierte Versionsnummer oben rechts neben dem TubeFlow-Logo anzeigen. Den Wert aus der installierten App beziehen. | Nach dem Update stimmt die Anzeige mit der installierten Version überein. Logo und Version passen neben die Uhr. |
| Laden und Scrollen | Beim Kaltstart einen sichtbaren Ladezustand prüfen. Scrollen auf dem Streamer vor und nach den UI-Änderungen vergleichen. | Abgemeldet kalt starten und Zeit bis zur ersten gefüllten Videoreihe notieren. Beim schnellen Navigieren Fokus und Ruckler beobachten. |
| Import und Update | Bestehenden lokalen Import als Regression prüfen. Einstellungen und bereits importierte Gruppen beim Update mit demselben Schlüssel übernehmen. | Vorab den echten Chrome-Export auf 0.1.3 importieren und das Ergebnis festhalten. Nach dem Update die Gruppen öffnen, denselben Export erneut importieren und auf Duplikate prüfen. App neu starten und Gruppen erneut prüfen. |
| Gruppen aufräumen | Eine einzelne lokale TubeFlow-Gruppe über langes OK und Bestätigung löschen. | Eine Testgruppe löschen und prüfen, dass andere Gruppen erhalten bleiben. Die Testdatei erneut importieren und die gelöschte Gruppe wiederfinden. |
| Ungesehene Videos | In importierten Gruppen über langes OK zwischen allen und ungesehenen Videos wechseln. Die Einstellung gilt für die laufende App-Sitzung. | Ein Video weitgehend ansehen, den Filter einschalten und prüfen, ob es ausgeblendet wird. Mit „Alle Videos anzeigen“ wieder einblenden. Bei einer leeren Filteransicht die Aktion zum Zurücksetzen prüfen. |

Deck-Sortierung nach Verlauf, Ungelesen-Zähler, Gem Finder und Drive-Sync bleiben eigene Folgearbeiten. Änderungen für den TV-Test zusammenfassen, den Build prüfen und die signierte Version nach ausdrücklicher Zustimmung einmal installieren.

## Gruppenimport und erste TV-Funktionen

1. Exporte aus Firefox und Chrome anhand realer Beispieldateien prüfen. Der Browser-Port dokumentiert `tubeflow-gruppen.json` mit `tubeflow-groups-v1` gegenüber dem für TV dokumentierten `tubeflow-backup*.json`-Routing. Dateiname, Schema und Importpfad am aktuellen Code abgleichen und die Lücke schließen. Kanonische Kanal-IDs, Handles, leere Gruppen, Zyklen, wiederholte Imports sowie Mitgliedschaften über mehrere Ebenen prüfen. Bestehende Einstellungen und Originalexporte erhalten.
2. Verschachtelte Gruppen und deduplizierte Ungelesen-Zähler über Untergruppen priorisieren. Begrenztes Vorladen und eindeutige Ladezustände vorsehen. Gepinnte Gruppen zuerst, Deck-Reihenfolge beim Start anhand lokaler Videotage der letzten 90 Tage aktualisieren und ohne Verlauf die bestehende Reihenfolge nutzen.
3. Gem Finder mit Profilen für verborgene, aufstrebende, fachlich spezialisierte und internationale Inhalte sowie Zufallsfunde prüfen. Die Browserprofile sind Suchfilter. Optionale DE-/EN-Metadatenfilter sowie API-Schlüssel, Berechtigungen und Kontingente separat validieren.
4. Danach Content Cleaner, native Kontextaktionen, vergessene Favoriten und leere Zustände prüfen. Kanalzusammenfassungen folgen später. Massenverwaltung, Takeout, Analyseansichten und API-Konfiguration bleiben primär im Browser.

## Gruppen-Sync als eigener Meilenstein

Nach einem stabilen Dateiimport folgt ein manueller Prototyp mit dediziertem Testkonto. Synchronisiert werden Gruppenhierarchie, Reihenfolge und Kanalmitgliedschaften. Cross-Client-Zugriff auf Drive-Appdaten mit eigenen OAuth-Clients bestätigen. Für automatische Synchronisierung zunächst parallele Bearbeitung, Offline-Wiederverbindung, Löschungen, Kontowechsel und abgebrochene Übertragungen testen. Die vollständige SmartTube-Sicherung bleibt ein eigener Vorgang. Wiedergabeverlauf und Filter sind spätere Themen.

## SmartTube-Upstream prüfen

Der gewählte SmartTube-Core steht in [`tools/tubeflow-core.json`](../tools/tubeflow-core.json). Der [Upstream-Workflow](../.github/workflows/tubeflow-upstream.yml) meldet Stable und Beta, prüft Überschneidungen und Merge-Konflikte und baut einen isolierten Debug-Kandidaten vom offiziellen Hauptzweig. Das Ergebnis dient der technischen Prüfung. Veröffentlichung und Installation benötigen eine eigene Freigabe. Die Zeitplanung verwendet den Standardbranch. Die Projektentscheidungen zu Datenmigrationen, Release-Kanälen und Geräteabnahme werden im privaten TubeFlow HQ geführt.
