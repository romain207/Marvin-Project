## 📋 Nos Tâches Principales

### Mouvements de base
- [X] Faire avancer, reculer et tourner le robot de manière précise.
- [X] Programmer le suivi de la ligne au sol.

### Interaction avec les palets
- [X] Détecter la présence d'un palet devant le robot.
- [X] Ouvrir et fermer la pince pour attraper le palet.
- [X] Sécuriser le palet pour le transporter.
- [X] Déposer proprement le palet dans la zone d'arrivée.

### Communication et Repérage
- [X] Recevoir la distance des palets envoyées par la caméra.
- [X] Calculer le chemin pour se rendre jusqu'au palet ciblé.

## 🧠 Stratégie et Gestion des Imprévus

### Stratégie Générale:
- [X] **Priorité de ramassage :** Quelle est notre stratégie principale ?
  > **Décision :** viser les palets les plus proches
- [X] **Fin de mission :** Comment le robot sait-il qu'il a terminé sa mission ou que le temps est écoulé ?
  > **Décision :** fonction pour qu'il tourne le programme pendant 5 minutes

### Gestion des Adversaires et des Obstacles
- [ ] **Face-à-face :** Que doit faire le robot s'il se trouve bloqué juste devant un autre robot ?
  > **Décision :** 
- [ ] **Esquive :** Comment doit-il réagir de manière générale s'il détecte un autre robot sur son chemin (le contourner, attendre, reculer) ?
  > **Décision :** 
- [X] **Palet volé :** Que faire s'il arrive à l'emplacement d'un palet, mais qu'un robot adverse vient de le prendre juste avant lui ?
  > **Décision :** Faire un nouveau scan

### Gestion des Erreurs de Manipulation
- [X] **Capture ratée :** Que faire si la pince se ferme mais que le robot a raté le palet ?
  > **Décision :** reculer et refaire un scan a 180°
- [X] **Perte en route :** Que doit faire le robot s'il fait tomber le palet pendant le trajet vers la zone de dépôt (l'abandonner, essayer de le reprendre) ?
  > **Décision :** refait un scan
- [X] **Perte de trajectoire :** Que se passe-t-il si le robot perd la ligne au sol pendant son déplacement ?
  > **Décision :** refait un scan
