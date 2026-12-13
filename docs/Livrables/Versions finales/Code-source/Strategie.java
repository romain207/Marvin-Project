import java.io.IOException;

/**
 * Le déroulé du match : quoi faire et dans quel ordre. Les mouvements eux-mêmes sont dans
 * Mouvements.
 * 1. Chemin du début : les 3 palets de notre colonne, codés en dur.
 * 2. Ensuite : scan à 360°, on prend le palet le plus proche, on le dépose, et on recommence.
 */
public class Strategie {

	private Mouvements mouvR;
	private Perception percept;

	public Strategie(Mouvements mouvR, Perception percept) {
		this.mouvR = mouvR;
		this.percept = percept;
	}


	// ---------- Chemin du début ----------
	// Même trajet que test3palets1() de Principal (ancien projet PIX) :
	//  - on prend le palet juste devant, on passe à côté des 2 autres palets de notre colonne et
	//    on va le déposer dans l'en-but adverse ;
	//  - on revient sur la ligne de notre colonne et on la redescend : on prend le palet le plus
	//    proche de l'en-but adverse et on le dépose, puis celui du milieu.
	// La différence avec Principal, c'est que les virages se font avec la boussole (Nord,
	// Sud...) au lieu de "tourner de 90°" : les petites erreurs d'angle ne s'additionnent pas.

	// positions de départ (les R), vues depuis notre en-but en regardant l'en-but adverse
	static final int DEPART_GAUCHE = 0;
	static final int DEPART_MILIEU = 1;
	static final int DEPART_DROITE = 2;

	// réglage fin du cap vers l'en-but pour les dépôts du chemin (°, positif = plus à gauche)
	static final float CORRECTION_CAP_NORD_CHEMIN = 0f;
	// distance max (mm) pour retrouver la ligne de notre colonne après le 1er dépôt
	static final int DISTANCE_MAX_LIGNE_COLONNE = 400;
	// distance du 1er palet (m) si l'ultrason ne le voit pas au départ
	static final float DISTANCE_PALET_DEPART = 0.50f;
	// au départ, une mesure plus loin que ça (m) n'est pas le 1er palet
	static final float DISTANCE_PALET_DEPART_MAX = 0.80f;
	// marge (mm) ajoutée à la distance du 1er palet (les pinces sont devant le capteur)
	static final int MARGE_PALET_DEPART = 150;
	// distance max (mm) vers les palets 2 et 3 si on ne touche rien
	static final int DISTANCE_MAX_PALET_COLONNE = 1300;
	// Après le 1er dépôt on recule un peu (mm) avant d'aller chercher la ligne de la colonne,
	// sinon le capteur couleur longe la ligne blanche et peut la prendre pour la ligne.
	static final int RECUL_AVANT_LIGNE_COLONNE = 100;
	// Distance (mm) faite après avoir vu la ligne de la colonne, avant de tourner vers le
	// palet 2. Le capteur est 10 cm devant les roues mais le robot dépasse un peu la ligne en
	// roulant. S'il tourne trop loin on baisse, pas assez loin on augmente.
	static final int AVANCE_APRES_LIGNE_COLONNE = 80;
	// Degrés en plus pour le demi-tour avec un palet (palets 2 et 3) : le palet frotte et le
	// robot tourne moins. Repart trop à gauche = augmenter, trop à droite = baisser. Sert
	// aussi pour tous les virages avec un palet (Mouvements.GLISSEMENT_AVEC_PALET).
	static final float CORRECTION_DEMI_TOUR_PALET = 15f;

	/** @return la position y (mm) de la ligne de la colonne de départ (y positif = à gauche,
	 *  0 = ligne noire du milieu) */
	static float yDeLaColonne(int positionDepart) {
		if (positionDepart == DEPART_DROITE) {
			return -Mouvements.ECART_COLONNES;
		}
		if (positionDepart == DEPART_GAUCHE) {
			return Mouvements.ECART_COLONNES;
		}
		return 0;
	}

	/** @return true si on passe à côté de nos palets par la droite avec le 1er palet. Départ à
	 *  gauche : par la gauche (côté mur). Départ au milieu ou à droite : par la droite. */
	static boolean contournerParLaDroite(int positionDepart) {
		return positionDepart != DEPART_GAUCHE;
	}

