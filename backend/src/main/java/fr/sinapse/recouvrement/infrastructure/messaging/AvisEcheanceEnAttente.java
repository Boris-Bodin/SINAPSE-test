package fr.sinapse.recouvrement.infrastructure.messaging;

import java.time.YearMonth;

record AvisEcheanceEnAttente(String employeurId, YearMonth periode) {

    String identifiantDeduplication() {
        return "avis-echeance:" + employeurId + ":" + periode;
    }
}
