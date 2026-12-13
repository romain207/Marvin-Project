# 🤖 Projet PIX — Robot autonome LEGO EV3

> **Module :** Introduction à l'Intelligence Artificielle et Robotique (6 ECTS)  
> **Établissement :** UFR de Mathématiques et Informatique — Université Grenoble Alpes  
> **Cadre :** Challenge PERSYCUP — Fablab  
> **Encadrant :** Damien Pellier  
> **Équipe Marvin :** Ahmed Aniati, Argoud Romain, Ben Allal Seghir Tanis, Niamouke Ekoumi

---

## 📌 Présentation du projet

**PIX** est un robot mobile autonome construit avec le kit **LEGO Mindstorms EV3** et programmé en **Java (leJOS)**.

<p align="center"><img src="docs/images/Pixou.jpg" alt="Le robot PIX sur le terrain, pinces ouvertes" width="420"></p>

Il évolue sur un terrain de 3 m × 2 m. Son but est de repérer les palets, de les saisir avec sa pince motorisée et de les déposer dans l'en-but adverse le plus vite possible.

## 🚀 Fonctionnalités principales

* **🎯 Scan ultrasons à 360° :** le robot tourne sur lui-même, relève les distances (journalisées dans `Releves1.txt`), filtre les murs et les mesures invalides, puis vise le palet le plus proche situé dans la zone de jeu.
* **🧭 Odométrie et boussole interne :** suivi de la position (X, Y) et du cap à partir des encodeurs des roues (`DifferentialPilot` + `OdometryPoseProvider`), avec recalage sur les lignes du terrain.
* **🎨 Capteur de couleur (RGB) :** reconnaissance des lignes colorées et de la ligne blanche d'en-but, utilisée pour le recalage et pour ne pas entrer dans l'en-but pendant une recherche.
* **🦾 Saisie du palet :** ouverture de la pince pendant l'approche, recentrage par balayage local si le palet sort de l'axe, fermeture au contact (capteur tactile) avec détection de blocage du moteur.
* **🏁 Programme des matchs (`Pixou`) :** chemin codé en dur pour les 3 palets de notre colonne, puis boucle autonome scan → prise → dépôt. Le robot attend le bouton Entrée pour partir, et Échap l'arrête à tout moment.
* **🏁 Programme de la qualification (`Qualif`) :** séquence rapide et pré-calibrée pour les 4 premiers palets, puis boucle autonome scan → prise → dépôt sur plusieurs points de scan.

> 🚧 **Esquive du robot adverse :** on l'a essayée début décembre (un pas de côté quand un obstacle était vu juste devant), mais elle posait des problèmes et on l'a retirée avant la compétition. Le code de cet essai est dans [`docs/cahier-de-bord/Essai-evitement.md`](docs/cahier-de-bord/Essai-evitement.md).

---

## 📁 Organisation du dépôt

```
Marvin-Project/
├── README.md
├── docs/
│   ├── images/                    Photo du robot
│   ├── cahier-de-bord/            Journal hebdomadaire, stratégies et essai d'évitement
│   └── Livrables/
│       ├── Versions finales/      Livrables définitifs
│       │   ├── Code-source/       ⬅ Code Java final du robot (Pixou, Qualif, Strategie, Mouvements, MouvPince, Perception)
│       │   ├── Cahier-des-charges.md / .pdf
│       │   ├── Documentation-interne.md / .pdf
│       │   ├── Plan-de-developpement.md / .pdf
│       │   ├── Plan-de-tests.md / .pdf
│       │   ├── Rapport_Projet_Pix.pdf
│       │   └── Rapport de projet.md
│       └── Versions x/            Versions de travail
│           ├── Code-source/       Version de travail du code (Qualif, Mouvements, MouvPince, Perception)
│           ├── Code-source.md
│           └── Documentation-interne.md
└── tests/                         Programmes de test (.java) et premiers essais (.md)
```

