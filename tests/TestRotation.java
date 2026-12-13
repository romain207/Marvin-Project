import lejos.hardware.Button;
import lejos.hardware.Sound;
import lejos.hardware.lcd.LCD;
import lejos.utility.Delay;

/**
 * Test pour mesurer le vrai écartement des roues (Mouvements.ECARTEMENT_ROUES), pour que les
 * rotations et la boussole soient justes. On lance cette classe à la place de Pixou.
 * 1. Poser le robot face à une ligne blanche, bien perpendiculaire, le capteur couleur juste
 *    sur la ligne. Pas de palet dans les pinces.
 * 2. Entrée : il se recale sur la ligne, fait 4 tours sur lui-même, puis se recale encore.
 *    L'écart du 2e recalage c'est l'erreur de ses rotations.
 * 3. Recopier la valeur affichée dans ECARTEMENT_ROUES et refaire le test (l'erreur doit être
 *    presque 0).
 */
public class TestRotation {

	// nombre de tours entre les deux recalages (plus il y en a, plus c'est précis)
	static final int NB_TOURS = 4;

	public static void main(String[] args) {
		Perception percept = new Perception();
		MouvPince pince = new MouvPince();
		Mouvements mouvR = new Mouvements(pince, percept);
		LCD.clear();
		LCD.drawString("Test rotation", 0, 0);
		LCD.drawString("Capteur sur la", 0, 2);
		LCD.drawString("ligne blanche", 0, 3);
		LCD.drawString("Entree = partir", 0, 5);
		LCD.drawString("Echap = quitter", 0, 6);
		if (Button.waitForAnyPress() == Button.ID_ESCAPE) {
			return;
		}
		Delay.msDelay(500); // le temps de lâcher le bouton sans pousser le robot
		LCD.clear();

		// 1. la boussole est calée sur la ligne blanche
		if (!mouvR.recalerBoussoleSurLigne(Mouvements.NORD, true)) {
			finir("Ligne pas vue :", "replace le robot");
			return;
		}

		// 2. plusieurs tours complets, à la même vitesse que les scans
		mouvR.tournerAngle(-360 * NB_TOURS);
		if (!mouvR.attendreSansEchap()) {
			return;
		}
		Delay.msDelay(200);

		// 3. nouveau recalage : on voit de combien la boussole a dérivé pendant les tours
		if (!mouvR.recalerBoussoleSurLigne(Mouvements.NORD, true)) {
			finir("2e recalage rate", "recommence");
			return;
		}
		float erreur = mouvR.dernierEcartRecalage();
		// le robot a vraiment tourné de 360 x NB_TOURS x (écartement du code / vrai écartement)
		double ecartement = Mouvements.ECARTEMENT_ROUES / (1 - erreur / (360.0 * NB_TOURS));
		double arrondi = Math.round(ecartement * 10) / 10.0;

		Sound.beep();
		LCD.clear();
		LCD.drawString("Erreur " + NB_TOURS + " tours :", 0, 0);
		LCD.drawString("  " + Math.round(erreur) + " deg", 0, 1);
		LCD.drawString("Mettre dans", 0, 3);
		LCD.drawString("ECARTEMENT_ROUES", 0, 4);
		LCD.drawString("  " + arrondi, 0, 5);
		LCD.drawString("Un bouton = fin", 0, 7);
		Button.waitForAnyPress();
	}

	private static void finir(String ligne1, String ligne2) {
		Sound.buzz();
		LCD.clear();
		LCD.drawString(ligne1, 0, 0);
		LCD.drawString(ligne2, 0, 1);
		LCD.drawString("Un bouton = fin", 0, 7);
		Button.waitForAnyPress();
	}
}
