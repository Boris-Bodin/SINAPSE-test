package fr.sinapse.recouvrement.domain;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Component
public class Bareme {

    private static final BigDecimal TAUX = new BigDecimal("0.10");

    public BigDecimal calculer(Declaration declaration) throws CalculException {
        BigDecimal assiette = declaration.getAssiette();
        if (assiette == null || assiette.signum() < 0) {
            throw new CalculException("Assiette invalide pour l'employeur " + declaration.getEmployeurId());
        }
        return assiette.multiply(TAUX).setScale(2, RoundingMode.HALF_UP);
    }
}
