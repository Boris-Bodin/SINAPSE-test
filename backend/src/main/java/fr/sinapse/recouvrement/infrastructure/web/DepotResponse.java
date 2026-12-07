package fr.sinapse.recouvrement.infrastructure.web;

import fr.sinapse.recouvrement.domain.Declaration;

import java.math.BigDecimal;

record DepotResponse(String employeurId, int mois, int annee, BigDecimal montant) {

    static DepotResponse from(Declaration declaration) {
        return new DepotResponse(declaration.getEmployeurId(), declaration.getPeriode().getMonthValue(),
                declaration.getPeriode().getYear(), declaration.getAssiette());
    }
}
