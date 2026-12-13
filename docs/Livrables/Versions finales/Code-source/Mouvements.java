import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import lejos.hardware.Button;
import lejos.hardware.Sound;
import lejos.hardware.lcd.LCD;
import lejos.hardware.motor.EV3LargeRegulatedMotor;
import lejos.hardware.port.MotorPort;
import lejos.robotics.localization.OdometryPoseProvider;
import lejos.robotics.navigation.DifferentialPilot;
import lejos.robotics.navigation.Pose;
import lejos.utility.Delay;

/**
 * Tous les déplacements du robot : la boussole (odométrie), avancer et tourner, les lignes,
 * le scan pour trouver un palet, la prise, le dépôt et l'esquive du robot adverse.
 * Les pinces sont dans MouvPince et les capteurs dans Perception.
 */
public class Mouvements {

	private DifferentialPilot pilot;
	private OdometryPoseProvider poseProvider;
	private MouvPince pince;
	private Perception percept; // null avec le constructeur sans paramètre (programmes de test)

	private EV3LargeRegulatedMotor roueG;
	private EV3LargeRegulatedMotor roueD;

	// Correction du diamètre des roues (mm) pour que le robot roule droit. Réglée avec
	// TestLigneDroite : s'il tire à droite on augmente, à gauche on diminue (environ 0.14 par
	// cm d'écart sur 1,5 m).
	public static final double CORRECTION_ROUES = 0.46;

	// Écartement des roues (mm), mesuré avec TestRotation. À la règle on trouvait 12,9 cm mais
	// ce qui compte c'est l'endroit où les pneus touchent le sol. S'il est faux, toutes les
	// rotations sont fausses (surtout le scan à 360°).
	public static final double ECARTEMENT_ROUES = 126.2;

	/** Le robot complet (programme Pixou). */
	@SuppressWarnings("deprecation")
	public Mouvements(MouvPince pince, Perception percept) {
		this.pince = pince;
		this.percept = percept;
		roueG = new EV3LargeRegulatedMotor(MotorPort.B);
		roueD = new EV3LargeRegulatedMotor(MotorPort.C);
		roueG.setStallThreshold(10, 2000);
		roueD.setStallThreshold(10, 2000);
		// roues de 56 mm, un peu corrigées pour rouler droit
		pilot = new DifferentialPilot(56 + CORRECTION_ROUES / 2, 56 - CORRECTION_ROUES / 2,
				ECARTEMENT_ROUES, roueG, roueD, false);
		// on garde l'accélération d'origine pour freiner court, et on démarre en douceur
		accelerationFreinage = pilot.getLinearAcceleration();
		pilot.setLinearAcceleration(ACCELERATION_DOUCE);
		setVitesse(PART_VITESSE_DEFAUT);
		pilot.setAngularSpeed(80); // vitesse de rotation en °/s

		// boussole (odométrie)
		poseProvider = new OdometryPoseProvider(pilot);
		definirPosition(0, 0, NORD);
	}

	/** Juste les roues, sans pinces ni capteurs (pour TestLigneDroite). */
	public Mouvements() {
		this(null, null);
	}


	// ---------- Écran ----------
	// Chaque info a sa ligne à l'écran.
	public static final int LIGNE_ACTION = 0;    // alertes, "Reprenez palet !", robot devant
	public static final int LIGNE_CIBLE = 1;     // où le scan pense que le palet est
	public static final int LIGNE_RECALAGE = 2;  // résultat du dernier recalage de la boussole
	public static final int LIGNE_SCORE = 3;     // palets déposés pendant les scans

	/** Écrit le texte sur une ligne de l'écran (en effaçant ce qu'il y avait avant). */
	public static void afficher(int ligne, String texte) {
		StringBuilder t = new StringBuilder(texte);
		while (t.length() < LCD.DISPLAY_CHAR_WIDTH) {
			t.append(' ');
		}
		LCD.drawString(t.substring(0, LCD.DISPLAY_CHAR_WIDTH), 0, ligne);
	}


	// ---------- Boussole et position ----------
	// Au lancement le robot est face à l'en-but adverse, c'est notre Nord (0°).
	// Les angles positifs sont vers la gauche.

	public static final float NORD = 0f;
	public static final float OUEST = 90f;
	public static final float SUD = 180f;
	public static final float EST = -90f;

	// true si on sait où est le robot sur le terrain (départ sur une position R)
	private boolean positionConnue = false;

	public boolean positionConnue() {
		return positionConnue;
	}

	/** Change la position de la boussole (x et y en mm, angle en degrés). */
	public void definirPosition(double x, double y, double angle) {
		poseProvider.setPose(new Pose((float) x, (float) y, (float) angle));
	}

	/** Le robot est posé sur sa position R, face à l'en-but adverse : x = 0 (notre ligne
	 *  blanche) et y = la ligne de sa colonne. */
	public void departSurPositionR(float yColonne) {
		definirPosition(0, yColonne, NORD);
		positionConnue = true;
	}

	public float getX() {
		return poseProvider.getPose().getX();
	}

	public float getY() {
		return poseProvider.getPose().getY();
	}

	/** @return le cap du robot, entre -180 et 180° */
	public float getCap() {
		return poseProvider.getPose().getHeading();
	}

	/** Ramène un angle entre -180 et 180°. */
	public static float normaliser(float angle) {
		while (angle < -180f) angle += 360f;
		while (angle > 180f) angle -= 360f;
		return angle;
	}

	/** Recale seulement x (mm), quand on est sur un repère sûr (la ligne blanche adverse). */
	public void recalerX(double x) {
		Delay.msDelay(100); // on attend que le robot soit bien arrêté
		definirPosition(x, getY(), getCap());
	}

	/** Recale seulement y (mm), quand on est sur une ligne connue (la ligne de notre colonne). */
	public void recalerY(double y) {
		Delay.msDelay(100);
		definirPosition(getX(), y, getCap());
	}


	// ---------- Terrain (en mm) ----------
	// x : vers l'en-but adverse, 0 sur notre ligne blanche et 2400 sur la ligne blanche adverse.
	// y : vers la gauche, 0 sur la ligne noire du milieu, colonnes de palets à -500, 0 et 500.
	// Le terrain fait 3 m sur 2 m, avec un en-but de 30 cm de chaque côté.

	public static final float X_LIGNE_ENBUT_ADVERSE = 2400;
	public static final float ECART_COLONNES = 500; // entre deux colonnes de palets
	// les murs
	public static final float X_MUR_ARRIERE = -300; // derrière notre en-but
	public static final float X_MUR_ADVERSE = 2700; // derrière l'en-but adverse
	public static final float Y_MUR = 1000;         // murs des côtés (y = -1000 et y = 1000)
	// Zone où on va chercher les palets : le scan ignore ce qu'il voit en dehors (murs, palets
	// déjà dans un en-but). 20 cm de marge avec les murs des côtés, sinon il prenait parfois
	// le mur pour un palet.
	public static final float X_MIN_ZONE_JEU = 100;
	public static final float X_MAX_ZONE_JEU = 2300;
	public static final float Y_MAX_ZONE_JEU = 800;
	// les deux capteurs sont 10 cm devant l'axe des roues (mesuré)
	public static final float DISTANCE_AXE_ULTRASON = 100;
	static final int DISTANCE_AXE_CAPTEUR_COULEUR = 100;

