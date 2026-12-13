import lejos.hardware.Button;
import lejos.hardware.Sound;
import lejos.hardware.lcd.LCD;
import lejos.utility.Delay;

/**
 * Test pour régler Mouvements.CORRECTION_ROUES : le robot roule 1,5 m tout droit à la vitesse
 * du chemin du début. On lance cette classe à la place de Pixou.
 * 1. Poser le robot sur une ligne droite du terrain, bien dans l'axe, le milieu entre les
 *    deux roues sur la ligne.
 * 2. Entrée : il roule 1,5 m et bipe.
 * 3. Mesurer de combien de cm le milieu du robot est à côté de la ligne.
 * 4. Dans Mouvements : CORRECTION_ROUES + 0.14 par cm à droite, - 0.14 par cm à gauche.
 * 5. Recommencer jusqu'à moins de 1 cm d'écart.
 */
public class TestLigneDroite {

	static final int LONGUEUR = 1500; // mm

	public static void main(String[] args) {
		Mouvements mouvR = new Mouvements();
		mouvR.setVitesse(Pixou.PART_VITESSE_CHEMIN);
		double vitesse = mouvR.getPilot().getLinearSpeed(); // en mm/s, pour l'afficher
		LCD.clear();
		LCD.drawString("Test ligne droite", 0, 0);
		LCD.drawString("Corr roues " + Mouvements.CORRECTION_ROUES, 0, 1);
		LCD.drawString("Vitesse " + (int) vitesse + " mm/s", 0, 2);
		LCD.drawString("Entree = partir", 0, 4);
		LCD.drawString("Echap = quitter", 0, 5);
		if (Button.waitForAnyPress() == Button.ID_ESCAPE) {
			return;
		}
		Delay.msDelay(500); // le temps de lâcher le bouton sans pousser le robot

		LCD.clear();
		LCD.drawString("En route...", 0, 0);
		mouvR.avancerAsync(LONGUEUR);
		boolean fini = mouvR.attendreSansEchap();
		Sound.beep();

		LCD.clear();
		LCD.drawString(fini ? "Fini : mesure le" : "Arret (Echap)", 0, 0);
		LCD.drawString("decalage en cm", 0, 1);
		LCD.drawString("droite : +0.14/cm", 0, 3);
		LCD.drawString("gauche : -0.14/cm", 0, 4);
		LCD.drawString("Un bouton = fin", 0, 6);
		Button.waitForAnyPress();
	}
}
