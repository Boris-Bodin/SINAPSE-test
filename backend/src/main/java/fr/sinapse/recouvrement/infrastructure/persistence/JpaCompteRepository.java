package fr.sinapse.recouvrement.infrastructure.persistence;

import fr.sinapse.recouvrement.domain.CompteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
@RequiredArgsConstructor
class JpaCompteRepository implements CompteRepository {

    private final CompteJpaRepository compteJpaRepository;

    @Override
    public void majSolde(String employeurId, BigDecimal montant) {
        compteJpaRepository.crediterSolde(employeurId, montant);
    }

    @Override
    public boolean existe(String employeurId) {
        return compteJpaRepository.existsById(employeurId);
    }
}
