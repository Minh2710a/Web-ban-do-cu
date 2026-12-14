package vn.vongmoi;

import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import vn.vongmoi.config.AppConfig;
import vn.vongmoi.repository.ApplicationRepository;

/** Spring Boot owns the application lifecycle and embedded web server. */
@SpringBootApplication
public class DemoApplication {
    public static void main(String[] args) {
        SpringApplication.run(DemoApplication.class, args);
    }

    @Bean
    ApplicationRunner startupMessage(AppConfig config, ApplicationRepository repository) {
        return args -> {
            System.out.println("Vòng Mới: http://localhost:" + config.port + " | Spring Boot | Java " + System.getProperty("java.version"));
            System.out.println("Dữ liệu: " + repository.description() + " | Chế độ: "
                + (config.demo ? "DEMO (tài khoản và sản phẩm minh hoạ)" : "PRODUCTION"));
            if (config.demo) System.out.println("Demo: demo@vongmoi.vn / Demo@123 | Admin: admin@vongmoi.vn / Admin@123");
        };
    }
}