	// true = le scan ignore ce qui est hors de la zone de jeu (seulement si on connaît la position)
	private boolean filtrerHorsTerrain = false;

	public void setFiltrerHorsTerrain(boolean filtrer) {
		this.filtrerHorsTerrain = filtrer;
	}

	/** @return true si l'objet vu par l'ultrason (cap en degrés, distance en m) est dans la
	 *  zone de jeu */
	private boolean dansZoneDeJeu(float xRobot, float yRobot, float cap, float distance) {
		double r = distance * 1000 + DISTANCE_AXE_ULTRASON; // en mm depuis l'axe des roues
		double a = Math.toRadians(cap);
		double x = xRobot + r * Math.cos(a);
		double y = yRobot + r * Math.sin(a);
		return x > X_MIN_ZONE_JEU && x < X_MAX_ZONE_JEU && Math.abs(y) < Y_MAX_ZONE_JEU;
	}


	// ---------- Vitesse ----------
	// Une seule vitesse pour toutes les lignes droites, réglée au début du chemin puis au début
	// des scans. On ne change pas de vitesse en roulant : les gros freinages faisaient patiner
	// les roues et la boussole se décalait.

	// 80 % de la vitesse max, c'est ce que conseille leJOS. Au-dessus une roue décroche et le
	// robot ne roule plus droit.
	public static final double PART_VITESSE_DEFAUT = 0.8;

	/** Règle la vitesse des lignes droites (0.8 = 80 % de la vitesse max des moteurs). */
	public void setVitesse(double partDuMax) {
		pilot.setLinearSpeed(partDuMax * pilot.getMaxLinearSpeed());
	}

	// Accélération (mm/s²) des démarrages et des virages. Quand le robot démarrait trop fort,
	// les roues glissaient et il partait de travers. Plus grand = plus rapide.
	static final double ACCELERATION_DOUCE = 300;
	// accélération d'origine du pilote, pour freiner court dans arret()
	private double accelerationFreinage;


	// ---------- Mouvements de base ----------

	public DifferentialPilot getPilot() {
		return pilot;
	}

	/** Lance une ligne droite de "distance" mm (négatif = recule) sans attendre la fin. */
	public void avancerAsync(int distance) {
		distanceDemandee = distance;
		robotVuDepuis = -1;
		pilot.travel(distance, true);
	}

	/** Arrête le robot tout de suite en freinant court (ligne vue, palet touché, Échap...). */
	public void arret() {
		pilot.setLinearAcceleration(accelerationFreinage);
		pilot.stop();
		pilot.setLinearAcceleration(ACCELERATION_DOUCE); // le prochain départ sera doux
	}

	/** Tourne sur place de "angle" degrés (positif = à gauche) sans attendre la fin. */
	public void tournerAngle(int angle) {
		pilot.rotate(angle, true);
	}

	public boolean estEnMouvement() {
		return pilot.isMoving();
	}

	// passe à true dès qu'on appuie sur Échap
	private boolean echap = false;

	/**
	 * Attend la fin du mouvement en cours.
	 * @return false si on a appuyé sur Échap (le robot est alors arrêté)
	 */
	public boolean attendreSansEchap() {
		while (estEnMouvement()) {
			if (Button.ESCAPE.isDown()) {
				arret();
				echap = true;
				return false;
			}
			Delay.msDelay(10);
		}
		return true;
	}

	/** @return true si Échap est appuyé (ou l'a déjà été), le robot est alors arrêté */
	public boolean echapAppuye() {
		if (Button.ESCAPE.isDown()) {
			arret();
			echap = true;
		}
		return echap;
	}

	/**
	 * Se tourne vers un cap de la boussole (NORD, SUD, EST, OUEST...). Le pivot ne s'arrête
	 * jamais pile sur l'angle demandé, donc on relit la boussole et on corrige (2 fois max).
	 * @return false si Échap
	 */
	public boolean orienterVers(float capVise) {
		for (int essai = 0; essai < 3; essai++) {
			float ecart = normaliser(capVise - getCap());
			if (Math.abs(ecart) < 1f) {
				break; // moins de 1°, c'est bon
			}
			tournerAngle(Math.round(ecart));
			if (!attendreSansEchap()) {
				return false;
			}
			Delay.msDelay(20); // le temps que le robot s'arrête avant de relire le cap
		}
		return true;
	}

	/**
	 * Pareil mais en un seul pivot, sans correction : plus rapide, mais précis à 1 ou 2° près.
	 * @return false si Échap
	 */
	public boolean orienterVersSansRetouche(float capVise) {
		float ecart = normaliser(capVise - getCap());
		if (Math.abs(ecart) < 1f) {
			return true;
		}
		tournerAngle(Math.round(ecart));
		return attendreSansEchap();
	}

	/**
	 * Avance tout droit de distanceMm (négatif = recule) et attend la fin. Si un robot nous
	 * bloque, on attend qu'il parte ou on le contourne, puis on finit la distance.
	 * @return false si Échap
	 */
	public boolean avancerDe(int distanceMm) {
		float x0 = getX();
		float y0 = getY();
		float cap = getCap();
		avancerAsync(distanceMm);
		while (estEnMouvement()) {
			if (echapAppuye()) {
				return false;
			}
			if (robotDevant()) {
				if (!attendreOuEsquiver()) {
					return false;
				}
				// ce qu'il reste à faire dans la direction de départ
				float reste = distanceMm - faitDepuis(x0, y0, cap);
				if (reste < 10 || ligneBlancheEsquive) {
					return true;
				}
				avancerAsync(Math.round(reste));
			}
			Delay.msDelay(10);
		}
		return true;
	}

	/**
	 * Demi-tour vers le Nord avec un palet dans les pinces, toujours par la droite. Le palet
	 * frotte par terre, les roues glissent et le robot tourne moins que prévu sans que la
	 * boussole le voie. Donc on tourne "correction" degrés de plus, puis on dit à la boussole
	 * qu'on est face au Nord.
	 * @return false si Échap
	 */
	public boolean demiTourVersLeNord(float correction) {
		// angle à faire vers la droite pour aller du cap actuel au Nord (entre 0 et 360°)
		float versLaDroite = getCap() - NORD;
		while (versLaDroite < 0) {
			versLaDroite += 360;
		}
		while (versLaDroite >= 360) {
			versLaDroite -= 360;
		}
		tournerAngle(-Math.round(versLaDroite + correction)); // négatif = vers la droite
		if (!attendreSansEchap()) {
			return false;
		}
		Delay.msDelay(100);
		definirPosition(getX(), getY(), NORD);
		return true;
	}