	/** @return le nom de la position de départ (pour l'écran) */
	static String nomDepart(int positionDepart) {
		if (positionDepart == DEPART_GAUCHE) {
			return "GAUCHE";
		}
		if (positionDepart == DEPART_MILIEU) {
			return "MILIEU";
		}
		return "DROITE";
	}

	/**
	 * Tout le début du match : dit à la boussole où le robot est posé, règle la vitesse, puis
	 * fait le chemin du début.
	 * @param positionDepart DEPART_GAUCHE, DEPART_MILIEU ou DEPART_DROITE
	 * @param partVitesse vitesse des lignes droites (0.8 = 80 % de la vitesse max)
	 * @param filtrerHorsTerrain true = les scans d'après ignorent les murs et les en-buts
	 * @return false si on a appuyé sur Échap
	 */
	public boolean jouerCheminDebut(int positionDepart, double partVitesse,
			boolean filtrerHorsTerrain) {
		// x = 0 sur notre ligne blanche, y = la ligne de notre colonne
		float yColonne = yDeLaColonne(positionDepart);
		mouvR.departSurPositionR(yColonne);
		mouvR.setFiltrerHorsTerrain(filtrerHorsTerrain);
		mouvR.setVitesse(partVitesse);
		return cheminDebut(contournerParLaDroite(positionDepart), yColonne);
	}

	/**
	 * Ramène les 3 palets de notre colonne dans l'en-but adverse. Le robot doit être posé sur
	 * sa position R, face à l'en-but adverse.
	 * @param parLaDroite true = on passe à côté de nos palets par la droite avec le 1er palet
	 * @param yColonne position y (mm) de la ligne de notre colonne
	 * @return false si on a appuyé sur Échap
	 */
	public boolean cheminDebut(boolean parLaDroite, float yColonne) {
		// --- Palet 1 : celui juste devant ---
		// on est face à lui, l'ultrason donne sa distance
		float d = percept.mesureFiable();
		if (d < 0 || d > DISTANCE_PALET_DEPART_MAX) {
			d = DISTANCE_PALET_DEPART;
		}
		// tout droit jusqu'au palet, sans viser à l'ultrason (il est trop près : le robot
		// freinait trop fort et partait de travers)
		mouvR.avancerJusquAuPalet(Math.round(d * 1000) + MARGE_PALET_DEPART);
		if (mouvR.echapAppuye()) {
			return false;
		}
		// on passe à côté des 2 autres palets de la colonne
		if (!mouvR.seDecaler(parLaDroite)) {
			return false;
		}
		// pas de recalage de la boussole ici : elle est encore juste et on gagne du temps
		mouvR.deposerEnButAdverse(CORRECTION_CAP_NORD_CHEMIN, false);
		if (mouvR.echapAppuye()) {
			return false;
		}

		// --- Retour sur la ligne de notre colonne ---
		// petit recul d'abord, sinon le capteur couleur longe la ligne blanche
		if (!mouvR.avancerDe(-RECUL_AVANT_LIGNE_COLONNE)) {
			return false;
		}
		if (!mouvR.orienterVers(parLaDroite ? Mouvements.OUEST : Mouvements.EST)) {
			return false;
		}
		boolean ligneColonneVue = mouvR.avancerJusqueLigne(DISTANCE_MAX_LIGNE_COLONNE);
		if (mouvR.echapAppuye()) {
			return false;
		}
		if (ligneColonneVue) {
			// la ligne de la colonne est pile Nord-Sud : on en profite pour recaler la boussole
			mouvR.recalerBoussoleSurLigne(parLaDroite ? Mouvements.OUEST : Mouvements.EST, false);
			if (mouvR.echapAppuye()) {
				return false;
			}
		}
		// le capteur est devant les roues : on avance pour mettre le robot sur la ligne
		if (!mouvR.avancerDe(AVANCE_APRES_LIGNE_COLONNE)) {
			return false;
		}
		if (ligneColonneVue) {
			mouvR.recalerY(yColonne); // on est pile sur la ligne de notre colonne
		}

		// --- Palet 2 : le plus proche de l'en-but adverse ---
		// trop près pour l'ultrason, on avance tout droit jusqu'au capteur tactile
		if (!mouvR.orienterVers(Mouvements.SUD)) {
			return false;
		}
		mouvR.avancerJusquAuPalet(DISTANCE_MAX_PALET_COLONNE);
		if (mouvR.echapAppuye()) {
			return false;
		}
		if (!mouvR.demiTourVersLeNord(CORRECTION_DEMI_TOUR_PALET)) {
			return false;
		}
		mouvR.deposerEnButAdverse(CORRECTION_CAP_NORD_CHEMIN, true);
		if (mouvR.echapAppuye()) {
			return false;
		}

		// --- Palet 3 : celui du milieu de la colonne ---
		if (!mouvR.orienterVers(Mouvements.SUD)) {
			return false;
		}
		mouvR.avancerJusquAuPalet(DISTANCE_MAX_PALET_COLONNE);
		if (mouvR.echapAppuye()) {
			return false;
		}
		if (!mouvR.demiTourVersLeNord(CORRECTION_DEMI_TOUR_PALET)) {
			return false;
		}
		mouvR.deposerEnButAdverse(CORRECTION_CAP_NORD_CHEMIN, true);
		return !mouvR.echapAppuye();
	}


