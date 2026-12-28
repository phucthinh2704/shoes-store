package vn.solestudio.shoesstore.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

@Service
public class AuthService {
    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwords;
    private final JwtService jwt;
    private final int refreshDays;
    private final SecureRandom random = new SecureRandom();

    public AuthService(JdbcTemplate jdbc, PasswordEncoder passwords, JwtService jwt,
                       @Value("${app.jwt.refresh-token-days:30}") int refreshDays) {
        this.jdbc = jdbc;
        this.passwords = passwords;
        this.jwt = jwt;
        this.refreshDays = refreshDays;
    }

    @Transactional
    public Map<String, Object> register(Map<String, Object> input, String userAgent, String ipAddress) {
        String email = text(input, "email").trim().toLowerCase();
        if (jdbc.queryForObject("SELECT count(*) FROM users WHERE email=?", Integer.class, email) > 0) {
            throw new ResponseStatusException(CONFLICT, "Email này đã được đăng ký.");
        }
        String id = newId();
        Instant now = Instant.now();
        jdbc.update("INSERT INTO users(id,name,email,password_hash,phone,role,is_active,token_version,created_at,updated_at) VALUES (?,?,?,?,?,'customer',true,0,?,?)",
                id, text(input, "name").trim(), email, passwords.encode(text(input, "password")), input.getOrDefault("phone", ""), Timestamp.from(now), Timestamp.from(now));
        return credentials(id, userAgent, ipAddress);
    }

    @Transactional
    public Map<String, Object> login(Map<String, Object> input, String userAgent, String ipAddress) {
        Map<String, Object> stored;
        try {
            stored = jdbc.queryForMap("SELECT id,name,email,password_hash,phone,role,is_active,token_version,created_at,updated_at FROM users WHERE lower(email)=lower(?)", text(input, "email").trim());
        } catch (EmptyResultDataAccessException ex) {
            throw new ResponseStatusException(UNAUTHORIZED, "Email hoặc mật khẩu không chính xác.");
        }
        if (!Boolean.TRUE.equals(stored.get("is_active")) || !passwords.matches(text(input, "password"), String.valueOf(stored.get("password_hash")))) {
            throw new ResponseStatusException(UNAUTHORIZED, "Email hoặc mật khẩu không chính xác.");
        }
        return credentials(String.valueOf(stored.get("id")), userAgent, ipAddress);
    }

    @Transactional
    public Map<String, Object> refresh(String rawToken, String userAgent, String ipAddress) {
        if (rawToken == null || rawToken.length() < 40 || rawToken.length() > 200) throw new ResponseStatusException(UNAUTHORIZED, "Phiên đăng nhập không còn hợp lệ.");
        Map<String, Object> session;
        try {
            session = jdbc.queryForMap("SELECT id,user_id,expires_at,revoked_at FROM refresh_sessions WHERE token_hash=? FOR UPDATE", hash(rawToken));
        } catch (EmptyResultDataAccessException ex) {
            throw new ResponseStatusException(UNAUTHORIZED, "Phiên đăng nhập không còn hợp lệ.");
        }
        String userId = String.valueOf(session.get("user_id"));
        if (session.get("revoked_at") != null) {
            jdbc.update("UPDATE refresh_sessions SET revoked_at=COALESCE(revoked_at,now()),updated_at=now() WHERE user_id=?", userId);
            jdbc.update("UPDATE users SET token_version=token_version+1,updated_at=now() WHERE id=?", userId);
            throw new ResponseStatusException(UNAUTHORIZED, "Refresh token đã được sử dụng. Vui lòng đăng nhập lại.");
        }
        if (toInstant(session.get("expires_at")).isBefore(Instant.now())) {
            jdbc.update("UPDATE refresh_sessions SET revoked_at=now(),updated_at=now() WHERE id=?", session.get("id"));
            throw new ResponseStatusException(UNAUTHORIZED, "Phiên đăng nhập đã hết hạn.");
        }
        jdbc.update("UPDATE refresh_sessions SET revoked_at=now(),updated_at=now() WHERE id=? AND revoked_at IS NULL", session.get("id"));
        return credentials(userId, userAgent, ipAddress);
    }

