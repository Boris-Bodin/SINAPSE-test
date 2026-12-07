package fr.sinapse.recouvrement.infrastructure.web;

import fr.sinapse.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class RecouvrementApiIntegrationTest {

    private static final String EMPLOYEUR_ID = "EMP-001";

    @Autowired
    private MockMvcTester mockMvc;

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
    void depotCreatesTheDeclarationOfTheConnectedEmployeur() {
        MockHttpSession session = sessionConnectee();

        assertThat(deposer(EMPLOYEUR_ID, session, 1, 2024, "1000.00")).hasStatus(HttpStatus.CREATED);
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
        return mockMvc.post().uri("/api/employeurs/{employeurId}/declarations", employeurId)
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"mois": %d, "annee": %d, "montant": %s}
                        """.formatted(mois, annee, montant))
                .exchange();
    }

}
