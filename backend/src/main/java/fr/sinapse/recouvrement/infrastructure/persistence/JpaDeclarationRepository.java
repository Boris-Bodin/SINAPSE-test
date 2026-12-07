package fr.sinapse.recouvrement.infrastructure.persistence;

import fr.sinapse.recouvrement.domain.Declaration;
import fr.sinapse.recouvrement.domain.DeclarationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.YearMonth;

@Component
@RequiredArgsConstructor
class JpaDeclarationRepository implements DeclarationRepository {

    private final DeclarationJpaRepository declarationJpaRepository;
    private final DeclarationEntityMapper declarationEntityMapper;

    @Override
    public void save(Declaration declaration) {
        declarationJpaRepository.save(declarationEntityMapper.toEntity(declaration));
    }

    @Override
    public boolean existePour(String employeurId, YearMonth periode) {
        return declarationJpaRepository.existsByEmployeurIdAndAnneeAndMois(employeurId, periode.getYear(), periode.getMonthValue());
    }
}