> 💡 **Le code final du robot est dans [`docs/Livrables/Versions finales/Code-source/`](docs/Livrables/Versions%20finales/Code-source/)**. Le dossier [`Versions x/Code-source/`](docs/Livrables/Versions%20x/Code-source/) garde la version de travail d'avant.

| Livrable | Lien |
| --- | --- |
| Cahier des charges | [Versions finales/Cahier-des-charges.md](docs/Livrables/Versions%20finales/Cahier-des-charges.md) · [PDF](docs/Livrables/Versions%20finales/Cahier-des-charges.pdf) |
| Plan de développement | [Versions finales/Plan-de-developpement.md](docs/Livrables/Versions%20finales/Plan-de-developpement.md) · [PDF](docs/Livrables/Versions%20finales/Plan-de-developpement.pdf) |
| Plan de tests | [Versions finales/Plan-de-tests.md](docs/Livrables/Versions%20finales/Plan-de-tests.md) · [PDF](docs/Livrables/Versions%20finales/Plan-de-tests.pdf) |
| Rapport de projet | [Versions finales/Rapport_Projet_Pix.pdf](docs/Livrables/Versions%20finales/Rapport_Projet_Pix.pdf) |
| Code source *(version finale)* | [Versions finales/Code-source/](docs/Livrables/Versions%20finales/Code-source/) |
| Documentation interne *(version finale)* | [Versions finales/Documentation-interne.md](docs/Livrables/Versions%20finales/Documentation-interne.md) · [PDF](docs/Livrables/Versions%20finales/Documentation-interne.pdf) |
| Code source *(version x)* | [Versions x/Code-source/](docs/Livrables/Versions%20x/Code-source/) |
| Documentation interne *(version x)* | [Versions x/Documentation-interne.md](docs/Livrables/Versions%20x/Documentation-interne.md) |

---

## 🛠️ Déploiement sur le robot (Eclipse + leJOS)

### 1. Prérequis

