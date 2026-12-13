# Documentation interne — Projet PIX (version finale)

Cette documentation décrit les classes du [code source final](Code-source/). Pour chaque classe on donne, comme demandé dans les consignes : ses **objectifs**, ses **relations avec les autres modules**, ses **définitions de types** et ses **procédures et variables externes**.

Toutes les classes sont dans le *package par défaut*. Il y a deux programmes principaux : `Pixou` pour les matchs et `Qualif` pour la manche de qualification. Ils utilisent le même socle commun (`Mouvements`, `MouvPince`, `Perception`).

**Repères utilisés dans tout le code :**
- la boussole (odométrie) a son Nord (0°) face à l'en-but adverse, et les angles positifs sont vers la gauche ;
- x va vers l'en-but adverse (0 sur notre ligne blanche, 2400 mm sur la ligne blanche adverse) ;
- y va vers la gauche (0 sur la ligne noire du milieu, colonnes de palets à -500, 0 et 500 mm).

---

## 1. Programme principal — Recherche et ramassage des palets

### Pixou (`Code-source/Pixou.java`)

- **Objectifs :** point d'entrée du programme des matchs. Il crée les capteurs, les pinces, la base roulante et la stratégie, puis démarre un thread démon d'arrêt d'urgence sur Échap. Il fait une première mesure de chaque capteur et attend l'appui sur Entrée (écran « PRET » avec la position de départ). Il exécute ensuite le chemin du début si `FAIRE_CHEMIN_DEBUT` est vrai (3 palets de la colonne de départ). Enfin, il règle la vitesse des lignes droites à 80 % pour la boucle scan 360°, prise et dépôt, et affiche le bilan sur l'écran.
- **Relations avec d'autres modules :** instancie `Perception`, `MouvPince`, `Mouvements` (`new Mouvements(mouvP, percept)`) et `Strategie` (`new Strategie(mouvR, percept)`). Lit `Strategie.DEPART_DROITE` et appelle `Strategie.nomDepart(int)`, `strategie.jouerCheminDebut(int, double, boolean)` et `strategie.ramasserLesAutresPalets()`. `TestLigneDroite` lit `Pixou.PART_VITESSE_CHEMIN`.
- **Définitions de types :** classe publique de démarrage (`public class Pixou`) avec cinq constantes statiques de package : `FAIRE_CHEMIN_DEBUT = true`, `POSITION_DEPART = Strategie.DEPART_DROITE`, `FILTRER_HORS_TERRAIN = true`, `PART_VITESSE_CHEMIN = 0.8` et `PART_VITESSE_SCANS = 0.8`. Elle contient aussi un `Thread` anonyme marqué `setDaemon(true)`.
- **Procédures et variables externes :**
  - *Dépendances leJOS et JDK :* `Button.ENTER`, `Button.ESCAPE`, `Sound` (`beepSequenceUp`, `beepSequence`), `LCD` (`clear`, `drawString`), `Delay.msDelay`, `java.io.IOException`, `Thread`, `System.exit(0)`.
  - *Méthodes définies :* `main(String[])` (`throws IOException`), `attendreBoutonDepart(Perception)` et `lancerArretUrgence(final Mouvements, final MouvPince)`.
  - *Appels internes au projet :* `percept.paletTouche()`, `percept.mesurer()`, `percept.identification()` ; `mouvR.setVitesse(double)`, `mouvR.echapAppuye()`, `mouvR.arret()` ; `mouvP.stop()` ; `Strategie.nomDepart(int)`, `strategie.jouerCheminDebut(int, double, boolean)`, `strategie.ramasserLesAutresPalets()`.

### Strategie (`Code-source/Strategie.java`)