	// Avec un palet, le robot tourne environ 8 % de moins que demandé (le palet frotte). On le
	// déduit du réglage du demi-tour (15° de plus pour 180°).
	static final float GLISSEMENT_AVEC_PALET = Strategie.CORRECTION_DEMI_TOUR_PALET / 180f;

	/**
	 * Se tourne vers un cap en tenant un palet : on tourne un peu plus pour compenser le
	 * glissement, puis on dit à la boussole qu'on est au bon cap.
	 * @return false si Échap
	 */
	public boolean orienterAvecPalet(float capVise) {
		float ecart = normaliser(capVise - getCap());
		if (Math.abs(ecart) < 1f) {
			return true;
		}
		tournerAngle(Math.round(ecart * (1 + GLISSEMENT_AVEC_PALET)));
		if (!attendreSansEchap()) {
			return false;
		}
		definirPosition(getX(), getY(), capVise);
		return true;
	}

	/**
	 * Va tout droit jusqu'au point (x, y) du terrain (mm).
	 * @return false si Échap
	 */
	public boolean allerAuPoint(float x, float y) {
		float dx = x - getX();
		float dy = y - getY();
		float cap = (float) Math.toDegrees(Math.atan2(dy, dx));
		if (!orienterVers(cap)) {
			return false;
		}
		return avancerDe(Math.round((float) Math.hypot(dx, dy)));
	}

	// seDecaler : on part en diagonale à 45° sur 30 cm (environ 21 cm sur le côté), comme dans
	// Principal. Les deux virages vont plus vite que les autres (160 °/s au lieu de 80).
	static final int DECALAGE_ANGLE = 45;
	static final int DECALAGE_DISTANCE = 300;
	static final double VITESSE_ROTATION_DECALAGE = 160;

	/**
	 * Se décale sur le côté en diagonale puis se remet face au Nord (pour passer à côté de nos
	 * palets avec le 1er palet).
	 * @param droite true = vers la droite
	 * @return false si Échap
	 */
	public boolean seDecaler(boolean droite) {
		float capDiagonale = droite ? NORD - DECALAGE_ANGLE : NORD + DECALAGE_ANGLE;
		double vitesseRotation = pilot.getAngularSpeed();
		pilot.setAngularSpeed(VITESSE_ROTATION_DECALAGE);
		boolean ok = orienterVersSansRetouche(capDiagonale)
				&& avancerDe(DECALAGE_DISTANCE)
				&& orienterVersSansRetouche(NORD);
		pilot.setAngularSpeed(vitesseRotation);
		return ok;
	}


	// ---------- Lignes ----------

	/**
	 * Avance tout droit jusqu'à voir une ligne de couleur (2 mesures de suite, pour ne pas
	 * s'arrêter sur un reflet).
	 * @param distanceMaxMm on s'arrête après cette distance même sans ligne
	 * @return true si la ligne a été vue
	 */
	public boolean avancerJusqueLigne(int distanceMaxMm) {
		float x0 = getX();
		float y0 = getY();
		float cap = getCap();
		avancerAsync(distanceMaxMm);
		int lignesDeSuite = 0;
		boolean ligneVue = false;
		while (estEnMouvement()) {
			if (echapAppuye()) {
				return false;
			}
			if (percept.surLigne()) {
				lignesDeSuite++;
				if (lignesDeSuite >= 2) {
					ligneVue = true;
					break;
				}
			} else {
				lignesDeSuite = 0;
			}
			if (robotDevant()) {
				if (!attendreOuEsquiver()) {
					return false;
				}
				float reste = distanceMaxMm - faitDepuis(x0, y0, cap);
				if (reste < 10 || ligneBlancheEsquive) {
					break;
				}
				avancerAsync(Math.round(reste));
				lignesDeSuite = 0;
			}
			Delay.msDelay(10);
		}
		arret();
		if (!ligneVue) {
			afficher(LIGNE_ACTION, "Ligne pas vue");
			Sound.buzz();
		}
		return ligneVue;
	}

	// ---------- Recaler la boussole sur une ligne ----------
	// Quand le capteur couleur est sur une ligne droite du terrain, le robot pivote de gauche à
	// droite. Le capteur (10 cm devant les roues) fait un arc de cercle et voit la ligne sur
	// une plage d'angles symétrique autour de la perpendiculaire à la ligne. Le milieu de la
	// plage c'est donc la vraie perpendiculaire, et on connaît son cap (Nord pour la ligne
	// blanche adverse, Ouest ou Est pour la ligne d'une colonne) : on corrige la boussole avec.

	static final boolean RECALER_BOUSSOLE_SUR_LIGNES = true;
	// demi-angle du balayage (°) : il faut dépasser les deux bords de la plage (~40°) plus
	// l'erreur de cap qu'on veut corriger
	static final int BALAYAGE_RECALAGE = 90;
	// si la ligne déborde encore du balayage, on continue de tourner jusqu'à 60° de plus
	static final int EXTENSION_RECALAGE = 60;
	static final double VITESSE_ROTATION_RECALAGE = 90; // °/s
	// une vraie plage fait au moins 70° : plus petite, on n'en voit qu'un bout et le milieu
	// serait faux, donc on ne recale pas
	static final float PLAGE_MIN_RECALAGE = 40;
	// pas de recalage sur la ligne blanche trop près d'un mur du côté (le palet taperait le mur)
	static final float Y_MAX_RECALAGE = 750;

	// écart (°) trouvé au dernier recalage, NaN s'il est raté (sert à TestRotation)
	private float dernierEcartRecalage = Float.NaN;

	public float dernierEcartRecalage() {
		return dernierEcartRecalage;
	}

	// angle tourné depuis le début du recalage (+ = à gauche)
	private float angleTourne;
	private float capPrecedentRecalage;

