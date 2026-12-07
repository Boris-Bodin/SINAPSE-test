package fr.sinapse.recouvrement.infrastructure.messaging;

import fr.sinapse.recouvrement.domain.AvisEcheancePublisher;
import lombok.RequiredArgsConstructor;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
@RequiredArgsConstructor
class JmsAvisEcheancePublisher implements AvisEcheancePublisher {

    private static final String AVIS_ECHEANCE = "avis-echeance";

    private final JmsTemplate jmsTemplate;

    @Override
    public void publier(String employeurId) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                jmsTemplate.convertAndSend(AVIS_ECHEANCE, employeurId);
            }
        });
    }
}
