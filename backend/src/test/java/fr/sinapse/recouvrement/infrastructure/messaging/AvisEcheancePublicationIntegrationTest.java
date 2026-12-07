package fr.sinapse.recouvrement.infrastructure.messaging;

import eu.rekawek.toxiproxy.Proxy;
import eu.rekawek.toxiproxy.model.Toxic;
import eu.rekawek.toxiproxy.model.ToxicDirection;
import fr.sinapse.BrokerOutageTestcontainersConfiguration;
import org.apache.activemq.artemis.jms.client.ActiveMQConnectionFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.testcontainers.activemq.ArtemisContainer;

import javax.sql.DataSource;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Duration;
import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@Import(BrokerOutageTestcontainersConfiguration.class)
@SpringBootTest(properties = "recouvrement.avis-echeance.delai-publication=200ms")
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class AvisEcheancePublicationIntegrationTest {

    private static final String EMPLOYEUR_ID = "EMP-001";
    private static final String AVIS_ECHEANCE = "avis-echeance";
    private static final Duration DELAI_RECEPTION = Duration.ofSeconds(15);
    private static final Duration DELAI_ABSENCE = Duration.ofSeconds(2);

    @Autowired
    private MockMvcTester mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private Proxy brokerProxy;

    @Autowired
    private ArtemisContainer artemisContainer;

    private ActiveMQConnectionFactory connexionDirecteAuBroker;
    private JmsTemplate fileAvisEcheance;

    @BeforeEach
    void setUp() {
        // Reads the queue straight from the broker, whatever the state of the proxy the application goes through.
        connexionDirecteAuBroker = new ActiveMQConnectionFactory(artemisContainer.getBrokerUrl(),
                artemisContainer.getUser(), artemisContainer.getPassword());
        fileAvisEcheance = new JmsTemplate(connexionDirecteAuBroker);
    }

    @AfterEach
    void tearDown() throws IOException {
        retablirBroker();
        connexionDirecteAuBroker.close();
    }

    @Test
    void depotSucceedsWhileBrokerIsDownAndItsAvisReachesTheQueueOnceBrokerIsBack(CapturedOutput output) throws IOException {
        YearMonth periode = YearMonth.of(2023, 1);
        BigDecimal soldeAvant = soldeEmployeur();

        couperBroker();

        assertThat(deposer(periode)).hasStatus(HttpStatus.CREATED);
        await().atMost(DELAI_RECEPTION).until(() -> output.getOut().contains("nouvel essai au prochain cycle"));
        assertThat(avisPublie(periode)).isFalse();
        assertThat(recevoirAvis(DELAI_ABSENCE)).isNull();

        retablirBroker();

        assertThat(recevoirAvis(DELAI_RECEPTION)).isEqualTo(EMPLOYEUR_ID);
        await().atMost(DELAI_RECEPTION).until(() -> avisPublie(periode));
        assertThat(recevoirAvis(DELAI_ABSENCE)).isNull();
        assertThat(soldeEmployeur()).isEqualByComparingTo(soldeAvant.add(new BigDecimal("100.00")));
    }

    @Test
    void avisReservedByAnotherInstanceIsSkippedAndNeverPublishedTwice() throws Exception {
        YearMonth periodeReservee = YearMonth.of(2023, 2);
        YearMonth periodeLibre = YearMonth.of(2023, 3);
        couperBroker();
        assertThat(deposer(periodeReservee)).hasStatus(HttpStatus.CREATED);

        try (Connection autreInstance = dataSource.getConnection()) {
            autreInstance.setAutoCommit(false);
            reserver(autreInstance, periodeReservee);
            retablirBroker();
            assertThat(deposer(periodeLibre)).hasStatus(HttpStatus.CREATED);

            assertThat(recevoirAvis(DELAI_RECEPTION)).isEqualTo(EMPLOYEUR_ID);
            await().atMost(DELAI_RECEPTION).until(() -> avisPublie(periodeLibre));
            assertThat(recevoirAvis(DELAI_ABSENCE)).isNull();
            assertThat(avisPublie(periodeReservee)).isFalse();

            marquerPublie(autreInstance, periodeReservee);
            autreInstance.commit();
        }

        assertThat(recevoirAvis(DELAI_ABSENCE)).isNull();
        assertThat(avisPublie(periodeReservee)).isTrue();
    }

    @Test
    void avisResentAfterAStopBetweenSendAndConfirmationIsDroppedByTheBroker() throws IOException {
        YearMonth periode = YearMonth.of(2023, 4);
        couperBroker();
        assertThat(deposer(periode)).hasStatus(HttpStatus.CREATED);
        envoyerCommeAvantUnArret(new AvisEcheanceEnAttente(EMPLOYEUR_ID, periode));
        assertThat(avisPublie(periode)).isFalse();

        retablirBroker();

        await().atMost(DELAI_RECEPTION).until(() -> avisPublie(periode));
        assertThat(recevoirAvis(DELAI_RECEPTION)).isEqualTo(EMPLOYEUR_ID);
        assertThat(recevoirAvis(DELAI_ABSENCE)).isNull();
    }

    // What a relay leaves behind when its process stops after the send but before confirming it in base.
    private void envoyerCommeAvantUnArret(AvisEcheanceEnAttente avis) {
        fileAvisEcheance.convertAndSend(AVIS_ECHEANCE, avis.employeurId(), message -> {
            message.setStringProperty(AvisEcheanceRelay.DUPLICATE_DETECTION_ID, avis.identifiantDeduplication());
            return message;
        });
    }

    // Resets every connection to the broker, as when its process dies, while keeping its address.
    private void couperBroker() throws IOException {
        brokerProxy.toxics().resetPeer("coupure-broker", ToxicDirection.UPSTREAM, 0);
    }

    private void retablirBroker() throws IOException {
        for (Toxic toxic : brokerProxy.toxics().getAll()) {
            toxic.remove();
        }
    }

    private Object recevoirAvis(Duration attente) {
        fileAvisEcheance.setReceiveTimeout(attente.toMillis());
        return fileAvisEcheance.receiveAndConvert(AVIS_ECHEANCE);
    }

    private void reserver(Connection connection, YearMonth periode) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "select 1 from avis_echeance where employeur_id = ? and annee = ? and mois = ? for update")) {
            executer(statement, periode);
        }
    }

    private void marquerPublie(Connection connection, YearMonth periode) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "update avis_echeance set publie_le = now() where employeur_id = ? and annee = ? and mois = ?")) {
            executer(statement, periode);
        }
    }

    private static void executer(PreparedStatement statement, YearMonth periode) throws SQLException {
        statement.setString(1, EMPLOYEUR_ID);
        statement.setInt(2, periode.getYear());
        statement.setInt(3, periode.getMonthValue());
        statement.execute();
    }

    private boolean avisPublie(YearMonth periode) {
        return jdbcTemplate.queryForObject(
                "select publie_le is not null from avis_echeance where employeur_id = ? and annee = ? and mois = ?",
                Boolean.class, EMPLOYEUR_ID, periode.getYear(), periode.getMonthValue());
    }

    private BigDecimal soldeEmployeur() {
        return jdbcTemplate.queryForObject("select solde from compte where employeur_id = ?", BigDecimal.class, EMPLOYEUR_ID);
    }

    private MvcTestResult deposer(YearMonth periode) {
        return mockMvc.post().uri("/api/employeurs/{employeurId}/declarations", EMPLOYEUR_ID)
                .session(sessionConnectee())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"mois": %d, "annee": %d, "montant": 1000.00}
                        """.formatted(periode.getMonthValue(), periode.getYear()))
                .exchange();
    }

    private MockHttpSession sessionConnectee() {
        MockHttpSession session = new MockHttpSession();
        assertThat(mockMvc.post().uri("/api/connexion")
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"employeurId": "%s"}
                        """.formatted(EMPLOYEUR_ID))
                .exchange()).hasStatusOk();
        return session;
    }

}
