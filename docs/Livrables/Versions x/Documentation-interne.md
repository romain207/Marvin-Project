# Documentation interne — Projet PIX (version x)

> Version de travail. Elle décrit le code de [`Code-source/`](./Code-source/) : `Qualif.java`, `Mouvements.java`, `MouvPince.java` et `Perception.java`.

## Vue d'ensemble

```
Qualif  (point d'entrée : main)
  ├── MouvPince   ← moteur des pinces (port A)
  ├── Perception  ← capteurs ultrason (S1), tactile (S2), couleur RGB (S4)
  └── Mouvements  ← roues (ports B et C), odométrie, scan 360°, prise et dépôt
          ├── utilise MouvPince
          └── utilise Perception   (Perception.centreDuPalet appelle Mouvements.normaliser)
```

| Classe | Rôle | Matériel |
| --- | --- | --- |
| `Qualif` | Programme principal : séquence de qualification puis boucle autonome scan → prise → dépôt | — |
| `Mouvements` | Déplacements, odométrie et boussole, recalages, scan 360°, prise et dépôt des palets | Moteurs B (gauche) et C (droite) |
| `MouvPince` | Ouverture et fermeture des pinces avec détection de blocage | Moteur moyen A |
| `Perception` | Lecture et filtrage des capteurs | Ultrason S1, tactile S2, couleur S4 |

---

## Qualif

**Objectifs.** Point d'entrée principal de la manche de qualification :
1. exécuter une séquence initiale en boucle ouverte pour ramasser et déposer 4 palets prédéfinis (`avancer2`, `tournerAngle2`) ;
2. se recaler au centre du terrain (`(1200, 0)`, face à `Mouvements.SUD`) et activer le filtrage hors terrain ;
3. enchaîner en boucle scan 360°, prise et dépôt, en cyclant sur 5 points de scan : `{1200, 0}`, `{950, 200}`, `{1450, 200}`, `{950, -200}`, `{1450, -200}`.

Dans cette version de travail, `Qualif` remplaçait le couple `Pixou` / `Strategie` (écarté pour éviter les signatures divergentes avec `Mouvements`). Dans la version finale, les deux programmes existent : `Pixou` pour les matchs et `Qualif` pour la qualification.

**Relations avec d'autres modules.** Instancie statiquement `MouvPince`, `Perception` et `Mouvements` via `new Mouvements(mouvP, percept)`. Pilote directement `mouvP` durant la séquence des 4 premiers palets, puis délègue la boucle dynamique à `mouvR` et lit `Mouvements.SUD`.

**Définitions de types.** Classe publique de démarrage (`public class Qualif`) exposant :
- `public static MouvPince mouvP`
- `public static Perception percept`
- `public static Mouvements mouvR`
- un tableau local `float[][] points` (5 paires `(x, y)` en mm) et un indice cyclique `int p`.

**Procédures et variables externes.**
- Dépendances JDK : `java.io.IOException` (capturée via `e.printStackTrace()`).
- Méthode définie : `main(String[] args)`.
- Appels sur les autres modules :
  - `mouvR.getPilot().setLinearAcceleration(300)`, `mouvR.vitesseRapide()`
  - `mouvR.avancer2(int)`, `mouvR.tournerAngle2(float)` (angles normalisés dans [-180, 180] : -10, 152, -170, -140, -174, -170, 160, 178)
  - `mouvR.departSurPositionR(0)`, `mouvR.definirPosition(1200, 0, Mouvements.SUD)`, `mouvR.setFiltrerHorsTerrain(true)`
  - `mouvR.echapAppuye()`, `mouvR.relevesEtViserPalet()`, `mouvR.allerPrendrePalet(float)`, `mouvR.deposerEnButAdverse()`, `mouvR.allerAuPoint(float, float)`
  - `mouvP.ouvrirPince()`, `mouvP.fermerPince()`

---

## Mouvements

**Objectifs.** Centraliser les déplacements et actions motrices de Pixou :
- odométrie et recalages (X, Y, cap sur lignes et détection de noir) ;
- filtrage des cibles hors zone de jeu ;
- gestion des vitesses (`VITESSE_NORMALE`, `PART_VITESSE_MAX` et `vitesseFixe`) ;
- mouvements de base et rotations orientées ou normalisées ;
- scan circulaire 360° avec journalisation dans `Releves1.txt` ;
- balayage local aller-retour qui annule le retard du capteur ;
- saisie de palets avec ouverture asynchrone des pinces et sécurité « ligne blanche adverse » ;
- dépôt dans l'en-but adverse avec démarrage doux anti-patinage et pause de retrait manuel (1000 ms).

**Relations avec d'autres modules.** Reçoit `MouvPince` et `Perception` par constructeur (`Mouvements(MouvPince, Perception)` ; `Mouvements()` délègue à `this(null, null)` pour les tests isolés). Appelée par `Qualif` et par `Perception.centreDuPalet(...)` (via `Mouvements.normaliser(float)`).
- Appels vers `MouvPince` : `ouvrirPinceSansAttendre()`, `enMouvement()`, `ouvrirPince()`, `fermerPince()`.
- Appels vers `Perception` : `identification()`, `surLigne()`, `enbutAteint()`, `allumer()`, `mesurer()`, `mesureFiable()`, `paletTouche()`, `Perception.centreDuPalet(...)` et `Perception.mesureValide(float)`.

