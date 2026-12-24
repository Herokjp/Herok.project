package org.starloco.locos.module;

import java.util.Map;
import java.util.TreeSet;

/** Hors serveur : ecrit les choix du module pour chaque reglage ; tests/donjons/parcours.py les suit avec les vrais scripts. */
public final class DonjonsVerif {
    public static void main(String[] args) {
        for (int nombre = Donjons.MIN; nombre <= Donjons.MAX; nombre++) {
            Map<Integer, Donjons.Plan> plans = Donjons.plans(nombre);
            for (Donjons.Plan plan : new java.util.HashSet<>(plans.values())) {
                StringBuilder gardees = new StringBuilder();
                for (int i = 0; i < plan.gardees().length; i++) {
                    if (!plan.gardees()[i]) continue;
                    Donjons.Salle salle = plan.donjon().salles().get(i);
                    gardees.append(gardees.isEmpty() ? "" : ",").append(salle.force() > 0 ? "" : "!");
                    for (int j = 0; j < salle.cartes().length; j++) gardees.append(j == 0 ? "" : "/").append(salle.cartes()[j]);
                }
                System.out.println("P\t" + nombre + "\t" + plan.donjon().nom() + "\t" + plan.combats() + "\t" + plan.donjon().combats() + "\t" + gardees);
                for (int de : new TreeSet<>(plan.rangs().keySet())) for (int vers : new TreeSet<>(plan.rangs().keySet())) {
                    int[] suite = plan.suite(de, vers);
                    if (suite != null) System.out.println("R\t" + nombre + "\t" + de + "\t" + vers + "\t" + suite[0] + "\t" + suite[1]);
                }
            }
        }
    }
}