    @Transactional
    public void logout(String rawToken) {
        if (rawToken != null && rawToken.length() >= 40 && rawToken.length() <= 200) {
            jdbc.update("UPDATE refresh_sessions SET revoked_at=now(),updated_at=now() WHERE token_hash=? AND revoked_at IS NULL", hash(rawToken));
        }
    }

    @Transactional
    public void logoutAll(String userId) {
        jdbc.update("UPDATE users SET token_version=token_version+1,updated_at=now() WHERE id=?", userId);
        jdbc.update("UPDATE refresh_sessions SET revoked_at=COALESCE(revoked_at,now()),updated_at=now() WHERE user_id=?", userId);
    }

    @Transactional
    public Map<String, Object> changePassword(String userId, Map<String, Object> input, String userAgent, String ipAddress) {
        Map<String, Object> user = jdbc.queryForMap("SELECT password_hash FROM users WHERE id=? AND is_active=true", userId);
        if (!passwords.matches(text(input, "currentPassword"), String.valueOf(user.get("password_hash")))) {
            throw new ResponseStatusException(BAD_REQUEST, "Mật khẩu hiện tại không chính xác.");
        }
        jdbc.update("UPDATE users SET password_hash=?,token_version=token_version+1,updated_at=now() WHERE id=?", passwords.encode(text(input, "newPassword")), userId);
        jdbc.update("UPDATE refresh_sessions SET revoked_at=COALESCE(revoked_at,now()),updated_at=now() WHERE user_id=?", userId);
        return credentials(userId, userAgent, ipAddress);
    }

    public Map<String, Object> user(String userId) {
        try { return jdbc.queryForMap("SELECT id AS _id,name,email,phone,role,is_active AS \"isActive\",created_at AS \"createdAt\",updated_at AS \"updatedAt\" FROM users WHERE id=?", userId); }
        catch (EmptyResultDataAccessException ex) { throw new ResponseStatusException(UNAUTHORIZED, "Tài khoản không tồn tại hoặc đã bị khóa."); }
    }

    public Map<String, Object> publicUser(String userId) { return user(userId); }

    private Map<String, Object> credentials(String userId, String userAgent, String ipAddress) {
        Map<String, Object> user = user(userId);
        int version = jdbc.queryForObject("SELECT token_version FROM users WHERE id=?", Integer.class, userId);
        byte[] bytes = new byte[48]; random.nextBytes(bytes);
        String refresh = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant now = Instant.now();
        jdbc.update("INSERT INTO refresh_sessions(id,user_id,token_hash,expires_at,revoked_at,user_agent,ip_address,created_at,updated_at) VALUES (?,?,?,?,NULL,?,?,?,?)",
                newId(), userId, hash(refresh), Timestamp.from(now.plus(refreshDays, ChronoUnit.DAYS)), safe(userAgent, 300), safe(ipAddress, 80), Timestamp.from(now), Timestamp.from(now));
        return Map.of("user", user, "accessToken", jwt.issue(userId, String.valueOf(user.get("role")), version), "refreshToken", refresh);
    }

    public static String newId() { return UUID.randomUUID().toString().replace("-", "").substring(0, 24); }
    private static String hash(String token) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception ex) { throw new IllegalStateException(ex); }
    }
    private static String safe(String value, int max) { return value == null ? "" : value.substring(0, Math.min(value.length(), max)); }
    private static Instant toInstant(Object value) {
        if (value instanceof Instant instant) return instant;
        if (value instanceof OffsetDateTime time) return time.toInstant();
        if (value instanceof java.sql.Timestamp time) return time.toInstant();
        return Instant.parse(String.valueOf(value));
    }
    private static String text(Map<String, Object> input, String key) { return String.valueOf(input.getOrDefault(key, "")); }
}
