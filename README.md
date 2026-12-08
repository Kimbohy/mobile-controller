# Mobile Controller

<img src="design/icon-512.png" alt="" width="96" height="96">

Neuf tirettes d’orgue, trois commutateurs et un fader de volume sur un téléphone Android. Le mode USB fonctionne directement avec le port MIDI de l’ordinateur. Le mode Wi-Fi utilise un pont Python sur le réseau local.

_Android MIDI control surface with nine organ drawbars, three switches and a volume fader. USB works out of the box. For Wi-Fi, run the desktop bridge on the same local network._

## Mise en route (3 étapes) / Quick start

1. Branchez le téléphone au PC avec un **câble USB de données**.
2. Sur le téléphone, choisissez **« MIDI »** dans la notification « Utiliser l'USB pour »
   (ou, une fois pour toutes : Options pour les développeurs → Configuration USB par défaut → MIDI).
3. Ouvrez Mobile Controller : l'indicateur passe au **vert**.

Puis, une seule fois dans votre VST ou DAW, utilisez le **MIDI Learn** : bougez une tirette, le paramètre est assigné.

## Mapping CC par défaut

Le mapping par défaut suit les orgues **Hammond XK-3c / IK B-3X** (tirettes CC 12–20, Leslie CC 1,
percussion CC 36, vibrato CC 40, volume CC 11). Des profils sont intégrés pour **Native Instruments B4 / EVB3**
et **setBfree** (tirettes inversées incluses) ; chaque CC reste modifiable dans Réglages → Mapping MIDI.
Détails et sources : [docs/mapping-cc.md](docs/mapping-cc.md).

## Connexion Wi-Fi / Wi-Fi setup

1. Lancez le pont sur l’ordinateur et activez son port MIDI d’entrée dans votre DAW. Pour la réception, activez également le port de retour. [Installation du pont](bridge/README.md)
2. Sur le téléphone, choisissez **Réglages → Mode de connexion → Wi-Fi**. Accordez l’accès au réseau local si Android le demande.
3. Saisissez l’adresse de l’ordinateur et le port UDP (9000 par défaut), puis touchez **Appliquer**. Le point passe au vert quand le pont répond. **Sync** renvoie toutes les valeurs si un paquet a été perdu. [Protocole UDP](docs/wifi-protocol.md)

_Start the bridge, choose Wi-Fi in Settings, enter the computer’s LAN address and port, then tap Apply. Use a trusted network. The bridge supports filtering by phone IP with `--allow`._

## Réception MIDI et presets

- **Suivre le synthé** permet aux tirettes et aux boutons de suivre les Control Change du canal et du mapping actifs. En USB, le périphérique doit aussi fournir un port de retour.
- **Transition douce** fait glisser les tirettes et le volume en 250 ms, 500 ms ou 1 s. Les boutons changent à mi-parcours. Touchez un contrôle pour reprendre la main.
- Les boutons **Leslie, Vibrato et Percussion** peuvent être placés à gauche ou à droite. Le volume reste à droite.

_MIDI input and smooth preset transitions are opt-in. USB, instant recall and switches on the right are the defaults for new and existing installations._

## Compatibilité testée

| Version | Environnement | Vérification |
| --- | --- | --- |
| 1.0 | Pixel 8 Pro, Android 17, Debian 13, Waterfall B3 | Contrôle MIDI USB. [Fiche MVP](docs/validation-mvp.md) |
| 1.2 | Debian 13, ALSA | Trajet UDP → port MIDI virtuel et retour. [Fiche v1.2](docs/validation-v1.2.md) |

La mise à niveau depuis l’APK 1.1.0 publié a été vérifiée sur un émulateur Android 17. Les essais du pont sous Windows et macOS restent à réaliser. [Icône dans le lanceur Android](design/screenshot-home.png)

## Confidentialité

En mode USB, l’application n’ouvre aucun socket réseau. Le mode Wi-Fi communique en UDP avec l’adresse et le port configurés. Il utilise les permissions Android `INTERNET` et `ACCESS_LOCAL_NETWORK`. Sur Android 17 et versions ultérieures, l’autorisation de réseau local est demandée au choix du Wi-Fi. Le pont est destiné à un réseau de confiance.

Aucun compte, aucune publicité, aucune télémétrie. _No network sockets in USB mode. Wi-Fi sends MIDI and heartbeats to the configured bridge. No accounts, advertising or analytics._

## Développement

```bash
./gradlew testDebugUnitTest          # tests de logique (sans téléphone)
./gradlew connectedDebugAndroidTest  # tests d'interface (téléphone branché)
./gradlew assembleDebug              # APK de debug
python3 -m unittest discover -s bridge -v   # pont et sockets UDP locaux
```

[Contribuer au projet](CONTRIBUTING.md) · [Licence MIT](LICENSE)

Les quatre icônes d’interface proviennent de Google Material Icons, distribuées sous licence Apache 2.0. [Material Icons](https://fonts.google.com/icons) · [Licence des icônes](app/src/main/assets/licenses/material-icons.txt)