	// ---------- Après le chemin du début : scan + prise des autres palets ----------
	// L'autre robot bouge aussi les palets, donc on refait un scan avant chaque prise :
	//  1. d'abord là où on vient de déposer (près de l'en-but adverse, les trajets sont courts) ;
	//  2. si on ne voit rien, on va scanner depuis les POINTS_SCAN ;
	//  3. dès qu'on a déposé un palet, on recommence au 1.

	// Points (mm) d'où on refait un scan quand on ne voit plus rien, entre deux croisements de
	// lignes pour ne pas rouler sur un palet. De là, le scan (1,20 m) voit presque tout le
	// terrain.
	static final float[][] POINTS_SCAN = { { 1500, 0 }, { 900, 0 } };
	// nombre de prises ratées de suite au même endroit avant d'aller scanner ailleurs
	static final int MAX_RATES_DE_SUITE = 2;

	/**
	 * Scanne, prend le palet le plus proche, le dépose, et recommence jusqu'à ce qu'il n'y ait
	 * plus de palet (ou Échap). Si on ne connaît pas la position du robot, on ne va pas aux
	 * POINTS_SCAN : on s'arrête dès qu'un scan ne trouve rien.
	 * @return le nombre de palets déposés
	 */
	public int ramasserLesAutresPalets() throws IOException {
		boolean positionConnue = mouvR.positionConnue();
		int deposes = 0;
		int pointSuivant = 0; // prochain point de scan
		int ratesDeSuite = 0;
		while (!mouvR.echapAppuye()) {
			float distance = -1;
			if (ratesDeSuite < MAX_RATES_DE_SUITE) {
				distance = mouvR.relevesEtViserPalet();
				if (mouvR.echapAppuye()) {
					break;
				}
			}

			if (distance < 0) {
				// rien d'ici : on va scanner depuis le point suivant
				if (!positionConnue || pointSuivant >= POINTS_SCAN.length) {
					break; // plus de palet nulle part
				}
				if (!mouvR.allerAuPoint(POINTS_SCAN[pointSuivant][0], POINTS_SCAN[pointSuivant][1])) {
					break;
				}
				pointSuivant++;
				ratesDeSuite = 0;
				continue;
			}

			boolean pris = mouvR.allerPrendrePalet(distance);
			if (mouvR.echapAppuye()) {
				break;
			}
			if (pris) {
				mouvR.deposerEnButAdverse();
				deposes++;
				Mouvements.afficher(Mouvements.LIGNE_SCORE, "Deposes : " + deposes);
				pointSuivant = 0; // on rescanne d'abord d'ici
				ratesDeSuite = 0;
			} else if (mouvR.alerteLigneBlanche()) {
				// le palet visé est déjà dans l'en-but adverse (ou c'était le mur) : on va
				// directement au point de scan suivant
				ratesDeSuite = MAX_RATES_DE_SUITE;
			} else {
				ratesDeSuite++; // raté (le palet a bougé ?) : on rescanne d'ici
			}
		}
		return deposes;
	}
}
