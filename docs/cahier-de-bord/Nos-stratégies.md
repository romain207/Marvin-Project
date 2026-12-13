## 📋 Nos Tâches Principales

### Mouvements de base
- [X] Faire avancer, reculer et tourner le robot de manière précise.
- [ ] Programmer le suivi de la ligne au sol. *(abandonné : remplacé par le scan à 360°, voir le plan de développement)*

### Interaction avec les palets
- [X] Détecter la présence d'un palet devant le robot.
- [X] Ouvrir et fermer la pince pour attraper le palet.
- [X] Sécuriser le palet pour le transporter.
- [X] Déposer proprement le palet dans la zone d'arrivée.

### Communication et Repérage
- [ ] Recevoir la distance des palets envoyées par la caméra. *(abandonné : on n'utilise que les capteurs du robot)*
- [X] Calculer le chemin pour se rendre jusqu'au palet ciblé.

## 🧠 Stratégie et Gestion des Imprévus

### Stratégie Générale:
- [X] **Priorité de ramassage :** Quelle est notre stratégie principale ?
  > **Décision :** viser les palets les plus proches
- [X] **Fin de mission :** Comment le robot sait-il qu'il a terminé sa mission ou que le temps est écoulé ?
  > **Décision :** le robot continue tant qu'il trouve des palets ; il s'arrête quand plus aucun point de scan n'en trouve, ou quand on appuie sur Échap

### Gestion des Adversaires et des Obstacles
- [X] **Face-à-face :** Que doit faire le robot s'il se trouve bloqué juste devant un autre robot ?
  > **Décision :** s'arrêter et lui laisser 4 s pour partir ; s'il est toujours là, le contourner (voir Esquive)
- [X] **Esquive :** Comment doit-il réagir de manière générale s'il détecte un autre robot sur son chemin (le contourner, attendre, reculer) ?
  > **Décision :** si l'ultrason voit un obstacle à moins de 30 cm qui n'est pas un mur, attendre 4 s, puis le contourner (60° et 15 cm, 35 cm tout droit, -60° et 10 cm) et finir le trajet
- [X] **Palet volé :** Que faire s'il arrive à l'emplacement d'un palet, mais qu'un robot adverse vient de le prendre juste avant lui ?
  > **Décision :** Faire un nouveau scan

### Gestion des Erreurs de Manipulation
- [X] **Capture ratée :** Que faire si la pince se ferme mais que le robot a raté le palet ?
  > **Décision :** refaire un scan complet sur place ; après 2 ratés de suite, aller scanner depuis un autre point
- [X] **Perte en route :** Que doit faire le robot s'il fait tomber le palet pendant le trajet vers la zone de dépôt (l'abandonner, essayer de le reprendre) ?
  > **Décision :** refait un scan
- [X] **Perte de trajectoire :** Que se passe-t-il si le robot perd la ligne au sol pendant son déplacement ?
  > **Décision :** refait un scan
