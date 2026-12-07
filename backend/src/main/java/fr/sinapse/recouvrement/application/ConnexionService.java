package fr.sinapse.recouvrement.application;

import fr.sinapse.recouvrement.domain.CompteRepository;
import fr.sinapse.recouvrement.domain.EmployeurInconnuException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ConnexionService {

    private final CompteRepository compteRepo;

    @Transactional(readOnly = true)
    public void connecter(String employeurId) throws EmployeurInconnuException {
        if (!compteRepo.existe(employeurId)) {
            throw new EmployeurInconnuException(employeurId);
        }
    }
}