- **Objectifs :** définir le déroulé du match (quoi faire et dans quel ordre) en laissant les déplacements, prises, dépôts et scans à `Mouvements`.
  - *Chemin du début, codé en dur :* le robot prend le palet juste devant, passe à côté des deux autres palets de sa colonne et le dépose. Il revient ensuite sur la ligne de sa colonne, s'en sert pour recaler sa boussole, et redescend la colonne pour les palets 2 et 3 (demi-tour compensé, puis dépôt).
  - *Ensuite :* boucle scan 360°, prise et dépôt. Quand aucun palet n'est vu, ou après 2 prises ratées de suite, le robot va scanner depuis les points `{ 1500, 0 }` puis `{ 900, 0 }` (mm). Après une alerte « ligne blanche », il passe directement au point suivant.
- **Relations avec d'autres modules :** stocke `Mouvements mouvR` et `Perception percept` reçus par le constructeur. Lit `Mouvements.ECART_COLONNES`, `Mouvements.SUD`, `Mouvements.OUEST`, `Mouvements.EST` et `Mouvements.LIGNE_SCORE`, et appelle `Mouvements.afficher(int, String)`. Utilisée par `Pixou`. `Mouvements` lit `Strategie.CORRECTION_DEMI_TOUR_PALET` pour compenser le glissement dans les virages avec un palet.
- **Définitions de types :** classe publique d'instance (`public class Strategie`) avec les champs privés `Mouvements mouvR` et `Perception percept`, et les constantes statiques de package :
  - positions de départ : `DEPART_GAUCHE = 0`, `DEPART_MILIEU = 1`, `DEPART_DROITE = 2` ;
  - chemin du début : `CORRECTION_CAP_NORD_CHEMIN = 0f`, `DISTANCE_MAX_LIGNE_COLONNE = 400`, `DISTANCE_PALET_DEPART = 0.50f`, `DISTANCE_PALET_DEPART_MAX = 0.80f`, `MARGE_PALET_DEPART = 150`, `DISTANCE_MAX_PALET_COLONNE = 1300`, `RECUL_AVANT_LIGNE_COLONNE = 100`, `AVANCE_APRES_LIGNE_COLONNE = 80`, `CORRECTION_DEMI_TOUR_PALET = 15f` ;
  - scans : `float[][] POINTS_SCAN = { { 1500, 0 }, { 900, 0 } }`, `MAX_RATES_DE_SUITE = 2`.
- **Procédures et variables externes :**
  - *Dépendances JDK :* `java.io.IOException`.
  - *Méthodes définies :* `Strategie(Mouvements, Perception)`, `yDeLaColonne(int)`, `contournerParLaDroite(int)`, `nomDepart(int)`, `jouerCheminDebut(int, double, boolean)`, `cheminDebut(boolean, float)` et `ramasserLesAutresPalets()` (`throws IOException`).
  - *Appels internes au projet :*
    - `percept.mesureFiable()` ;
    - pour le chemin du début : `mouvR.departSurPositionR(float)`, `mouvR.setFiltrerHorsTerrain(boolean)`, `mouvR.setVitesse(double)`, `mouvR.avancerJusquAuPalet(int)`, `mouvR.seDecaler(boolean)`, `mouvR.deposerEnButAdverse(float, boolean)`, `mouvR.avancerDe(int)`, `mouvR.orienterVers(float)`, `mouvR.avancerJusqueLigne(int)`, `mouvR.recalerBoussoleSurLigne(float, boolean)`, `mouvR.recalerY(double)`, `mouvR.demiTourVersLeNord(float)` ;
    - pour les scans : `mouvR.positionConnue()`, `mouvR.relevesEtViserPalet()`, `mouvR.allerAuPoint(float, float)`, `mouvR.allerPrendrePalet(float)`, `mouvR.deposerEnButAdverse()`, `mouvR.alerteLigneBlanche()` ;
    - partout : `mouvR.echapAppuye()`.

---

## 2. Programme secondaire — Manche de qualification

### Qualif (`Code-source/Qualif.java`)

