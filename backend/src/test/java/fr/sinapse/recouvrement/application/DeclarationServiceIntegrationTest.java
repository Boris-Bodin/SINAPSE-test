package fr.sinapse.recouvrement.application;

import fr.sinapse.TestcontainersConfiguration;
import fr.sinapse.recouvrement.domain.CalculException;
import fr.sinapse.recouvrement.domain.Declaration;
import jakarta.jms.ConnectionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class DeclarationServiceIntegrationTest {

    private static final String EMPLOYEUR_ID = "EMP-001";
    private static final String AVIS_ECHEANCE = "avis-echeance";

    @Autowired
    private DeclarationService declarationService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ConnectionFactory connectionFactory;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private JmsTemplate avisEcheanceReader;

    @BeforeEach
    void setUp() {
        avisEcheanceReader = new JmsTemplate(connectionFactory);
        avisEcheanceReader.setReceiveTimeout(1_000);
    }

    @Test
    void deposerPersistsDeclarationCreditsSoldeAndPublishesAvisEcheance() throws CalculException {
        int declarationsAvant = countDeclarations();
        BigDecimal soldeAvant = soldeEmployeur();

        declarationService.deposer(new Declaration(EMPLOYEUR_ID, new BigDecimal("1000.00")));

        assertThat(countDeclarations()).isEqualTo(declarationsAvant + 1);
        assertThat(soldeEmployeur()).isEqualByComparingTo(soldeAvant.add(new BigDecimal("100.00")));
        assertThat(avisEcheanceReader.receiveAndConvert(AVIS_ECHEANCE)).isEqualTo(EMPLOYEUR_ID);
    }

    @Test
    void deposerRollsBackDeclarationWhenCalculFails() {
        int declarationsAvant = countDeclarations();
        BigDecimal soldeAvant = soldeEmployeur();

        assertThatThrownBy(() -> declarationService.deposer(new Declaration(EMPLOYEUR_ID, new BigDecimal("-1.00"))))
                .isInstanceOf(CalculException.class);

        assertThat(countDeclarations()).isEqualTo(declarationsAvant);
        assertThat(soldeEmployeur()).isEqualByComparingTo(soldeAvant);
        assertThat(avisEcheanceReader.receiveAndConvert(AVIS_ECHEANCE)).isNull();
    }

    @Test
    void deposerPublishesNothingWhenTransactionIsRolledBack() {
        int declarationsAvant = countDeclarations();

        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            try {
                declarationService.deposer(new Declaration(EMPLOYEUR_ID, new BigDecimal("1000.00")));
            } catch (CalculException e) {
                throw new IllegalStateException(e);
            }
            status.setRollbackOnly();
        });

        assertThat(countDeclarations()).isEqualTo(declarationsAvant);
        assertThat(avisEcheanceReader.receiveAndConvert(AVIS_ECHEANCE)).isNull();
    }

    private int countDeclarations() {
        return jdbcTemplate.queryForObject("select count(*) from declaration", Integer.class);
    }

    private BigDecimal soldeEmployeur() {
        return jdbcTemplate.queryForObject("select solde from compte where employeur_id = ?", BigDecimal.class, EMPLOYEUR_ID);
    }

}
