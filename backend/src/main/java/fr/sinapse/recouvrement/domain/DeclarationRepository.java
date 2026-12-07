package fr.sinapse.recouvrement.domain;

import java.time.YearMonth;

public interface DeclarationRepository {

    void save(Declaration declaration);

    boolean existePour(String employeurId, YearMonth periode);
}
