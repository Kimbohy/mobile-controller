# Protocole Wi-Fi (UDP) / Wi-Fi protocol (UDP)

Version 1. Port par défaut : UDP 9000. Une seule « liaison » à la fois.

## Principe

- Le téléphone envoie ses messages MIDI en **octets bruts** dans des datagrammes UDP vers le pont.
  Un datagramme contient un ou plusieurs messages MIDI complets, sans enveloppe.
- Le pont renvoie à l'**adresse source du dernier datagramme reçu** ce que le VST envoie, de la même façon.

## Battement de cœur

| Sens             | Octets (hexa)       | Rôle                          |
| ---------------- | ------------------- | ----------------------------- |
| téléphone → pont | `F0 7D 4D 43 01 F7` | **ping**, toutes les secondes |
| pont → téléphone | `F0 7D 4D 43 02 F7` | **pong**, en réponse          |

- `7D` = identifiant SysEx « non commercial », `4D 43` = « MC ».
- Tout datagramme qui commence par `F0 7D 4D 43` est une **trame de contrôle** : le pont ne la transmet jamais au VST, le téléphone ne la transmet jamais à l'app. Les trames de contrôle inconnues sont ignorées (extensions futures).
- Le téléphone considère la liaison **établie** à la réception d'un pong, et **perdue** après 3 secondes sans pong.

## Limites connues

- UDP peut perdre ou réordonner des paquets : le bouton **Sync** renvoie tout l'état.
- Pas d'authentification ni de chiffrement : réseau de confiance uniquement ; le pont peut filtrer l'adresse du téléphone (`--allow`).
## Appairage par QR code

Depuis Tirety 1.3, le pont Windows génère `tirety://bridge/v1/<IPv4>/<port>` pour l’interface sélectionnée, par exemple `tirety://bridge/v1/192.168.1.42/9000`. Le scan configure une destination unicast IPv4 et active le Wi-Fi après autorisation Android. Le téléphone conserve aussi la saisie manuelle. Le QR code ne contient aucun secret.

Le pont Windows répond au ping quand ses ports MIDI sont ouverts, réserve la session à cette source jusqu’à trois secondes sans ping et relaie les Control Change dans les deux sens. Le pont Python utilise le dernier émetteur accepté.

## Wire format

Send complete MIDI 1.0 messages in UDP datagrams to the configured computer and port (default 9000). The bridge sends feedback to the source IP address and port of the last accepted non-empty datagram. The phone sends a ping every second, accepts pongs only from its configured endpoint, and times out after three seconds. The reserved SysEx frames in the table above stay on the network side of the bridge.
