import lejos.hardware.motor.EV3MediumRegulatedMotor;
import lejos.hardware.port.MotorPort;
import lejos.utility.Delay;

/**
 * Contrôle le moteur des pinces (port A) : ouverture, fermeture et détection de blocage.
 */
public class MouvPince extends java.lang.Object {

	private EV3MediumRegulatedMotor pince;

	/** Durée maximale (ms) d'un mouvement avant arrêt forcé du moteur. */
	private static final int TEMPS_MAX_MS = 3000;

	/** Angle moteur (degrés) entre la position fermée (0) et ouverte. */
	private static final int ANGLE_OUVERTURE = 1650;

	/** Seuils de détection d'un blocage (palet serré ou butée mécanique). */
	private static final int BLOCAGE_DEGRES = 3;
	private static final int BLOCAGE_MS = 150;

	/** Initialise le moteur des pinces (doivent être fermées au démarrage = position 0). */
	public MouvPince() {
		pince = new EV3MediumRegulatedMotor(MotorPort.A);
		pince.setSpeed(pince.getMaxSpeed());
		pince.resetTachoCount();
	}

	/** Ouvre complètement les pinces et attend la fin du mouvement. */
	public void ouvrirPince() {
		allerA(ANGLE_OUVERTURE);
	}

	/** Referme les pinces jusqu'à la position initiale (0) et attend la fin du mouvement. */
	public void fermerPince() {
		allerA(0);
	}

	/** Lance l'ouverture des pinces sans bloquer (permet de rouler en même temps). */
	public void ouvrirPinceSansAttendre() {
		pince.rotateTo(ANGLE_OUVERTURE, true);
	}

	/** @return true si le moteur des pinces est actuellement en rotation. */
	public boolean enMouvement() {
		return pince.isMoving();
	}

	/**
	 * Déplace la pince vers une position cible et coupe le moteur dès qu'il force
	 * (immobilité détectée sur BLOCAGE_MS) ou après TEMPS_MAX_MS.
	 */
	private void allerA(int position) {
		pince.rotateTo(position, true);
		long debut = System.currentTimeMillis();
		int dernierAngle = pince.getTachoCount();
		long dernierMouvement = debut;

		while (pince.isMoving() && System.currentTimeMillis() - debut < TEMPS_MAX_MS) {
			Delay.msDelay(20);
			int angle = pince.getTachoCount();
			long maintenant = System.currentTimeMillis();
			if (Math.abs(angle - dernierAngle) > BLOCAGE_DEGRES) {
				dernierAngle = angle;
				dernierMouvement = maintenant;
			} else if (maintenant - dernierMouvement > BLOCAGE_MS) {
				break;
			}
		}
		pince.stop();
	}

	public void stop() {
		pince.stop();
	}

	/**
	 * Referme des pinces déjà ouvertes (ex. après un dépôt) et réinitialise le zéro moteur.
	 * À n'appeler que si les pinces sont ouvertes.
	 */
	public void fermerDepuisOuvert() {
		pince.rotate(-ANGLE_OUVERTURE, true);
		long debut = System.currentTimeMillis();
		while (pince.isMoving() && System.currentTimeMillis() - debut < TEMPS_MAX_MS) {
			Delay.msDelay(20);
		}
		pince.stop();
		pince.resetTachoCount();
	}
}
