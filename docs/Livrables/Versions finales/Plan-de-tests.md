# Plan de tests et de validation — Projet PIX

| | |
| --- | --- |
| **Module** | Introduction à l'Intelligence Artificielle et Robotique (Licence MIASHS L3 — UGA / Fablab) |
| **Encadrant** | Damien Pellier |
| **Équipe Marvin** | Ahmed Aniati, Argoud Romain, Ben Allal Seghir Tanis, Niamouke Ekoumi |
| **Version** | 1.1 — Décembre 2026 |

> Version source (Google Docs) : [Plan de tests](https://docs.google.com/document/d/17jq6S2vsy6d5LYhgnEXWP-WCw7YoCgV46grgHnG3RZc/edit)

---

## 1. Objectif et périmètre du plan de tests

Ce document définit le protocole de validation fonctionnelle et matérielle du robot autonome PIX (LEGO Mindstorms EV3 sous leJOS Java) dans le cadre du tournoi PERSYCUP. Il permet de vérifier la conformité du système par rapport aux exigences du Cahier des Charges, de calibrer les paramètres physiques sur l'arène (3 m × 2 m) et d'analyser les performances observées en conditions réelles de qualification et de match.

## 2. Environnement et conditions de test

- **Matériel testé :** brique LEGO Mindstorms EV3, châssis tribot, deux moteurs de propulsion (ports B et C, roues Ø 56 mm), un moteur de pince (port A), capteur à ultrasons frontal, capteur de couleur (mode RGB) orienté au sol.
- **Environnement logiciel :** Java JDK 7, bibliothèque leJOS EV3, IDE Eclipse (2024), classe de navigation Pilot.
- **Terrain d'essai :** arène réglementaire de 3 m × 2 m quadrillée par des lignes colorées (cases de 50 cm × 60 cm), zones d'en-but de 30 cm de profondeur, bordures fermées et 9 palets cylindriques répartis aux intersections.

## 3. Cahier de recette — Tests unitaires et d'intégration

| ID test | Module / Fonction | Scénario et protocole de test | Critère d'acceptation | Résultat observé | Statut |
| --- | --- | --- | --- | --- | --- |
| TEST-ENV-01 | Socle logiciel & Câblage | Compilation d'un programme leJOS sous Eclipse/JDK 7, transfert vers la brique EV3 et exécution d'une avance droite de 50 cm. | Connexion stable et déplacement rectiligne sans rotation parasite. | Blocage initial JDK résolu ; inversion des ports B/C corrigée avant validation. | ✅ Validé |
| TEST-NAV-01 | Vitesse et Propulsion (Pilot) | Mesure de la vitesse linéaire maximale sur une ligne droite de 2 m avec consigne moteur au plafond (700). | Déplacement fluide et rectiligne à vitesse maximale constante. | Vitesse plafonnée à 34,2 cm/s (roues 56 mm) avec trajectoire stable via Pilot. | ✅ Validé |
| TEST-NAV-02 | Calibration angulaire (« Degrés de Pix ») | Commande d'une rotation sur place pour effectuer un tour complet exact (360° réels) et vérification de l'alignement au repère initial. | Erreur angulaire inférieure à ±3° après un tour complet. | Calibré à 840° initiaux, puis stabilisé à 420° « degrés de Pix » pour 360° réels. | ✅ Validé |
| TEST-NAV-03 | Suivi de ligne PID (initial) | Suivi d'une ligne colorée au sol sur 1,5 m via régulation proportionnelle pour rejoindre un palet. | Suivi continu sans décrochage en moins de 5 secondes. | Trop lent et peu direct par rapport au balayage ultrasons ; abandonné (pivot S5). | ⛔ Abandonné (pivot) |
| TEST-NAV-04 | Recalage couleur & Boussole interne | Approche de la zone d'en-but et détection de la ligne de couleur en mode RGB couplée à la boussole interne (odométrie). | Détection fiable de la ligne d'en-but et orientation correcte pour le dépôt. | Recalage fonctionnel, mais allonge le temps de dépôt en match face aux robots rapides. | ⚠️ Validé (avec réserve) |
| TEST-NAV-05 | Ligne droite (programme `TestLigneDroite`) | Robot posé dans l'axe d'une ligne droite du terrain, le milieu entre les deux roues sur la ligne. Il roule 1,5 m tout droit à 80 % de la vitesse max, puis on mesure de combien de cm le milieu du robot est à côté de la ligne. On corrige `CORRECTION_ROUES` (environ 0,14 par cm d'écart) et on recommence. | Écart latéral le plus faible possible (objectif : moins de 1 cm sur 1,5 m). | Réglage par essais successifs : 9 à 9,5 cm vers la droite avec la valeur 0, 5 cm avec 0,6, puis 2 à 3 cm vers la gauche avec 1,3. Valeur retenue : 0,46. | ✅ Réglé |
| TEST-NAV-06 | Écartement des roues (programme `TestRotation`) | Robot posé face à une ligne blanche, capteur couleur sur la ligne, sans palet. Le robot recale sa boussole sur la ligne (balayage), fait 4 tours complets sur place, puis se recale à nouveau : l'écart du 2e recalage donne l'erreur des rotations et l'écartement réel à mettre dans `ECARTEMENT_ROUES`. | Erreur inférieure à ±3° sur 4 tours. | 1er essai (écartement de 130 mm dans le code) : le robot tournait 2,8 % de trop (environ 10° par tour), écartement mesuré 126,4 mm. 2e essai : erreur de −2° sur 4 tours, valeur affinée à 126,2 mm. | ✅ Validé |
| TEST-NET-01 | Réception UDP caméra zénithale | Écoute sur le port UDP 8888 (192.168.1.255) et décodage des trames `ID;X;Y\n` à 10 Hz sans ralentir les moteurs. | Décodage temps réel sans latence moteur. | Non retenu pour la compétition : l'équipe a privilégié une autonomie embarquée 100 % capteurs. | ⛔ Non retenu (pivot) |
| TEST-PER-01 | Scan Ultrasons à 360° & Filtrage | Rotation complète sur place (360°, d'abord réglée à 420 « degrés de Pix », puis en vrais degrés avec la classe Pilot) avec enregistrement des distances ultrasons et filtrage des valeurs Infinity (murs). | Acquisition complète d'un tableau de distances sur 360° sans blocage. | Tableau relevé avec succès ; les murs (Infinity) sont correctement filtrés. | ✅ Validé |
| TEST-PER-02 | Détection de palet & Calcul d'angle | Présentation de 1 à 3 palets à différentes distances (30 cm à 120 cm) et vérification du calcul d'angle via détection des sauts de distance. | Alignement face au palet le plus proche (écart < 5 cm à l'arrivée). | Détection fiable des bordures de palets par rupture de distance ; bug intermittent relevé le jour J. | ⚠️ Validé (partiel) |
| TEST-PER-03 | Évitement d'obstacle dynamique | Placement d'un robot adverse sur la trajectoire frontale de Pix pendant un trajet vers un palet. | Détection de l'adversaire et manœuvre de contournement sans collision prolongée. | Une première version (pas de côté quand un obstacle était vu juste devant, en allant vers l'en-but) a été codée et essayée avant la compétition, mais elle ne fonctionnait pas bien et causait des problèmes : elle a été retirée, donc Pix n'avait pas d'esquive pendant les matchs. Une nouvelle version (attente de 4 s puis contournement) est dans le code final, pas encore validée sur le robot. | ⚠️ Essayé, non retenu |
| TEST-PER-04 | Reconnaissance des couleurs (programme `TestCouleur`) | Robot immobile posé successivement sur le sol, sur la ligne blanche et sur chaque ligne de couleur. On relève les valeurs R, V, B affichées et la couleur reconnue. | Chaque couleur du terrain reconnue, et le blanc bien séparé du jaune. | Valeurs relevées (en millièmes) : blanc R165 V135 B60, jaune R119 V89 B13, rouge R71 V16 B5, gris R43 V42 B21, bleu R14 V21 B18, noir R8 V9 B4. Seuils du blanc placés à mi-chemin (R > 90, V > 80, B > 40) ; les autres couleurs sont reconnues par la référence la plus proche. Le vert n'a pas été mesuré. | ⚠️ Validé (sauf le vert) |
| TEST-CAP-01 | Ouverture et fermeture de pince | Exécution de `ouvrirPince()`, approche d'un palet à vitesse réduite et exécution de `fermerPince()` (moteur port A). | Verrouillage mécanique ferme du palet (4 réussites sur 5 minimum). | Tachymètre inutilisable lors du blocage sur le palet ; verrouillage réussi par commande temporisée (≥ 80 %). | ✅ Validé |

## 4. Tests système et scénarios de compétition

| ID scénario | Contexte & mode | Protocole d'exécution | Résultat attendu | Résultat réel (entraînement vs jour J) |
| --- | --- | --- | --- | --- |
| QUAL-01 | Qualifications (mono-agent statique, 2 min 30) | Départ depuis le repère R face à la ligne rouge. Exécution de la séquence déterministe calibrée pour ramasser les 4 premiers palets à l'aveugle, puis bascule sur le scan 360° au centre. | 4 palets sécurisés en moins de 1 min 30, puis collecte des palets restants. | **Entraînement :** 4/4 palets validés. **Jour J :** déréglé par un ajustement de dernière minute ; bascule sur le code match (3 palets marqués). |
| MATCH-01 | Matchs (multi-agent dynamique) | Exécution de la boucle autonome : Scan 360° → Extraction → Calcul angle → Capture → Dépôt en-but. Simulation d'un vol de palet par retrait manuel pendant l'approche. | Détection de l'absence du palet, arrêt de l'approche et relance immédiate d'un scan 360°. | **Validé :** Pix détecte la disparition du palet et recalcule une nouvelle cible en direct. |
| MATCH-02 | Tournoi final (3 matchs officiels) | Confrontation directe contre un robot adverse sur l'arène (bonus de 3 pts au premier palet déposé). | Victoire ou score compétitif grâce à l'enchaînement des captures. | **Matchs 1 & 2 :** défaites (vitesse limitée à 34,2 cm/s, perte de temps au recalage couleur et absence d'esquive). **Match 3 :** victoire en match de classement (5e place sur 7). |

## 5. Synthèse des anomalies et axes d'amélioration

- **Sensibilité des paramètres déterministes (QUAL-01) :** le calibrage fixe des angles s'est révélé fragile face aux modifications de dernière minute.
  *Action corrective :* verrouiller les constantes calibrées via un fichier de configuration et privilégier le guidage par capteurs.
- **Latence lors du dépôt (TEST-NAV-04) :** le recalage systématique sur la ligne colorée de l'en-but ralentit le cycle et pénalise l'obtention du bonus de rapidité (3 points).
  *Action corrective :* simplifier la validation de zone d'en-but via la boussole interne.
- **Absence d'esquive multi-agent (TEST-PER-03) :** en face-à-face avec un adversaire, Pix reste bloqué.
  *Action corrective :* une première routine d'évitement a été essayée puis retirée, car elle posait des problèmes. La nouvelle routine du code final (obstacle à moins de 30 cm qui n'est pas un mur, attente de 4 s puis contournement) reste à valider sur le robot.
