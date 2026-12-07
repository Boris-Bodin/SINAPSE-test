package fr.sinapse;

import eu.rekawek.toxiproxy.Proxy;
import eu.rekawek.toxiproxy.ToxiproxyClient;
import org.springframework.boot.autoconfigure.jms.artemis.ArtemisConnectionDetails;
import org.springframework.boot.autoconfigure.jms.artemis.ArtemisMode;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.activemq.ArtemisContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.ToxiproxyContainer;
import org.testcontainers.utility.DockerImageName;

import java.io.IOException;

/**
 * Same containers as {@link TestcontainersConfiguration}, except that the application reaches Artemis through
 * Toxiproxy, a TCP proxy, so that a test can cut the broker off and bring it back.
 * <p>
 * Stopping the Artemis container instead would not do: Testcontainers removes it and a new one gets another random
 * port, which the application, configured once at startup, cannot reach. The proxy keeps the broker address stable.
 * <p>
 * Kept apart from {@link TestcontainersConfiguration} so that only outage tests start the extra container.
 */
@TestConfiguration(proxyBeanMethods = false)
public class BrokerOutageTestcontainersConfiguration {

	private static final String ARTEMIS_HOST = "artemis";
	private static final int ARTEMIS_PORT = 61616;
	private static final int PROXIED_ARTEMIS_PORT = 8666;

	@Bean
	Network brokerNetwork() {
		return Network.newNetwork();
	}

	@Bean
	ArtemisContainer artemisContainer(Network brokerNetwork) {
		return new ArtemisContainer(TestcontainersConfiguration.ARTEMIS_IMAGE)
				.withNetwork(brokerNetwork)
				.withNetworkAliases(ARTEMIS_HOST);
	}

	@Bean
	ToxiproxyContainer toxiproxyContainer(Network brokerNetwork) {
		return new ToxiproxyContainer(DockerImageName.parse("ghcr.io/shopify/toxiproxy:2.12.0"))
				.withNetwork(brokerNetwork);
	}

	@Bean
	Proxy brokerProxy(ToxiproxyContainer toxiproxyContainer, ArtemisContainer artemisContainer) throws IOException {
		return new ToxiproxyClient(toxiproxyContainer.getHost(), toxiproxyContainer.getControlPort())
				.createProxy(ARTEMIS_HOST, "0.0.0.0:" + PROXIED_ARTEMIS_PORT, ARTEMIS_HOST + ":" + ARTEMIS_PORT);
	}

	@Bean
	ArtemisConnectionDetails artemisConnectionDetails(ToxiproxyContainer toxiproxyContainer,
													  ArtemisContainer artemisContainer, Proxy brokerProxy) {
		// With Artemis' default 30 s call timeout, a cut-off broker would only be noticed half a minute later.
		String brokerUrl = "tcp://%s:%d?callTimeout=2000".formatted(toxiproxyContainer.getHost(),
				toxiproxyContainer.getMappedPort(PROXIED_ARTEMIS_PORT));
		return new ArtemisConnectionDetails() {

			@Override
			public ArtemisMode getMode() {
				return ArtemisMode.NATIVE;
			}

			@Override
			public String getBrokerUrl() {
				return brokerUrl;
			}

			@Override
			public String getUser() {
				return artemisContainer.getUser();
			}

			@Override
			public String getPassword() {
				return artemisContainer.getPassword();
			}
		};
	}

	@Bean
	@ServiceConnection
	PostgreSQLContainer<?> postgresContainer() {
		return new PostgreSQLContainer<>(TestcontainersConfiguration.POSTGRES_IMAGE);
	}

}
