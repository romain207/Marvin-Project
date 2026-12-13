import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import lejos.hardware.port.SensorPort;
import lejos.hardware.sensor.EV3ColorSensor;
import lejos.hardware.sensor.EV3TouchSensor;
import lejos.hardware.sensor.EV3UltrasonicSensor;
import lejos.hardware.sensor.SensorMode;
import lejos.robotics.SampleProvider;
import lejos.utility.Delay;

/**
 * Les capteurs du robot : ultrason (port S1), tactile (S2) et couleur (S4).
 * Cette classe lit seulement les capteurs, elle ne fait jamais bouger le robot.
 */
public class Perception {

	// ultrason (S1) : donne la distance en mètres. Attention, il peut aussi capter les
	// ultrasons de l'autre robot.
	private EV3UltrasonicSensor detection;
	private SampleProvider detec;
	private float[] tab;

	// couleur (S4)
	private EV3ColorSensor couleur;
	private SampleProvider modeLumiereRGB;
	private float[] valLum;

	// tactile (S2) : enfoncé quand un palet est entre les pinces
	private EV3TouchSensor tactile;
	private SampleProvider modeTactile;
	private float[] valTactile;

	public Perception() {
		tactile = new EV3TouchSensor(SensorPort.S2);
		modeTactile = tactile.getTouchMode();
		valTactile = new float[modeTactile.sampleSize()];

		detection = new EV3UltrasonicSensor(SensorPort.S1);
		detec = detection.getDistanceMode();
		tab = new float[detec.sampleSize()];

		couleur = new EV3ColorSensor(SensorPort.S4);
		modeLumiereRGB = couleur.getRGBMode();
		valLum = new float[modeLumiereRGB.sampleSize()];
	}

	public void allumer() {
		detection.enable();
	}

	public void eteindre() {
		detection.disable();
	}

	/** @return true si le capteur tactile est enfoncé (palet dans les pinces) */
	public boolean paletTouche() {
		modeTactile.fetchSample(valTactile, 0);
		return valTactile[0] > 0.5f;
	}

	public boolean zoneLibre() {
		return this.mesurer() > 0.1f;
	}

	/** @return true si le capteur couleur est sur du blanc (ligne d'un en-but) */
	public boolean enbutAteint() {
		return identification().equals("Blanc");
	}

	/** @return la distance vue par l'ultrason, en mètres */
	public float mesurer() {
		detec.fetchSample(tab, 0);
		return tab[0];
	}

	/** @return true si l'ultrason voit quelque chose à moins de 40 cm */
	public boolean alerte1() {
		return mesurer() < 0.4f;
	}

	/** @return les valeurs du capteur couleur {rouge, vert, bleu}, entre 0 et 1 */
	public float[] lireRGB() {
		modeLumiereRGB.fetchSample(valLum, 0);
		return new float[] { valLum[0], valLum[1], valLum[2] };
	}

	// ---------- Couleurs ----------
	// Valeurs mesurées sur le terrain avec TestCouleur (en millièmes) :
	//   blanc R165 V135 B60  | jaune R119 V89 B13 | rouge R71 V16 B5
	//   gris  R43  V42  B21  | bleu  R14  V21 B18 | noir  R8  V9  B4
	// Les seuils du blanc sont à mi-chemin entre le blanc et la couleur la plus proche, pour
	// garder de la marge si la ligne est usée. C'est surtout le bleu (60 sur le blanc, 21 max
	// ailleurs) qui fait la différence avec le jaune.
	static final float BLANC_R_MIN = 0.090f;
	static final float BLANC_V_MIN = 0.080f;
	static final float BLANC_B_MIN = 0.040f;

	// Les autres couleurs (R, V, B). Si une couleur est mal reconnue, on la mesure avec
	// TestCouleur et on corrige sa ligne. Le vert n'a pas encore été mesuré.
	static final String[] NOMS_COULEURS = { "Gris", "Rouge", "Noir", "Bleu", "Jaune" };
	static final float[][] REF_COULEURS = {
		{ 0.043f, 0.042f, 0.021f }, // gris (le sol)
		{ 0.071f, 0.016f, 0.005f }, // rouge
		{ 0.008f, 0.009f, 0.004f }, // noir
		{ 0.014f, 0.021f, 0.018f }, // bleu
		{ 0.119f, 0.089f, 0.013f }, // jaune
	};