	/**
	 * Recale la boussole sur la ligne que le capteur couleur vient de voir.
	 * @param capPerpendiculaire cap de la perpendiculaire à la ligne, dans le sens où on
	 *        roulait (NORD pour la ligne blanche adverse)
	 * @param blanche true = ligne blanche, false = ligne de couleur
	 * @return true si c'est recalé (le robot est alors face à capPerpendiculaire), false si la
	 *         ligne n'a pas été bien vue (on revient au cap de départ sans toucher à la
	 *         boussole) ou si Échap
	 */
	public boolean recalerBoussoleSurLigne(float capPerpendiculaire, boolean blanche) {
		if (!RECALER_BOUSSOLE_SUR_LIGNES) {
			return false;
		}
		double vitesseRotation = pilot.getAngularSpeed();
		pilot.setAngularSpeed(VITESSE_ROTATION_RECALAGE);
		float capDepart = getCap();
		angleTourne = 0;
		capPrecedentRecalage = capDepart;

		// 1. on se met à gauche
		tournerAngle(BALAYAGE_RECALAGE);
		if (!attendreSansEchap()) {
			pilot.setAngularSpeed(vitesseRotation);
			return false;
		}
		Delay.msDelay(50);
		suivreRotation();
		// encore sur la ligne : elle continue plus à gauche (grosse erreur de cap), on continue
		// de tourner jusqu'à en sortir
		boolean debutCoupe = false;
		if (capteurSurLigne(blanche)) {
			tournerAngle(EXTENSION_RECALAGE);
			int horsDeSuite = 0;
			while (estEnMouvement()) {
				if (echapAppuye()) {
					pilot.setAngularSpeed(vitesseRotation);
					return false;
				}
				suivreRotation();
				if (capteurSurLigne(blanche)) {
					horsDeSuite = 0;
				} else if (++horsDeSuite >= 2) {
					pilot.stop(); // sorti de la ligne (arrêt en douceur)
					break;
				}
				Delay.msDelay(5);
			}
			Delay.msDelay(50);
			suivreRotation();
			debutCoupe = horsDeSuite < 2; // jamais sorti de la ligne
		}
		float angleDebut = angleTourne;

		// 2. on balaye vers la droite en notant où le capteur voit la ligne (2 mesures de suite)
		float premier = Float.NaN; // début de la plage
		float dernier = Float.NaN; // fin de la plage
		float anglePrecedent = angleTourne;
		int deSuite = 0;
		int horsDeSuite = 0;
		boolean arreteHorsLigne = false;
		tournerAngle(-Math.round(angleDebut + BALAYAGE_RECALAGE + EXTENSION_RECALAGE));
		while (estEnMouvement()) {
			if (echapAppuye()) {
				pilot.setAngularSpeed(vitesseRotation);
				return false;
			}
			suivreRotation();
			if (capteurSurLigne(blanche)) {
				deSuite++;
				horsDeSuite = 0;
				if (deSuite == 2 && Float.isNaN(premier)) {
					premier = anglePrecedent;
				}
				if (deSuite >= 2) {
					dernier = angleTourne;
				}
			} else {
				deSuite = 0;
				horsDeSuite++;
				if (angleTourne <= -BALAYAGE_RECALAGE && horsDeSuite >= 2) {
					// assez loin à droite et sorti de la ligne : c'est fini. On s'arrête en
					// douceur, un freinage brusque fait glisser les roues et fausse l'angle
					pilot.stop();
					arreteHorsLigne = true;
					break;
				}
			}
			anglePrecedent = angleTourne;
			Delay.msDelay(5);
		}
		Delay.msDelay(50);
		suivreRotation();
		pilot.setAngularSpeed(vitesseRotation);
		// arrivé au bout en étant toujours sur la ligne : la plage est coupée
		boolean finCoupee = !arreteHorsLigne && deSuite > 0;

		// 3. il faut la plage entière et assez large, sinon on ne touche pas à la boussole
		boolean plageEntiere = !Float.isNaN(premier) && !debutCoupe && !finCoupee
				&& Math.abs(premier - dernier) >= PLAGE_MIN_RECALAGE;
		if (!plageEntiere) {
			afficher(LIGNE_RECALAGE, "Recal : RATE");
			Sound.buzz();
			orienterVers(capDepart);
			return false;
		}

		// 4. le milieu de la plage c'est la vraie perpendiculaire : on corrige la boussole
		float milieu = (premier + dernier) / 2;
		float ecart = normaliser(capPerpendiculaire - (capDepart + milieu));
		definirPosition(getX(), getY(), normaliser(getCap() + ecart));
		dernierEcartRecalage = ecart;
		afficher(LIGNE_RECALAGE, "Recal : " + avecSigne(ecart) + " deg");

		// 5. on se met face à la perpendiculaire
		return orienterVers(capPerpendiculaire);
	}

	/** Ajoute à angleTourne ce que le robot a tourné depuis la dernière mesure. */
	private void suivreRotation() {
		float cap = getCap();
		angleTourne += normaliser(cap - capPrecedentRecalage);
		capPrecedentRecalage = cap;
	}

	private boolean capteurSurLigne(boolean blanche) {
		return blanche ? percept.enButAtteint() : percept.surLigne();
	}


	// ---------- Scan et visée du palet ----------

	// Correction (°) ajoutée à l'angle trouvé par le scan (positif = plus à gauche). Le robot
	// tourne pendant la mesure, donc il voit le palet un peu trop à droite.
	// Vise trop à gauche = baisser, trop à droite = augmenter.
	public static final float CORRECTION_ANGLE = 3f;

	// demi-angle (°) du petit balayage pour se recentrer sur un palet. Il faut voir les deux
	// bords du palet, et le faisceau de l'ultrason fait déjà ~25°.
	public static final int BALAYAGE_EN_AVANCANT = 20;

