# TubeFlow TV

Arbeite im Fork `robwag78/SmartTube` auf `tubeflow-0.1`. Das Android-TV-Paket ist `org.tubeflow.tv`. Die [TubeFlow-Roadmap](docs/TUBEFLOW-ROADMAP.md) bündelt Projektentscheidungen, offene Arbeiten und den Einstieg für lokale Gerätetests.

## Produkt und Code

- TubeFlow TV übernimmt die native SmartTube-Oberfläche, Fernbedienungsnavigation, Wiedergabe, Empfehlungen und SponsorBlock. Firefox und Chrome bleiben der Ort für die Gruppenverwaltung. Am TV stehen Entdecken und Ansehen im Vordergrund.
- Prüfe bei Änderungen an gemeinsamem Code die bestehenden SmartTube-Varianten. Halte die bereits installierte SmartTube-App samt Daten und Einstellungen unangetastet.
- Nutze für Import und Sync die in der Roadmap verlinkten Entwürfe. Prüfe das tatsächliche Dateiformat und die Implementierung am jeweiligen Commit. Arbeite mit Testdaten. Halte Zugangsdaten, API-Schlüssel, OAuth-Tokens und Signaturschlüssel aus Git, Logs und Exportdateien heraus.

## Build und Gerät

- Der [TubeFlow-Workflow](.github/workflows/tubeflow-build.yml) nutzt rekursive Submodule, JDK 17 und `./gradlew :smarttubetv:assembleStstableDebug`. Ordne jedes Artefakt seinem Commit und GitHub-Actions-Lauf zu.
- Prüfe vor einem Installationsvorschlag APK-Paket, SHA-256 und Signatur. Unterscheide die CI-Debug-Signatur von der dauerhaften TubeFlow-Signatur. Bei einem Signaturkonflikt halte an.
- Prüfe lokal mit `adb devices -l`, ob der Google TV Streamer autorisiert verbunden ist. Gib Modell, APK-Version und Signaturstatus an und warte vor jeder Installation oder Aktualisierung auf ausdrückliche Zustimmung. Verwende danach das explizit ausgewählte Gerät.
- Dokumentiere nach einem genehmigten Test Build, APK-Version, Gerät, beobachtete Ergebnisse und offene Fehler. Führe größere UI-Änderungen erst nach dem ersten physischen Basistest weiter.