- **Objectifs :** point d'entrée dédié à la manche de qualification, où le robot est seul sur le terrain.
  - Il exécute en boucle ouverte une séquence d'angles et de distances réglés aux essais pour ramasser et déposer 4 palets.
  - Il se recale ensuite au centre du terrain (`(1200, 0)` face à `Mouvements.SUD`) et active le filtre hors terrain.
  - Puis il enchaîne scan 360°, prise et dépôt, en changeant de point de scan après chaque échec parmi 5 points : `{1200, 0}`, `{950, 200}`, `{1450, 200}`, `{950, -200}` et `{1450, -200}`.
- **Relations avec d'autres modules :** crée en statique `MouvPince`, `Perception` et `Mouvements` (`new Mouvements(mouvP, percept)`). Pilote directement `mouvP` pendant la séquence des 4 premiers palets, puis laisse la boucle à `mouvR`. Lit `Mouvements.SUD`.
- **Définitions de types :** classe publique de démarrage (`public class Qualif`) avec `public static MouvPince mouvP`, `public static Perception percept` et `public static Mouvements mouvR`, un tableau local `float[][] points` (5 points (x, y) en mm) et un indice `int p`.
- **Procédures et variables externes :**
  - *Dépendances JDK :* `java.io.IOException` (attrapée avec `e.printStackTrace()`).
  - *Méthode définie :* `main(String[] args)`.
  - *Appels internes au projet :*
    - pour la séquence à l'aveugle : `mouvR.getPilot().setLinearAcceleration(300)`, `mouvR.vitesseRapide()`, `mouvR.avancer2(int)`, `mouvR.tournerAngle2(float)` (angles -10, 152, 190, 220, 186, 190, 160 et 178, ramenés entre -180 et 180°), `mouvP.ouvrirPince()`, `mouvP.fermerPince()` ;
    - pour le recalage au centre : `mouvR.departSurPositionR(0)`, `mouvR.definirPosition(1200, 0, Mouvements.SUD)`, `mouvR.setFiltrerHorsTerrain(true)` ;
    - pour la boucle : `mouvR.echapAppuye()`, `mouvR.relevesEtViserPalet()`, `mouvR.allerPrendrePalet(float)`, `mouvR.deposerEnButAdverse()`, `mouvR.allerAuPoint(float, float)`.

---

## 3. Socle commun (moteurs et capteurs)

### Mouvements (`Code-source/Mouvements.java`)

- **Objectifs :** centraliser tous les déplacements et toutes les actions motrices du robot :
  - **boussole :** odométrie et recalages (x sur la ligne blanche adverse, y sur la ligne de la colonne, cap par balayage sur une ligne) ;
  - **filtre du scan :** ignorer ce qui est hors de la zone de jeu ;
  - **vitesse :** une seule vitesse pour les lignes droites (`setVitesse`), des départs et des virages en douceur, un freinage court ;
  - **mouvements de base :** rotations et orientations à la boussole, virages avec un palet compensés (glissement) ;
  - **scan :** tour complet à 360° avec relevés dans `Releves1.txt`, et balayage local aller-retour qui annule le retard du capteur ;
  - **prise du palet :** ouverture des pinces en roulant, recentrage, alerte ligne blanche adverse ;
  - **dépôt :** dans l'en-but adverse, avec une pause de 1000 ms pour reprendre le palet à la main ;
  - **esquive du robot adverse :** pendant toutes les lignes droites en marche avant ;
  - **fonctions de `Qualif` :** `vitesseRapide`, `avancer2`, `tournerAngle2`.
