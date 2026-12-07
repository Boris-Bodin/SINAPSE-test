package fr.sinapse.recouvrement.domain;

import java.math.BigDecimal;

public interface CompteRepository {

    void majSolde(String employeurId, BigDecimal montant);

    boolean existe(String employeurId);
}
