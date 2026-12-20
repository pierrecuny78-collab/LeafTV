# LeafTV

Chaînes, guide des programmes personnel et replay autorisé — tout visible dès l'entrée.

## Version 0.2.0
- 30 chaînes de départ par catégories (généraliste, info, culture, sport…) avec lien vers le site/replay officiel du diffuseur. Aucun flux sous droits n'est redistribué.
- Recherche, catégories, favoris, récents, chaîne au hasard.
- Ajout de tes propres flux autorisés (m3u8/mp4 lus dans l'application) et import de playlist M3U.
- Guide des programmes personnel (émission, chaîne, jour, heure, marqué vu).
- Export/import JSON sans écrasement, journal de crash, thème clair/sombre et couleur au choix.
- Ancienne bibliothèque 0.1.0 (`leaftv_library`/`entries`) relue et reprise, jamais effacée.

Installation : par-dessus l'ancienne version, sans désinstaller (les données locales sont conservées).
Compilation : GitHub Actions (JDK 17, Gradle 8.9) ou Gradle local, variantes Debug et Release.
