package fr.sinapse.recouvrement.application;

import fr.sinapse.TestcontainersConfiguration;
import fr.sinapse.recouvrement.domain.CalculException;
import fr.sinapse.recouvrement.domain.Declaration;
import fr.sinapse.recouvrement.domain.DeclarationDejaDeposeeException;
import fr.sinapse.recouvrement.domain.EmployeurInconnuException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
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

    @Autowired
    private DeclarationService declarationService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private DataSource dataSource;

    @Test
    void deposerPersistsDeclarationCreditsSoldeAndRecordsAvisEcheance() throws Exception {
        YearMonth periode = YearMonth.of(2025, 1);
        int declarationsAvant = countDeclarations();
        BigDecimal soldeAvant = soldeEmployeur();

        declarationService.deposer(declaration(periode, "1000.00"));

        assertThat(countDeclarations()).isEqualTo(declarationsAvant + 1);
        assertThat(soldeEmployeur()).isEqualByComparingTo(soldeAvant.add(new BigDecimal("100.00")));
        assertThat(countAvis(periode)).isEqualTo(1);
    }

    @Test
    void deposerRollsBackDeclarationWhenCalculFails() {
        YearMonth periode = YearMonth.of(2025, 2);
        int declarationsAvant = countDeclarations();
        BigDecimal soldeAvant = soldeEmployeur();

        assertThatThrownBy(() -> declarationService.deposer(declaration(periode, "-1.00")))
                .isInstanceOf(CalculException.class);

        assertThat(countDeclarations()).isEqualTo(declarationsAvant);
        assertThat(soldeEmployeur()).isEqualByComparingTo(soldeAvant);
        assertThat(countAvis(periode)).isZero();
    }

    @Test
    void deposerRecordsNoAvisWhenTransactionIsRolledBack() {
        YearMonth periode = YearMonth.of(2025, 3);
        int declarationsAvant = countDeclarations();

        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            try {
                declarationService.deposer(declaration(periode, "1000.00"));
            } catch (CalculException | DeclarationDejaDeposeeException | EmployeurInconnuException e) {
                throw new IllegalStateException(e);
            }
            status.setRollbackOnly();
        });

        assertThat(countDeclarations()).isEqualTo(declarationsAvant);
        assertThat(countAvis(periode)).isZero();
    }

    @Test
    void deposerLeavesNoDeclarationNorAvisWhenTheCompteIsMissing() {
        String employeurSansCompte = "EMP-SANS-COMPTE";
        Declaration declaration = new Declaration(employeurSansCompte, YearMonth.of(2025, 7), new BigDecimal("1000.00"));

        assertThatThrownBy(() -> declarationService.deposer(declaration))
                .isInstanceOf(EmployeurInconnuException.class);

        assertThat(countLignesEmployeur("declaration", employeurSansCompte)).isZero();
        assertThat(countLignesEmployeur("avis_echeance", employeurSansCompte)).isZero();
    }

    @Test
    void deposerRejectsASecondDeclarationForTheSamePeriode() throws Exception {
        YearMonth periode = YearMonth.of(2025, 4);
        declarationService.deposer(declaration(periode, "1000.00"));
        int declarationsAvant = countDeclarations();
        BigDecimal soldeAvant = soldeEmployeur();

        assertThatThrownBy(() -> declarationService.deposer(declaration(periode, "500.00")))
                .isInstanceOf(DeclarationDejaDeposeeException.class);

        assertThat(countDeclarations()).isEqualTo(declarationsAvant);
        assertThat(soldeEmployeur()).isEqualByComparingTo(soldeAvant);
        assertThat(countAvis(periode)).isEqualTo(1);
    }

    @Test
    void deposerAcceptsTheSameDeclarationAgainWithoutCreditingSoldeAgain() throws Exception {
        YearMonth periode = YearMonth.of(2025, 5);
        declarationService.deposer(declaration(periode, "1000.00"));
        BigDecimal soldeAvant = soldeEmployeur();

        assertThat(declarationService.deposer(declaration(periode, "1000.00"))).isFalse();

        assertThat(countDeclarations(periode)).isEqualTo(1);
        assertThat(soldeEmployeur()).isEqualByComparingTo(soldeAvant);
        assertThat(countAvis(periode)).isEqualTo(1);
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
        assertThat(countAvis(periode)).isEqualTo(1);
    }

    @Test
    void twoConcurrentDepotsWithDifferentMontantsAcceptOneAndRejectTheOther() throws Exception {
        YearMonth periode = YearMonth.of(2025, 8);
        BigDecimal soldeAvant = soldeEmployeur();
        ExecutorService instances = Executors.newFixedThreadPool(2);
        Map<String, Future<Boolean>> depotsParAssiette = new LinkedHashMap<>();

        try (Connection verrouCompte = dataSource.getConnection()) {
            verrouCompte.setAutoCommit(false);
            verrouillerCompte(verrouCompte);
            for (String assiette : List.of("1000.00", "2000.00")) {
                depotsParAssiette.put(assiette, instances.submit(() -> declarationService.deposer(declaration(periode, assiette))));
            }
            attendreTransactionsBloquees(2);
            verrouCompte.commit();
        } finally {
            instances.shutdown();
        }

        BigDecimal assietteAcceptee = new BigDecimal(seuleAssietteAcceptee(depotsParAssiette));
        assertThat(countDeclarations(periode)).isEqualTo(1);
        assertThat(assietteDeclaree(periode)).isEqualByComparingTo(assietteAcceptee);
        assertThat(countAvis(periode)).isEqualTo(1);
        assertThat(soldeEmployeur()).isEqualByComparingTo(soldeAvant.add(assietteAcceptee.multiply(new BigDecimal("0.10"))));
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

    private static String seuleAssietteAcceptee(Map<String, Future<Boolean>> depotsParAssiette) throws Exception {
        List<String> acceptees = new ArrayList<>();
        for (Map.Entry<String, Future<Boolean>> depot : depotsParAssiette.entrySet()) {
            try {
                assertThat(depot.getValue().get(10, TimeUnit.SECONDS)).isTrue();
                acceptees.add(depot.getKey());
            } catch (ExecutionException e) {
                assertThat(e.getCause()).isInstanceOf(DeclarationDejaDeposeeException.class);
            }
        }
        assertThat(acceptees).hasSize(1);
        return acceptees.getFirst();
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

    private BigDecimal assietteDeclaree(YearMonth periode) {
        return jdbcTemplate.queryForObject("select assiette from declaration where employeur_id = ? and annee = ? and mois = ?",
                BigDecimal.class, EMPLOYEUR_ID, periode.getYear(), periode.getMonthValue());
    }

    private int countAvis(YearMonth periode) {
        return jdbcTemplate.queryForObject("select count(*) from avis_echeance where employeur_id = ? and annee = ? and mois = ?",
                Integer.class, EMPLOYEUR_ID, periode.getYear(), periode.getMonthValue());
    }

    private int countLignesEmployeur(String table, String employeurId) {
        return jdbcTemplate.queryForObject("select count(*) from " + table + " where employeur_id = ?", Integer.class, employeurId);
    }

    private BigDecimal soldeEmployeur() {
        return jdbcTemplate.queryForObject("select solde from compte where employeur_id = ?", BigDecimal.class, EMPLOYEUR_ID);
    }

}
