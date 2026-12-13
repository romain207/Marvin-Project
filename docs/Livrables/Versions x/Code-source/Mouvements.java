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
 * Gère tous les déplacements de Pixou : odométrie, navigation, recalage sur lignes,
 * scan/visée, prise et dépôt des palets.
 */
public class Mouvements extends java.lang.Object {

	private DifferentialPilot pilot;
	private OdometryPoseProvider poseProvider;
	private Navigator nav;
	private MouvPince pince;
	private Perception percept;

	private EV3LargeRegulatedMotor roueG;
	private EV3LargeRegulatedMotor roueD;

	/** Correction du diamètre des roues (mm) pour rouler droit : augmenter si le robot tire à droite. */
	public static final double CORRECTION_ROUES = 0.46;

	/** Constructeur complet (roues, pinces et capteurs) pour le programme principal. */
	@SuppressWarnings("deprecation")
	public Mouvements(MouvPince pince, Perception percept) {
		this.pince = pince;
		this.percept = percept;
		roueG = new EV3LargeRegulatedMotor(MotorPort.B);
		roueD = new EV3LargeRegulatedMotor(MotorPort.C);
		roueG.setStallThreshold(10, 2000);
		roueD.setStallThreshold(10, 2000);

		// Roues de 56 mm (ajustées) et écartement de 130 mm
		pilot = new DifferentialPilot(56 + CORRECTION_ROUES / 2, 56 - CORRECTION_ROUES / 2, 130,
				roueG, roueD, false);
		pilot.setLinearSpeed(VITESSE_NORMALE);
		pilot.setAngularSpeed(80);

		poseProvider = new OdometryPoseProvider(pilot);
		nav = new Navigator(pilot, poseProvider);
		definirPosition(0, 0, NORD);
	}

	/** Constructeur sans capteurs ni pinces pour les programmes de test de déplacement. */
	public Mouvements() {
		this(null, null);
	}

	// ===================== BOUSSOLE ET POSITION =====================
	// Nord (0°) = face à l'en-but adverse ; angle positif = vers la gauche.

	public static final float NORD = 0f;
	public static final float OUEST = 90f;
	public static final float SUD = 180f;
	public static final float EST = -90f;

	/** Indique si la position sur le terrain est connue (autorise le recalage sur ligne blanche). */
	private boolean positionConnue = false;

	public void allerVers(double x, double y) {
		nav.goTo((float) x, (float) y);
	}

	public void definirPosition(double x, double y, double angle) {
		poseProvider.setPose(new Pose((float) x, (float) y, (float) angle));
	}

	/** Initialise la position connue sur une base de départ R face à l'en-but adverse. */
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

	public float getCap() {
		return poseProvider.getPose().getHeading();
	}

	/** Ramène un angle dans l'intervalle [-180, 180]. */
	public static float normaliser(float angle) {
		while (angle < -180f) angle += 360f;
		while (angle > 180f) angle -= 360f;
		return angle;
	}

	/** Recale uniquement la coordonnée X (mm) sur un repère sûr. */
	public void recalerX(double x) {
		Delay.msDelay(100);
		definirPosition(x, getY(), getCap());
	}

	/** Recale uniquement la coordonnée Y (mm) sur un repère sûr. */
	public void recalerY(double y) {
		Delay.msDelay(100);
		definirPosition(getX(), y, getCap());
	}

	/** Recale toute la position si le capteur couleur détecte du noir. */
	public void recalagePosition(float vraiX, float vraiY, float vraiAngle) {
		if (percept.identification().equals("Noir")) {
			definirPosition(vraiX, vraiY, vraiAngle);
			Sound.beep();
		}
	}

	// ===================== TERRAIN (en mm) =====================
	// x : 0 (notre ligne blanche) -> 2400 (ligne blanche adverse) ; y : vers la gauche (0 au centre).

	public static final float X_LIGNE_ENBUT_ADVERSE = 2400;
	public static final float ECART_COLONNES = 500;

	/** Limites de la zone de jeu (hors en-buts et avec marge de 20 cm par rapport aux murs). */
	public static final float X_MIN_ZONE_JEU = 100;
	public static final float X_MAX_ZONE_JEU = 2300;
	public static final float Y_MAX_ZONE_JEU = 800;

	/** Distance (mm) entre l'axe des roues et les capteurs situés à l'avant. */
	public static final float DISTANCE_AXE_ULTRASON = 100;
	static final int DISTANCE_AXE_CAPTEUR_COULEUR = 100;

	private boolean filtrerHorsTerrain = false;

	public void setFiltrerHorsTerrain(boolean filtrer) {
		this.filtrerHorsTerrain = filtrer;
	}

