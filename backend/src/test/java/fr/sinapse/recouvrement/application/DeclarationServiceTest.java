package fr.sinapse.recouvrement.application;

import fr.sinapse.recouvrement.domain.AvisEcheancePublisher;
import fr.sinapse.recouvrement.domain.Bareme;
import fr.sinapse.recouvrement.domain.CalculException;
import fr.sinapse.recouvrement.domain.CompteRepository;
import fr.sinapse.recouvrement.domain.Declaration;
import fr.sinapse.recouvrement.domain.DeclarationDejaDeposeeException;
import fr.sinapse.recouvrement.domain.DeclarationRepository;
import fr.sinapse.recouvrement.domain.EmployeurInconnuException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class DeclarationServiceTest {

    private static final String EMPLOYEUR_ID = "EMP-001";
    private static final YearMonth PERIODE = YearMonth.of(2026, 1);
    private static final BigDecimal MONTANT_COTISATIONS = new BigDecimal("100.00");

    private DeclarationRepository declarationRepo;
    private CompteRepository compteRepo;
    private AvisEcheancePublisher avisEcheancePublisher;
    private DeclarationService declarationService;

    @BeforeEach
    void setUp() {
        declarationRepo = mock(DeclarationRepository.class);
        compteRepo = mock(CompteRepository.class);
        avisEcheancePublisher = mock(AvisEcheancePublisher.class);
        declarationService = new DeclarationService(declarationRepo, compteRepo, new Bareme(), avisEcheancePublisher);
    }

    @Test
    void givenADeclarationThenDeposerShouldCreateItAndUpdateSolde() throws Exception {
        Declaration declaration = createDeclaration("1000.00");
        when(declarationRepo.enregistrerSiPeriodeLibre(declaration)).thenReturn(true);

        assertThat(declarationService.deposer(declaration)).isTrue();

        verify(compteRepo).majSolde(EMPLOYEUR_ID, MONTANT_COTISATIONS);
        verify(avisEcheancePublisher).publier(EMPLOYEUR_ID, PERIODE);
    }

    @Test
    void givenANegativeAssietteThenDeposerShouldThrowWithoutUpdatingSoldeNorPublishing() {
        Declaration declaration = createDeclaration("-1.00");
        when(declarationRepo.enregistrerSiPeriodeLibre(declaration)).thenReturn(true);

        assertThatThrownBy(() -> declarationService.deposer(declaration)).isInstanceOf(CalculException.class);

        verifyNoInteractions(compteRepo, avisEcheancePublisher);
    }

    @Test
    void givenAMissingCompteThenDeposerShouldThrowWithoutPublishing() throws Exception {
        Declaration declaration = createDeclaration("1000.00");
        when(declarationRepo.enregistrerSiPeriodeLibre(declaration)).thenReturn(true);
        doThrow(new EmployeurInconnuException(EMPLOYEUR_ID)).when(compteRepo).majSolde(EMPLOYEUR_ID, MONTANT_COTISATIONS);

        assertThatThrownBy(() -> declarationService.deposer(declaration)).isInstanceOf(EmployeurInconnuException.class);

        verifyNoInteractions(avisEcheancePublisher);
    }

    @Test
    void givenTheSameDeclarationAlreadyDeposeeThenDeposerShouldSucceedWithoutCreatingNorUpdatingSolde() throws Exception {
        when(declarationRepo.enregistrerSiPeriodeLibre(any())).thenReturn(false);
        when(declarationRepo.trouver(EMPLOYEUR_ID, PERIODE)).thenReturn(Optional.of(createDeclaration("1000.00")));

        assertThat(declarationService.deposer(createDeclaration("1000.0"))).isFalse();

        verifyNoInteractions(compteRepo, avisEcheancePublisher);
    }

    @Test
    void givenAnotherDeclarationAlreadyDeposeeForThePeriodeThenDeposerShouldThrowWithoutUpdatingSolde() {
        when(declarationRepo.enregistrerSiPeriodeLibre(any())).thenReturn(false);
        when(declarationRepo.trouver(EMPLOYEUR_ID, PERIODE)).thenReturn(Optional.of(createDeclaration("1000.00")));

        assertThatThrownBy(() -> declarationService.deposer(createDeclaration("500.00")))
                .isInstanceOf(DeclarationDejaDeposeeException.class);

        verifyNoInteractions(compteRepo, avisEcheancePublisher);
    }

    private Declaration createDeclaration(String assiette) {
        return new Declaration(EMPLOYEUR_ID, PERIODE, new BigDecimal(assiette));
    }

}