	/**
	 * Fait un tour complet en mesurant les distances, trouve le palet le plus proche et se
	 * tourne vers lui. Les mesures sont aussi écrites dans Releves1.txt sur la brique.
	 * @return la distance du palet en mètres, ou -1 si rien n'a été trouvé
	 */
	public float relevesEtViserPalet() throws IOException {
		List<Float> liste = new ArrayList<>();
		List<Float> caps = new ArrayList<>(); // le cap du robot à chaque mesure

		percept.allumer();
		tournerAngle(-360); // un tour complet, sans attendre

		Delay.msDelay(20);

		while (estEnMouvement()) {
			float distance = percept.mesurer();
			liste.add(distance);
			caps.add(getCap());
			Delay.msDelay(30);
		}
		arret();
		Delay.msDelay(200); // on attend d'être bien arrêté avant de lire le cap
		float capFinal = getCap();
		// on a tourné sur place : la position est la même pendant tout le scan
		float xRobot = getX();
		float yRobot = getY();

		if (liste.size() < 10) {
			return -1; // pas assez de mesures
		}

		// 1. on écrit les mesures dans Releves1.txt, et -1 pour les mesures ratées
		List<Float> propres = new ArrayList<>();
		try (BufferedWriter f = new BufferedWriter(new FileWriter("Releves1.txt", false))) {
			for (float d : liste) {
				if (Float.isInfinite(d) || Float.isNaN(d) || d < 0.05f) {
					f.write("-1");
					f.newLine();
					propres.add(-1.0f);
				} else {
					f.write(String.valueOf(d));
					f.newLine();
					propres.add(d);
				}
			}
		}

		// 2. on cherche les "creux" : la distance chute d'un coup (début du palet) puis remonte
		//    d'un coup (fin du palet). On fait le tour en boucle puisque c'est un cercle.
		int n = propres.size();
		float seuilSaut = 0.15f;     // saut d'au moins 15 cm
		float distMaxPalet = 1.20f;  // on ignore ce qui est à plus de 1,20 m
		int largeurMaxPalet = n / 4; // un palet fait moins de 90° de large, sinon c'est un mur

		int meilleurIndex = -1;
		float meilleureDistance = distMaxPalet;
		float meilleurCap = 0;

		int i = 0;
		while (i < n) {
			float curr = propres.get(i);
			float prev1 = propres.get((i - 1 + n) % n);
			float prev2 = propres.get((i - 2 + n) % n);

			// ça chute d'un coup (sur 1 ou 2 mesures, ou juste après une mesure ratée)
			boolean saut1 = (prev1 > 0) && ((prev1 - curr) >= seuilSaut);
			boolean saut2 = (prev2 > 0) && ((prev2 - curr) >= seuilSaut) && (prev1 > curr);
			boolean apresPerte = (prev1 < 0) || (prev2 < 0);

			if (curr > 0 && curr <= distMaxPalet && (saut1 || saut2 || apresPerte)) {
				float minDansCreux = curr;
				boolean sortieTrouvee = false;
				int pas = 1;

				// on avance tant qu'on est sur l'objet
				while (pas <= largeurMaxPalet) {
					int idx = (i + pas) % n;
					float val = propres.get(idx);

					// ça remonte d'un coup, ou mesure ratée : fin du palet
					if (val < 0 || (val - minDansCreux) >= seuilSaut) {
						sortieTrouvee = true;
						break;
					}
					if (val < minDansCreux) {
						minDansCreux = val;
					}
					pas++;
				}

				// on garde le creux le plus proche
				if (sortieTrouvee && minDansCreux < meilleureDistance) {
					// milieu entre le début et la fin du palet
					float capEntree = caps.get(i);
					float capSortie = caps.get((i + pas - 1) % n);
					float capMilieu = capEntree + normaliser(capSortie - capEntree) / 2;
					// on ignore ce qui est hors de la zone de jeu (mur, en-but)
					if (!filtrerHorsTerrain || dansZoneDeJeu(xRobot, yRobot,
							capMilieu + CORRECTION_ANGLE, minDansCreux)) {
						meilleureDistance = minDansCreux;
						meilleurIndex = (i + (pas - 1) / 2) % n;
						meilleurCap = capMilieu;
					}
				}
				i += pas;
			} else {
				i++;
			}
		}

		if (meilleurIndex == -1) {
			return -1; // aucun palet
		}

		// 3. on se tourne vers le palet
		float angleBrut = normaliser(meilleurCap - capFinal + CORRECTION_ANGLE);
		int angleVersPalet = Math.round(angleBrut);

		// on affiche où on pense que le palet est sur le terrain (pratique pour voir si c'est un mur)
		double rCible = meilleureDistance * 1000 + DISTANCE_AXE_ULTRASON;
		double aCible = Math.toRadians(meilleurCap + CORRECTION_ANGLE);
		afficher(LIGNE_CIBLE, "Cible x" + (int) (xRobot + rCible * Math.cos(aCible))
				+ " y" + (int) (yRobot + rCible * Math.sin(aCible)));

		tournerAngle(angleVersPalet);
		while (estEnMouvement()) {
			Delay.msDelay(20);
		}
		return meilleureDistance;
	}

	/** Tourne de "angle" degrés en notant les distances et les caps pendant la rotation. */
	private void balayer(int angle, List<Float> distances, List<Float> caps) {
		tournerAngle(angle);
		while (estEnMouvement()) {
			distances.add(percept.mesurer());
			caps.add(getCap());
			Delay.msDelay(20);
		}
	}

	/**
	 * Petit balayage lent de -20° à +20° puis retour, pour se remettre pile en face du palet.
	 * On cherche le milieu du palet à l'aller et au retour et on fait la moyenne : le retard
	 * du capteur décale l'aller d'un côté et le retour de l'autre, donc ça s'annule.
	 * @param distanceAttendue distance à peu près du palet (m), pour ignorer ce qui est derrière
	 * @return la nouvelle distance du palet (m), ou -1 si on ne l'a pas retrouvé (on revient
	 *         alors au cap de départ)
	 */
	public float balayageLocal(float distanceAttendue) {
		int amplitude = BALAYAGE_EN_AVANCANT;
		double vitesseRotation = pilot.getAngularSpeed();
		pilot.setAngularSpeed(30); // lent pour mieux mesurer

		float capDepart = getCap();

		// 1. on se met à droite
		tournerAngle(-amplitude);
		attendreSansEchap();

		// 2. aller : de droite à gauche
		List<Float> distAller = new ArrayList<>();
		List<Float> capsAller = new ArrayList<>();
		balayer(2 * amplitude, distAller, capsAller);

		// 3. retour : de gauche à droite
		List<Float> distRetour = new ArrayList<>();
		List<Float> capsRetour = new ArrayList<>();
		balayer(-2 * amplitude, distRetour, capsRetour);

		Delay.msDelay(100);
		float capActuel = getCap();

		float centreAller = Perception.centreDuPalet(distAller, capsAller, distanceAttendue);
		float centreRetour = Perception.centreDuPalet(distRetour, capsRetour, distanceAttendue);

		float capCible;
		if (!Float.isNaN(centreAller) && !Float.isNaN(centreRetour)) {
			capCible = centreAller + normaliser(centreRetour - centreAller) / 2;
		} else if (!Float.isNaN(centreAller)) {
			capCible = centreAller;
		} else if (!Float.isNaN(centreRetour)) {
			capCible = centreRetour;
		} else {
			// pas retrouvé : on revient au cap de départ
			tournerAngle(Math.round(normaliser(capDepart - capActuel)));
			attendreSansEchap();
			pilot.setAngularSpeed(vitesseRotation);
			return -1;
		}

		// 4. on se tourne vers le milieu du palet
		tournerAngle(Math.round(normaliser(capCible - capActuel)));
		attendreSansEchap();
		pilot.setAngularSpeed(vitesseRotation);
		return percept.mesureFiable();
	}


	// ---------- Prise du palet ----------

	// true = en allant vers le palet, si on ne le voit plus en face (la distance remonte d'un
	// coup), on s'arrête et on refait un petit balayage pour se recentrer
	public static final boolean RECENTRAGE_EN_AVANCANT = true;
	public static final float SEUIL_HAUSSE = 0.05f; // hausse (m) qui veut dire qu'on n'est plus en face
	// à moins de ça (m) du palet on ne se recentre plus : il passe sous l'ultrason, les
	// mesures ne veulent plus rien dire
	public static final float FIN_RECENTRAGE = 0.32f;
	public static final int MAX_REAJUSTEMENTS = 3;

	// Alerte ligne blanche : si en allant vers un palet on arrive sur la ligne blanche adverse
	// en roulant vers le Nord, c'est que le palet est déjà dans l'en-but (ou que c'est le mur).
	// On s'arrête sans entrer, on recule et on ne prend rien.
	private boolean alerteLigneBlanche = false;

	/** @return true si le dernier allerPrendrePalet s'est arrêté sur la ligne blanche adverse */
	public boolean alerteLigneBlanche() {
		return alerteLigneBlanche;
	}

