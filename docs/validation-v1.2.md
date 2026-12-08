# Validation de Mobile Controller 1.2.0

Essais du 8 décembre 2026 sur Debian 13. L’émulateur Medium Phone sous Android 17 (API 37) a servi aux essais de l’APK release signé et aux tests Compose en paysage. Les essais MIDI de bureau utilisent le pont Python 3.13 avec Mido 1.3.3, python-rtmidi 1.5.8 et de vrais ports virtuels ALSA.

| Essai | Résultat observé | Reste à vérifier |
| --- | --- | --- |
| Interface | Tests Compose du point de connexion, du verrou, des flèches, des actions de recherche et d’annulation. Nom et état des commutateurs visibles sur des lignes distinctes dans la release. | Relecture visuelle FR/EN sur Pixel. |
| Position des boutons | Position initiale à droite. Position à gauche conservée après trois arrêts du processus. Volume toujours à droite. | — |
| Transition de preset | Sur le trajet émulateur → UDP → ALSA, le volume a pris plusieurs valeurs intermédiaires. Le rappel s’est terminé par les 13 CC attendus. Un simple contact sur le fader a interrompu le rappel. Les tests unitaires couvrent la courbe et le basculement des switches à mi-parcours. | Essai musical avec un VST. |
| Réception USB | Parseur testé avec CC fragmenté, running status, horloge MIDI intercalée, valeurs inversées et CC partagé entre contrôles. | Retour en provenance d’un vrai port USB sur téléphone. |
| Anti-écho | Fenêtre de 300 ms vérifiée par contrôle en test unitaire. Sur la liaison Android/ALSA, un CC de volume reçu sur le canal 5 a été appliqué sans renvoi. Le même CC sur le canal 1 a été ignoré. | Écho retardé d’un VST pendant un geste sur téléphone. |
| Wi-Fi | Émission et réception sur l’APK release via 10.0.2.2 et le pont de Debian. Tests UDP de changement de cible, redémarrage, expiration et reprise après perte des pongs. Refus de permission, acceptation et retour en USB après révocation vérifiés dans Android. | Réseau Wi-Fi physique, perte de couverture et bascules avec un câble USB. Pont Windows et macOS. |
| Permissions | Le manifeste de l’APK signé déclare uniquement `INTERNET` et `ACCESS_LOCAL_NETWORK`. L’APK 1.1.0 publié et la 1.2.0 ont le même certificat SHA-256. | — |
| Migration | Installation de la 1.1.0 publiée, configuration dans son interface, puis installation par-dessus de la release 1.2.0. L’assistant est resté terminé. Canal 5, setBfree, CC personnalisé 71, positions des tirettes et preset 3 retrouvés et vérifiés dans les trames MIDI. | — |
| Non-régression | Suites JVM et Compose, retour de la permission réseau, rappel de preset et synchronisation complète. | Latence USB < 10 ms, débranchement/rebranchement ×10 et endurance sur le couple téléphone/VST. |
| Icône | Icône adaptative visible et entière avec le masque rond du lanceur Android 17. Ressources monochrome et de repli présentes. [Capture du lanceur](../design/screenshot-home.png) | Activer les icônes thématiques sur le Pixel. |
| Poids et démarrage | APK de **1 324 983 octets** pour une limite de 8 388 608. Trois lancements à froid en USB après un arrêt forcé ont pris **1 239, 1 425 et 1 193 ms** sur l’émulateur. | Cible de 1 000 ms dépassée sur l’émulateur. Mesure à réaliser sur Pixel. |

Avec les réglages USB par défaut, une seconde série sur le même émulateur a donné 1 188, 1 034 et 1 074 ms pour l’APK 1.1.0 publié, puis 1 216, 1 132 et 1 065 ms pour la 1.2.0. Ces mesures utilisent `am force-stop` et `am start -W`.

## Résultats automatisés

201 tests unitaires JVM, 54 tests d’interface sur Android 17 et 23 tests Python réussis. Android Lint a terminé avec zéro erreur et douze avertissements. Deux vérifications de la bibliothèque AndroidX Lifecycle ont été ignorées par sa version du plug-in lint.

## Reproduire les contrôles automatisés

```sh
./gradlew testDebugUnitTest lintDebug assembleRelease
./gradlew connectedDebugAndroidTest
python3 -m unittest discover -s bridge -v
```

Les tests du transport et du pont utilisent des sockets UDP sur la boucle locale. Les tests automatiques du pont fonctionnent avec la bibliothèque standard de Python. La vérification des ports ALSA utilise les dépendances de `bridge/requirements.txt`. [Installation et commandes du pont](../bridge/README.md)

## Essais sur téléphone et VST

1. En USB, activer **Suivre le synthé**. Envoyer un CC du profil sur le canal configuré, puis sur un autre canal. Vérifier l’affichage et l’absence de renvoi vers le VST. Répéter avec une tirette inversée et un switch.
2. Faire renvoyer au VST les CC reçus pendant un geste. Vérifier que la tirette suit le doigt. Rappeler un preset avec transition pendant que le VST émet, puis interrompre la transition au toucher.
3. Sur le même réseau Wi-Fi, faire jouer les deux directions MIDI. Arrêter le pont, observer le point après trois secondes, relancer et synchroniser. Répéter la bascule USB/Wi-Fi dix fois.
4. Mesurer la latence et la reconnexion USB avec le matériel habituel. [Validation MVP](validation-mvp.md) · [Validation 1.1](validation-v1.1.md)
5. Sur le téléphone, mesurer plusieurs lancements à froid de la release et relever `TotalTime` pour chacun.

```sh
adb shell am force-stop io.github.kimbohy.mobilecontroller
adb shell am start -W -n io.github.kimbohy.mobilecontroller/.MainActivity
```