- **Relations avec d'autres modules :** reçoit `MouvPince` et `Perception` par le constructeur (`Mouvements(MouvPince, Perception)`). `Mouvements()` appelle `this(null, null)` et ne sert qu'à `TestLigneDroite`. La classe est utilisée par `Pixou`, `Strategie`, `Qualif`, `TestLigneDroite` et `TestRotation`. Elle appelle `pince.*` et `percept.*`, ainsi que `Perception.centreDuPalet(...)` et `Perception.mesureValide(float)`, et lit `Strategie.CORRECTION_DEMI_TOUR_PALET`. `Perception.centreDuPalet(...)` appelle en retour `Mouvements.normaliser(float)`.
- **Définitions de types :** classe publique d'instance (`public class Mouvements`).
  - *Attributs :* `DifferentialPilot pilot`, `OdometryPoseProvider poseProvider`, `MouvPince pince`, `Perception percept`, `EV3LargeRegulatedMotor` (`roueG`, `roueD`).
  - *États privés :* `positionConnue`, `filtrerHorsTerrain`, `accelerationFreinage`, `echap`, `dernierEcartRecalage`, `angleTourne`, `capPrecedentRecalage`, `alerteLigneBlanche`, `distanceDemandee`, `robotVuDepuis`, `ligneBlancheEsquive`.
  - *Constantes :*
    - mécanique : `CORRECTION_ROUES = 0.46`, `ECARTEMENT_ROUES = 126.2`, roues de 56 mm ;
    - écran : `LIGNE_ACTION = 0`, `LIGNE_CIBLE = 1`, `LIGNE_RECALAGE = 2`, `LIGNE_SCORE = 3` ;
    - boussole : `NORD = 0f`, `OUEST = 90f`, `SUD = 180f`, `EST = -90f` ;
    - terrain : `X_LIGNE_ENBUT_ADVERSE = 2400`, `ECART_COLONNES = 500`, `X_MUR_ARRIERE = -300`, `X_MUR_ADVERSE = 2700`, `Y_MUR = 1000`, `X_MIN_ZONE_JEU = 100`, `X_MAX_ZONE_JEU = 2300`, `Y_MAX_ZONE_JEU = 800`, `DISTANCE_AXE_ULTRASON = 100`, `DISTANCE_AXE_CAPTEUR_COULEUR = 100` ;
    - vitesse : `PART_VITESSE_DEFAUT = 0.8`, `ACCELERATION_DOUCE = 300` ;
    - virages avec palet : `GLISSEMENT_AVEC_PALET = Strategie.CORRECTION_DEMI_TOUR_PALET / 180f` ;
    - décalage : `DECALAGE_ANGLE = 45`, `DECALAGE_DISTANCE = 300`, `VITESSE_ROTATION_DECALAGE = 160` ;
    - recalage : `RECALER_BOUSSOLE_SUR_LIGNES = true`, `BALAYAGE_RECALAGE = 90`, `EXTENSION_RECALAGE = 60`, `VITESSE_ROTATION_RECALAGE = 90`, `PLAGE_MIN_RECALAGE = 40`, `Y_MAX_RECALAGE = 750` ;
    - scan et prise : `CORRECTION_ANGLE = 3f`, `BALAYAGE_EN_AVANCANT = 20`, `RECENTRAGE_EN_AVANCANT = true`, `SEUIL_HAUSSE = 0.05f`, `FIN_RECENTRAGE = 0.32f`, `MAX_REAJUSTEMENTS = 3` ;
    - esquive : `DISTANCE_ROBOT = 0.30f`, `ATTENTE_ROBOT_MS = 4000`, `MARGE_MUR = 250`, `ANGLE_ESQUIVE = 60`, `ESQUIVE_ALLER = 150`, `ESQUIVE_LONGER = 350`, `ESQUIVE_RETOUR = 100` ;
    - dépôt : `DISTANCE_MAX_NORD = 3000`, `AVANCE_APRES_LIGNE = 50`, `RECUL_APRES_DEPOT = 150`, `PAUSE_RETRAIT_PALET_MS = 1000`, `CORRECTION_CAP_NORD = 0f` ;
    - Qualif : `PART_VITESSE_QUALIF = 0.85`, `ECARTEMENT_REGLAGE_QUALIF = 130`.
