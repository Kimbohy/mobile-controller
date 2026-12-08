#!/usr/bin/env python3
"""Mobile Controller — pont Wi-Fi (UDP) <-> MIDI.

Le téléphone envoie des octets MIDI bruts en UDP ; le pont les transmet à un port MIDI virtuel
(ou loopMIDI sous Windows). Ce que le VST envoie en retour est renvoyé au téléphone (réception MIDI).
Protocole : voir docs/wifi-protocol.md.
"""
from __future__ import annotations

import argparse
import platform
import socket
import sys
import threading
from contextlib import ExitStack
from typing import Callable, Optional, Sequence, Tuple

# Battement de cœur : SysEx de la plage non commerciale (0x7D) + "MC". Jamais transmis au VST.
PING = bytes([0xF0, 0x7D, 0x4D, 0x43, 0x01, 0xF7])
PONG = bytes([0xF0, 0x7D, 0x4D, 0x43, 0x02, 0xF7])
CONTROL_PREFIX = bytes([0xF0, 0x7D, 0x4D, 0x43])

DEFAULT_PORT = 9000
Address = Tuple[str, int]


def is_control(data: bytes) -> bool:
    """Vrai pour les trames de contrôle du protocole (ping, pong, et celles à venir)."""
    return data.startswith(CONTROL_PREFIX)


class BridgeCore:
    """Logique du pont, sans réseau ni MIDI : testable."""

    def __init__(self, send_midi: Callable[[bytes], None], allowed_ip: Optional[str] = None) -> None:
        self.send_midi = send_midi
        self.allowed_ip = allowed_ip
        self._phone: Optional[Address] = None
        self._lock = threading.Lock()

    @property
    def phone(self) -> Optional[Address]:
        with self._lock:
            return self._phone

    def on_datagram(self, data: bytes, addr: Address) -> Optional[bytes]:
        """Traite un datagramme du téléphone. Retourne la réponse à lui renvoyer, ou None."""
        if self.allowed_ip is not None and addr[0] != self.allowed_ip:
            return None
        if not data:
            return None
        with self._lock:
            self._phone = addr
        if data == PING:
            return PONG
        if is_control(data):
            return None  # trame de contrôle inconnue ou vide : jamais transmise au VST
        self.send_midi(data)
        return None

    def from_daw(self, data: bytes) -> Optional[Tuple[bytes, Address]]:
        """Que faire d'un message venant du VST : (octets, adresse du téléphone), ou None si inconnu."""
        phone = self.phone
        if phone is None or not data or is_control(data):
            return None
        return data, phone


def find_port(names: Sequence[str], wanted: str) -> Optional[str]:
    """Nom exact d'abord, puis sous-chaîne sans tenir compte de la casse (loopMIDI ajoute un numéro)."""
    if wanted in names:
        return wanted
    lowered = wanted.lower()
    for name in sorted(names, key=len):
        if lowered in name.lower():
            return name
    return None


def parse_listen(text: str) -> Address:
    """'0.0.0.0:9000' ou ':9000' -> ('0.0.0.0', 9000)."""
    host, separator, port = text.rpartition(":")
    if not separator or not port.isascii() or not port.isdecimal() or not 1 <= int(port) <= 65535:
        raise argparse.ArgumentTypeError("utilisez adresse:port avec un port de 1 à 65535")
    return host or "0.0.0.0", int(port)


def serve(sock: socket.socket, core: BridgeCore, stop: threading.Event) -> None:
    """Boucle UDP : répond aux pings, transmet le MIDI. Tourne jusqu'à `stop`."""
    sock.settimeout(0.2)
    while not stop.is_set():
        try:
            data, addr = sock.recvfrom(65535)
        except socket.timeout:
            continue
        except ConnectionResetError:
            continue  # ICMP asynchrone sous Windows
        reply = core.on_datagram(data, addr)
        if reply is not None:
            sock.sendto(reply, addr)


def forward_to_phone(sock: socket.socket, core: BridgeCore, data: bytes) -> bool:
    """Renvoie au téléphone un message venant du VST. Faux si le téléphone ne s'est pas encore manifesté."""
    item = core.from_daw(data)
    if item is None:
        return False
    payload, addr = item
    try:
        sock.sendto(payload, addr)
    except OSError:
        return False
    return True


