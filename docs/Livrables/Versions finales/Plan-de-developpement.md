# Plan de développement — Projet PIX (Équipe Marvin)

**Répartition modulaire des tâches**

| | |
| --- | --- |
| **Module** | Introduction à l'Intelligence Artificielle et Robotique (Licence MIASHS L3 — UGA / Fablab) |
| **Encadrant** | Damien Pellier |
| **Équipe Marvin** | Ahmed Aniati, Argoud Romain, Ben Allal Seghir Tanis, Niamouke Ekoumi |
| **Version** | 2.1 (bilan complet sur 12 semaines) |

> Version source (Google Docs) : [Plan de développement](https://docs.google.com/document/d/1lHgTC4Fkw36_hdgWM3rjyFZ9-6C1tU6LUiBUI-2Yb68/edit)

---

## 1. Répartition modulaire des tâches

| Membre | Rôle | Modules & tâches principales | Contributions GitHub & livrables | Temps estimé (h) | Temps réel (h) | Écart de charge (h) |
| --- | --- | --- | --- | --- | --- | --- |
| **Argoud Romain** | Architecte Déplacement, Couleur & Préhension | Configuration classe leJOS Pilot, calibration des angles (« degrés de Pix » : 840° puis 420°, puis mesure de l'écartement réel des roues avec TestRotation), recalage RGB face aux lignes de l'en-but, contrôle de la pince (moteur port A). | Commits module Pilot, calibration couleurs/angles, tests terrain, programmes de test (TestCouleur, TestLigneDroite, TestRotation, TestPince), rédaction Rapport | 26 | 31 | +5 |
| **Ahmed Aniati** | Chef de projet & Stratégie Qualifications | Coordination d'équipe, suivi du planning (12 semaines), calibrage des trajectoires déterministes (4 palets en qualification), gestion du dépôt de palets et rédaction du Cahier des Charges / Rapport. | Commits stratégie qualifications, gestion GitHub, rédaction CDC et Rapport final | 26 | 30 | +4 |
| **Ben Allal Seghir Tanis** | Responsable Capteurs, Scan 360° & Documentation | Intégration capteur ultrasons, développement de l'algorithme de balayage circulaire 360° (filtrage Infinity, détection des sauts de distance et calcul d'angle), veille réseau UDP et rédaction des livrables. | Commits module Ultrasons 360°, parsing/filtrage données, Plan de Développement & Tests | 25 | 28 | +3 |
| **Niamouke Ekoumi (Eben)** | Développeur Machine à États (FSM) & Boussole | Architecture logicielle centrale (boucle autonome des matchs), boussole interne (odométrie), sélection du palet le plus proche et gestion des imprévus en match. | Commits architecture FSM, boussole interne, boucle match, intégration finale | 21 | 23 | +2 |

---

## 2. Métriques et indicateurs de suivi

- **Charge totale estimée :** 98 heures
- **Charge totale réelle :** 112 heures
- **Écart de charge global :** +14 heures (temps réel − temps estimé)
- **Taux de dérive global :** +14,29 % (((112 − 98) / 98) × 100)
- **Taux d'avancement des tâches prévues :** 86,4 % (19 actions unitaires réalisées sur 22 ; 3 abandonnées suite au pivot)

---

## 3. Suivi détaillé par module et pivots techniques

| Module | Sous-fonction | Actions / tâches unitaires | Matériel / E-S | Responsable | État | Temps estimé (h) | Temps réel (h) | Notes & pivots techniques (bilan) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Environnement & Socle | Configuration leJOS | Installation JDK 7 + Eclipse 2024 + plugin leJOS, résolution câblage moteurs B/C | Brique EV3, PC | Équipe | ✅ Fait | 6 | 9 | Blocage de compatibilité JDK 7 résolu en S1-S2 ; inversion initiale ports B/C corrigée. |
| Navigation & Déplacement | Déplacement de base | Avancer, reculer et pivoter via la classe leJOS Pilot (plafond vitesse 700 / 34,2 cm/s) | Moteurs B & C, Codeurs | Romain | ✅ Fait | 6 | 7 | Abandon des déplacements bruts au profit de la classe Pilot pour des trajectoires droites. Correction du diamètre des roues réglée ensuite avec le programme TestLigneDroite (1,5 m en ligne droite). |
| Navigation & Déplacement | Calibration angulaire | Mesurer et calibrer le facteur de rotation (« degrés de Pix ») | Moteurs B & C | Romain | ✅ Fait | 4 | 6 | 1 tour réel (360°) = 840° initiaux, recalibré à 420° après ajustement mécanique. Avec la classe Pilot, l'écartement réel des roues a ensuite été mesuré avec le programme TestRotation (4 tours entre deux recalages sur la ligne blanche) : 126,2 mm au lieu des 130 mm mesurés à la règle, erreur restante de 2° sur 4 tours. |
| Navigation & Déplacement | Suivi de ligne (PID) | Suivre les lignes colorées au sol pour rejoindre les palets | Capteur couleur, Moteurs | Romain | ⛔ Abandonné (pivot S5) | 8 | 3 | Abandonné sur conseil de l'encadrant : trop lent face au scan direct par ultrasons. |
| Navigation & Déplacement | Recalage ligne & Boussole | Détecter les lignes de couleur (mode RGB) pour le recalage en-but + boussole interne (odométrie) | Capteur couleur RGB, Odométrie | Romain / Ekoumi | ✅ Fait | 8 | 10 | Capteur couleur reconverti en détecteur d'alignement face à l'en-but + mémoire d'orientation. |
| Communication & Vision | Réception UDP & Parsing | Écouter le flux UDP (192.168.1.255:8888) et décoder `ID;X;Y\n` dans un tableau | WiFi EV3 | Tanis / Ekoumi | ⛔ Abandonné (facultatif) | 8 | 2 | Non retenu en compétition : priorité donnée à l'autonomie embarquée (scan 360°). |
| Perception & Obstacles | Scan Ultrasons à 360° | Initialiser le capteur ultrasons, effectuer une rotation complète et relever les distances | Capteur Ultrasons, Moteurs | Tanis | ✅ Fait | 8 | 11 | Remplace le suivi de ligne et le capteur IR pour localiser les palets sur l'arène. |
| Perception & Obstacles | Détection de palets & Angle | Filtrer les valeurs Infinity (murs), détecter les sauts de distance et calculer l'angle de visée | Algorithme Java | Tanis / Ekoumi | ✅ Fait | 8 | 11 | Identification des bordures de palets par rupture de distance et calcul de l'index angulaire. |
| Perception & Obstacles | Évitement adversaire | Détecter et contourner dynamiquement un robot adverse en face-à-face | Capteur Ultrasons | Romain / Ekoumi | ⚠️ Essayé puis retiré | 6 | 2 | Une première version (pas de côté quand un obstacle était vu juste devant, en allant vers l'en-but) a été codée et essayée avant la compétition, mais elle ne fonctionnait pas bien et causait des problèmes : elle a été retirée, donc Pix n'avait pas d'esquive pendant les matchs. Une nouvelle version (attente de 4 s puis contournement) a été écrite ensuite pour le code final ; elle reste à valider sur le robot. |
| Saisie & Transport | Ouverture / Fermeture pince | Ouvrir la pince (`ouvrirPince`), approcher du palet et verrouiller (`fermerPince`) | Moteur port A | Romain | ✅ Fait | 6 | 8 | Tachymètre du moteur A inutilisable lors du blocage sur le palet : gestion temporisée/forcée. |
| Saisie & Transport | Acheminement & Dépôt | Transporter le palet verrouillé vers l'en-but via la boussole interne et relâcher | Pince, Pilot, Boussole | Ekoumi / Aniati | ✅ Fait | 6 | 7 | Recalage sur la ligne d'en-but avant ouverture de la pince. |
| Stratégie & IA | Boucle autonome Matchs | Intégrer l'agent orienté but/utilité (palet le plus proche + gestion palet volé/perdu) | Architecture FSM Java | Ekoumi | ✅ Fait | 10 | 12 | Boucle : Scan → Extraction → Angle → Capture → Dépôt. Relance scan si palet perdu/volé. |
| Stratégie & IA | Séquence Qualifications | Programmer le circuit déterministe rapide pour sécuriser 4 palets depuis le repère R | Séquence calibrée | Aniati | ⚠️ Fait (déréglé J-0) | 10 | 15 | Fonctionnel à l'entraînement, mais déréglé par un ajustement de dernière minute le jour J. |
| Documentation & Tests | Livrables & Validation | Rédiger Cahier des Charges, Plan de Développement, Plan de Tests et Rapport Final | Google Docs / GitHub | Équipe | ✅ Fait | 4 | 9 | Finalisation complète des 4 livrables académiques. |
