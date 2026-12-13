import lejos.hardware.motor.EV3MediumRegulatedMotor;
import lejos.hardware.port.MotorPort;
import lejos.utility.Delay;

/**
 * Le moteur des pinces (port A) : ouvrir et fermer.
 * Les pinces doivent être fermées quand on lance le programme.
 */
public class MouvPince extends java.lang.Object {

	private EV3MediumRegulatedMotor pince;

	// au bout de 3 s on coupe le moteur quoi qu'il arrive
	private static final int TEMPS_MAX_MS = 3000;

	// angle du moteur (°) entre pinces fermées et pinces ouvertes
	private static final int ANGLE_OUVERTURE = 1650;

	// Si le moteur tourne de moins de 3° en 150 ms, c'est qu'il force (palet serré entre les
	// pinces, ou butée) : on l'arrête tout de suite au lieu d'attendre les 3 s.
	private static final int BLOCAGE_DEGRES = 3;
	private static final int BLOCAGE_MS = 150;

	public MouvPince() {
		pince = new EV3MediumRegulatedMotor(MotorPort.A);
		pince.setSpeed(pince.getMaxSpeed());
		pince.resetTachoCount(); // 0 = pinces fermées
	}

	public void ouvrirPince() {
		allerA(ANGLE_OUVERTURE);
	}

	public void fermerPince() {
		allerA(0);
	}

	/** Commence à ouvrir les pinces sans attendre : le robot peut rouler pendant ce temps. */
	public void ouvrirPinceSansAttendre() {
		pince.rotateTo(ANGLE_OUVERTURE, true);
	}

	/** @return true si les pinces sont en train de bouger */
	public boolean enMouvement() {
		return pince.isMoving();
	}

	/**
	 * Amène les pinces à une position. On s'arrête dès que le moteur force (palet serré ou
	 * butée), ou au bout de TEMPS_MAX_MS.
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
				break; // ça ne bouge plus : palet serré ou butée
			}
		}
		pince.stop();
	}

	public void stop() {
		pince.stop();
	}

	/**
	 * Referme des pinces restées ouvertes (par exemple après un arrêt en plein match). Le
	 * moteur recule de ANGLE_OUVERTURE peu importe sa position au lancement, puis cette
	 * position devient le nouveau 0. Seulement si les pinces sont ouvertes, sinon le moteur
	 * force contre la butée pendant 3 s.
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