def build_parser() -> argparse.ArgumentParser:
    p = argparse.ArgumentParser(description="Mobile Controller : pont Wi-Fi (UDP) vers MIDI")
    p.add_argument("--listen", type=parse_listen, default=f"0.0.0.0:{DEFAULT_PORT}", help="adresse:port d'écoute (défaut %(default)s)")
    p.add_argument("--out", default="Mobile Controller", help="port MIDI vers le VST (nom du port virtuel, ou de loopMIDI)")
    p.add_argument("--in", dest="midi_in", default="Mobile Controller In", help="port MIDI venant du VST")
    p.add_argument("--virtual", action=argparse.BooleanOptionalAction, default=None,
                   help="créer des ports virtuels (défaut : oui sauf sous Windows)")
    p.add_argument("--allow", default=None, help="n'accepter que cette adresse IP (celle du téléphone)")
    p.add_argument("--list", action="store_true", help="liste les ports MIDI puis quitte")
    p.add_argument("--quiet", action="store_true", help="moins de messages")
    return p


def main(argv: Optional[Sequence[str]] = None) -> int:
    args = build_parser().parse_args(argv)
    try:
        import mido
        mido.set_backend("mido.backends.rtmidi", load=True)
        if args.list:
            print("Sorties MIDI :", *mido.get_output_names(), sep="\n  ")
            print("Entrées MIDI :", *mido.get_input_names(), sep="\n  ")
            return 0
        return run_bridge(mido, args)
    except ImportError:
        print("Il manque mido / python-rtmidi : pip install -r requirements.txt", file=sys.stderr)
    except (OSError, RuntimeError) as error:
        print(f"Pont MIDI indisponible : {error}", file=sys.stderr)
    except KeyboardInterrupt:
        return 0
    return 2


def run_bridge(mido, args: argparse.Namespace) -> int:
    virtual = args.virtual if args.virtual is not None else platform.system() != "Windows"
    host, port = args.listen
    out_name, in_name = args.out, args.midi_in
    if not virtual:
        out_name = find_port(mido.get_output_names(), out_name)
        in_name = find_port(mido.get_input_names(), in_name)
        if out_name is None or in_name is None:
            print("Port MIDI introuvable. Utilisez --list pour vérifier --out et --in.", file=sys.stderr)
            return 2

    with ExitStack() as resources:
        sock = resources.enter_context(socket.socket(socket.AF_INET, socket.SOCK_DGRAM))
        sock.bind((host, port))
        midi_out = resources.enter_context(mido.open_output(out_name, virtual=virtual))

        def send_midi(data: bytes) -> None:
            for msg in mido.parse_all(data):
                # Un datagramme peut contenir plusieurs messages, dont un SysEx réservé.
                if msg.type != "sysex" or not is_control(msg.bin()):
                    midi_out.send(msg)
            if not args.quiet:
                print("tél → MIDI :", data.hex(" "))

        core = BridgeCore(send_midi, allowed_ip=args.allow)

        def on_daw_message(msg) -> None:
            data = bytes(msg.bin())
            if forward_to_phone(sock, core, data) and not args.quiet:
                print("MIDI → tél :", data.hex(" "))

        resources.enter_context(mido.open_input(in_name, virtual=virtual, callback=on_daw_message))
        print(f"Pont prêt : UDP {host}:{port} | vers le VST : '{out_name}' | depuis le VST : '{in_name}'")
        try:
            addresses = socket.gethostbyname_ex(socket.gethostname())[2] if host == "0.0.0.0" else [host]
        except OSError:
            addresses = []
        candidates = sorted(a for a in set(addresses) if not a.startswith("127."))
        if candidates:
            print("Adresses de cet ordinateur :", ", ".join(candidates))
        elif host == "0.0.0.0":
            print("Adresse à saisir sur le téléphone : consultez les réglages réseau de cet ordinateur.")
        if args.allow:
            print(f"Seul {args.allow} est accepté.")
        print("Ctrl+C pour arrêter.", flush=True)
        serve(sock, core, threading.Event())
    return 0


if __name__ == "__main__":
    sys.exit(main())