	/** @return le nom de la couleur sous le capteur ("Blanc", "Gris", "Rouge", "Noir"...) */
	public String identification() {
		modeLumiereRGB.fetchSample(valLum, 0);
		float red = valLum[0];
		float green = valLum[1];
		float blue = valLum[2];

		// blanc : les trois valeurs sont hautes
		if (red > BLANC_R_MIN && green > BLANC_V_MIN && blue > BLANC_B_MIN) {
			return "Blanc";
		}

		// sinon on prend la couleur de référence la plus proche
		String meilleure = "Inconnu";
		float meilleureDistance = Float.MAX_VALUE;
		for (int k = 0; k < NOMS_COULEURS.length; k++) {
			float dr = red - REF_COULEURS[k][0];
			float dv = green - REF_COULEURS[k][1];
			float db = blue - REF_COULEURS[k][2];
			float distance = dr * dr + dv * dv + db * db;
			if (distance < meilleureDistance) {
				meilleureDistance = distance;
				meilleure = NOMS_COULEURS[k];
			}
		}
		return meilleure;
	}

	/**
	 * @return true si le capteur est sur une ligne de couleur du terrain, c'est-à-dire tout
	 * sauf le gris du sol et le blanc des en-buts
	 */
	public boolean surLigne() {
		String c = identification();
		return !c.equals("Gris") && !c.equals("Blanc");
	}

	// ---------- Outils pour l'ultrason ----------

	/** @return true si la mesure est utilisable (pas infinie, pas NaN, pas trop petite) */
	public static boolean mesureValide(float d) {
		return !Float.isInfinite(d) && !Float.isNaN(d) && d > 0.03f;
	}

	/**
	 * Mesure la distance de façon fiable (robot arrêté) : on prend la médiane de 5 mesures,
	 * sans compter les mesures ratées.
	 * @return la distance en mètres, ou -1 si on ne voit rien de fiable
	 */
	public float mesureFiable() {
		List<Float> valeurs = new ArrayList<>();
		for (int k = 0; k < 5; k++) {
			float d = mesurer();
			if (mesureValide(d)) {
				valeurs.add(d);
			}
			Delay.msDelay(30);
		}
		if (valeurs.size() < 3) {
			return -1;
		}
		Collections.sort(valeurs);
		return valeurs.get(valeurs.size() / 2);
	}

	private static boolean surPalet(List<Float> distances, int k, float limite) {
		float d = distances.get(k);
		return mesureValide(d) && d <= limite;
	}

	/**
	 * Trouve le palet dans un balayage : on part de la mesure la plus proche et on s'étend à
	 * gauche et à droite tant que la distance reste proche du minimum. Les bords du palet sont
	 * là où la distance saute (fond, mur, mesure ratée).
	 * @return le cap du milieu du palet, ou NaN si on n'a rien trouvé
	 */
	public static float centreDuPalet(List<Float> distances, List<Float> caps, float distanceAttendue) {
		int iMin = -1;
		float dMin = Float.MAX_VALUE;
		for (int k = 0; k < distances.size(); k++) {
			float d = distances.get(k);
			if (mesureValide(d) && d <= distanceAttendue + 0.15f && d < dMin) {
				dMin = d;
				iMin = k;
			}
		}
		if (iMin < 0) {
			return Float.NaN;
		}
		float limite = dMin + 0.06f; // plus de 6 cm derrière, ce n'est plus le palet
		int debut = iMin;
		int fin = iMin;
		while (debut > 0 && surPalet(distances, debut - 1, limite)) debut--;
		while (fin < distances.size() - 1 && surPalet(distances, fin + 1, limite)) fin++;

		float capDebut = caps.get(debut);
		return capDebut + Mouvements.normaliser(caps.get(fin) - capDebut) / 2;
	}
}