- **Fonctionnement de l'esquive :**
  - *Détection (`robotDevant()`) :* elle est appelée dans les boucles de `avancerDe`, `avancerJusqueLigne`, `avancerJusquAuPalet`, `allerPrendrePalet` et de la montée vers la ligne blanche du dépôt. Un objet compte comme un robot si l'ultrason le voit à moins de `DISTANCE_ROBOT` pendant au moins 0,1 s et qu'il est sur la distance qu'il reste à rouler. Il ne faut pas non plus que ce soit un mur : `estUnMur(float)` calcule où est l'objet avec la boussole et ignore ce qui est à moins de `MARGE_MUR` d'un mur. Les mesures prises pendant que les pinces bougent sont ignorées, et la détection n'est active que si la position du robot est connue.
  - *Réaction (`attendreOuEsquiver()`) :* le robot s'arrête et laisse au robot adverse `ATTENTE_ROBOT_MS` pour partir. Il repart dès que la voie est libre depuis 0,3 s.
  - *Contournement (`esquiver()`) :* si le robot adverse est toujours là, le robot fait 60° et 15 cm, puis 35 cm au cap de départ, puis -60° et 10 cm, et se remet au cap de départ. Il part du côté du milieu du terrain. La boussole suit tous ces mouvements, et `faitDepuis(...)` permet ensuite de finir la distance qui restait. Si une étape tombe sur la ligne blanche adverse, l'esquive s'arrête et la position x est recalée.
  - *État :* cette version n'a pas encore été testée sur le robot en match. Une première version (pas de côté devant un obstacle) avait été essayée avant la compétition, puis retirée car elle posait des problèmes.
- **Procédures et variables externes :**
  - *Dépendances leJOS et JDK :* `EV3LargeRegulatedMotor`, `MotorPort` (B, C), `DifferentialPilot` (`@SuppressWarnings("deprecation")`), `OdometryPoseProvider`, `Pose`, `Button.ESCAPE`, `Sound.buzz`, `LCD` (`drawString`, `DISPLAY_CHAR_WIDTH`), `Delay.msDelay`, `BufferedWriter`, `FileWriter`, `IOException`, `ArrayList`, `List`, `System.currentTimeMillis`.
  - *Méthodes définies :*
    - constructeurs : `Mouvements(MouvPince, Perception)`, `Mouvements()` ;
    - écran : `afficher(int, String)` (statique), `avecSigne(float)` (privée, statique) ;
    - boussole et position : `positionConnue()`, `definirPosition(double, double, double)`, `departSurPositionR(float)`, `getX()`, `getY()`, `getCap()`, `normaliser(float)` (statique), `recalerX(double)`, `recalerY(double)` ;
    - terrain : `setFiltrerHorsTerrain(boolean)`, `dansZoneDeJeu(float, float, float, float)` (privée) ;
    - vitesse et mouvements de base : `setVitesse(double)`, `getPilot()`, `avancerAsync(int)`, `arret()`, `tournerAngle(int)`, `estEnMouvement()`, `attendreSansEchap()`, `echapAppuye()`, `orienterVers(float)`, `orienterVersSansRetouche(float)`, `avancerDe(int)`, `demiTourVersLeNord(float)`, `orienterAvecPalet(float)`, `allerAuPoint(float, float)`, `seDecaler(boolean)` ;
    - lignes : `avancerJusqueLigne(int)`, `dernierEcartRecalage()`, `recalerBoussoleSurLigne(float, boolean)`, `suivreRotation()` (privée), `capteurSurLigne(boolean)` (privée) ;
    - scan : `relevesEtViserPalet()` (`throws IOException`), `balayer(int, List<Float>, List<Float>)` (privée), `balayageLocal(float)` ;
    - prise : `alerteLigneBlanche()`, `versEnButAdverse()` (privée), `allerPrendrePalet(float)`, `avancerJusquAuPalet(int)` ;
    - esquive : `robotDevant()`, `estUnMur(float)`, `attendreOuEsquiver()`, `esquiver()`, `tournerEtAvancer(float, int)`, `faitDepuis(float, float, float)` (toutes privées) ;
    - dépôt : `deposerEnButAdverse()`, `deposerEnButAdverse(float, boolean)` ;
    - Qualif : `vitesseRapide()`, `avancer2(int)`, `tournerAngle2(float)`.
  - *Appels internes au projet :* `pince.ouvrirPinceSansAttendre()`, `pince.ouvrirPince()`, `pince.fermerPince()`, `pince.enMouvement()` ; `percept.allumer()`, `percept.mesurer()`, `percept.mesureFiable()`, `percept.paletTouche()`, `percept.enButAtteint()`, `percept.surLigne()` ; `Perception.centreDuPalet(...)`, `Perception.mesureValide(float)` ; `Strategie.CORRECTION_DEMI_TOUR_PALET`.

