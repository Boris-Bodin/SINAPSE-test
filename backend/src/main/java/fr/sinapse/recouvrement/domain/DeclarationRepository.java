package fr.sinapse.recouvrement.domain;

import java.time.YearMonth;
import java.util.Optional;

public interface DeclarationRepository {

    boolean enregistrerSiPeriodeLibre(Declaration declaration);

    Optional<Declaration> trouver(String employeurId, YearMonth periode);
}
