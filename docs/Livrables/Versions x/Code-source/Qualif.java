import java.io.IOException;

/**
 * Programme de la qualification (Run As -> LeJOS EV3 Program, à la place de Pixou).
 * En qualif on est seul sur le terrain : le robot ramasse d'abord 4 palets à l'aveugle, avec
 * des angles et des distances trouvés en testant (sans utiliser les capteurs). Ensuite il va
 * au centre et fait des scans en boucle, comme le programme des matchs.
 * Le robot part dès le lancement. On le pose sur le repère R face à la ligne rouge, pinces
 * fermées.
 */
public class Qualif {
	public static MouvPince mouvP = new MouvPince();
	public static Perception percept = new Perception();
	public static Mouvements mouvR = new Mouvements(mouvP, percept);

	public static void main(String[] args) {

		mouvR.getPilot().setLinearAcceleration(300);
		mouvR.vitesseRapide();
		// on ouvre les pinces avant de partir
		mouvP.ouvrirPince();

		// 1er palet : depuis le R rouge, palet au croisement rouge / vert
		mouvR.avancer2(450);
		mouvP.fermerPince();
		mouvR.tournerAngle2(-10);
		mouvR.avancer2(2000);
		mouvP.ouvrirPince();

		// 2e palet : depuis le R noir, palet au croisement rouge / bleu (en diagonale, derrière
		// à gauche)
		mouvR.tournerAngle2(152);
		mouvR.avancer2(630);
		mouvP.fermerPince();

		mouvR.tournerAngle2(190); // demi-tour vers le R du milieu (190 devient -170)
		mouvR.avancer2(700);
		mouvP.ouvrirPince();

		// 3e palet : depuis le R noir, palet au croisement noir / bleu (tout droit derrière).
		// Angle trouvé en testant, à retoucher si besoin.
		mouvR.tournerAngle2(220); // devient -140
		mouvR.avancer2(600);
		mouvP.fermerPince();

		mouvR.tournerAngle2(186); // demi-tour vers le R du milieu, face au Nord (devient -174)
		mouvR.avancer2(550);
		mouvP.ouvrirPince();

		// 4e palet : depuis le R noir, palet au croisement jaune / bleu (en diagonale, derrière
		// à droite). Angle trouvé en testant, à retoucher si besoin.
		mouvR.tournerAngle2(190); // devient -170
		mouvR.avancer2(1200);
		mouvP.fermerPince();

		mouvR.tournerAngle2(160); // demi-tour vers le R du milieu
		mouvR.avancer2(1200);
		mouvP.ouvrirPince();

		// on va au centre du terrain pour scanner
		mouvP.fermerPince();
		mouvR.tournerAngle2(178);
		mouvR.avancer2(1200);

		// on recale la boussole : le robot est au centre, face au Sud
		mouvR.departSurPositionR(0);
		mouvR.definirPosition(1200, 0, Mouvements.SUD); // à ajuster
		mouvR.setFiltrerHorsTerrain(true);

		// points de scan : le centre, puis le milieu des cases autour (loin des palets)
		float[][] points = { {1200, 0}, {950, 200}, {1450, 200}, {950, -200}, {1450, -200} };
		int p = 0;

		try {
			while (!mouvR.echapAppuye()) {
				float d = mouvR.relevesEtViserPalet();

				if (d > 0 && mouvR.allerPrendrePalet(d)) {
					mouvR.deposerEnButAdverse();
					p = 0; // palet déposé : on revient scanner au centre
				} else {
					p = (p + 1) % points.length; // raté : on essaie un autre point de scan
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