| Élément | Version / remarque |
| --- | --- |
| Brique LEGO Mindstorms EV3 | avec une carte **micro-SD de 2 à 32 Go** (SDHC, formatée en FAT32 ; les cartes SDXC ne sont pas supportées) |
| **JDK 7 (1.7)** | version exigée par leJOS EV3 0.9.1. **Sous Windows, prendre le JDK 7 32 bits** (l'installeur leJOS ne détecte pas un JDK 64 bits). |
| **leJOS EV3 0.9.1-beta** | [sourceforge.net/projects/ev3.lejos.p/files/0.9.1-beta](https://sourceforge.net/projects/ev3.lejos.p/files/0.9.1-beta/) |
| **Eclipse IDE for Java Developers** | nous avons utilisé Eclipse 2024. Les versions récentes d'Eclipse ont besoin d'un Java plus récent pour *se lancer* (elles embarquent leur propre JRE) ; le JDK 7 sert uniquement à *compiler* le projet du robot. |
| Câble USB mini-USB ↔ USB | ou un dongle Wi-Fi / Bluetooth pour une connexion sans fil |

### 2. Installer leJOS et préparer la carte SD (une seule fois)

1. Installer le **JDK 7**, puis lancer l'installeur **leJOS EV3 0.9.1-beta**. Quand il le demande, indiquer le dossier du JDK 7.
2. À la fin de l'installation, lancer l'utilitaire **EV3SDCard** (proposé par l'installeur, ou `bin/ev3sdcard` dans le dossier leJOS). Insérer la micro-SD vide, choisir l'image leJOS et l'archive du **JRE Java 7 embarqué pour EV3** (« Java SE Embedded 7 » pour Linux ARM, à télécharger sur le site d'Oracle comme l'indique l'utilitaire), puis écrire la carte.
3. Insérer la carte dans la brique et allumer : le premier démarrage installe leJOS (environ 8 minutes). Les démarrages suivants affichent directement le menu leJOS.

> Si la carte SD du Fablab contient déjà leJOS, passer directement à l'étape 3.

### 3. Installer et configurer le plugin leJOS dans Eclipse

1. Dans Eclipse : **Help → Install New Software… → Add…**
   - Name : `leJOS EV3`
   - Location : `http://lejos.sourceforge.net/tools/eclipse/plugin/ev3`

   Cocher **leJOS EV3 support**, installer, puis redémarrer Eclipse.
   *(Autre possibilité : chercher « leJOS EV3 » dans **Help → Eclipse Marketplace**.)*
2. **Window → Preferences → leJOS EV3** : renseigner **EV3_HOME** avec le dossier d'installation de leJOS, puis **Apply**.
3. **Window → Preferences → Java → Installed JREs → Add… → Standard VM** : ajouter le dossier du **JDK 7**.
4. Dans la même page de préférences leJOS EV3, régler la connexion :
   - **USB** (le plus simple) : laisser la détection automatique, ou cocher *Connect to named brick* avec l'adresse `10.0.1.1` ;
   - **Wi-Fi** : saisir l'adresse IP affichée sur l'écran de la brique.

### 4. Importer le code de PIX

1. **File → New → Project… → LeJOS EV3 → LeJOS EV3 Project**, nommer le projet (par exemple `Pix`) et terminer.
2. Copier les 6 fichiers de [`docs/Livrables/Versions finales/Code-source/`](docs/Livrables/Versions%20finales/Code-source/) dans le dossier **`src`** du projet (package par défaut, pas de `package` à ajouter) :
   - `Pixou.java` (programme des matchs), `Qualif.java` (programme de la qualification) ;
   - `Strategie.java`, `Mouvements.java`, `MouvPince.java`, `Perception.java`.
3. *(Facultatif)* Copier aussi les programmes de test de [`tests/`](tests/) (`TestCouleur.java`, `TestLigneDroite.java`, `TestPince.java`, `TestRotation.java`) : ils utilisent les classes du code source.
4. Clic droit sur le projet → **Properties** :
   - **Java Build Path → Libraries** : la JRE du projet doit être le **JDK 7** ajouté à l'étape 3 ;
   - **Java Compiler** : *Compiler compliance level* = **1.7**.
5. Vérifier qu'il n'y a pas d'erreur de compilation (onglet *Problems*).

### 5. Câbler le robot

| Port | Élément |
| --- | --- |
| **A** | Moteur moyen des **pinces** |
| **B** | Grand moteur **roue gauche** |
| **C** | Grand moteur **roue droite** |
| **S1** | Capteur à **ultrasons** (avant) |
| **S2** | Capteur **tactile** (dans les pinces) |
| **S4** | Capteur de **couleur** (orienté vers le sol) |

### 6. Envoyer et lancer le programme

**Quel programme lancer, et dans quel ordre ?** Chaque programme se lance de la même façon : clic droit sur le fichier → **Run As → LeJOS EV3 Program**. Les tests (dossier [`tests/`](tests/)) sont à copier dans le même projet.

| Ordre | Programme | Quand le lancer |
| --- | --- | --- |
| 1 | `TestPince` | Si les pinces sont restées ouvertes (par exemple après un arrêt en plein match) : il les referme et remet la position 0. |
| 2 | `TestCouleur` | Sur un nouveau terrain ou sous un autre éclairage, pour vérifier que les couleurs sont bien reconnues. |
| 3 | `TestLigneDroite`, puis `TestRotation` | Si le robot dévie en ligne droite ou tourne mal, pour régler `CORRECTION_ROUES` puis `ECARTEMENT_ROUES` dans `Mouvements.java`. |
| 4 | **`Qualif`** | Pour la manche de qualification. |
| 5 | **`Pixou`** | Pour les matchs, après avoir réglé `POSITION_DEPART`. |

En temps normal (robot déjà réglé, pinces fermées), il suffit de lancer directement **`Qualif`** ou **`Pixou`**. Le détail est ci-dessous.


1. Allumer la brique (menu leJOS affiché) et la brancher au PC (USB ou Wi-Fi).
2. **Avant chaque match**, dans `Pixou.java`, mettre `POSITION_DEPART` sur la base **R** choisie : `Strategie.DEPART_GAUCHE`, `DEPART_MILIEU` ou `DEPART_DROITE` (vue depuis notre en-but, en regardant l'en-but adverse).
3. **Placer le robot** sur cette base **R**, face à l'en-but adverse, avec **les pinces fermées** (position 0 du moteur de pince).
4. Dans Eclipse : clic droit sur **`Pixou.java` → Run As → LeJOS EV3 Program**.
   Le plugin compile le projet, crée `Pixou.jar`, l'envoie sur la brique et le lance. La console *leJOS EV3* d'Eclipse affiche la progression.
5. La brique affiche **PRET** et la position de départ : **le robot part dès qu'on appuie sur Entrée**.
6. Pour la **qualification**, lancer **`Qualif.java`** à la place, robot posé sur la base R face à la ligne rouge. ⚠️ Lui **démarre immédiatement** (séquence des 4 palets, puis boucle autonome).

Pour relancer plus tard sans PC : sur la brique, menu **Programs → Pixou.jar** (ou **Qualif.jar**) **→ Execute**.

### 7. Arrêter le robot

* **Bouton Échap (ESCAPE)** de la brique :
  - avec `Pixou`, arrête le robot **à tout moment** (une surveillance tourne en parallèle du programme) ;
  - avec `Qualif`, arrête le robot pendant la boucle autonome (scan, prise, dépôt).
* **Échap + Bas** maintenus ensemble : arrêt forcé du programme leJOS à tout moment, y compris pendant la séquence de qualification.

### 8. Dépannage

| Problème | Solution |
| --- | --- |
| L'installeur leJOS ne trouve pas de JDK | Installer un **JDK 7 32 bits** (Windows) et l'indiquer manuellement. |
| `EV3_HOME is not set` dans Eclipse | Renseigner le dossier leJOS dans **Preferences → leJOS EV3**. |
| Brique introuvable au lancement | Vérifier le câble USB et que le menu leJOS est affiché ; sinon saisir l'IP (`10.0.1.1` en USB) dans les préférences leJOS EV3. |
| Erreur de version de classe (*Unsupported major.minor version*) | Le projet n'est pas compilé en Java 7 : remettre la conformité à **1.7** et la JRE du projet sur le **JDK 7**. |
| Le robot tourne d'un seul côté ou part en arc de cercle | Vérifier que la roue gauche est bien sur **B** et la roue droite sur **C**. |
| Le robot ne roule pas droit | Lancer `TestLigneDroite` et régler `CORRECTION_ROUES` dans `Mouvements.java`. |
| Les rotations ne sont pas justes (le robot n'est pas vraiment face au Nord) | Lancer `TestRotation` et recopier la valeur affichée dans `ECARTEMENT_ROUES` (`Mouvements.java`). |
| Une ligne de couleur est mal reconnue | Lancer `TestCouleur` et corriger les valeurs de la couleur dans `Perception.java`. |
| La pince force ou ne se ferme pas complètement | Relancer le programme avec les **pinces fermées** au départ (si elles sont restées ouvertes, lancer `TestPince`). |

---

## 🧪 Tests

Le dossier [`tests/`](tests/) contient :

* les **programmes de test** du code final, en `.java` : `TestCouleur` (capteur couleur), `TestLigneDroite` (ligne droite), `TestRotation` (rotations) et `TestPince` (pinces) ;
* les **premiers essais** des premières semaines, en `.md` (rotation, pince, ultrasons, couleur).

Le détail est dans [`tests/README.md`](tests/README.md). Le protocole complet et les résultats sont dans le [Plan de tests](docs/Livrables/Versions%20finales/Plan-de-tests.md).
