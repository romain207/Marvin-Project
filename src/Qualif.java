import java.io.IOException;

public class Qualif {
	public static MouvPince mouvP = new MouvPince();
	public static Perception percept = new Perception();
	public static Mouvements mouvR = new Mouvements(mouvP, percept);

	public static void main(String[] args) {

		mouvR.getPilot().setLinearAcceleration(300);
		mouvR.vitesseRapide();
		// Ouverture des pinces avant le départ
		mouvP.ouvrirPince();

		// 1er palet : R rouge -> Palet Rouge x Vert
		mouvR.avancer2(450);
		mouvP.fermerPince();
		mouvR.tournerAngle2(-10);
		mouvR.avancer2(2000);
		mouvP.ouvrirPince();

		// 2e palet : R noir -> Palet Rouge x Bleu (diagonale arrière gauche)
		mouvR.tournerAngle2(152);
		mouvR.avancer2(630);
		mouvP.fermerPince();

		mouvR.tournerAngle2(190); // Demi-tour vers R central
		mouvR.avancer2(700);
		mouvP.ouvrirPince();

		// 3e palet : R noir -> Palet Noir x Bleu (tout droit arrière) modifier angle empirique du 3
		mouvR.tournerAngle2(220);
		mouvR.avancer2(600);
		mouvP.fermerPince();

		mouvR.tournerAngle2(186); // Demi-tour vers R central (face Nord)
		mouvR.avancer2(550);
		mouvP.ouvrirPince();

		// 4e palet : R noir -> Palet Jaune x Bleu (diagonale arrière droite) modifier angle empirique du 4
		mouvR.tournerAngle2(190); // Normalisé automatiquement en -140° (chemin le plus court)
		mouvR.avancer2(1200);
		mouvP.fermerPince();

		mouvR.tournerAngle2(160); // Demi-tour vers R central
		mouvR.avancer2(1200);
		mouvP.ouvrirPince();

		// Aller au centre pour scanner et déposer un palet
		mouvP.fermerPince();
		mouvR.tournerAngle2(178); // Normalisé automatiquement en -40° pour revenir face au Nord
		mouvR.avancer2(1200);

		// Recalage de la boussole : le robot est au centre, face au Sud
		mouvR.departSurPositionR(0);
		mouvR.definirPosition(1200, 0, Mouvements.SUD); // a ajuster
		mouvR.setFiltrerHorsTerrain(true);

		// Points de scan : centre, puis centres de cases (loin des palets de la grille)
		float[][] points = { {1200, 0}, {950, 200}, {1450, 200}, {950, -200}, {1450, -200} };
		int p = 0;

		try {
			while (!mouvR.echapAppuye()) {
				float d = mouvR.relevesEtViserPalet();

				if (d > 0 && mouvR.allerPrendrePalet(d)) {
					mouvR.deposerEnButAdverse();
					p = 0; // succès : retour au centre
				} else {
					p = (p + 1) % points.length; // échec : autre point de scan
				}

				if (!mouvR.echapAppuye()) {
					mouvR.allerAuPoint(points[p][0], points[p][1]);
				}
			}
		} catch (IOException e) {
			e.printStackTrace();
		}
	}
}
