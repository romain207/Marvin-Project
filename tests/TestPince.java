import lejos.hardware.Sound;
import lejos.hardware.lcd.LCD;
import lejos.utility.Delay;

/**
 * Referme les pinces si elles sont restées ouvertes (après un arrêt en plein match par
 * exemple). On lance cette classe à la place de Pixou, avec les pinces ouvertes.
 * Le robot ne roule pas.
 */
public class TestPince {

	public static void main(String[] args) {
		MouvPince mouvP = new MouvPince();
		LCD.clear();
		LCD.drawString("Test pince", 0, 0);
		LCD.drawString("Fermeture...", 0, 2);

		mouvP.fermerDepuisOuvert();

		LCD.drawString("Pinces fermees", 0, 2);
		Sound.beep();
		Delay.msDelay(2000);
	}
}
