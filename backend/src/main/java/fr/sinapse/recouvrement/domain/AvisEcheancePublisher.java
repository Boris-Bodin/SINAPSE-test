package fr.sinapse.recouvrement.domain;

import java.time.YearMonth;

public interface AvisEcheancePublisher {

    void publier(String employeurId, YearMonth periode);
}
