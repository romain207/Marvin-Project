# Tests

Il y a deux sortes de fichiers dans ce dossier.

## Programmes de test du code final (`.java`)

Ce sont de vrais programmes : on les copie dans le dossier `src` du projet Eclipse avec le code de [`Versions finales/Code-source`](../docs/Livrables/Versions%20finales/Code-source/), puis on lance celui qu'on veut avec **Run As → LeJOS EV3 Program** (à la place de `Pixou`).

| Programme | Ce qu'il teste | Ce qu'on règle avec |
| --- | --- | --- |
| [`TestCouleur.java`](TestCouleur.java) | Le capteur couleur : affiche les valeurs R, V, B et la couleur reconnue. Le robot ne bouge pas. | Les valeurs des couleurs dans `Perception.java` |
| [`TestLigneDroite.java`](TestLigneDroite.java) | La ligne droite : le robot roule 1,5 m tout droit, puis on mesure de combien il s'est décalé. | `CORRECTION_ROUES` dans `Mouvements.java` |
| [`TestRotation.java`](TestRotation.java) | Les rotations : le robot se recale sur une ligne blanche, fait 4 tours sur lui-même, puis se recale encore. Il affiche l'erreur et l'écartement des roues à mettre. | `ECARTEMENT_ROUES` dans `Mouvements.java` |
| [`TestPince.java`](TestPince.java) | Referme les pinces si elles sont restées ouvertes (par exemple après un arrêt en plein match). | — |

Les protocoles et les résultats sont dans le [Plan de tests](../docs/Livrables/Versions%20finales/Plan-de-tests.md).

## Premiers essais (`.md`)

Ce sont les petits programmes écrits pendant les premières semaines pour découvrir le robot, gardés tels quels pour l'historique. Ils ne compilent pas avec le code final (chacun avait ses propres classes de l'époque).

| Fichier | Ce qu'il testait |
| --- | --- |
| [`TestTournerPIX.md`](TestTournerPIX.md) | Faire tourner le robot sur lui-même |
| [`TestPince.md`](TestPince.md) | Ouvrir et fermer la pince |
| [`TestCaptUltrasons.md`](TestCaptUltrasons.md) | Lire une distance avec l'ultrason |
| [`TestPerception.md`](TestPerception.md) | Ultrason et première version de la reconnaissance des couleurs |
| [`main.md`](main.md) | Premier scan : un tour complet en enregistrant les distances dans un fichier |
