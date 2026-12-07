package fr.sinapse.recouvrement.infrastructure.persistence;

import fr.sinapse.recouvrement.domain.CompteRepository;
import fr.sinapse.recouvrement.domain.EmployeurInconnuException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
@RequiredArgsConstructor
class JpaCompteRepository implements CompteRepository {

    private final CompteJpaRepository compteJpaRepository;

    @Override
    public void majSolde(String employeurId, BigDecimal montant) throws EmployeurInconnuException {
        if (compteJpaRepository.crediterSolde(employeurId, montant) != 1) {
            throw new EmployeurInconnuException(employeurId);
        }
    }

    @Override
    public boolean existe(String employeurId) {
        return compteJpaRepository.existsById(employeurId);
    }
}
