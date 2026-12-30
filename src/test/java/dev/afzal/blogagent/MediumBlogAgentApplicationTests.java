package dev.afzal.blogagent;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {"telegram.bot-token=", "telegram.owner-chat-id=0"})
class MediumBlogAgentApplicationTests {

	@Test
	void contextLoads() {
	}

}
