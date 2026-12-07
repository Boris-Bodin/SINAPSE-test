package fr.sinapse.recouvrement.application;

import fr.sinapse.TestcontainersConfiguration;
import fr.sinapse.recouvrement.domain.CalculException;
import fr.sinapse.recouvrement.domain.Declaration;
import fr.sinapse.recouvrement.domain.DeclarationDejaDeposeeException;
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

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Duration;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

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

    @Autowired
    private DataSource dataSource;

    private JmsTemplate avisEcheanceReader;

    @BeforeEach
    void setUp() {
        avisEcheanceReader = new JmsTemplate(connectionFactory);
        avisEcheanceReader.setReceiveTimeout(1_000);
    }

    @Test
    void deposerPersistsDeclarationCreditsSoldeAndPublishesAvisEcheance() throws Exception {
        int declarationsAvant = countDeclarations();
        BigDecimal soldeAvant = soldeEmployeur();

        declarationService.deposer(declaration(YearMonth.of(2025, 1), "1000.00"));

        assertThat(countDeclarations()).isEqualTo(declarationsAvant + 1);
        assertThat(soldeEmployeur()).isEqualByComparingTo(soldeAvant.add(new BigDecimal("100.00")));
        assertThat(avisEcheanceReader.receiveAndConvert(AVIS_ECHEANCE)).isEqualTo(EMPLOYEUR_ID);
    }

    @Test
    void deposerRollsBackDeclarationWhenCalculFails() {
        int declarationsAvant = countDeclarations();
        BigDecimal soldeAvant = soldeEmployeur();

        assertThatThrownBy(() -> declarationService.deposer(declaration(YearMonth.of(2025, 2), "-1.00")))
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
                declarationService.deposer(declaration(YearMonth.of(2025, 3), "1000.00"));
            } catch (CalculException | DeclarationDejaDeposeeException e) {
                throw new IllegalStateException(e);
            }
            status.setRollbackOnly();
        });

        assertThat(countDeclarations()).isEqualTo(declarationsAvant);
        assertThat(avisEcheanceReader.receiveAndConvert(AVIS_ECHEANCE)).isNull();
    }

    @Test
    void deposerRejectsASecondDeclarationForTheSamePeriode() throws Exception {
        YearMonth periode = YearMonth.of(2025, 4);
        declarationService.deposer(declaration(periode, "1000.00"));
        avisEcheanceReader.receiveAndConvert(AVIS_ECHEANCE);
        int declarationsAvant = countDeclarations();
        BigDecimal soldeAvant = soldeEmployeur();

        assertThatThrownBy(() -> declarationService.deposer(declaration(periode, "500.00")))
                .isInstanceOf(DeclarationDejaDeposeeException.class);

        assertThat(countDeclarations()).isEqualTo(declarationsAvant);
        assertThat(soldeEmployeur()).isEqualByComparingTo(soldeAvant);
        assertThat(avisEcheanceReader.receiveAndConvert(AVIS_ECHEANCE)).isNull();
    }

    @Test
    void deposerAcceptsTheSameDeclarationAgainWithoutCreditingSoldeAgain() throws Exception {
        YearMonth periode = YearMonth.of(2025, 5);
        declarationService.deposer(declaration(periode, "1000.00"));
        avisEcheanceReader.receiveAndConvert(AVIS_ECHEANCE);
        BigDecimal soldeAvant = soldeEmployeur();

        assertThat(declarationService.deposer(declaration(periode, "1000.00"))).isFalse();

        assertThat(countDeclarations(periode)).isEqualTo(1);
        assertThat(soldeEmployeur()).isEqualByComparingTo(soldeAvant);
        assertThat(avisEcheanceReader.receiveAndConvert(AVIS_ECHEANCE)).isNull();
    }

    @Test
    void twoConcurrentIdenticalDepotsBothSucceedAndCreditSoldeOnce() throws Exception {
        YearMonth periode = YearMonth.of(2025, 6);
        BigDecimal soldeAvant = soldeEmployeur();
        ExecutorService instances = Executors.newFixedThreadPool(2);
        List<Future<Boolean>> depots = new ArrayList<>();

        // Holding the compte row keeps the first depot uncommitted until the second one is in flight too,
        // so both really race on the same periode instead of running one after the other.
        try (Connection verrouCompte = dataSource.getConnection()) {
            verrouCompte.setAutoCommit(false);
            verrouillerCompte(verrouCompte);
            for (int i = 0; i < 2; i++) {
                depots.add(instances.submit(() -> declarationService.deposer(declaration(periode, "1000.00"))));
            }
            attendreTransactionsBloquees(2);
            verrouCompte.commit();
        } finally {
            instances.shutdown();
        }

        assertThat(declarationsCreees(depots)).containsExactlyInAnyOrder(true, false);
        assertThat(countDeclarations(periode)).isEqualTo(1);
        assertThat(soldeEmployeur()).isEqualByComparingTo(soldeAvant.add(new BigDecimal("100.00")));
        assertThat(avisEcheanceReader.receiveAndConvert(AVIS_ECHEANCE)).isEqualTo(EMPLOYEUR_ID);
        assertThat(avisEcheanceReader.receiveAndConvert(AVIS_ECHEANCE)).isNull();
    }

    private void verrouillerCompte(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("select solde from compte where employeur_id = ? for update")) {
            statement.setString(1, EMPLOYEUR_ID);
            statement.execute();
        }
    }

    private void attendreTransactionsBloquees(int attendues) throws InterruptedException {
        long limite = System.nanoTime() + Duration.ofSeconds(10).toNanos();
        while (transactionsBloquees() < attendues) {
            if (System.nanoTime() > limite) {
                throw new AssertionError("Moins de " + attendues + " transactions en attente de verrou après 10 s");
            }
            Thread.sleep(20);
        }
    }

    private int transactionsBloquees() {
        return jdbcTemplate.queryForObject("select count(distinct pid) from pg_locks where not granted", Integer.class);
    }

    private static List<Boolean> declarationsCreees(List<Future<Boolean>> depots) throws Exception {
        List<Boolean> creees = new ArrayList<>();
        for (Future<Boolean> depot : depots) {
            creees.add(depot.get(10, TimeUnit.SECONDS));
        }
        return creees;
    }

    private Declaration declaration(YearMonth periode, String assiette) {
        return new Declaration(EMPLOYEUR_ID, periode, new BigDecimal(assiette));
    }

    private int countDeclarations() {
        return jdbcTemplate.queryForObject("select count(*) from declaration", Integer.class);
    }

    private int countDeclarations(YearMonth periode) {
        return jdbcTemplate.queryForObject("select count(*) from declaration where employeur_id = ? and annee = ? and mois = ?",
                Integer.class, EMPLOYEUR_ID, periode.getYear(), periode.getMonthValue());
    }

    private BigDecimal soldeEmployeur() {
        return jdbcTemplate.queryForObject("select solde from compte where employeur_id = ?", BigDecimal.class, EMPLOYEUR_ID);
    }

}
