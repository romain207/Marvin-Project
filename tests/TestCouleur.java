import lejos.hardware.Button;
import lejos.hardware.lcd.LCD;
import lejos.utility.Delay;

/**
 * Test du capteur couleur (port S4) : affiche les valeurs R, V, B et la couleur reconnue.
 * On lance cette classe à la place de Pixou, on pose le robot sur le sol puis sur les
 * différentes lignes et on note les valeurs. Le robot ne bouge pas. Échap pour quitter.
 */
public class TestCouleur {

	public static void main(String[] args) {
		Perception percept = new Perception();
		LCD.clear();
		LCD.drawString("Test couleur S4", 0, 0);
		LCD.drawString("Echap = quitter", 0, 7);

		while (!Button.ESCAPE.isDown()) {
			float[] rgb = percept.lireRGB();
			// en millièmes : c'est du blanc si R > 90, V > 80 et B > 40
			LCD.drawString("R: " + (int) (rgb[0] * 1000) + "     ", 0, 2);
			LCD.drawString("V: " + (int) (rgb[1] * 1000) + "     ", 0, 3);
			LCD.drawString("B: " + (int) (rgb[2] * 1000) + "     ", 0, 4);
			LCD.drawString("-> " + percept.identification() + "        ", 0, 5);
			Delay.msDelay(150);
		}
	}
}
