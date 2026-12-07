package fr.sinapse.recouvrement.application;

import fr.sinapse.recouvrement.domain.CompteRepository;
import fr.sinapse.recouvrement.domain.EmployeurInconnuException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ConnexionServiceTest {

    private static final String EMPLOYEUR_ID = "EMP-001";

    private CompteRepository compteRepo;
    private ConnexionService connexionService;

    @BeforeEach
    void setUp() {
        compteRepo = mock(CompteRepository.class);
        connexionService = new ConnexionService(compteRepo);
    }

    @Test
    void connecterAcceptsAnExistingEmployeur() {
        when(compteRepo.existe(EMPLOYEUR_ID)).thenReturn(true);

        assertThatCode(() -> connexionService.connecter(EMPLOYEUR_ID)).doesNotThrowAnyException();
    }

    @Test
    void connecterRejectsAnUnknownEmployeur() {
        when(compteRepo.existe(EMPLOYEUR_ID)).thenReturn(false);

        assertThatThrownBy(() -> connexionService.connecter(EMPLOYEUR_ID))
                .isInstanceOf(EmployeurInconnuException.class)
                .hasMessageContaining(EMPLOYEUR_ID);
    }

}
