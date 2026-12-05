# Nutella Tsunami – Forge 1.20.1

Eine riesige, realistische Flutwelle – komplett aus Nutella.
Sie baut sich am Horizont langsam auf (man sieht sie wachsen), rollt dann mit überhängender,
tropfender Lippe über das Land, reißt Bäume und Häuser mit und stürzt am Ende in sich zusammen.
Zurück bleibt eine klebrige Nutella-Schicht.

## Was drin ist

- **Eigenes 3D-Modell mit Animation**: Die Welle wird prozedural aus einem Wellenprofil berechnet
  (Buckel → brechende Welle mit Röhre → Einsturz) und jedes Bild neu animiert: fließende Oberfläche,
  zähe „Rinnen“ wie bei herablaufender Schokolade, Lippe bricht in der Mitte zuerst, Nutella-Fäden hängen herab.
- **Glänzende Optik**: zweiter, additiver Glanz-Pass (Sonnen-/Mondreflex + Himmelsspiegelung).
- **Partikel**: dicke Tropfen, Spritzer am Kamm und am Fuß, Nutella-Sprühnebel, Riesen-Explosion beim Einsturz.
- **Sounds** (selbst synthetisiert): Erdbeben-Grollen beim Aufbau, zähes Tosen der Welle, Aufprall, Platscher.
- **Kamerawackeln**: leichtes Erdbeben beim Aufbau, stärker je näher die Welle kommt.
- **Zerstörung**: Bäume, Häuser usw. werden mitgerissen (natürliches Gelände bleibt), Trümmer fliegen.
- **Kreaturen und Spieler** werden mitgerissen, nehmen Schaden und sehen unter Nutella nichts mehr.
- **Folgt dem Gelände**: Die Welle passt sich Hügeln, Tälern und dem Meer an.
- **Fluss-Nutella** (mit Eimer) und **Nutella-Schicht** (1–8 Lagen, klebrig, mit leerer Hand essbar).
- **Zufällige Tsunamis**: im Schnitt alle 5 Minecraft-Tage, bevorzugt aus Richtung Meer.
- Alle Texturen, Sounds und das Logo sind eigene Arbeiten.

## Bauen

Du brauchst **Java 17** (z. B. Eclipse Temurin 17) und Internet (Gradle lädt Minecraft und Forge beim ersten Mal herunter).

```
# Windows
gradlew.bat build

# Linux / macOS
./gradlew build
```

Die fertige Mod liegt danach in `build/libs/nutellatsunami-1.0.0.jar`.
Kopiere sie in den `mods`-Ordner einer Minecraft-1.20.1-Installation mit **Forge 47.x**.

Direkt aus dem Projekt testen: `gradlew runClient`

Wenn du das Projekt auf GitHub hochlädst, baut der Workflow in `.github/workflows/build.yml`
die JAR automatisch – du findest sie dann unter *Actions → Build → Artifacts*.

## Befehle (Cheats bzw. OP nötig)

| Befehl | Wirkung |
|---|---|
| `/tsunami spawn` | Welle baut sich dort auf, wohin du schaust, und rollt auf dich zu |
| `/tsunami spawn <höhe> [breite] [abstand]` | z. B. `/tsunami spawn 80 300 150` |
| `/tsunami ozean [höhe]` | Welle kommt aus Richtung des nächsten Ozeans |
| `/tsunami stop` | Alle Tsunamis entfernen |
| `/tsunami random <true\|false>` | Zufällige Tsunamis an/aus |
| `/tsunami random` | Zeigt, ob zufällige Tsunamis an sind |

## Einstellungen

`config/nutellatsunami-common.toml` (Welt/Server):
Häufigkeit, Höhe (35–60), Breite (240), Geschwindigkeit (8 Blöcke/s), Dauer von Aufbau (35 s),
Heranrollen (40 s) und Einsturz (8 s), Zerstörung an/aus, maximale Blockhärte, Trümmer, Nutella-Schicht, Schaden.

`config/nutellatsunami-client.toml` (pro Spieler):
Kamerawackeln an/aus, Partikelmenge, Lautstärke.

## Ablauf eines Tsunamis

1. **Aufbau (35 s)** – Die Erde bebt, ein Grollen kommt näher, am Horizont wächst ein brauner Buckel
   zu einer riesigen Wand heran. Die Lippe beginnt sich zu formen.
2. **Heranrollen (40 s)** – Titel „NUTELLA-TSUNAMI!“. Die Welle rollt mit ca. 8 Blöcken/s,
   die Lippe hängt über und tropft, alles im Weg wird mitgerissen. Lauf auf einen Berg!
3. **Einsturz (8 s)** – Die Lippe kracht nach vorne auf den Boden, Nutella spritzt in alle Richtungen,
   die Welle fällt in sich zusammen und hinterlässt eine dicke Schicht.

## Projektstruktur

```
src/main/java/de/nacedev/nutellatsunami/
  wave/        Form, Zeitablauf und 3D-Modell der Welle (reine Mathematik, ohne Minecraft)
  entity/      TsunamiEntity: Bewegung, Zerstörung, Mitreißen, Synchronisation
  client/      Renderer, Partikel, Sounds, Kamerawackeln
  block/       Nutella-Schicht
  fluid/       Fluss-Nutella
  command/     /tsunami
  event/       Zufalls-Tsunamis, Spawn-Logik
tools/         Python-Skripte, mit denen Texturen und Sounds erzeugt wurden
```

## Hinweis

„Nutella“ ist eine Marke von Ferrero. Für den privaten Gebrauch ist das kein Problem –
wenn du die Mod öffentlich (z. B. auf CurseForge oder Modrinth) veröffentlichen willst,
benenne sie lieber um (z. B. „Schoko-Tsunami“): Die Namen stehen in
`gradle.properties` (`mod_name`) und in `src/main/resources/assets/nutellatsunami/lang/`.