**Définitions de types.** Classe publique d'instance (`public class Mouvements extends java.lang.Object`) encapsulant :
- `DifferentialPilot pilot`, `OdometryPoseProvider poseProvider`, `Navigator nav`, `MouvPince pince`, `Perception percept`, `EV3LargeRegulatedMotor roueG, roueD` ;
- des états privés : `positionConnue = false`, `filtrerHorsTerrain = false`, `vitesseFixe = 0`, `echap = false`, `alerteLigneBlanche = false`.

Constantes :

| Groupe | Constantes |
| --- | --- |
| Mécanique | `CORRECTION_ROUES = 0.46`, roues 56 mm ajustées, écartement 130 mm |
| Boussole | `NORD = 0f`, `OUEST = 90f`, `SUD = 180f`, `EST = -90f` |
| Terrain (mm) | `X_LIGNE_ENBUT_ADVERSE = 2400`, `ECART_COLONNES = 500`, `X_MIN_ZONE_JEU = 100`, `X_MAX_ZONE_JEU = 2300`, `Y_MAX_ZONE_JEU = 800`, `DISTANCE_AXE_ULTRASON = 100`, `DISTANCE_AXE_CAPTEUR_COULEUR = 100` |
| Vitesses | `VITESSE_NORMALE = 500`, `PART_VITESSE_MAX = 0.85` |
| Décalage | `DECALAGE_ANGLE = 45`, `DECALAGE_DISTANCE = 300` |
| Recalage | `RECALER_BOUSSOLE_SUR_LIGNES = true`, `BALAYAGE_RECALAGE = 90`, `VITESSE_ROTATION_RECALAGE = 90`, `PLAGE_MIN_RECALAGE = 40`, `Y_MAX_RECALAGE = 750` |
| Scan et prise | `CORRECTION_ANGLE = 10f`, `BALAYAGE_EN_AVANCANT = 20`, `RECENTRAGE_EN_AVANCANT = true`, `SEUIL_HAUSSE = 0.05f`, `FIN_RECENTRAGE = 0.32f`, `MAX_REAJUSTEMENTS = 3` |
| Dépôt | `DISTANCE_MAX_NORD = 3000`, `AVANCE_APRES_LIGNE = 50`, `RECUL_APRES_DEPOT = 150`, `PAUSE_RETRAIT_PALET_MS = 1000`, `CORRECTION_CAP_NORD = -2f`, `ACCELERATION_DEPART = 300`, `DISTANCE_DEPART_DOUX = 150` |

Repère du terrain : x va de 0 (notre ligne blanche) à 2400 (ligne blanche adverse) ; y est positif vers la gauche (0 au centre). Le Nord (0°) est la direction de l'en-but adverse ; un angle positif tourne vers la gauche.

**Procédures et variables externes.**
- Dépendances leJOS et JDK : `EV3LargeRegulatedMotor`, `MotorPort` (B, C), `DifferentialPilot` (`@SuppressWarnings("deprecation")`), `OdometryPoseProvider`, `Navigator`, `Pose`, `Button.ESCAPE`, `Sound` (`beep`, `twoBeeps`, `beepSequenceUp`, `buzz`), `LCD.drawString`, `Delay.msDelay`, `BufferedWriter`, `FileWriter`, `IOException`, `ArrayList`, `List`.
- Méthodes définies :
  - **Construction :** `Mouvements(MouvPince, Perception)`, `Mouvements()`
  - **Position et boussole :** `allerVers(double, double)`, `definirPosition(double, double, double)`, `departSurPositionR(float)`, `getX()`, `getY()`, `getCap()`, `normaliser(float)` (statique), `recalerX(double)`, `recalerY(double)`, `recalagePosition(float, float, float)`, `setFiltrerHorsTerrain(boolean)`, `dansZoneDeJeu(float, float, float, float)` (privée)
  - **Vitesses :** `setVitesseFixe(double)`, `vitesseRapide()`, `vitesseNormale()`, `getPilot()`
  - **Mouvements de base :** `avancer()`, `avancerAsync(int)`, `reculer()`, `arret()`, `avancer2(int)`, `tournerAngle2(float)`, `tournerAngleBrut(int)`, `tournerAngle(int)`, `estEnMouvement()`, `attendreSansEchap()`, `echapAppuye()`
  - **Orientation et trajets :** `orienterVers(float)`, `orienterVersSansRetouche(float)`, `avancerDe(int, boolean)`, `demiTourVers(float, float)`, `allerAuPoint(float, float)`, `seDecaler(boolean)`
  - **Lignes :** `avancerJusqueLigne(int)`, `recalerBoussoleSurLigne(float, boolean)`
  - **Scan et visée :** `relevesEtViserPalet()` (throws `IOException`), `balayer(int, List<Float>, List<Float>)` (privée), `balayageLocal(int, float)`, `chercherPalet()`
  - **Prise :** `alerteLigneBlanche()`, `versEnButAdverse()` (privée), `allerPrendrePalet(float)`, `avancerJusquAuPalet(int)`
  - **Dépôt :** `deposerEnButAdverse()`, `deposerEnButAdverse(boolean)`, `deposerEnButAdverse(boolean, float)`