### MouvPince (`Code-source/MouvPince.java`)

- **Objectifs :** piloter uniquement le moteur moyen des pinces sur `MotorPort.A` : ouverture en attendant la fin ou sans attendre, fermeture, remise à zéro depuis la position ouverte et arrêt. Le moteur est coupé dès qu'un blocage mécanique est détecté (palet serré ou butée), sans attendre le délai maximal de 3000 ms.
- **Relations avec d'autres modules :** aucune dépendance vers les autres classes du projet. Utilisée par `Pixou`, `Qualif`, `Mouvements`, `TestRotation` et `TestPince`.
- **Définitions de types :** classe publique d'instance (`public class MouvPince`) avec `EV3MediumRegulatedMotor pince` et quatre constantes privées `int` : `ANGLE_OUVERTURE = 1650`, `TEMPS_MAX_MS = 3000`, `BLOCAGE_DEGRES = 3` et `BLOCAGE_MS = 150`. La position 0 correspond aux pinces fermées au démarrage (`resetTachoCount()`).
- **Procédures et variables externes :**
  - *Dépendances leJOS :* `EV3MediumRegulatedMotor`, `MotorPort.A`, `Delay.msDelay`.
  - *Méthodes définies :*
    - `MouvPince()`, `ouvrirPince()`, `fermerPince()`, `ouvrirPinceSansAttendre()`, `enMouvement()`, `stop()` et `fermerDepuisOuvert()` ;
    - `allerA(int)` (privée) : regarde `pince.getTachoCount()` toutes les 20 ms et coupe le moteur s'il bouge de `BLOCAGE_DEGRES` ou moins pendant plus de `BLOCAGE_MS`, ou après `TEMPS_MAX_MS`.

### Perception (`Code-source/Perception.java`)

- **Objectifs :** gérer uniquement la lecture et le filtrage des trois capteurs : ultrason (`SensorPort.S1`), tactile dans les pinces (`SensorPort.S2`) et couleur RGB vers le sol (`SensorPort.S4`). La classe sert à :
  - allumer l'ultrason et mesurer une distance, de façon fiable (médiane) si besoin ;
  - détecter la saisie d'un palet ;
  - reconnaître la couleur du sol : seuils pour le blanc, puis couleur de référence la plus proche (distance euclidienne au carré) ;
  - repérer les lignes colorées (`surLigne()`) et la ligne blanche d'un en-but (`enButAtteint()`) ;
  - estimer le cap du milieu d'un palet pendant un balayage local.