	/** Vérifie si un obstacle détecté se trouve bien dans la zone de jeu (ni mur, ni en-but). */
	private boolean dansZoneDeJeu(float xRobot, float yRobot, float cap, float distance) {
		double r = distance * 1000 + DISTANCE_AXE_ULTRASON;
		double a = Math.toRadians(cap);
		double x = xRobot + r * Math.cos(a);
		double y = yRobot + r * Math.sin(a);
		return x > X_MIN_ZONE_JEU && x < X_MAX_ZONE_JEU && Math.abs(y) < Y_MAX_ZONE_JEU;
	}

	// ===================== VITESSES =====================

	public static final double VITESSE_NORMALE = 500;
	public static final double PART_VITESSE_MAX = 0.85;

	/** Si > 0, impose une vitesse constante sur toutes les lignes droites. */
	private double vitesseFixe = 0;

	public void setVitesseFixe(double vitesse) {
		vitesseFixe = vitesse;
		vitesseNormale();
	}

	public void vitesseRapide() {
		if (vitesseFixe > 0) {
			pilot.setLinearSpeed(vitesseFixe);
			return;
		}
		pilot.setLinearSpeed(PART_VITESSE_MAX * pilot.getMaxLinearSpeed());
	}

	public void vitesseNormale() {
		if (vitesseFixe > 0) {
			pilot.setLinearSpeed(vitesseFixe);
			return;
		}
		pilot.setLinearSpeed(VITESSE_NORMALE);
	}

	// ===================== MOUVEMENTS DE BASE =====================

	public DifferentialPilot getPilot() {
		return this.pilot;
	}

	public void avancer() {
		pilot.forward();
	}

	public void avancerAsync(int distance) {
		pilot.travel(distance, true);
	}

	public void reculer() {
		pilot.backward();
	}

	public void arret() {
		nav.stop();
		pilot.stop();
	}
	/** Avance d'une distance précise (mm) et attend la fin du mouvement. */
	public void avancer2(int distance) {
		pilot.travel(distance);
	}

	/** Tourne de l'angle demandé (normalisé dans [-180, 180] pour prendre le chemin le plus court). */
	public void tournerAngle2(float angle) {
		pilot.rotate(Math.round(normaliser(angle)));
	}

	/** Tourne d'un angle exact sans normalisation (utile si tu veux forcer plus de 180°, ex : 190°). */
	public void tournerAngleBrut(int angle) {
		pilot.rotate(angle);
	}

	/** Pivote sur place de l'angle donné (positif = gauche) sans bloquer l'exécution. */
	public void tournerAngle(int angle) {
		pilot.rotate(angle, true);
	}

	public boolean estEnMouvement() {
		return pilot.isMoving() || nav.isMoving();
	}

	private boolean echap = false;

	/** Attend la fin du mouvement en cours, sauf si Échap est pressé (arrêt immédiat). */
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

	/** Vérifie si le bouton Échap est appuyé et arrête le robot le cas échéant. */
	public boolean echapAppuye() {
		if (Button.ESCAPE.isDown()) {
			arret();
			echap = true;
		}
		return echap;
	}

	/** Oriente le robot vers un cap précis avec jusqu'à 2 micro-ajustements. */
	public boolean orienterVers(float capVise) {
		for (int essai = 0; essai < 3; essai++) {
			float ecart = normaliser(capVise - getCap());
			if (Math.abs(ecart) < 1f) {
				break;
			}
			tournerAngle(Math.round(ecart));
			if (!attendreSansEchap()) {
				return false;
			}
			Delay.msDelay(20);
		}
		return true;
	}

	/** Oriente rapidement le robot vers un cap en un seul pivot (précision à ~1-2°). */
	public boolean orienterVersSansRetouche(float capVise) {
		float ecart = normaliser(capVise - getCap());
		if (Math.abs(ecart) < 1f) {
			return true;
		}
		tournerAngle(Math.round(ecart));
		return attendreSansEchap();
	}

	/** Avance ou recule de distanceMm (négatif = recul) à la vitesse choisie. */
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
	 * Pivote toujours par la droite vers un cap avec une correction angulaire pour compenser
	 * le glissement des roues lorsqu'un palet est tenu, puis réaligne la boussole.
	 */
	public boolean demiTourVers(float capVise, float correction) {
		float versLaDroite = getCap() - capVise;
		while (versLaDroite < 0) {
			versLaDroite += 360;
		}
		while (versLaDroite >= 360) {
			versLaDroite -= 360;
		}
		tournerAngle(-Math.round(versLaDroite + correction));
		if (!attendreSansEchap()) {
			return false;
		}
		Delay.msDelay(100);
		definirPosition(getX(), getY(), capVise);
		return true;
	}

