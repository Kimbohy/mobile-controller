#!/usr/bin/env python3
"""Se fait passer pour le téléphone : ping, un Control Change, puis écoute ce que le pont renvoie."""
import argparse
import socket
import sys
import time

from tirety_bridge import PING, PONG


def main() -> int:
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("host", help="adresse du pont, ex. 127.0.0.1")
    p.add_argument("--port", type=int, default=9000)
    p.add_argument("--channel", type=int, default=1, help="canal MIDI 1..16")
    p.add_argument("--cc", type=int, default=None, help="numéro de CC à envoyer (rien si absent)")
    p.add_argument("--value", type=int, default=64)
    p.add_argument("--listen", type=float, default=0.0, help="secondes d'écoute des messages renvoyés par le pont")
    args = p.parse_args()

    if not 1 <= args.channel <= 16 or not 1 <= args.port <= 65535:
        p.error("canal 1..16, port 1..65535")
    if not 0 <= args.value <= 127 or (args.cc is not None and not 0 <= args.cc <= 127):
        p.error("CC et valeur 0..127")

    with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as sock:
        sock.connect((args.host, args.port))
        sock.settimeout(0.5)
        sock.send(PING)
        try:
            if sock.recv(65535) != PONG:
                print("réponse inattendue au ping")
                return 1
        except (socket.timeout, ConnectionRefusedError):
            print("Aucun pong. Vérifiez l’adresse, le port et le pare-feu.")
            return 1

        if args.cc is not None:
            message = bytes([0xB0 | (args.channel - 1), args.cc, args.value])
            sock.send(message)
            print("envoyé :", message.hex(" "))

        end = time.monotonic() + args.listen
        while time.monotonic() < end:
            try:
                data = sock.recv(65535)
            except socket.timeout:
                sock.send(PING)
                continue
            if data != PONG:
                print("reçu du VST :", data.hex(" "))
    return 0


if __name__ == "__main__":
    sys.exit(main())
