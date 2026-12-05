# Werkzeuge

Mit diesen Skripten wurden alle Texturen, das Logo und die Sounds der Mod erzeugt (komplett prozedural, keine fremden Grafiken).

    pip install numpy scipy pillow
    python gen_textures.py   # schreibt nach src/main/resources/...
    python gen_sounds.py     # braucht zusaetzlich ffmpeg (fuer OGG)

Farben, Muster und Klang lassen sich oben in den Skripten anpassen.
