# Pont Wi-Fi Mobile Controller / Mobile Controller Wi-Fi bridge

Petit programme à lancer **sur l'ordinateur** pour utiliser Mobile Controller en Wi-Fi (au lieu du câble USB).
_A small program to run **on the computer** to use Mobile Controller over Wi-Fi instead of the USB cable._

## Installation

Python 3.9 ou plus récent.

```bash
cd bridge
python3 -m venv .venv
. .venv/bin/activate            # Windows : .venv\Scripts\activate
pip install -r requirements.txt
```

Sur Debian 13, les paquets `python3-mido` et `python3-rtmidi` peuvent aussi être installés avec APT et utilisés avec le Python système. Pour compiler `python-rtmidi` via pip sous Debian/Ubuntu, installez `build-essential pkg-config python3-dev libasound2-dev libjack-jackd2-dev`.

## Lancer

```bash
python mc_bridge.py --allow 192.168.1.50  # remplacer par l’adresse du téléphone
```

- **Linux / macOS** : le pont crée deux ports MIDI virtuels, `Mobile Controller` (vers ton VST) et `Mobile Controller In` (depuis ton VST). Dans ton VST/DAW, active `Mobile Controller` comme entrée MIDI (et `Mobile Controller In` comme sortie si tu veux la réception).
- **Windows** : installe [loopMIDI](https://www.tobias-erichsen.de/software/loopmidi.html), crée deux ports nommés `Mobile Controller` et `Mobile Controller In`, puis lance `python mc_bridge.py --no-virtual`. Dans ton DAW : entrée `Mobile Controller`, sortie `Mobile Controller In`.
- `python mc_bridge.py --list` affiche les ports MIDI ; `--listen 0.0.0.0:9100` change le port UDP.

Dans l'application : Réglages → Mode de connexion → **Wi-Fi**, saisis l’adresse IP locale de l’ordinateur (visible dans ses réglages réseau) et le port (9000), puis **Appliquer**.

## Pare-feu

Le port UDP (9000 par défaut) doit être ouvert en entrée : Windows te le propose au premier lancement ; sous Linux avec `ufw` : `sudo ufw allow 9000/udp`.

_Start the bridge on the computer and select its output as the MIDI input in your DAW. Route the DAW’s MIDI output to Mobile Controller In for feedback. Set the phone’s Wi-Fi target to the computer’s LAN address and port. USB needs no bridge._

## Tester sans téléphone

Pour le test en boucle locale, lancez le pont avec `--allow 127.0.0.1`. L’option `--listen 5` de la sonde laisse cinq secondes pour envoyer un CC en retour depuis un autre terminal.

```bash
python udp_probe.py 127.0.0.1 --cc 12 --value 100 --listen 5      # se fait passer pour le téléphone
python send_cc.py --cc 12 --value 64                              # se fait passer pour le VST
python -m unittest discover -v                                    # tests automatiques
```

## Sécurité

Le protocole **n'a pas d'authentification** : toute machine du réseau qui atteint le port peut envoyer du MIDI à ton VST. Utilise `--allow <IP-du-téléphone>`, et uniquement sur un réseau de confiance (pas un Wi-Fi public).