- **Relations avec d'autres modules :** créée dans `Pixou`, `Qualif`, `TestCouleur` et `TestRotation`, et donnée à `Mouvements` et `Strategie`. Appelle `Mouvements.normaliser(float)` dans `centreDuPalet(...)`. Les couleurs de référence ont été mesurées avec `TestCouleur`.
- **Définitions de types :** classe publique d'instance (`public class Perception`).
  - *Attributs privés :* `EV3UltrasonicSensor ultrason`, `SampleProvider modeDistance`, `float[] valDistance`, `EV3ColorSensor capteurCouleur`, `SampleProvider modeRGB`, `float[] valRGB`, `EV3TouchSensor tactile`, `SampleProvider modeTactile`, `float[] valTactile`.
  - *Seuils statiques de package du blanc :* `BLANC_R_MIN = 0.090f`, `BLANC_V_MIN = 0.080f`, `BLANC_B_MIN = 0.040f`.
  - *Références de couleur :* `String[] NOMS_COULEURS` et `float[][] REF_COULEURS` pour "Gris", "Rouge", "Noir", "Bleu" et "Jaune" (le vert n'a pas encore été mesuré).
- **Procédures et variables externes :**
  - *Dépendances leJOS et JDK :* `SensorPort` (S1, S2, S4), `EV3UltrasonicSensor`, `EV3TouchSensor`, `EV3ColorSensor`, `SampleProvider`, `Delay.msDelay`, `ArrayList`, `Collections`, `List`.
  - *Méthodes définies :*
    - `Perception()`, `allumer()`, `paletTouche()`, `enButAtteint()`, `mesurer()`, `lireRGB()`, `identification()` et `surLigne()` ;
    - `mesureValide(float)` (statique) : mesure finie, pas NaN et plus grande que 0.03f ;
    - `mesureFiable()` : médiane de 5 mesures espacées de 30 ms, -1 si moins de 3 sont valides ;
    - `surPalet(List<Float>, int, float)` (privée, statique) ;
    - `centreDuPalet(List<Float>, List<Float>, float)` (statique) : fenêtre `distanceAttendue + 0.15f`, élargissement jusqu'à `dMin + 0.06f`, renvoie `Float.NaN` si le palet n'est pas trouvé.

---

## 4. Programmes de test (dossier `tests/`)

Ces programmes se copient avec le code source dans le même projet Eclipse et se lancent à la place de `Pixou`.

| Classe | Objectif | Relations | Procédures et variables externes |
| --- | --- | --- | --- |
| `TestCouleur` | Afficher en continu les valeurs R, V, B (en millièmes) et la couleur reconnue, pour régler les couleurs de `Perception`. Le robot ne bouge pas. | Crée une `Perception` ; appelle `lireRGB()` et `identification()`. | `Button.ESCAPE`, `LCD`, `Delay` ; `main(String[])`. |
| `TestLigneDroite` | Faire rouler le robot 1,5 m tout droit à la vitesse du chemin du début, pour régler `Mouvements.CORRECTION_ROUES`. | Crée un `Mouvements()` (sans pinces ni capteurs) ; lit `Pixou.PART_VITESSE_CHEMIN` ; appelle `setVitesse(double)`, `getPilot()`, `avancerAsync(int)`, `attendreSansEchap()`. | Constante `LONGUEUR = 1500` ; `Button`, `Sound`, `LCD`, `Delay` ; `main(String[])`. |
| `TestRotation` | Mesurer l'écartement réel des roues : recalage sur la ligne blanche, 4 tours sur place, nouveau recalage, puis affichage de la valeur à mettre dans `Mouvements.ECARTEMENT_ROUES`. | Crée `Perception`, `MouvPince` et `Mouvements` ; appelle `recalerBoussoleSurLigne(float, boolean)`, `tournerAngle(int)`, `attendreSansEchap()`, `dernierEcartRecalage()`. | Constante `NB_TOURS = 4` ; `Button`, `Sound`, `LCD`, `Delay` ; `main(String[])`, `finir(String, String)` (privée). |
| `TestPince` | Refermer des pinces restées ouvertes et remettre leur position 0. | Crée un `MouvPince` ; appelle `fermerDepuisOuvert()`. | `Sound`, `LCD`, `Delay` ; `main(String[])`. |
