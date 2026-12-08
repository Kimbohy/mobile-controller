# Changelog

Format inspiré de [Keep a Changelog](https://keepachangelog.com/fr/1.1.0/) ; versions sémantiques.

## [1.3.1](https://github.com/Kimbohy/mobile-controller/releases/tag/v1.3.1)

- Scanner de pont avec viseur dédié et instructions à côté de la caméra en paysage. Les réglages sont organisés en Connexion, Jeu et MIDI, avec un retour toujours accessible.
- Le Leslie reste indépendant des presets, y compris au rappel des anciens emplacements. Le fader porte le nom **Expression** et conserve son mapping.
- La transition douce est activée à 500 ms par défaut. La mise à jour active également cette transition pour l’ancien réglage initial (désactivé, 500 ms). Les durées personnalisées sont conservées.
- Le pont Windows est distribué sous le nom `Tirety-MIDI-Bridge-Windows-x64.exe`. L’application et le pont affichent le nom de leur créateur, Finoana Lovatiana RABARIJAONA.

## [1.3.0](https://github.com/Kimbohy/mobile-controller/releases/tag/v1.3.0)

- Le projet et l’application deviennent **Tirety**. Le nouvel identifiant Android est `io.github.kimbohy.tirety`.
- Pont Windows x64 portable avec QR code local, sélection de l’interface réseau et ports MIDI virtuels natifs sur les systèmes dotés de Windows MIDI Services.
- Scanner intégré à l’accueil et aux réglages Android pour connecter et mémoriser le pont en Wi-Fi.

## [1.2.0]

### Ajouté

- Connexion Wi-Fi optionnelle via un pont UDP/MIDI pour ordinateur, avec détection de perte de liaison et reconnexion.
- Réception des CC du synthé en USB et en Wi-Fi, avec filtrage du canal, application du mapping et protection anti-écho.
- Transitions de preset interruptibles de 250 ms, 500 ms ou 1 s.
- Position gauche ou droite des boutons Leslie, Vibrato et Percussion.
- Icône d’application adaptative, monochrome et compatible avec les anciens lanceurs.

### Modifié

- En performance, l’état connecté est indiqué par un point. Le nom du périphérique reste visible dans les réglages.
- Verrou, réglages et retour utilisent des icônes vectorielles. Les boutons à deux états affichent leur nom et leur état sur deux lignes.
- La recherche est désactivée quand la liaison est établie. « Annuler mes modifications » rétablit le profil actif et se désactive une fois les modifications annulées.
- Le mode USB reste le mode initial. Le Wi-Fi utilise les permissions Internet et réseau local, et les réglages et presets existants sont conservés.

## [1.1.0] — 2026-12-13

### Ajouté

- 8 presets rappelables d'un geste (toucher) et sauvegardables par appui long.
- Bouton Sync : renvoie toutes les valeurs courantes au VST.
- Verrouillage tactile par appui long.
- Numéro de CC modifiable pour chaque contrôle, et interrupteur d'inversion des tirettes.
- Profils de mapping : Hammond XK-3c / IK B-3X, Native Instruments B4 / EVB3, setBfree, Mobile Controller 1.0.

### Modifié

- **Mapping par défaut** : les nouvelles installations utilisent désormais le profil Hammond XK-3c / IK B-3X
  (tirettes CC 12–20, Leslie CC 1, percussion CC 36, vibrato CC 40) au lieu de CC 20–31.
- Les installations existantes **conservent automatiquement l'ancien mapping** (profil « Mobile Controller 1.0 »)
  pour ne pas casser un MIDI Learn déjà fait. Le nouveau défaut se choisit dans Réglages → Mapping MIDI.
- Barre du haut : la phrase d'aide « aucun port MIDI » s'affiche sous la barre.

## [1.0.0] — 2026-12-12

### Ajouté

- Page Orgue : 9 tirettes, switches Leslie / Vibrato / Percussion, volume.
- Envoi de Control Change MIDI par USB, canal réglable (1–16), sans doublons.
- Indicateur de connexion, reconnexion automatique, aide intégrée.
- Écran toujours allumé, paysage, assistant de première mise en route.
- Sauvegarde automatique de l'état et des réglages.
