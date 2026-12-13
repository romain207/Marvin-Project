# Code source — Projet PIX (version x)

Les fichiers Java sont dans le dossier [`Code-source/`](./Code-source/). Ils sont dans le *package par défaut* : il suffit de les copier dans le dossier `src` d'un projet leJOS EV3 sous Eclipse (voir le [README](../../../README.md), section « Déploiement sur le robot »).

| Fichier | Rôle |
| --- | --- |
| [`Qualif.java`](./Code-source/Qualif.java) | **Classe principale (`main`)** : séquence de qualification (4 palets), puis boucle autonome scan 360° → prise → dépôt |
| [`Mouvements.java`](./Code-source/Mouvements.java) | Déplacements (`DifferentialPilot`), odométrie et boussole, recalage sur lignes, scan 360°, prise et dépôt des palets |
| [`MouvPince.java`](./Code-source/MouvPince.java) | Moteur des pinces (port A) avec détection de blocage |
| [`Perception.java`](./Code-source/Perception.java) | Capteurs ultrason (S1), tactile (S2) et couleur RGB (S4) |

Le détail des classes, constantes et méthodes est dans la [documentation interne](./Documentation-interne.md).

## Branchements attendus sur la brique EV3

| Port | Élément |
| --- | --- |
| A | Moteur moyen des pinces |
| B | Grand moteur, roue gauche |
| C | Grand moteur, roue droite |
| S1 | Capteur à ultrasons (avant) |
| S2 | Capteur tactile (dans les pinces) |
| S4 | Capteur de couleur (orienté vers le sol) |