	/** @return true si on roule vers l'en-but adverse : vers le Nord, et dans la moitié adverse
	 *  du terrain si on connaît la position (pour ne pas confondre avec notre ligne blanche) */
	private boolean versEnButAdverse() {
		boolean versLeNord = Math.abs(normaliser(getCap() - NORD)) < 90;
		boolean moitieAdverse = !positionConnue || getX() > X_LIGNE_ENBUT_ADVERSE / 2;
		return versLeNord && moitieAdverse;
	}

	/**
	 * Ouvre les pinces, avance vers le palet et referme dès que le capteur tactile est enfoncé
	 * (ou après la distance + 15 cm). En route la distance doit baisser : si elle remonte d'un
	 * coup, on se recentre avec balayageLocal. Si on arrive sur la ligne blanche adverse en
	 * allant vers le Nord : alerte, on recule et on ne prend rien.
	 * @param distanceM distance du palet en mètres (trouvée par le scan)
	 * @return true si le palet a été attrapé
	 */
	public boolean allerPrendrePalet(float distanceM) {
		alerteLigneBlanche = false;
		pince.ouvrirPinceSansAttendre(); // elles s'ouvrent pendant qu'on roule

		boolean touche = false;
		int reajustements = 0;
		float restant = distanceM;
		// passe à false pour de bon quand on est trop près du palet pour se recentrer
		boolean recentrageAutorise = RECENTRAGE_EN_AVANCANT && distanceM > FIN_RECENTRAGE;

		while (true) {
			// + 15 cm parce que l'ultrason est en retrait des pinces et ne voit plus le palet
			// de près
			avancerAsync((int) (restant * 1000 + 150));

			float dMin = Float.MAX_VALUE; // plus petite distance vue
			float parcouruAuMin = 0;      // distance roulée (m) quand on a vu dMin
			int anomalies = 0;            // mesures de suite où ça remonte
			boolean decale = false;
			int blancsDeSuite = 0;
			boolean alerte = false;
			boolean robotVu = false;

			while (estEnMouvement()) {
				if (percept.paletTouche()) {
					touche = true;
					break;
				}
				// ligne blanche adverse en allant vers le Nord (2 mesures de suite) : alerte
				if (percept.enButAtteint() && versEnButAdverse()) {
					blancsDeSuite++;
					if (blancsDeSuite >= 2) {
						alerte = true;
						break;
					}
				} else {
					blancsDeSuite = 0;
				}
				// les pinces passent devant l'ultrason quand elles s'ouvrent : on attend
				if (pince.enMouvement()) {
					Delay.msDelay(20);
					continue;
				}
				float d = percept.mesurer();
				float parcouru = Math.abs(pilot.getMovementIncrement()) / 1000f;

				// distance estimée du palet : dernière bonne mesure moins ce qu'on a roulé depuis
				// (l'ultrason ne voit jamais un palet à moins de ~32 cm)
				float estimee = (dMin == Float.MAX_VALUE)
						? restant - parcouru
						: dMin - (parcouru - parcouruAuMin);
				if (estimee < FIN_RECENTRAGE) {
					recentrageAutorise = false;
				}
				// un robot entre nous et le palet
				if (robotDevant()) {
					robotVu = true;
					restant = estimee;
					break;
				}
				boolean surveiller = recentrageAutorise && reajustements < MAX_REAJUSTEMENTS;

				if (Perception.mesureValide(d) && d <= dMin) {
					dMin = d; // ça baisse, on est bien en face
					parcouruAuMin = parcouru;
					anomalies = 0;
				} else if (surveiller && dMin != Float.MAX_VALUE
						&& (!Perception.mesureValide(d) || d > dMin + SEUIL_HAUSSE)) {
					anomalies++; // ça remonte d'un coup
					if (anomalies >= 2) { // 2 fois de suite, pour ne pas réagir à un bruit
						decale = true;
						break;
					}
				} else {
					anomalies = 0;
				}
				Delay.msDelay(20);
			}
			arret();

			if (robotVu) {
				float x0 = getX();
				float y0 = getY();
				float cap = getCap();
				if (!attendreOuEsquiver()) {
					break;
				}
				if (!ligneBlancheEsquive) {
					// on repart vers le palet avec ce qu'il reste à faire
					restant = Math.max(0, restant - faitDepuis(x0, y0, cap) / 1000f);
					continue;
				}
				alerte = true; // l'esquive est tombée sur la ligne blanche adverse
			}

			if (alerte) {
				alerteLigneBlanche = true;
				afficher(LIGNE_ACTION, "ALERTE en-but !");
				Sound.buzz();
				// le capteur couleur est sur la ligne blanche : on en profite pour recaler x
				recalerX(X_LIGNE_ENBUT_ADVERSE
						- DISTANCE_AXE_CAPTEUR_COULEUR * Math.cos(Math.toRadians(getCap())));
				avancerAsync(-RECUL_APRES_DEPOT); // on ressort de la ligne
				attendreSansEchap();
				break;
			}

			if (touche || !decale) {
				break;
			}

			// plus en face : on se recentre avec un petit balayage
			reajustements++;
			float nouvelle = balayageLocal(dMin);
			if (nouvelle > 0) {
				restant = nouvelle;
				if (nouvelle < FIN_RECENTRAGE) {
					recentrageAutorise = false;
				}
			} else {
				// pas retrouvé : on est trop près pour l'ultrason, on finit tout droit
				restant = dMin;
				recentrageAutorise = false;
			}
		}

		pince.fermerPince();
		if (!touche) {
			Sound.buzz(); // pinces fermées sans avoir senti le palet
		}
		return touche;
	}

	/**
	 * Ouvre les pinces et avance tout droit jusqu'à ce que le capteur tactile sente le palet,
	 * puis referme. Pas besoin de voir le palet à l'ultrason : sert pour les palets de notre
	 * colonne au début (repris de avancerPlusPrendrePaletAsync de Principal).
	 * @param distanceMaxMm distance max si on ne touche rien
	 * @return true si le palet a été attrapé (false aussi si Échap)
	 */
	public boolean avancerJusquAuPalet(int distanceMaxMm) {
		pince.ouvrirPinceSansAttendre(); // elles s'ouvrent pendant qu'on roule
		float x0 = getX();
		float y0 = getY();
		float cap = getCap();
		avancerAsync(distanceMaxMm);

		boolean touche = false;
		while (estEnMouvement()) {
			if (Button.ESCAPE.isDown()) {
				arret();
				return false;
			}
			if (percept.paletTouche()) {
				touche = true;
				break;
			}
			if (robotDevant()) {
				if (!attendreOuEsquiver()) {
					return false;
				}
				float reste = distanceMaxMm - faitDepuis(x0, y0, cap);
				if (reste < 10 || ligneBlancheEsquive) {
					break;
				}
				avancerAsync(Math.round(reste));
			}
			Delay.msDelay(20);
		}
		arret();

		pince.fermerPince();
		if (!touche) {
			Sound.buzz(); // on a fait la distance max sans sentir de palet
		}
		return touche;
	}


