# Pont Wi-Fi Tirety / Tirety Wi-Fi bridge

Petit programme à lancer **sur l'ordinateur** pour utiliser Tirety en Wi-Fi (au lieu du câble USB).
_A small program to run **on the computer** to use Tirety over Wi-Fi instead of the USB cable._

## Windows x64

Ouvrez **Tirety-MIDI-Bridge-Windows-x64.exe** et gardez la fenêtre ouverte pendant la session. Le QR code contient l’adresse du PC et le port UDP réellement ouvert. Si le PC est relié à plusieurs réseaux, choisissez celui du téléphone dans la liste. Au premier lancement de l’application Android ou dans ses réglages, touchez **Scanner le QR code du pont**. Une nouvelle adresse du PC nécessite un nouveau scan.

- **Windows 11 avec Windows MIDI Services actif**. Le programme demande au service une paire de ports virtuels. Dans le DAW, sélectionnez **Tirety** en entrée et en sortie. Le pont utilise l’autre extrémité, **Tirety Bridge**. [Bouclage MIDI sous Windows](https://microsoft.github.io/MIDI/kb/virtual-loopback/)
- **Windows sans ce service, dont Windows 10**. Le programme s’ouvre et affiche le QR code. Pour acheminer le MIDI jusqu’au DAW, créez deux ports **Tirety Out** et **Tirety In** avec un câble MIDI virtuel tel que loopMIDI. Choisissez **Tirety Out** comme entrée dans le DAW et **Tirety In** comme sortie. Le pont les détecte automatiquement. [loopMIDI](https://www.tobias-erichsen.de/software/loopmidi.html)
- Si le point reste en attente, vérifiez le statut MIDI indiqué dans la fenêtre, le réseau choisi et l’autorisation du pare-feu Windows sur le réseau privé. Un réseau invité peut isoler le téléphone du PC.

L’EXE utilise les bibliothèques système de Windows et inclut le générateur de QR code Nayuki 1.8.0 sous licence MIT. La création des ports natifs suit les interfaces publiées par Microsoft. [Générateur QR](https://github.com/nayuki/QR-Code-generator/tree/v1.8.0/c) · [Interfaces MIDI Services](https://github.com/microsoft/MIDI/blob/main/src/in-box/idl/WindowsMidiServices.idl)

### Compiler l’EXE sous Linux

Avec GCC pour MinGW-w64 x86-64, Binutils et Bash installés, exécutez `bridge/windows/build.sh` à la racine du projet. Le fichier produit est `build/distributions/Tirety-MIDI-Bridge-Windows-x64.exe`.

## Pont Python pour Linux et macOS

Python 3.9 ou plus récent.

```bash
cd bridge
python3 -m venv .venv
. .venv/bin/activate            # Windows : .venv\Scripts\activate
pip install -r requirements.txt
```

Sur Debian 13, les paquets `python3-mido` et `python3-rtmidi` peuvent aussi être installés avec APT et utilisés avec le Python système. Pour compiler `python-rtmidi` via pip sous Debian/Ubuntu, installez `build-essential pkg-config python3-dev libasound2-dev libjack-jackd2-dev`.

### Lancer le pont Python

```bash
python tirety_bridge.py --allow 192.168.1.50  # remplacer par l’adresse du téléphone
```

- **Linux / macOS** : le pont crée deux ports MIDI virtuels, `Tirety` (vers ton VST) et `Tirety In` (depuis ton VST). Dans ton VST/DAW, active `Tirety` comme entrée MIDI (et `Tirety In` comme sortie si tu veux la réception).
- **Windows** : installe [loopMIDI](https://www.tobias-erichsen.de/software/loopmidi.html), crée deux ports nommés `Tirety` et `Tirety In`, puis lance `python tirety_bridge.py --no-virtual`. Dans ton DAW : entrée `Tirety`, sortie `Tirety In`.
- `python tirety_bridge.py --list` affiche les ports MIDI ; `--listen 0.0.0.0:9100` change le port UDP.

Dans l'application : Réglages → Mode de connexion → **Wi-Fi**, saisis l’adresse IP locale de l’ordinateur (visible dans ses réglages réseau) et le port (9000), puis **Appliquer**.

## Pare-feu

Le port UDP (9000 par défaut) doit être ouvert en entrée : Windows te le propose au premier lancement ; sous Linux avec `ufw` : `sudo ufw allow 9000/udp`.

_Start the bridge on the computer and select its output as the MIDI input in your DAW. Route the DAW’s MIDI output to Tirety In for feedback. Set the phone’s Wi-Fi target to the computer’s LAN address and port. USB needs no bridge._

## Tester le pont Python sans téléphone

Pour le test en boucle locale, lancez le pont avec `--allow 127.0.0.1`. L’option `--listen 5` de la sonde laisse cinq secondes pour envoyer un CC en retour depuis un autre terminal.

```bash
python udp_probe.py 127.0.0.1 --cc 12 --value 100 --listen 5      # se fait passer pour le téléphone
python send_cc.py --cc 12 --value 64                              # se fait passer pour le VST
python -m unittest discover -v                                    # tests automatiques
```

## Sécurité

Le protocole utilise le réseau local sans authentification. Utilisez un réseau de confiance. L’EXE réserve la session au téléphone qui a envoyé le premier ping jusqu’à trois secondes de silence. Avec le pont Python, `--allow <IP-du-téléphone>` limite la réception à cette adresse.
