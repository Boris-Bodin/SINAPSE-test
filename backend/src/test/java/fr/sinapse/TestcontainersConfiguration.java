package fr.sinapse;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.activemq.ArtemisContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

	// Testcontainers 1.x only knows the image under its former name.
	static final DockerImageName ARTEMIS_IMAGE = DockerImageName.parse("apache/artemis:2.57.0-alpine")
			.asCompatibleSubstituteFor("apache/activemq-artemis");
	static final DockerImageName POSTGRES_IMAGE = DockerImageName.parse("postgres:18-alpine");

	@Bean
	@ServiceConnection
	ArtemisContainer artemisContainer() {
		return new ArtemisContainer(ARTEMIS_IMAGE);
	}

	@Bean
	@ServiceConnection
	PostgreSQLContainer<?> postgresContainer() {
		return new PostgreSQLContainer<>(POSTGRES_IMAGE);
	}

}
