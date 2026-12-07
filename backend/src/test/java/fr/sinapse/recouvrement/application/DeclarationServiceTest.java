package fr.sinapse.recouvrement.application;

import fr.sinapse.recouvrement.domain.AvisEcheancePublisher;
import fr.sinapse.recouvrement.domain.Bareme;
import fr.sinapse.recouvrement.domain.CalculException;
import fr.sinapse.recouvrement.domain.CompteRepository;
import fr.sinapse.recouvrement.domain.Declaration;
import fr.sinapse.recouvrement.domain.DeclarationDejaDeposeeException;
import fr.sinapse.recouvrement.domain.DeclarationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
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
    void givenADeclarationThenDeposerShouldReturnVoidAndUpdateSolde() throws Exception {
        Declaration declaration = createDeclaration(new BigDecimal("1000.00"));

        declarationService.deposer(declaration);

        verify(declarationRepo).save(declaration);
        verify(compteRepo).majSolde(EMPLOYEUR_ID, MONTANT_COTISATIONS);
        verify(avisEcheancePublisher).publier(EMPLOYEUR_ID);
    }

    @Test
    void givenANegativeAssietteThenDeposerShouldThrowWithoutUpdatingSoldeNorPublishing() {
        Declaration declaration = createDeclaration(new BigDecimal("-1.00"));

        assertThatThrownBy(() -> declarationService.deposer(declaration)).isInstanceOf(CalculException.class);

        verifyNoInteractions(compteRepo, avisEcheancePublisher);
    }

    @Test
    void givenAnAlreadyDeclaredPeriodeThenDeposerShouldThrowWithoutSavingNorUpdatingSolde() {
        when(declarationRepo.existePour(EMPLOYEUR_ID, PERIODE)).thenReturn(true);
        Declaration declaration = createDeclaration(new BigDecimal("1000.00"));

        assertThatThrownBy(() -> declarationService.deposer(declaration))
                .isInstanceOf(DeclarationDejaDeposeeException.class);

        verify(declarationRepo, never()).save(any());
        verifyNoInteractions(compteRepo, avisEcheancePublisher);
    }

    private Declaration createDeclaration(BigDecimal assiette) {
        return new Declaration(EMPLOYEUR_ID, PERIODE, assiette);
    }

}
