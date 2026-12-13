# Essai d'évitement du robot adverse (début décembre)

Début décembre (le 03/12), avant la compétition, on a essayé d'ajouter une esquive du robot adverse dans le programme des matchs. L'idée venait de `eviterRobot()` de l'ancien projet PIX (`Principal`).

**Ce qu'elle faisait :** en roulant vers l'en-but adverse pour déposer un palet, si l'ultrason voyait quelque chose entre 35 et 45 cm devant (2 mesures de suite), et que ce n'était pas le mur du fond d'après la boussole, le robot faisait un pas de côté de 30 cm vers le milieu du terrain. Il se remettait ensuite face au Nord et repartait vers l'en-but.

**Pourquoi on l'a retirée :** aux essais, elle ne fonctionnait pas bien et causait des problèmes. On l'a enlevée le jour même, avant la compétition : le robot n'avait donc pas d'esquive pendant les matchs. Une esquive fiable reste un axe d'amélioration (voir le [plan de tests](../Livrables/Versions%20finales/Plan-de-tests.md), TEST-PER-03).

Le code ci-dessous est celui de l'essai. Il était dans `Mouvements.java`.

## Les réglages et la fonction

```java
// ---------- Éviter le robot adverse ----------

// on évite ce que l'ultrason voit à moins de ça (m) devant. En dessous de 0,35 m, l'ultrason
// n'est pas fiable et il pourrait voir le palet qu'on tient.
static final float DISTANCE_EVITEMENT = 0.45f;
// pas de côté (mm) pour passer à côté de l'obstacle
static final int PAS_DE_COTE = 300;

/**
 * En roulant vers l'en-but adverse : si l'ultrason voit quelque chose juste devant et que ce
 * n'est pas le mur du fond (la boussole sait à quelle distance il est), c'est le robot adverse
 * (ou un palet). On fait un pas de côté vers le milieu du terrain et on se remet face au Nord.
 * @return true si on a fait un pas de côté (il faut alors repartir vers l'en-but)
 */
public boolean eviterObstacleDevant() {
	if (!positionConnue) {
		return false; // sans la position, on ne peut pas savoir si c'est le mur
	}
	// le mur du fond est 30 cm après la ligne blanche : distance mur - ultrason, en mètres
	float distanceMur = (X_LIGNE_ENBUT_ADVERSE + 300 - getX() - DISTANCE_AXE_ULTRASON) / 1000f;
	for (int mesure = 0; mesure < 2; mesure++) { // 2 mesures, pour ignorer un écho parasite
		float d = percept.mesurer();
		boolean obstacle = Perception.mesureValide(d) && d >= 0.35f && d <= DISTANCE_EVITEMENT
				&& d < distanceMur - 0.15f; // au moins 15 cm avant le mur
		if (!obstacle) {
			return false;
		}
		Delay.msDelay(30);
	}
	arret();
	afficher(LIGNE_ACTION, "Obstacle evite !");
	// pas de côté vers le milieu du terrain (y < 0 : on est à droite, le milieu est à l'Ouest)
	orienterVersSansRetouche(getY() < 0 ? OUEST : EST);
	avancerDe(PAS_DE_COTE);
	orienterVersSansRetouche(NORD);
	return true;
}
```

## L'appel dans `deposerEnButAdverse`

Dans la boucle qui roule vers la ligne blanche adverse :

```java
// robot adverse (ou palet) juste devant : pas de côté, puis on repart vers l'en-but
if (eviterObstacleDevant()) {
	pilot.setLinearAcceleration(accelerationNormale);
	departDoux = false;
	avancerAsync(DISTANCE_MAX_NORD);
	blancsDeSuite = 0;
	continue;
}
```
