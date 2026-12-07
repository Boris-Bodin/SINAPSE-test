package fr.sinapse.recouvrement.application;

import org.springframework.stereotype.Service;

@Service
public class DeclarationService {

    public void deposer(Declaration d) throws CalculException {
        declarationRepo.save(d);
        calculerCotisations(d);
        jmsTemplate.convertAndSend("avis-echeance", d.getEmployeurId());
    }

    @Transactional
    private void calculerCotisations(Declaration d) throws CalculException {
        BigDecimal montant = bareme.calculer(d);
        compteRepo.majSolde(d.getEmployeurId(), montant);
    }
}