---

## MouvPince

**Objectifs.** Piloter uniquement le moteur moyen des pinces sur `MotorPort.A` : ouverture bloquante ou asynchrone, fermeture, réinitialisation du zéro depuis la position ouverte et arrêt. Le moteur est coupé dès qu'un blocage mécanique est détecté (palet serré ou butée), sans attendre le délai maximal de 3000 ms.

**Relations avec d'autres modules.** Aucune dépendance vers les autres classes du projet. Utilisée par `Qualif` (`ouvrirPince()`, `fermerPince()`) et par `Mouvements` (`ouvrirPinceSansAttendre()`, `enMouvement()`, `ouvrirPince()`, `fermerPince()`).

**Définitions de types.** Classe publique d'instance (`public class MouvPince extends java.lang.Object`) encapsulant `EV3MediumRegulatedMotor pince` et quatre constantes privées `int` : `TEMPS_MAX_MS = 3000`, `ANGLE_OUVERTURE = 1650`, `BLOCAGE_DEGRES = 3` et `BLOCAGE_MS = 150`. Position 0 = pinces fermées au démarrage (`resetTachoCount()`).

> ⚠️ Les pinces doivent être **fermées** au lancement du programme, car c'est la position 0 du moteur.

**Procédures et variables externes.**
- Dépendances leJOS : `EV3MediumRegulatedMotor`, `MotorPort.A`, `Delay.msDelay`.
- Méthodes définies : `MouvPince()`, `ouvrirPince()`, `fermerPince()`, `ouvrirPinceSansAttendre()`, `enMouvement()`, `allerA(int)` (privée : lit `pince.getTachoCount()` toutes les 20 ms et coupe le moteur si la variation reste ≤ `BLOCAGE_DEGRES` pendant plus de `BLOCAGE_MS`, ou après `TEMPS_MAX_MS`), `stop()` et `fermerDepuisOuvert()`.

---

## Perception

**Objectifs.** Gérer exclusivement la lecture et le filtrage des trois capteurs de Pixou :
- ultrason (`SensorPort.S1`) ;
- tactile interne aux pinces (`SensorPort.S2`) ;
- couleur RGB au sol (`SensorPort.S4`).

Elle permet d'activer ou désactiver l'ultrason, de détecter la saisie d'un palet, de lever une alerte de proximité (< 0,4 m), d'identifier les couleurs de surface (seuillage pour le blanc, puis plus proche voisin RGB par distance euclidienne au carré), de repérer les lignes colorées (`surLigne()`) et d'estimer le cap central d'un palet lors d'un balayage local.

**Relations avec d'autres modules.** Instanciée dans `Qualif` et injectée dans `Mouvements`. Appelle `Mouvements.normaliser(float)` dans `centreDuPalet(...)`. Les références RGB ont été mesurées avec le programme de test `TestCouleur` (dans le dossier [`tests/`](../../../tests/)).

**Définitions de types.** Classe publique d'instance (`public class Perception`) encapsulant :
- des attributs privés : `EV3UltrasonicSensor detection`, `SampleProvider detec`, `float[] tab`, `EV3ColorSensor couleur`, `SampleProvider modeLumiereRGB`, `float[] valLum`, `EV3TouchSensor tactile`, `SampleProvider modeTactile`, `float[] valTactile` ;
- les seuils statiques (visibilité package) du blanc : `BLANC_R_MIN = 0.090f`, `BLANC_V_MIN = 0.080f`, `BLANC_B_MIN = 0.040f` ;
- les références couleur `String[] NOMS_COULEURS` et `float[][] REF_COULEURS` pour « Gris », « Rouge », « Noir », « Bleu », « Jaune » (« Vert » en attente de relevé RGB).

**Procédures et variables externes.**
- Dépendances leJOS et JDK : `SensorPort` (S1, S2, S4), `EV3UltrasonicSensor`, `EV3TouchSensor`, `EV3ColorSensor`, `SampleProvider`, `Delay.msDelay`, `ArrayList`, `Collections`, `List`.
- Méthodes définies :
  - `Perception()`, `allumer()`, `eteindre()`
  - `paletTouche()`, `zoneLibre()`, `enbutAteint()`
  - `mesurer()`, `alerte1()` (`mesurer() < 0.4f`), `lireRGB()`, `identification()`, `surLigne()`
  - `mesureValide(float)` (statique : valeur finie, non NaN et > 0,03 m)
  - `mesureFiable()` (médiane sur 5 relevés espacés de 30 ms ; renvoie -1 si moins de 3 relevés valides)
  - `surPalet(List<Float>, int, float)` (privée, statique)
  - `centreDuPalet(List<Float>, List<Float>, float)` (statique : fenêtre `distanceAttendue + 0.15f`, élargissement à `dMin + 0.06f` ; renvoie `Float.NaN` si le palet est absent)
