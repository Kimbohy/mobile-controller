#!/usr/bin/env python3
"""Se fait passer pour le VST : envoie un Control Change dans le port d'entrée du pont."""
import argparse
import sys

from mc_bridge import find_port


def main() -> int:
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--to", default="Mobile Controller In", help="nom (ou partie du nom) du port d'entrée du pont")
    p.add_argument("--channel", type=int, default=1, help="canal MIDI 1..16")
    p.add_argument("--cc", type=int, required=True)
    p.add_argument("--value", type=int, required=True)
    args = p.parse_args()

    if not 1 <= args.channel <= 16 or not (0 <= args.cc <= 127 and 0 <= args.value <= 127):
        p.error("canal 1..16, CC et valeur 0..127")

    import mido
    mido.set_backend("mido.backends.rtmidi")

    names = mido.get_output_names()
    name = find_port(names, args.to)
    if name is None:
        print(f"Port '{args.to}' introuvable. Ports disponibles : {names}", file=sys.stderr)
        return 1
    with mido.open_output(name) as port:
        port.send(mido.Message("control_change", channel=args.channel - 1, control=args.cc, value=args.value))
    print(f"envoyé vers '{name}' : canal {args.channel}, CC {args.cc} = {args.value}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
