import java.io.IOException;

import lejos.hardware.Button;
import lejos.hardware.Sound;
import lejos.hardware.lcd.LCD;
import lejos.utility.Delay;

/**
 * Programme principal du robot (Run As -> LeJOS EV3 Program).
 * Il y a juste les réglages du match et les grandes étapes. Le reste est dans :
 *  - Strategie : le déroulé du match (chemin du début, puis scans) ;
 *  - Mouvements : tout ce qui fait bouger le robot (boussole, lignes, scan, prise, dépôt,
 *    esquive du robot adverse) ;
 *  - MouvPince : ouvrir et fermer les pinces ;
 *  - Perception : lire les capteurs (ultrason, tactile, couleur).
 */
public class Pixou {

	// ---------- Réglages du match (à vérifier avant chaque match) ----------

	// true = on fait le chemin du début (3 palets) puis les scans.
	// false = seulement les scans, robot posé n'importe où face à l'en-but adverse. On ne
	// connaît alors pas la position du robot : pas de filtre des murs, pas de points de scan
	// et pas d'esquive.
	static final boolean FAIRE_CHEMIN_DEBUT = true;

	// À CHANGER AVANT CHAQUE MATCH : la position R où on pose le robot, vue depuis notre
	// en-but en regardant l'en-but adverse. Strategie.DEPART_GAUCHE, DEPART_MILIEU ou
	// DEPART_DROITE.
	static final int POSITION_DEPART = Strategie.DEPART_DROITE;

	// true = le scan ignore les murs et les palets déjà dans un en-but. Mettre false si le
	// robot ignore de vrais palets (boussole décalée).
	static final boolean FILTRER_HORS_TERRAIN = true;

	// vitesse des lignes droites, en part de la vitesse max (0.8 = 80 %, environ 300 mm/s),
	// pendant le chemin du début puis pendant les scans
	static final double PART_VITESSE_CHEMIN = 0.8;
	static final double PART_VITESSE_SCANS = 0.8;


	public static void main(String[] args) throws IOException {
		Perception percept = new Perception();
		final MouvPince mouvP = new MouvPince();
		final Mouvements mouvR = new Mouvements(mouvP, percept);
		Strategie strategie = new Strategie(mouvR, percept);
		LCD.clear();
		lancerArretUrgence(mouvR, mouvP);

		// 0. tout est prêt, on attend le bouton Entrée
		attendreBoutonDepart(percept);

		// 1. chemin du début : les 3 palets de notre colonne
		if (FAIRE_CHEMIN_DEBUT) {
			if (!strategie.jouerCheminDebut(POSITION_DEPART, PART_VITESSE_CHEMIN,
					FILTRER_HORS_TERRAIN)) {
				LCD.drawString("Arret (Echap)   ", 0, 0);
				Delay.msDelay(2000);
				return;
			}
			LCD.clear();
		}

		// 2. ensuite : scan, prise et dépôt des autres palets, en boucle
		mouvR.setVitesse(PART_VITESSE_SCANS);
		int deposes = strategie.ramasserLesAutresPalets();

		// 3. fin : bilan à l'écran
		LCD.clear();
		LCD.drawString(mouvR.echapAppuye() ? "Arret (Echap)" : "Plus de palet", 0, 0);
		LCD.drawString("Scan : " + deposes + " deposes", 0, 1);
		Sound.beepSequence();
		Delay.msDelay(5000);
	}

	/**
	 * On lance le programme un peu avant le match (Java et les capteurs mettent plusieurs
	 * secondes à démarrer), puis le robot part dès qu'on appuie sur Entrée.
	 */
	static void attendreBoutonDepart(Perception percept) {
		// la toute première mesure de chaque capteur est lente, autant la faire maintenant
		percept.paletTouche();
		percept.mesurer();
		percept.identification();

		LCD.clear();
		LCD.drawString("PRET", 0, 0);
		LCD.drawString("Depart : " + Strategie.nomDepart(POSITION_DEPART), 0, 2);
		LCD.drawString("Entree = GO", 0, 4);
		LCD.drawString("Echap = arret", 0, 5);
		Sound.beepSequenceUp();
		while (!Button.ENTER.isDown()) {
			Delay.msDelay(10);
		}
		LCD.clear();
	}

	/**
	 * Arrêt d'urgence : un appui sur Échap arrête le robot à n'importe quel moment et quitte
	 * le programme. Ça tourne dans un thread à côté, donc ça marche même pendant un scan ou
	 * un mouvement de pince.
	 */
	static void lancerArretUrgence(final Mouvements mouvR, final MouvPince mouvP) {
		Thread surveillance = new Thread() {
			@Override
			public void run() {
				while (!Button.ESCAPE.isDown()) {
					Delay.msDelay(20);
				}
				mouvR.arret();
				mouvP.stop();
				LCD.clear();
				LCD.drawString("Arret (Echap)", 0, 0);
				System.exit(0);
			}
		};
		surveillance.setDaemon(true); // ne garde pas le programme en vie à la fin du match
		surveillance.start();
	}
}
