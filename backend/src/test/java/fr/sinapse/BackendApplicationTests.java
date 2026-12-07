package fr.sinapse;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class BackendApplicationTests {

	@Autowired
	private MockMvcTester mockMvc;

	@Test
	void reportsDatabaseAndBrokerAsUp() {
		assertThat(mockMvc.get().uri("/actuator/health"))
				.hasStatusOk()
				.bodyJson()
				.satisfies(health -> {
					assertThat(health).extractingPath("$.components.db.status").isEqualTo("UP");
					assertThat(health).extractingPath("$.components.jms.status").isEqualTo("UP");
				});
	}

}
