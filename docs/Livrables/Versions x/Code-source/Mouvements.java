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
import lejos.robotics.navigation.Navigator;
import lejos.robotics.navigation.Pose;
import lejos.utility.Delay;

/**
 * Tous les déplacements du robot : la boussole (odométrie), avancer et tourner, les lignes,
 * le scan pour trouver un palet, la prise et le dépôt.
 * Les pinces sont dans MouvPince et les capteurs dans Perception.
 */
public class Mouvements extends java.lang.Object {

	private DifferentialPilot pilot;
	private OdometryPoseProvider poseProvider;
	private Navigator nav;
	private MouvPince pince;
	private Perception percept;

	private EV3LargeRegulatedMotor roueG;
	private EV3LargeRegulatedMotor roueD;

	// Correction du diamètre des roues (mm) pour que le robot roule droit. Réglée avec
	// TestLigneDroite : s'il tire à droite on augmente, à gauche on diminue.
	public static final double CORRECTION_ROUES = 0.46;

	/** Le robot complet (roues, pinces et capteurs). */
	@SuppressWarnings("deprecation")
	public Mouvements(MouvPince pince, Perception percept) {
		this.pince = pince;
		this.percept = percept;
		roueG = new EV3LargeRegulatedMotor(MotorPort.B);
		roueD = new EV3LargeRegulatedMotor(MotorPort.C);
		roueG.setStallThreshold(10, 2000);
		roueD.setStallThreshold(10, 2000);

		// roues de 56 mm un peu corrigées pour rouler droit, écartement de 130 mm
		pilot = new DifferentialPilot(56 + CORRECTION_ROUES / 2, 56 - CORRECTION_ROUES / 2, 130,
				roueG, roueD, false);
		pilot.setLinearSpeed(VITESSE_NORMALE);
		pilot.setAngularSpeed(80);

		// boussole (odométrie) et navigateur
		poseProvider = new OdometryPoseProvider(pilot);
		nav = new Navigator(pilot, poseProvider);
		definirPosition(0, 0, NORD);
	}