	// ---------- Esquive du robot adverse ----------
	// Un palet n'est plus vu par l'ultrason à moins de 32 cm (il passe sous le capteur). Donc
	// si on voit quelque chose de plus près, c'est l'autre robot, ou un mur, mais avec la
	// boussole on sait où sont les murs. On s'arrête, on lui laisse 4 s pour partir et sinon
	// on le contourne. C'est surveillé dans toutes les lignes droites en marche avant
	// (avancerDe, avancerJusqueLigne, avancerJusquAuPalet, allerPrendrePalet et le dépôt), pas
	// pendant les rotations. Il faut connaître la position du robot pour reconnaître les murs,
	// donc ça ne marche qu'après un départ sur une position R.

	// Plus près que ça (m), c'est un robot. Normalement c'est 32 cm (un palet n'est plus vu
	// en dessous), mais on met une petite marge pour être sûr de ne pas prendre un palet
	// pour un robot.
	static final float DISTANCE_ROBOT = 0.30f;
	static final int ATTENTE_ROBOT_MS = 4000;  // temps qu'on lui laisse pour partir
	static final float MARGE_MUR = 250;        // mm, ce qu'on voit aussi près d'un mur c'est le mur
	// Le contournement : on tourne de 60° et on avance de 15 cm, on se remet droit et on avance
	// de 35 cm, on tourne de -60° et on avance de 10 cm, puis on se remet droit.
	static final int ANGLE_ESQUIVE = 60;
	static final int ESQUIVE_ALLER = 150;
	static final int ESQUIVE_LONGER = 350;
	static final int ESQUIVE_RETOUR = 100;

	private int distanceDemandee = 0;  // longueur (mm) de la ligne droite en cours
	private long robotVuDepuis = -1;   // heure (ms) où on a commencé à voir le robot
	// true si la dernière esquive s'est arrêtée sur la ligne blanche adverse
	private boolean ligneBlancheEsquive = false;

	/**
	 * À appeler en boucle pendant qu'on avance.
	 * @return true si un robot nous bloque : vu à moins de DISTANCE_ROBOT pendant 0,1 s, sur
	 *         notre trajet, et ce n'est pas un mur
	 */
	private boolean robotDevant() {
		if (percept == null || !positionConnue || distanceDemandee <= 0 || pince.enMouvement()) {
			robotVuDepuis = -1;
			return false;
		}
		float d = percept.mesurer();
		// ce qu'il nous reste à rouler : si le robot est plus loin, on ne le touchera pas
		// (+ 10 cm parce que les pinces dépassent devant l'ultrason)
		float reste = distanceDemandee - Math.abs(pilot.getMovementIncrement());
		boolean vu = Perception.mesureValide(d) && d < DISTANCE_ROBOT && d * 1000 < reste + 100
				&& !estUnMur(d);
		if (!vu) {
			robotVuDepuis = -1;
			return false;
		}
		if (robotVuDepuis < 0) {
			robotVuDepuis = System.currentTimeMillis();
		}
		return System.currentTimeMillis() - robotVuDepuis >= 100;
	}

	/** @return true si ce que voit l'ultrason à d mètres devant est un mur (d'après la boussole) */
	private boolean estUnMur(float d) {
		double r = d * 1000 + DISTANCE_AXE_ULTRASON; // en mm depuis l'axe des roues
		double a = Math.toRadians(getCap());
		double x = getX() + r * Math.cos(a);
		double y = getY() + r * Math.sin(a);
		return x < X_MUR_ARRIERE + MARGE_MUR || x > X_MUR_ADVERSE - MARGE_MUR
				|| Math.abs(y) > Y_MUR - MARGE_MUR;
	}

	/**
	 * On s'arrête devant le robot et on attend qu'il parte (ATTENTE_ROBOT_MS au plus). S'il est
	 * encore là au bout de ce temps, on le contourne.
	 * @return false si Échap
	 */
	private boolean attendreOuEsquiver() {
		arret();
		afficher(LIGNE_ACTION, "Robot devant !");
		ligneBlancheEsquive = false;
		long debut = System.currentTimeMillis();
		long libreDepuis = -1;
		while (System.currentTimeMillis() - debut < ATTENTE_ROBOT_MS) {
			if (echapAppuye()) {
				return false;
			}
			float d = percept.mesurer();
			if (Perception.mesureValide(d) && d < DISTANCE_ROBOT) {
				libreDepuis = -1; // il est toujours là
			} else if (libreDepuis < 0) {
				libreDepuis = System.currentTimeMillis();
			} else if (System.currentTimeMillis() - libreDepuis > 300) {
				afficher(LIGNE_ACTION, "");
				return true; // parti depuis 0,3 s : on repart
			}
			Delay.msDelay(20);
		}
		afficher(LIGNE_ACTION, "Esquive");
		return esquiver();
	}

	/**
	 * Contourne le robot puis se remet au cap de départ. La boussole suit tous ces mouvements,
	 * donc après on sait toujours où on est et on peut finir le trajet. On part du côté du
	 * milieu du terrain pour ne pas finir dans un mur.
	 * @return false si Échap
	 */
	private boolean esquiver() {
		float cap = getCap();
		// à gauche du robot, y augmente de cos(cap) : on va à gauche si ça nous rapproche du
		// milieu (y = 0), sinon à droite
		float angle = ANGLE_ESQUIVE;
		if (getY() * Math.cos(Math.toRadians(cap)) > 0) {
			angle = -ANGLE_ESQUIVE;
		}
		if (tournerEtAvancer(cap + angle, ESQUIVE_ALLER) && tournerEtAvancer(cap, ESQUIVE_LONGER)) {
			tournerEtAvancer(cap - angle, ESQUIVE_RETOUR);
		}
		afficher(LIGNE_ACTION, "");
		return !echapAppuye() && orienterVers(cap);
	}

	/**
	 * Un bout de l'esquive : se tourne vers capVise et avance de distanceMm. On s'arrête si on
	 * tombe sur la ligne blanche adverse, pour ne pas rentrer dans l'en-but.
	 * @return false si Échap ou si on est sur la ligne blanche
	 */
	private boolean tournerEtAvancer(float capVise, int distanceMm) {
		if (!orienterVersSansRetouche(capVise)) {
			return false;
		}
		avancerAsync(distanceMm);
		int blancsDeSuite = 0;
		while (estEnMouvement()) {
			if (echapAppuye()) {
				return false;
			}
			if (percept.enButAtteint() && versEnButAdverse()) {
				blancsDeSuite++;
				if (blancsDeSuite >= 2) {
					arret();
					// on est sur la ligne blanche : on en profite pour recaler x
					recalerX(X_LIGNE_ENBUT_ADVERSE
							- DISTANCE_AXE_CAPTEUR_COULEUR * Math.cos(Math.toRadians(getCap())));
					ligneBlancheEsquive = true;
					return false;
				}
			} else {
				blancsDeSuite = 0;
			}
			Delay.msDelay(10);
		}
		return true;
	}

