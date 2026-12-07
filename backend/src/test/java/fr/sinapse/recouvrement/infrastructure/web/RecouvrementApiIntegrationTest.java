package fr.sinapse.recouvrement.infrastructure.web;

import fr.sinapse.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class RecouvrementApiIntegrationTest {

    private static final String EMPLOYEUR_ID = "EMP-001";

    @Autowired
    private MockMvcTester mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void connexionReturnsTheKnownEmployeur() {
        assertThat(connecter(EMPLOYEUR_ID, new MockHttpSession()))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.employeurId").isEqualTo(EMPLOYEUR_ID);
    }

    @Test
    void connexionRejectsAnUnknownEmployeur() {
        assertThat(connecter("EMP-INCONNU", new MockHttpSession())).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void connexionRejectsABlankIdentifiant() {
        assertThat(connecter(" ", new MockHttpSession())).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void aRejectedConnexionEndsThePreviousEmployeurSession() {
        MockHttpSession session = sessionConnectee();

        assertThat(connecter("EMP-INCONNU", session)).hasStatus(HttpStatus.NOT_FOUND);

        assertThat(deposer(EMPLOYEUR_ID, session, 8, 2024, "1000.00")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void depotCreatesTheDeclarationOfTheConnectedEmployeur() {
        MockHttpSession session = sessionConnectee();

        assertThat(deposer(EMPLOYEUR_ID, session, 1, 2024, "1000.00"))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson().isLenientlyEqualTo(confirmation(1, 2024, "1000.00"));
    }

    @Test
    void depotOfTheSameDeclarationAgainConfirmsItWithOk() {
        MockHttpSession session = sessionConnectee();
        deposer(EMPLOYEUR_ID, session, 6, 2024, "1000.00");

        assertThat(deposer(EMPLOYEUR_ID, session, 6, 2024, "1000.00"))
                .hasStatusOk()
                .bodyJson().isLenientlyEqualTo(confirmation(6, 2024, "1000.00"));
    }

    @Test
    void depotRejectsASecondDeclarationForTheSamePeriode() {
        MockHttpSession session = sessionConnectee();
        deposer(EMPLOYEUR_ID, session, 2, 2024, "1000.00");

        assertThat(deposer(EMPLOYEUR_ID, session, 2, 2024, "500.00")).hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    void depotRejectsANegativeMontant() {
        assertThat(deposer(EMPLOYEUR_ID, sessionConnectee(), 3, 2024, "-1.00"))
                .hasStatus(HttpStatus.UNPROCESSABLE_ENTITY);
    }

    @Test
    void depotRejectsAnInvalidMois() {
        assertThat(deposer(EMPLOYEUR_ID, sessionConnectee(), 13, 2024, "1000.00"))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void depotRejectsAMontantWithMoreThanTwoDecimals() {
        assertThat(deposer(EMPLOYEUR_ID, sessionConnectee(), 7, 2024, "1000.001"))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void depotRejectsAFractionalMois() {
        assertThat(deposer(EMPLOYEUR_ID, sessionConnectee(), """
                {"mois": 3.9, "annee": 2024, "montant": 1000.00}
                """)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void depotKeepsEveryDigitOfAMontantSentAsADecimalString() {
        assertThat(deposer(EMPLOYEUR_ID, sessionConnectee(), """
                {"mois": 9, "annee": 2024, "montant": "12345678901234567.89"}
                """)).hasStatus(HttpStatus.CREATED);

        assertThat(jdbcTemplate.queryForObject("select assiette from declaration where employeur_id = ? and annee = 2024 and mois = 9",
                BigDecimal.class, EMPLOYEUR_ID)).isEqualTo(new BigDecimal("12345678901234567.89"));
    }

    @Test
    void depotRequiresAConnectedEmployeur() {
        assertThat(deposer(EMPLOYEUR_ID, new MockHttpSession(), 4, 2024, "1000.00"))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void depotRefusesAnotherEmployeurThanTheConnectedOne() {
        assertThat(deposer("EMP-002", sessionConnectee(), 5, 2024, "1000.00"))
                .hasStatus(HttpStatus.FORBIDDEN);
    }

    private MockHttpSession sessionConnectee() {
        MockHttpSession session = new MockHttpSession();
        assertThat(connecter(EMPLOYEUR_ID, session)).hasStatusOk();
        return session;
    }

    private static String confirmation(int mois, int annee, String montant) {
        return """
                {"employeurId": "%s", "mois": %d, "annee": %d, "montant": %s}
                """.formatted(EMPLOYEUR_ID, mois, annee, montant);
    }

    private MvcTestResult connecter(String employeurId, MockHttpSession session) {
        return mockMvc.post().uri("/api/connexion")
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"employeurId": "%s"}
                        """.formatted(employeurId))
                .exchange();
    }

    private MvcTestResult deposer(String employeurId, MockHttpSession session, int mois, int annee, String montant) {
        return deposer(employeurId, session, """
                {"mois": %d, "annee": %d, "montant": %s}
                """.formatted(mois, annee, montant));
    }

    private MvcTestResult deposer(String employeurId, MockHttpSession session, String corps) {
        return mockMvc.post().uri("/api/employeurs/{employeurId}/declarations", employeurId)
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corps)
                .exchange();
    }

}