	/** Oriente le robot vers le point (x, y) puis avance en ligne droite. */
	public boolean allerAuPoint(float x, float y) {
		float dx = x - getX();
		float dy = y - getY();
		float cap = (float) Math.toDegrees(Math.atan2(dy, dx));
		if (!orienterVers(cap)) {
			return false;
		}
		return avancerDe(Math.round((float) Math.hypot(dx, dy)), true);
	}

	static final int DECALAGE_ANGLE = 45;
	static final int DECALAGE_DISTANCE = 300;

	/** Effectue un décalage latéral en diagonale puis se remet face au Nord. */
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

	// ===================== LIGNES =====================

	/** Avance jusqu'à détecter une ligne au sol (2 lectures consécutives) ou atteindre distanceMaxMm. */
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

	static final boolean RECALER_BOUSSOLE_SUR_LIGNES = true;
	static final int BALAYAGE_RECALAGE = 90;
	static final double VITESSE_ROTATION_RECALAGE = 90;
	static final float PLAGE_MIN_RECALAGE = 40;
	static final float Y_MAX_RECALAGE = 750;

	/**
	 * Balaye autour d'une ligne détectée pour en trouver le milieu angulaire,
	 * corrige l'erreur de la boussole et oriente le robot perpendiculairement à la ligne.
	 */
	public boolean recalerBoussoleSurLigne(float capPerpendiculaire, boolean blanche) {
		if (!RECALER_BOUSSOLE_SUR_LIGNES) {
			return false;
		}
		LCD.drawString("Recalage cap... ", 0, 3);
		double vitesseRotation = pilot.getAngularSpeed();
		pilot.setAngularSpeed(VITESSE_ROTATION_RECALAGE);
		float capDepart = getCap();

		// 1. Se placer à gauche
		tournerAngle(BALAYAGE_RECALAGE);
		if (!attendreSansEchap()) {
			pilot.setAngularSpeed(vitesseRotation);
			return false;
		}
		Delay.msDelay(50);
		float capDebutBalayage = getCap();

		// 2. Balayer vers la droite et relever la plage de détection
		float premier = Float.NaN;
		float dernier = Float.NaN;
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

		// 3. Vérifier que la plage détectée est complète et suffisamment large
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

		// 4. Corriger la boussole à partir du milieu de la plage et s'aligner
		float milieu = premier + normaliser(dernier - premier) / 2;
		float ecart = normaliser(capPerpendiculaire - milieu);
		definirPosition(getX(), getY(), normaliser(getCap() + ecart));
		LCD.drawString("Cap corrige " + Math.round(ecart) + " ", 0, 4);
		Sound.twoBeeps();

		return orienterVers(capPerpendiculaire);
	}

	// ===================== SCAN ET VISÉE DU PALET =====================

	/** Compensation angulaire (degrés) du retard de mesure lors du scan (positif = plus à gauche). */
	public static final float CORRECTION_ANGLE = 10f;
	/** Demi-amplitude (°) du balayage de recentrage pendant l'approche. */
	public static final int BALAYAGE_EN_AVANCANT = 20;

	/**
	 * Effectue un tour complet pour détecter le palet le plus proche dans la zone de jeu
	 * et oriente le robot dans sa direction.
	 * @return la distance du palet en mètres, ou -1 si aucun palet n'est trouvé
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

		// 1. Sauvegarde des relevés dans Releves1.txt et filtrage des valeurs invalides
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

		// 2. Détection circulaire des objets étroits (chute puis remontée de distance)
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

		// 3. Rotation vers le palet le plus proche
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

	private void balayer(int angle, List<Float> distances, List<Float> caps) {
		tournerAngle(angle);
		while (estEnMouvement()) {
			distances.add(percept.mesurer());
			caps.add(getCap());
			Delay.msDelay(20);
		}
	}

	/**
	 * Effectue un balayage lent aller-retour sur ±amplitude pour recentrer précisément
	 * le robot sur le palet (la moyenne aller/retour annule le retard du capteur).
	 */
	public float balayageLocal(int amplitude, float distanceAttendue) {
		double vitesseNormale = pilot.getAngularSpeed();
		pilot.setAngularSpeed(30);

		float capDepart = getCap();

		// 1. Se placer à droite
		tournerAngle(-amplitude);
		attendreSansEchap();

		// 2. Aller (droite -> gauche) et retour (gauche -> droite)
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

		// 3. S'orienter vers le centre calculé
		int correction = Math.round(normaliser(capCible - capDepart));
		tournerAngle(Math.round(normaliser(capCible - capActuel)));
		attendreSansEchap();
		pilot.setAngularSpeed(vitesseNormale);

		float d = percept.mesureFiable();
		LCD.drawString("Corr " + correction + "deg " + (int) (d * 100) + "cm ", 0, 4);
		return d;
	}

