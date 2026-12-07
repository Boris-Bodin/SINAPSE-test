package fr.sinapse.recouvrement.infrastructure.persistence;

import fr.sinapse.recouvrement.domain.Declaration;
import fr.sinapse.recouvrement.domain.DeclarationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.YearMonth;
import java.util.Optional;

@Component
@RequiredArgsConstructor
class JpaDeclarationRepository implements DeclarationRepository {

    private final DeclarationJpaRepository declarationJpaRepository;
    private final DeclarationEntityMapper declarationEntityMapper;

    @Override
    public boolean enregistrerSiPeriodeLibre(Declaration declaration) {
        YearMonth periode = declaration.getPeriode();
        int lignesInserees = declarationJpaRepository.insererSiPeriodeLibre(declaration.getEmployeurId(),
                periode.getYear(), periode.getMonthValue(), declaration.getAssiette());
        return lignesInserees == 1;
    }

    @Override
    public Optional<Declaration> trouver(String employeurId, YearMonth periode) {
        return declarationJpaRepository.findByEmployeurIdAndAnneeAndMois(employeurId, periode.getYear(), periode.getMonthValue())
                .map(declarationEntityMapper::toDomain);
    }
}
