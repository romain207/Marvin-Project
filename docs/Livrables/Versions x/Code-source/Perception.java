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
 * Gère la lecture des capteurs de Pixou : ultrason (S1), tactile (S2) et couleur (S4).
 */
public class Perception {

	// Capteur ultrason (port S1)
	private EV3UltrasonicSensor detection;
	private SampleProvider detec;
	private float[] tab;

	// Capteur couleur (port S4)
	private EV3ColorSensor couleur;
	private SampleProvider modeLumiereRGB;
	private float[] valLum;

	// Capteur tactile (port S2) : enfoncé lorsqu'un palet est dans les pinces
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

	/** @return true si le capteur tactile est enfoncé (palet saisi). */
	public boolean paletTouche() {
		modeTactile.fetchSample(valTactile, 0);
		return valTactile[0] > 0.5f;
	}

	public boolean zoneLibre() {
		return this.mesurer() > 0.1f;
	}

	public boolean enbutAteint() {
		return identification().equals("Blanc");
	}

	/** @return la distance brute mesurée par l'ultrason (en mètres). */
	public float mesurer() {
		detec.fetchSample(tab, 0);
		return tab[0];
	}

	/** @return true si un obstacle est détecté à moins de 40 cm. */
	public boolean alerte1() {
		return mesurer() < 0.4f;
	}

	/** @return les valeurs brutes {rouge, vert, bleu} du capteur couleur (entre 0 et 1). */
	public float[] lireRGB() {
		modeLumiereRGB.fetchSample(valLum, 0);
		return new float[] { valLum[0], valLum[1], valLum[2] };
	}

	// ===================== IDENTIFICATION DES COULEURS =====================

	// Seuils minimaux pour le blanc (calibrés sur le terrain, notamment sur le bleu pour l'écarter du jaune)
	static final float BLANC_R_MIN = 0.090f;
	static final float BLANC_V_MIN = 0.080f;
	static final float BLANC_B_MIN = 0.040f;

	// Couleurs de référence du terrain (R, V, B) mesurées avec TestCouleur
	static final String[] NOMS_COULEURS = { "Gris", "Rouge", "Noir", "Bleu", "Jaune" };
	static final float[][] REF_COULEURS = {
		{ 0.043f, 0.042f, 0.021f }, // Gris (sol)
		{ 0.071f, 0.016f, 0.005f }, // Rouge
		{ 0.008f, 0.009f, 0.004f }, // Noir
		{ 0.014f, 0.021f, 0.018f }, // Bleu
		{ 0.119f, 0.089f, 0.013f }, // Jaune
	};

	/** Identifie la couleur au sol par seuillage (Blanc) puis plus proche voisin RGB. */
	public String identification() {
		modeLumiereRGB.fetchSample(valLum, 0);
		float red = valLum[0];
		float green = valLum[1];
		float blue = valLum[2];

		if (red > BLANC_R_MIN && green > BLANC_V_MIN && blue > BLANC_B_MIN) {
			return "Blanc";
		}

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

	/** @return true si le capteur est sur une ligne colorée (ni le sol gris, ni le blanc d'en-but). */
	public boolean surLigne() {
		String c = identification();
		return !c.equals("Gris") && !c.equals("Blanc");
	}

	// ===================== OUTILS DE MESURE ULTRASON =====================

	/** @return true si la distance ultrason est exploitable (finie et > 3 cm). */
	public static boolean mesureValide(float d) {
		return !Float.isInfinite(d) && !Float.isNaN(d) && d > 0.03f;
	}

	/**
	 * Calcule la médiane de 5 mesures consécutives (robot immobile) pour filtrer les échos perdus.
	 * @return la distance fiable en mètres, ou -1 si moins de 3 mesures sont valides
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
	 * Repère le minimum de distance lors d'un balayage local et s'étend sur ses bords
	 * (marge de +6 cm) pour calculer le cap central du palet.
	 * @return le cap du milieu du palet, ou NaN s'il n'est pas détecté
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
		float limite = dMin + 0.06f;
		int debut = iMin;
		int fin = iMin;
		while (debut > 0 && surPalet(distances, debut - 1, limite)) debut--;
		while (fin < distances.size() - 1 && surPalet(distances, fin + 1, limite)) fin++;

		float capDebut = caps.get(debut);
		return capDebut + Mouvements.normaliser(caps.get(fin) - capDebut) / 2;
	}
}