	/** Juste les roues, sans pinces ni capteurs (pour les programmes de test). */
	public Mouvements() {
		this(null, null);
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

	/** Envoie le robot vers le point (x, y) en mm avec le Navigator. */
	public void allerVers(double x, double y) {
		nav.goTo((float) x, (float) y);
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

	/** Recale toute la position si le capteur couleur est sur du noir. */
	public void recalagePosition(float vraiX, float vraiY, float vraiAngle) {
		if (percept.identification().equals("Noir")) {
			definirPosition(vraiX, vraiY, vraiAngle);
			Sound.beep();
		}
	}

	// ---------- Terrain (en mm) ----------
	// x : vers l'en-but adverse, 0 sur notre ligne blanche et 2400 sur la ligne blanche adverse.
	// y : vers la gauche, 0 sur la ligne noire du milieu.

	public static final float X_LIGNE_ENBUT_ADVERSE = 2400;
	public static final float ECART_COLONNES = 500; // entre deux colonnes de palets

	// Zone où on va chercher les palets : le scan ignore ce qu'il voit en dehors (murs, palets
	// déjà dans un en-but). 20 cm de marge avec les murs des côtés.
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

	// ---------- Vitesses ----------

	public static final double VITESSE_NORMALE = 500;   // mm/s
	public static final double PART_VITESSE_MAX = 0.85; // vitesse rapide : 85 % du max

	// si > 0, on roule toujours à cette vitesse (mm/s) dans toutes les lignes droites
	private double vitesseFixe = 0;

	/** Roule toujours à la même vitesse (mm/s) dans toutes les lignes droites. */
	public void setVitesseFixe(double vitesse) {
		vitesseFixe = vitesse;
		vitesseNormale();
	}

	/** Met la vitesse rapide (ou la vitesse fixe s'il y en a une). */
	public void vitesseRapide() {
		if (vitesseFixe > 0) {
			pilot.setLinearSpeed(vitesseFixe);
			return;
		}
		pilot.setLinearSpeed(PART_VITESSE_MAX * pilot.getMaxLinearSpeed());
	}

	/** Met la vitesse normale (ou la vitesse fixe s'il y en a une). */
	public void vitesseNormale() {
		if (vitesseFixe > 0) {
			pilot.setLinearSpeed(vitesseFixe);
			return;
		}
		pilot.setLinearSpeed(VITESSE_NORMALE);
	}

	// ---------- Mouvements de base ----------

	public DifferentialPilot getPilot() {
		return this.pilot;
	}

	public void avancer() {
		pilot.forward();
	}

	/** Lance une ligne droite de "distance" mm (négatif = recule) sans attendre la fin. */
	public void avancerAsync(int distance) {
		pilot.travel(distance, true);
	}

	public void reculer() {
		pilot.backward();
	}

	/** Arrête le robot tout de suite (ligne vue, palet touché, Échap...). */
	public void arret() {
		nav.stop();
		pilot.stop();
	}
	/** Avance de "distance" mm (négatif = recule) et attend la fin. */
	public void avancer2(int distance) {
		pilot.travel(distance);
	}

	/** Tourne de "angle" degrés par le chemin le plus court (190° devient -170°) et attend la
	 *  fin. */
	public void tournerAngle2(float angle) {
		pilot.rotate(Math.round(normaliser(angle)));
	}

	/** Tourne de "angle" degrés tel quel, sans le ramener entre -180 et 180° (pour forcer plus
	 *  de 180°, par exemple 190°), et attend la fin. */
	public void tournerAngleBrut(int angle) {
		pilot.rotate(angle);
	}

	/** Tourne sur place de "angle" degrés (positif = à gauche) sans attendre la fin. */
	public void tournerAngle(int angle) {
		pilot.rotate(angle, true);
	}

	public boolean estEnMouvement() {
		return pilot.isMoving() || nav.isMoving();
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
	 * Avance tout droit de distanceMm (négatif = recule) et attend la fin.
	 * @param rapide true = vitesse rapide, false = vitesse normale
	 * @return false si Échap
	 */
	public boolean avancerDe(int distanceMm, boolean rapide) {
		if (rapide) {
			vitesseRapide();
		} else {
			vitesseNormale();
		}
		avancerAsync(distanceMm);
		boolean ok = attendreSansEchap();
		vitesseNormale();
		return ok;
	}

	/**
	 * Se tourne vers un cap avec un palet dans les pinces, toujours par la droite. Le palet
	 * frotte par terre, les roues glissent et le robot tourne moins que prévu sans que la
	 * boussole le voie. Donc on tourne "correction" degrés de plus, puis on dit à la boussole
	 * qu'on est au bon cap.
	 * @return false si Échap
	 */
	public boolean demiTourVers(float capVise, float correction) {
		float versLaDroite = getCap() - capVise;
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
		return avancerDe(Math.round((float) Math.hypot(dx, dy)), true);
	}

	// seDecaler : on part en diagonale à 45° sur 30 cm (environ 21 cm sur le côté)
	static final int DECALAGE_ANGLE = 45;
	static final int DECALAGE_DISTANCE = 300;

	/**
	 * Se décale sur le côté en diagonale puis se remet face au Nord (pour passer à côté de nos
	 * palets avec le 1er palet).
	 * @param droite true = vers la droite
	 * @return false si Échap
	 */
	public boolean seDecaler(boolean droite) {
		LCD.drawString("Decalage... ", 0, 3);
		float capDiagonale = droite ? NORD - DECALAGE_ANGLE : NORD + DECALAGE_ANGLE;
		if (!orienterVersSansRetouche(capDiagonale)) {
			return false;
		}
		if (!avancerDe(DECALAGE_DISTANCE, false)) {
			return false;
		}
		return orienterVersSansRetouche(NORD);
	}

	// ---------- Lignes ----------

	/**
	 * Avance tout droit jusqu'à voir une ligne de couleur (2 mesures de suite, pour ne pas
	 * s'arrêter sur un reflet).
	 * @param distanceMaxMm on s'arrête après cette distance même sans ligne
	 * @return true si la ligne a été vue
	 */
	public boolean avancerJusqueLigne(int distanceMaxMm) {
		LCD.drawString("Vers ligne... ", 0, 3);
		vitesseNormale();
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
			Delay.msDelay(10);
		}
		arret();
		if (!ligneVue) {
			LCD.drawString("Ligne pas vue ", 0, 3);
			Sound.buzz();
		}
		return ligneVue;
	}

	// ---------- Recaler la boussole sur une ligne ----------
	// Quand le capteur couleur est sur une ligne droite du terrain, le robot pivote de gauche à
	// droite. Le capteur (10 cm devant les roues) voit la ligne sur une plage d'angles
	// symétrique autour de la perpendiculaire à la ligne. Le milieu de la plage c'est donc la
	// vraie perpendiculaire, et on connaît son cap : on corrige la boussole avec.

	static final boolean RECALER_BOUSSOLE_SUR_LIGNES = true;
	static final int BALAYAGE_RECALAGE = 90;            // demi-angle du balayage (°)
	static final double VITESSE_ROTATION_RECALAGE = 90; // °/s
	// une plage plus petite que ça (°) : on n'a vu qu'un bout de la ligne, on ne recale pas
	static final float PLAGE_MIN_RECALAGE = 40;
	// pas de recalage sur la ligne blanche trop près d'un mur du côté
	static final float Y_MAX_RECALAGE = 750;

	/**
	 * Recale la boussole sur la ligne que le capteur couleur vient de voir.
	 * @param capPerpendiculaire cap de la perpendiculaire à la ligne, dans le sens où on
	 *        roulait (NORD pour la ligne blanche adverse)
	 * @param blanche true = ligne blanche, false = ligne de couleur
	 * @return true si c'est recalé (le robot est alors face à capPerpendiculaire), false si la
	 *         ligne n'a pas été bien vue (on revient au cap de départ) ou si Échap
	 */
	public boolean recalerBoussoleSurLigne(float capPerpendiculaire, boolean blanche) {
		if (!RECALER_BOUSSOLE_SUR_LIGNES) {
			return false;
		}
		LCD.drawString("Recalage cap... ", 0, 3);
		double vitesseRotation = pilot.getAngularSpeed();
		pilot.setAngularSpeed(VITESSE_ROTATION_RECALAGE);
		float capDepart = getCap();

		// 1. on se met à gauche
		tournerAngle(BALAYAGE_RECALAGE);
		if (!attendreSansEchap()) {
			pilot.setAngularSpeed(vitesseRotation);
			return false;
		}
		Delay.msDelay(50);
		float capDebutBalayage = getCap();

		// 2. on balaye vers la droite en notant où le capteur voit la ligne (2 mesures de suite)
		float premier = Float.NaN; // début de la plage
		float dernier = Float.NaN; // fin de la plage
		float capPrecedent = capDebutBalayage;
		int deSuite = 0;
		tournerAngle(-2 * BALAYAGE_RECALAGE);
		while (estEnMouvement()) {
			if (echapAppuye()) {
				pilot.setAngularSpeed(vitesseRotation);
				return false;
			}
			float cap = getCap();
			boolean surLaLigne = blanche ? percept.enbutAteint() : percept.surLigne();
			if (surLaLigne) {
				deSuite++;
				if (deSuite == 2 && Float.isNaN(premier)) {
					premier = capPrecedent;
				}
				if (deSuite >= 2) {
					dernier = cap;
				}
			} else {
				deSuite = 0;
			}
			capPrecedent = cap;
			Delay.msDelay(5);
		}
		Delay.msDelay(50);
		float capFinBalayage = getCap();
		pilot.setAngularSpeed(vitesseRotation);

		// 3. il faut la plage entière (pas coupée à un bout) et assez large, sinon on ne touche
		//    pas à la boussole
		boolean plageEntiere = !Float.isNaN(premier)
				&& Math.abs(normaliser(premier - capDebutBalayage)) > 3
				&& Math.abs(normaliser(capFinBalayage - dernier)) > 3
				&& Math.abs(normaliser(premier - dernier)) >= PLAGE_MIN_RECALAGE;
		if (!plageEntiere) {
			LCD.drawString("Recalage rate ", 0, 3);
			Sound.buzz();
			orienterVers(capDepart);
			return false;
		}

		// 4. le milieu de la plage c'est la vraie perpendiculaire : on corrige la boussole et on
		//    se met face à elle
		float milieu = premier + normaliser(dernier - premier) / 2;
		float ecart = normaliser(capPerpendiculaire - milieu);
		definirPosition(getX(), getY(), normaliser(getCap() + ecart));
		LCD.drawString("Cap corrige " + Math.round(ecart) + " ", 0, 4);
		Sound.twoBeeps();

		return orienterVers(capPerpendiculaire);
	}

	// ---------- Scan et visée du palet ----------

	// Correction (°) ajoutée à l'angle trouvé par le scan (positif = plus à gauche). Le robot
	// tourne pendant la mesure, donc il voit le palet un peu trop à droite.
	public static final float CORRECTION_ANGLE = 10f;
	// demi-angle (°) du petit balayage pour se recentrer sur un palet
	public static final int BALAYAGE_EN_AVANCANT = 20;

	/**
	 * Fait un tour complet en mesurant les distances, trouve le palet le plus proche et se
	 * tourne vers lui. Les mesures sont aussi écrites dans Releves1.txt sur la brique.
	 * @return la distance du palet en mètres, ou -1 si rien n'a été trouvé
	 */
	public float relevesEtViserPalet() throws IOException {
		List<Float> liste = new ArrayList<>();
		List<Float> caps = new ArrayList<>();

		percept.allumer();
		tournerAngle(-360);
		Delay.msDelay(20);

		while (estEnMouvement()) {
			liste.add(percept.mesurer());
			caps.add(getCap());
			Delay.msDelay(30);
		}
		arret();
		Delay.msDelay(200);
		float capFinal = getCap();
		float xRobot = getX();
		float yRobot = getY();
		int ignores = 0;

		if (liste.size() < 10) {
			System.out.println("Erreur: trop peu de mesures");
			return -1;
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
		float seuilSaut = 0.15f;
		float distMaxPalet = 1.20f;
		int largeurMaxPalet = n / 4;

		int meilleurIndex = -1;
		float meilleureDistance = distMaxPalet;
		float meilleurCap = 0;

		int i = 0;
		while (i < n) {
			float curr = propres.get(i);
			float prev1 = propres.get((i - 1 + n) % n);
			float prev2 = propres.get((i - 2 + n) % n);

			boolean saut1 = (prev1 > 0) && ((prev1 - curr) >= seuilSaut);
			boolean saut2 = (prev2 > 0) && ((prev2 - curr) >= seuilSaut) && (prev1 > curr);
			boolean apresPerte = (prev1 < 0) || (prev2 < 0);

			if (curr > 0 && curr <= distMaxPalet && (saut1 || saut2 || apresPerte)) {
				float minDansCreux = curr;
				boolean sortieTrouvee = false;
				int pas = 1;

				while (pas <= largeurMaxPalet) {
					int idx = (i + pas) % n;
					float val = propres.get(idx);

					if (val < 0 || (val - minDansCreux) >= seuilSaut) {
						sortieTrouvee = true;
						break;
					}
					if (val < minDansCreux) {
						minDansCreux = val;
					}
					pas++;
				}

				if (sortieTrouvee && minDansCreux < meilleureDistance) {
					float capEntree = caps.get(i);
					float capSortie = caps.get((i + pas - 1) % n);
					float capMilieu = capEntree + normaliser(capSortie - capEntree) / 2;

					if (!filtrerHorsTerrain || dansZoneDeJeu(xRobot, yRobot,
							capMilieu + CORRECTION_ANGLE, minDansCreux)) {
						meilleureDistance = minDansCreux;
						meilleurIndex = (i + (pas - 1) / 2) % n;
						meilleurCap = capMilieu;
					} else {
						ignores++;
					}
				}
				i += pas;
			} else {
				i++;
			}
		}

		if (filtrerHorsTerrain) {
			System.out.println("Hors terrain ignores: " + ignores);
		}
		if (meilleurIndex == -1) {
			System.out.println("Aucun palet detecte");
			return -1;
		}

		// 3. on se tourne vers le palet le plus proche
		float angleBrut = normaliser(meilleurCap - capFinal + CORRECTION_ANGLE);
		int angleVersPalet = Math.round(angleBrut);

		System.out.println("Plus proche: " + (int) (meilleureDistance * 100) + " cm");
		System.out.println("Angle: " + angleVersPalet + " deg");

		double rCible = meilleureDistance * 1000 + DISTANCE_AXE_ULTRASON;
		double aCible = Math.toRadians(meilleurCap + CORRECTION_ANGLE);
		LCD.drawString("Cible x" + (int) (xRobot + rCible * Math.cos(aCible))
				+ " y" + (int) (yRobot + rCible * Math.sin(aCible)) + " ", 0, 6);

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
	 * Petit balayage lent de -amplitude à +amplitude puis retour, pour se remettre pile en
	 * face du palet. On cherche le milieu du palet à l'aller et au retour et on fait la
	 * moyenne : le retard du capteur décale l'aller d'un côté et le retour de l'autre.
	 * @return la nouvelle distance du palet (m), ou -1 si on ne l'a pas retrouvé
	 */
	public float balayageLocal(int amplitude, float distanceAttendue) {
		double vitesseNormale = pilot.getAngularSpeed();
		pilot.setAngularSpeed(30);

		float capDepart = getCap();

		// 1. on se met à droite
		tournerAngle(-amplitude);
		attendreSansEchap();

		// 2. aller (de droite à gauche) puis retour (de gauche à droite)
		List<Float> distAller = new ArrayList<>();
		List<Float> capsAller = new ArrayList<>();
		balayer(2 * amplitude, distAller, capsAller);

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
			tournerAngle(Math.round(normaliser(capDepart - capActuel)));
			attendreSansEchap();
			pilot.setAngularSpeed(vitesseNormale);
			return -1;
		}

		// 3. on se tourne vers le milieu du palet
		int correction = Math.round(normaliser(capCible - capDepart));
		tournerAngle(Math.round(normaliser(capCible - capActuel)));
		attendreSansEchap();
		pilot.setAngularSpeed(vitesseNormale);

		float d = percept.mesureFiable();
		LCD.drawString("Corr " + correction + "deg " + (int) (d * 100) + "cm ", 0, 4);
		return d;
	}

	/** Tourne sur place jusqu'à voir quelque chose à moins de 40 cm et s'arrête face à lui. */
	public void chercherPalet() {
		tournerAngle(3600);
		boolean cibleTrouvee = false;

		while (estEnMouvement() && !cibleTrouvee) {
			float distance = percept.mesurer();
			if (distance > 0 && distance < 0.40f) {
				arret();
				cibleTrouvee = true;
				Sound.twoBeeps();
			}
		}
	}

	// ---------- Prise du palet ----------

	public static final boolean RECENTRAGE_EN_AVANCANT = true;
	public static final float SEUIL_HAUSSE = 0.05f; // hausse (m) qui veut dire qu'on n'est plus en face
	// à moins de ça (m) du palet on ne se recentre plus : il passe sous l'ultrason
	public static final float FIN_RECENTRAGE = 0.32f;
	public static final int MAX_REAJUSTEMENTS = 3;

	private boolean alerteLigneBlanche = false;

	/** @return true si le dernier allerPrendrePalet s'est arrêté sur la ligne blanche adverse */
	public boolean alerteLigneBlanche() {
		return alerteLigneBlanche;
	}

	/** @return true si on roule vers l'en-but adverse : vers le Nord, et dans la moitié adverse
	 *  du terrain si on connaît la position */
	private boolean versEnButAdverse() {
		boolean versLeNord = Math.abs(normaliser(getCap() - NORD)) < 90;
		boolean moitieAdverse = !positionConnue || getX() > X_LIGNE_ENBUT_ADVERSE / 2;
		return versLeNord && moitieAdverse;
	}

	/**
	 * Ouvre les pinces, avance vers le palet et referme dès que le capteur tactile est enfoncé.
	 * En route la distance doit baisser : si elle remonte d'un coup, on se recentre avec
	 * balayageLocal. Si on arrive sur la ligne blanche adverse en allant vers le Nord : alerte,
	 * on recule et on ne prend rien.
	 * @param distanceM distance du palet en mètres (trouvée par le scan)
	 * @return true si le palet a été attrapé
	 */
	public boolean allerPrendrePalet(float distanceM) {
		alerteLigneBlanche = false;
		LCD.drawString("Ouverture pinces", 0, 3);
		pince.ouvrirPinceSansAttendre();

		boolean touche = false;
		int reajustements = 0;
		float restant = distanceM;
		boolean recentrageAutorise = RECENTRAGE_EN_AVANCANT && distanceM > FIN_RECENTRAGE;

		while (true) {
			LCD.drawString("Avance... ", 0, 3);
			vitesseRapide();
			avancerAsync((int) (restant * 1000 + 150));

			float dMin = Float.MAX_VALUE;
			float parcouruAuMin = 0;
			int anomalies = 0;
			boolean decale = false;
			int blancsDeSuite = 0;
			boolean alerte = false;

			while (estEnMouvement()) {
				if (percept.paletTouche()) {
					touche = true;
					break;
				}
				// ligne blanche adverse en allant vers le Nord : on ne rentre pas dans l'en-but
				if (percept.enbutAteint() && versEnButAdverse()) {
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

				float estimee = (dMin == Float.MAX_VALUE)
						? restant - parcouru
						: dMin - (parcouru - parcouruAuMin);
				if (estimee < FIN_RECENTRAGE) {
					recentrageAutorise = false;
				}
				boolean surveiller = recentrageAutorise && reajustements < MAX_REAJUSTEMENTS;

				if (Perception.mesureValide(d) && d <= dMin) {
					dMin = d;
					parcouruAuMin = parcouru;
					anomalies = 0;
				} else if (surveiller && dMin != Float.MAX_VALUE
						&& (!Perception.mesureValide(d) || d > dMin + SEUIL_HAUSSE)) {
					anomalies++;
					if (anomalies >= 2) {
						decale = true;
						break;
					}
				} else {
					anomalies = 0;
				}
				Delay.msDelay(20);
			}
			arret();

			if (alerte) {
				alerteLigneBlanche = true;
				LCD.drawString("ALERTE en-but ! ", 0, 3);
				Sound.buzz();
				recalerX(X_LIGNE_ENBUT_ADVERSE
						- DISTANCE_AXE_CAPTEUR_COULEUR * Math.cos(Math.toRadians(getCap())));
				avancerAsync(-RECUL_APRES_DEPOT);
				attendreSansEchap();
				break;
			}

			if (touche || !decale) {
				break;
			}

			// plus en face : on se recentre avec un petit balayage
			reajustements++;
			Sound.beep();
			LCD.drawString("Reajuste " + reajustements + " +-" + BALAYAGE_EN_AVANCANT + " ", 0, 3);
			float nouvelle = balayageLocal(BALAYAGE_EN_AVANCANT, dMin);
			if (nouvelle > 0) {
				restant = nouvelle;
				if (nouvelle < FIN_RECENTRAGE) {
					recentrageAutorise = false;
				}
			} else {
				restant = dMin;
				recentrageAutorise = false;
			}
		}

		LCD.drawString("Fermeture pinces", 0, 3);
		pince.fermerPince();
		if (touche) {
			Sound.beepSequenceUp();
		} else {
			Sound.buzz();
		}
		return touche;
	}

	/**
	 * Ouvre les pinces et avance tout droit jusqu'à ce que le capteur tactile sente le palet,
	 * puis referme (pour les palets trop près pour l'ultrason).
	 * @return true si le palet a été attrapé
	 */
	public boolean avancerJusquAuPalet(int distanceMaxMm) {
		LCD.drawString("Ouverture pinces", 0, 3);
		pince.ouvrirPinceSansAttendre();

		vitesseRapide();
		LCD.drawString("Vers palet... ", 0, 3);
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
			Delay.msDelay(20);
		}
		arret();

		LCD.drawString("Fermeture pinces", 0, 3);
		pince.fermerPince();
		if (touche) {
			Sound.beepSequenceUp();
		} else {
			Sound.buzz();
		}
		return touche;
	}

	// ---------- Dépôt dans l'en-but adverse ----------

	static final int DISTANCE_MAX_NORD = 3000;       // sécurité si on ne voit pas la ligne (mm)
	static final int AVANCE_APRES_LIGNE = 50;        // distance faite après la ligne avant de lâcher (mm)
	static final int RECUL_APRES_DEPOT = 150;        // recul (mm) pour ressortir de la ligne (alerte)
	static final int PAUSE_RETRAIT_PALET_MS = 1000;  // le temps de reprendre le palet à la main
	static final float CORRECTION_CAP_NORD = -2f;    // réglage fin du cap vers l'en-but (°)
	static final double ACCELERATION_DEPART = 300;   // départ en douceur (mm/s²)
	static final int DISTANCE_DEPART_DOUX = 150;     // distance (mm) faite en douceur au départ

	/** Dépose le palet et referme les pinces. */
	public void deposerEnButAdverse() {
		deposerEnButAdverse(true);
	}

	/** Dépose le palet (refermerPinces = true pour refermer les pinces après). */
	public void deposerEnButAdverse(boolean refermerPinces) {
		deposerEnButAdverse(refermerPinces, CORRECTION_CAP_NORD);
	}

	/**
	 * Se met face au Nord, roule jusqu'à la ligne blanche adverse, recale la position et la
	 * boussole dessus, rentre un peu dans l'en-but et lâche le palet.
	 * @param refermerPinces true = on referme les pinces après le dépôt
	 * @param correctionCap réglage fin du cap vers l'en-but (°, positif = plus à gauche)
	 */
	public void deposerEnButAdverse(boolean refermerPinces, float correctionCap) {
		// 1. face au Nord
		LCD.drawString("Cap Nord... ", 0, 3);
		if (!orienterVers(NORD + correctionCap)) {
			return;
		}

		// 2. tout droit jusqu'à la ligne blanche, en démarrant en douceur pour ne pas patiner
		LCD.drawString("Vers en-but... ", 0, 3);
		vitesseRapide();
		double accelerationNormale = pilot.getLinearAcceleration();
		pilot.setLinearAcceleration(ACCELERATION_DEPART);
		boolean departDoux = true;
		avancerAsync(DISTANCE_MAX_NORD);
		int blancsDeSuite = 0;
		boolean ligneVue = false;
		float parcouruALaLigne = 0;
		while (estEnMouvement()) {
			if (echapAppuye()) {
				pilot.setLinearAcceleration(accelerationNormale);
				return;
			}
			if (departDoux && Math.abs(pilot.getMovementIncrement()) > DISTANCE_DEPART_DOUX) {
				pilot.setLinearAcceleration(accelerationNormale);
				departDoux = false;
			}
			if (percept.enbutAteint()) {
				blancsDeSuite++;
				if (blancsDeSuite >= 2) {
					ligneVue = true;
					parcouruALaLigne = Math.abs(pilot.getMovementIncrement());
					break;
				}
			} else {
				blancsDeSuite = 0;
			}
			Delay.msDelay(10);
		}
		arret();
		pilot.setLinearAcceleration(accelerationNormale);
		if (!ligneVue) {
			LCD.drawString("Ligne pas vue ", 0, 3);
			Sound.buzz();
			return;
		}
		Sound.beep();

		// la ligne blanche est un repère sûr : on recale x, puis la boussole dessus
		float depassement = Math.max(0, Math.abs(pilot.getMovementIncrement()) - parcouruALaLigne);
		recalerX(X_LIGNE_ENBUT_ADVERSE - DISTANCE_AXE_CAPTEUR_COULEUR + depassement);

		if (RECALER_BOUSSOLE_SUR_LIGNES && positionConnue && Math.abs(getY()) < Y_MAX_RECALAGE) {
			recalerBoussoleSurLigne(NORD, true);
			if (echapAppuye()) {
				return;
			}
		}

		// 3. on rentre un peu dans l'en-but et on lâche le palet
		avancerAsync(AVANCE_APRES_LIGNE);
		if (!attendreSansEchap()) {
			return;
		}

		LCD.drawString("Depot ", 0, 3);
		pince.ouvrirPince();
		LCD.drawString("Reprenez palet !", 0, 3);
		Delay.msDelay(PAUSE_RETRAIT_PALET_MS);

		// 4. on referme les pinces si on l'a demandé
		if (refermerPinces) {
			LCD.drawString("Fermeture pinces", 0, 3);
			pince.fermerPince();
		}
	}
}
