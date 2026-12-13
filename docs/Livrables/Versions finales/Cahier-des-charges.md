# Cahier des charges — Persycup (Projet PIX)

| | | | |
| --- | --- | --- | --- |
| **Version du document** | 1.4 | **Validé par** | |
| **Date du document** | 28/09/26 | **Validé le** | |
| **Auteurs** | Ahmed Aniati, Argoud Romain, Ben Allal Seghir Tanis, Niamouke Ekoumi | **Soumis le** | |
| **Type de diffusion** | Document électronique (.odt) | **Confidentialité** | Réservé aux étudiants de l'UFR de Mathématiques et Informatique de l'Université Grenoble Alpes |

> Version source (Google Docs) : [Cahier des charges — Projet PIX](https://docs.google.com/document/d/1SzZ-XK0gFjA2LYsABfqN-x2kukCbB99DbH2T9t5TrZc/edit?usp=sharing)

## Sommaire

1. [Introduction](#1-introduction)
   - 1.1 Contexte
   - 1.2 Historique
2. [Description de la demande](#2-description-de-la-demande)
   - 2.1 Objectifs
   - 2.2 Produit du projet
   - 2.3 Fonctions du produit
3. [Contraintes](#3-contraintes)
   - 3.1 Contraintes de délais
   - 3.2 Contraintes matérielles
   - 3.3 Autres contraintes
   - 3.4 Exigences et critères d'acceptation
4. [Déroulement du projet](#4-déroulement-du-projet)
   - 4.1 Planification
   - 4.2 Ressources
   - 4.3 Organisation

---

## 1. Introduction

### 1.1. Contexte

Ce projet s'inscrit dans le cadre du module « Introduction à l'intelligence artificielle et robotique » dispensé au Fablab. L'évaluation repose entièrement sur la réalisation d'un projet pratique en groupe : le développement d'un robot palettiseur autonome en LEGO.

### 1.2. Historique

Le projet s'appuie sur le cadre du challenge PERSYCUP (ligue Mindstorms). Il fait suite aux travaux de développement de robots mobiles autonomes confrontés à la recherche, la saisie et le transport de palets répartis sur une arène dans un temps limité.

## 2. Description de la demande

### 2.1. Objectifs

- **Collecte optimale :** ramasser un maximum de palets sur le plateau de jeu en un minimum de temps.
- **Autonomie complète :** naviguer de manière autonome sur l'arène de jeu sans intervention humaine.
- **Compétition :** affronter et comparer les performances du robot avec les autres équipes lors du tournoi final de la semaine 12.

### 2.2. Produit du projet

Le produit final est le robot autonome PIX, conçu sur la base d'une brique LEGO Mindstorms EV3 et programmé en Java embarqué à l'aide de la bibliothèque leJOS.

### 2.3. Fonctions du produit (de la primitivité aux fonctions de base, décomposition en actions atomiques)

| Module | Sous-fonction | Actions / Tâches unitaires | Matériel / Entrées-Sorties |
| --- | --- | --- | --- |
| **Navigation & Déplacement** | Déplacement de base | Le robot avance à vitesse définie | Moteurs / Codeurs |
| | | Le robot recule à vitesse définie | |
| | | Le robot tourne d'un angle donné | |
| | Suivi de ligne & Recalage | Initialiser et calibrer le capteur de couleur au sol | Capteur de couleur, Correcteur P/PID, Moteurs |
| | | Détecter en continu les variations de couleur/luminosité | |
| | | Calculer l'erreur par rapport à la consigne (bord de ligne) | |
| | | Régler la vitesse différentielle des moteurs (correcteur P/PID) | |
| | | Détecter le franchissement des intersections colorées (recalage position) | |
| **Communication & Vision Zénithale** | Réception des données réseau | Écouter le flux UDP broadcast (192.168.1.255:8888) diffusé par la caméra zénithale | Interface réseau / WiFi |
| | Décodage des positions | Accéder aux données du capteur zénithal | Algorithme de parsing string/tableau |
| | | Extraire les identifiants et positions des palets depuis le format `ID;X;Y\n` | |
| | | Enregistrer chaque donnée reçue dans un tableau | |
| **Perception & Détection d'Obstacles** | Cartographie IR locale | Initialiser le capteur infrarouge | Capteur IR, Moteurs |
| | | Effectuer une rotation du robot sur lui-même | |
| | | Relever chaque distance mesurée et l'enregistrer dans un tableau | |
| | Balayage & Détection fine US | Initialiser le capteur ultrasons avant | Capteur Ultrasons avant, Moteurs |
| | | Effectuer une rotation complète à 360° | |
| | | Relever et enregistrer les distances dans un tableau d'environnement | |
| | | Déclencher une alerte si distance et renvoyer un tableau de confirmation | |
| **Saisie & Transport** | Approche & Verrouillage | Exécuter l'ouverture de la pince | Pince motorisée, Capteur Ultrasons, Moteurs |
| | | Approcher le palet à vitesse réduite | |
| | | Fermer la pince dès confirmation du capteur ultrasons pour verrouiller le palet | |
| | Acheminement & Dépôt | Transporter le palet verrouillé vers les coordonnées de la zone de dépôt | Pince motorisée, Navigation |
| | | Relâcher le palet dans la zone de dépôt | |

## 3. Contraintes

### 3.1. Contraintes de délais

- **Durée globale :** projet à réaliser sur 12 semaines tout au long du semestre.
- **Jalon final :** démonstration lors de la compétition finale, accompagnée du rendu du code source et de la documentation en semaine 12 (13 max).

### 3.2. Contraintes matérielles

- **Terrain de jeu :** arène fermée rectangulaire de 3 m × 2 m délimitée par des bordures en verre et équipée d'un marquage au sol coloré.
- **Unité centrale & propulsion :** brique LEGO Mindstorms EV3 alimentant deux moteurs principaux avec codeurs tachymétriques pour l'odométrie.
- **Capteurs embarqués :** un capteur de couleur orienté vers le sol et un capteur à ultrasons orienté vers l'avant.
- **Actionneur :** un moteur auxiliaire dédié à l'ouverture et la fermeture de la pince.

### 3.3. Autres contraintes

- **Langage & Environnement :** développement en Java avec la bibliothèque leJOS sous Eclipse.
- **Versionnage :** utilisation obligatoire d'un dépôt GitHub pour la gestion du code et le suivi du travail d'équipe.
- **Organisation :** présence obligatoire aux séances hebdomadaires (lundi 13h00 – 17h00 au Fablab) et travail en équipe de 4.

### 3.4. Exigences et critères d'acceptation

| Domaine | Tests à valider | Critère de réussite |
| --- | --- | --- |
| Réseau | Réception UDP | Traitement fluide à 10 Hz sans latence sur la boucle moteur. |
| Suivi de ligne | Régulation PID | Suivi fluide d'un bord de ligne colorée par régulation proportionnelle. |
| Odométrie | Précision de trajet | Déplacement précis vers des coordonnées (X, Y) données à l'aide des encodeurs moteurs. |
| Capture | Verrouillage du palet | 4 saisies réussies sur 5 présentations du palet à 8 cm. |
| Sécurité | Limites du terrain | Détection des limites de la table (3 m × 2 m) pour éviter la chute du robot. |

## 4. Déroulement du projet

### 4.1. Planification

- **Semaines 1 à 3 :** prise en main du robot PIX, installation de l'environnement leJOS et initialisation du cahier des charges.
- **Semaines 4 à 6 :** établissement du plan de développement et validation des fonctions élémentaires (suivi de ligne, ultrasons, pince).
- **Semaines 7 à 9 :** conception du code réseau (réception UDP) et intégration de la navigation par coordonnées.
- **Semaines 10 et 11 :** élaboration des plans de tests, mise au point de la machine à états et rédaction de la documentation interne.
- **Semaine 12 :** compétition finale et remise des livrables (code et rapport).

### 4.2. Ressources

- **Matériel fourni :** kit LEGO Mindstorms prêté sous la responsabilité du groupe, arène de jeu et système de vision infrarouge zénithale.
- **Logiciels & Documents :** environnement leJOS, IDE Eclipse avec plugin Git, protocoles réseau (`ir_camera.pdf`) et exemples de code fournis (`lejos_exemples.zip`).

### 4.3. Organisation

- Répartition modulaire des tâches au sein de l'équipe (module UDP, algorithme de suivi de ligne, gestion de la pince, machine à états globale).
- Intégration continue, révision de code et suivi des modifications via le dépôt GitHub du groupe.
