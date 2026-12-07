package fr.sinapse;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.activemq.ArtemisContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

	@Bean
	@ServiceConnection
	ArtemisContainer artemisContainer() {
		// Testcontainers 1.x only knows the image under its former name.
		return new ArtemisContainer(DockerImageName.parse("apache/artemis:2.57.0-alpine")
				.asCompatibleSubstituteFor("apache/activemq-artemis"));
	}

	@Bean
	@ServiceConnection
	PostgreSQLContainer<?> postgresContainer() {
		return new PostgreSQLContainer<>(DockerImageName.parse("postgres:18-alpine"));
	}

}