	/** @return la distance (mm) faite dans la direction "cap" depuis le point (x0, y0) */
	private float faitDepuis(float x0, float y0, float cap) {
		double a = Math.toRadians(cap);
		return (float) ((getX() - x0) * Math.cos(a) + (getY() - y0) * Math.sin(a));
	}


	// ---------- Dépôt dans l'en-but adverse ----------
	// Le robot se remet face au Nord, roule jusqu'à la ligne blanche adverse, rentre un peu et
	// lâche le palet. On reprend le palet à la main tout de suite (règle du concours), donc pas
	// de recul : il attend 1 s et il repart.

	static final int DISTANCE_MAX_NORD = 3000; // sécurité si on ne voit pas la ligne (mm)
	// distance faite après la ligne avant de lâcher le palet (mm). Le mur est 30 cm après.
	static final int AVANCE_APRES_LIGNE = 50;
	static final int RECUL_APRES_DEPOT = 150;  // recul (mm) pour ressortir de la ligne (alerte)
	static final int PAUSE_RETRAIT_PALET_MS = 1000; // le temps de reprendre le palet à la main
	// réglage fin du cap vers l'en-but après un scan (°, positif = plus à gauche)
	static final float CORRECTION_CAP_NORD = 0f;

	/** Dépose le palet après un scan. Les pinces restent ouvertes. */
	public void deposerEnButAdverse() {
		deposerEnButAdverse(CORRECTION_CAP_NORD, true);
	}

	/** @return l'angle arrondi avec son signe, par exemple "+5" ou "-12" */
	private static String avecSigne(float angle) {
		int a = Math.round(angle);
		return (a >= 0 ? "+" : "") + a;
	}

	/**
	 * Dépose le palet dans l'en-but adverse. Les pinces restent ouvertes.
	 * @param correctionCap réglage fin du cap vers l'en-but (°, positif = plus à gauche)
	 * @param recalerBoussole true = on recale la boussole sur la ligne blanche ; false = non,
	 *        c'est plus rapide (palet 1, la boussole est encore juste)
	 */
	public void deposerEnButAdverse(float correctionCap, boolean recalerBoussole) {
		dernierEcartRecalage = Float.NaN;
		// 1. face au Nord en un seul pivot, en compensant le palet qui frotte
		if (!orienterAvecPalet(NORD + correctionCap)) {
			return;
		}

		// 2. tout droit jusqu'à la ligne blanche adverse
		avancerAsync(DISTANCE_MAX_NORD);
		int blancsDeSuite = 0;
		boolean ligneVue = false;
		boolean xDejaRecale = false; // l'esquive a déjà recalé x sur la ligne
		float parcouruALaLigne = 0;  // distance roulée (mm) quand on a vu la ligne
		while (estEnMouvement()) {
			if (echapAppuye()) {
				return;
			}
			if (percept.enButAtteint()) {
				blancsDeSuite++;
				if (blancsDeSuite >= 2) { // 2 mesures de suite, pour ignorer un reflet
					ligneVue = true;
					parcouruALaLigne = Math.abs(pilot.getMovementIncrement());
					break;
				}
			} else {
				blancsDeSuite = 0;
			}
			if (robotDevant()) {
				if (!attendreOuEsquiver()) {
					return;
				}
				if (ligneBlancheEsquive) { // l'esquive nous a amenés sur la ligne
					ligneVue = true;
					xDejaRecale = true;
					break;
				}
				blancsDeSuite = 0;
				avancerAsync(DISTANCE_MAX_NORD);
			}
			Delay.msDelay(10);
		}
		arret();
		if (!ligneVue) {
			// 3 m sans voir la ligne : on ne lâche pas le palet n'importe où
			afficher(LIGNE_ACTION, "Ligne pas vue");
			Sound.buzz();
			return;
		}
		// La ligne blanche est un repère sûr pour x : quand le capteur l'a vue, l'axe des roues
		// était 10 cm avant. On ajoute ce qu'on a roulé en freinant.
		if (!xDejaRecale) {
			float depassement = Math.max(0, Math.abs(pilot.getMovementIncrement()) - parcouruALaLigne);
			recalerX(X_LIGNE_ENBUT_ADVERSE - DISTANCE_AXE_CAPTEUR_COULEUR + depassement);
		}

		// 2b. la ligne blanche est pile Est-Ouest : on recale la boussole dessus (seulement si
		//     on connaît la position et qu'on n'est pas trop près d'un mur du côté)
		if (recalerBoussole && RECALER_BOUSSOLE_SUR_LIGNES && positionConnue
				&& Math.abs(getY()) < Y_MAX_RECALAGE) {
			recalerBoussoleSurLigne(NORD, true);
			if (echapAppuye()) {
				return;
			}
		}

		// 3. on rentre un peu dans l'en-but (pas de surveillance du robot ici : l'ultrason voit
		//    le mur du fond)
		avancerAsync(AVANCE_APRES_LIGNE);
		if (!attendreSansEchap()) {
			return;
		}

		// 4. on lâche le palet (pinces complètement ouvertes) et on attend 1 s qu'on le reprenne
		pince.ouvrirPince();
		afficher(LIGNE_ACTION, "Reprenez palet !");
		Delay.msDelay(PAUSE_RETRAIT_PALET_MS);
	}


	// ---------- Pour Qualif ----------
	// Qualif enchaîne des lignes droites et des virages à l'aveugle, sans surveiller les lignes
	// ni les robots. Ses angles ont été réglés quand ECARTEMENT_ROUES valait encore 130 : le
	// robot tournait alors un peu trop (130 / 126,2, environ 3 %). On garde ce rapport pour
	// qu'il fasse les mêmes virages qu'aux essais.

	// vitesse des lignes droites de Qualif (85 % de la vitesse max)
	static final double PART_VITESSE_QUALIF = 0.85;
	// écartement des roues (mm) avec lequel les angles de Qualif ont été réglés
	static final double ECARTEMENT_REGLAGE_QUALIF = 130;

	/** Met la vitesse des lignes droites de Qualif. */
	public void vitesseRapide() {
		setVitesse(PART_VITESSE_QUALIF);
	}

	/** Avance de "distance" mm (négatif = recule) et attend la fin. */
	public void avancer2(int distance) {
		pilot.travel(distance);
	}

	/** Tourne de "angle" degrés par le chemin le plus court (190° devient -170°) et attend la
	 *  fin. */
	public void tournerAngle2(float angle) {
		pilot.rotate(Math.round(normaliser(angle) * ECARTEMENT_REGLAGE_QUALIF / ECARTEMENT_ROUES));
	}
}