	/** Tourne sur place jusqu'à détecter un objet à moins de 40 cm. */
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

	// ===================== PRISE DU PALET =====================

	public static final boolean RECENTRAGE_EN_AVANCANT = true;
	public static final float SEUIL_HAUSSE = 0.05f;
	/** Distance (m) en dessous de laquelle l'ultrason perd le palet (fin des recentrages). */
	public static final float FIN_RECENTRAGE = 0.32f;
	public static final int MAX_REAJUSTEMENTS = 3;

	private boolean alerteLigneBlanche = false;

	public boolean alerteLigneBlanche() {
		return alerteLigneBlanche;
	}

	/** Indique si le robot roule vers le Nord dans la moitié adverse du terrain. */
	private boolean versEnButAdverse() {
		boolean versLeNord = Math.abs(normaliser(getCap() - NORD)) < 90;
		boolean moitieAdverse = !positionConnue || getX() > X_LIGNE_ENBUT_ADVERSE / 2;
		return versLeNord && moitieAdverse;
	}

	/**
	 * Ouvre les pinces, avance vers le palet avec recentrage dynamique si besoin,
	 * s'arrête en cas de détection de la ligne blanche adverse et referme les pinces au contact.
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
				// Sécurité : ne pas entrer dans l'en-but adverse pendant la recherche
				if (percept.enbutAteint() && versEnButAdverse()) {
					blancsDeSuite++;
					if (blancsDeSuite >= 2) {
						alerte = true;
						break;
					}
				} else {
					blancsDeSuite = 0;
				}
				// Attendre que les pinces soient ouvertes pour éviter de fausser l'ultrason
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

			// Recentrage par balayage local si le palet n'est plus dans l'axe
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

	/** Ouvre les pinces et avance tout droit jusqu'au contact tactile (pour palets très proches). */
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

	// ===================== DÉPÔT DANS L'EN-BUT ADVERSE =====================

	static final int DISTANCE_MAX_NORD = 3000;
	static final int AVANCE_APRES_LIGNE = 50;
	static final int RECUL_APRES_DEPOT = 150;
	static final int PAUSE_RETRAIT_PALET_MS = 1000;
	static final float CORRECTION_CAP_NORD = -2f;
	static final double ACCELERATION_DEPART = 300;
	static final int DISTANCE_DEPART_DOUX = 150;

	public void deposerEnButAdverse() {
		deposerEnButAdverse(true);
	}

	public void deposerEnButAdverse(boolean refermerPinces) {
		deposerEnButAdverse(refermerPinces, CORRECTION_CAP_NORD);
	}

	/**
	 * S'oriente vers le Nord, roule jusqu'à la ligne blanche adverse, recale la position
	 * et la boussole, entre dans l'en-but et ouvre les pinces pour le dépôt.
	 */
	public void deposerEnButAdverse(boolean refermerPinces, float correctionCap) {
		// 1. S'orienter face au Nord
		LCD.drawString("Cap Nord... ", 0, 3);
		if (!orienterVers(NORD + correctionCap)) {
			return;
		}

		// 2. Avancer jusqu'à la ligne blanche avec un démarrage progressif anti-patinage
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

		// Recalage de X puis de la boussole sur la ligne blanche
		float depassement = Math.max(0, Math.abs(pilot.getMovementIncrement()) - parcouruALaLigne);
		recalerX(X_LIGNE_ENBUT_ADVERSE - DISTANCE_AXE_CAPTEUR_COULEUR + depassement);

		if (RECALER_BOUSSOLE_SUR_LIGNES && positionConnue && Math.abs(getY()) < Y_MAX_RECALAGE) {
			recalerBoussoleSurLigne(NORD, true);
			if (echapAppuye()) {
				return;
			}
		}

		// 3. Entrer dans l'en-but et ouvrir les pinces
		avancerAsync(AVANCE_APRES_LIGNE);
		if (!attendreSansEchap()) {
			return;
		}

		LCD.drawString("Depot ", 0, 3);
		pince.ouvrirPince();
		LCD.drawString("Reprenez palet !", 0, 3);
		Delay.msDelay(PAUSE_RETRAIT_PALET_MS);

		// 4. Refermer les pinces si demandé
		if (refermerPinces) {
			LCD.drawString("Fermeture pinces", 0, 3);
			pince.fermerPince();
		}
	}
}
