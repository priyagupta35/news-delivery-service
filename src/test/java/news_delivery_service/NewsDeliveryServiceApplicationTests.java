package news_delivery_service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import com.techpulse.delivery.NewsDeliveryServiceApplication;

@SpringBootTest(classes = NewsDeliveryServiceApplication.class)
@ActiveProfiles("test")
class NewsDeliveryServiceApplicationTests {

    @Test
    void contextLoads() {
    }
}
