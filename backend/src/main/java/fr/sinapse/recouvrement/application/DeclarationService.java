package fr.sinapse.recouvrement.application;

import fr.sinapse.recouvrement.domain.AvisEcheancePublisher;
import fr.sinapse.recouvrement.domain.Bareme;
import fr.sinapse.recouvrement.domain.CalculException;
import fr.sinapse.recouvrement.domain.CompteRepository;
import fr.sinapse.recouvrement.domain.Declaration;
import fr.sinapse.recouvrement.domain.DeclarationDejaDeposeeException;
import fr.sinapse.recouvrement.domain.DeclarationRepository;
import fr.sinapse.recouvrement.domain.EmployeurInconnuException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class DeclarationService {

    private final DeclarationRepository declarationRepo;
    private final CompteRepository compteRepo;
    private final Bareme bareme;
    private final AvisEcheancePublisher avisEcheancePublisher;

    @Transactional(rollbackFor = {CalculException.class, EmployeurInconnuException.class})
    public boolean deposer(Declaration d)
            throws CalculException, DeclarationDejaDeposeeException, EmployeurInconnuException {
        if (!declarationRepo.enregistrerSiPeriodeLibre(d)) {
            verifierMemeContenu(d);
            return false;
        }
        calculerCotisations(d);
        avisEcheancePublisher.publier(d.getEmployeurId(), d.getPeriode());
        return true;
    }

    private void verifierMemeContenu(Declaration d) throws DeclarationDejaDeposeeException {
        Declaration existante = declarationRepo.trouver(d.getEmployeurId(), d.getPeriode())
                .orElseThrow(() -> new IllegalStateException(
                        "Période " + d.getPeriode() + " occupée sans déclaration pour l'employeur " + d.getEmployeurId()));
        if (!existante.aLeMemeContenuQue(d)) {
            throw new DeclarationDejaDeposeeException(d.getEmployeurId(), d.getPeriode());
        }
    }

    private void calculerCotisations(Declaration d) throws CalculException, EmployeurInconnuException {
        BigDecimal montant = bareme.calculer(d);
        compteRepo.majSolde(d.getEmployeurId(), montant);
    }
}
