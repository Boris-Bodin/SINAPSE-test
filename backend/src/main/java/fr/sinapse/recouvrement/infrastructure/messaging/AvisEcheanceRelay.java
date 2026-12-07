package fr.sinapse.recouvrement.infrastructure.messaging;

import lombok.RequiredArgsConstructor;
import org.apache.activemq.artemis.api.core.Message;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jms.JmsException;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Slf4j
@Component
@RequiredArgsConstructor
class AvisEcheanceRelay {

    private static final String AVIS_ECHEANCE = "avis-echeance";

    // Artemis drops a message whose id it has already received: an avis sent again because the process stopped
    // before confirming the first send in base reaches the queue only once.
    static final String DUPLICATE_DETECTION_ID = Message.HDR_DUPLICATE_DETECTION_ID.toString();

    private final AvisEcheanceOutbox outbox;
    private final JmsTemplate jmsTemplate;
    private final TransactionTemplate transactionTemplate;

    @Scheduled(fixedDelayString = "${recouvrement.avis-echeance.delai-publication}")
    void publierAvisEnAttente() {
        try {
            boolean avisPublie;
            do {
                avisPublie = Boolean.TRUE.equals(transactionTemplate.execute(status -> publierProchainAvis()));
            } while (avisPublie);
        } catch (JmsException e) {
            log.warn("Publication des avis d'échéance suspendue, nouvel essai au prochain cycle : {}", e.getMessage());
        }
    }

    // The avis stays locked until its send is confirmed in base: a failed send rolls back and leaves it pending.
    private boolean publierProchainAvis() {
        return outbox.reserverProchainEnAttente()
                .map(avis -> {
                    jmsTemplate.convertAndSend(AVIS_ECHEANCE, avis.employeurId(), message -> {
                        message.setStringProperty(DUPLICATE_DETECTION_ID, avis.identifiantDeduplication());
                        return message;
                    });
                    outbox.marquerPublie(avis);
                    return true;
                })
                .orElse(false);
    }
}
