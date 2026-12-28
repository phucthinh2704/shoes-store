package vn.solestudio.shoesstore.api;

import java.time.Instant;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class HealthController {
    private final JdbcTemplate jdbc;
    public HealthController(JdbcTemplate jdbc){this.jdbc=jdbc;}
    @GetMapping("/health") ApiEnvelope<?> health(){jdbc.queryForObject("SELECT 1",Integer.class);return ApiEnvelope.of(Map.of("status","ok","database","connected","timestamp",Instant.now()));}
}
