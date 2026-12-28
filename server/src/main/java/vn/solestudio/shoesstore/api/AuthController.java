package vn.solestudio.shoesstore.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import vn.solestudio.shoesstore.auth.AuthService;
import vn.solestudio.shoesstore.auth.UserPrincipal;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthService auth;
    private final int refreshDays;
    public AuthController(AuthService auth, @Value("${app.jwt.refresh-token-days:30}") int refreshDays) { this.auth=auth; this.refreshDays=refreshDays; }

    public record RegisterRequest(@NotBlank @Size(min=2,max=100) String name, @Email @Size(max=254) String email,
                                  @NotBlank @Size(min=8,max=100) String password, @Size(max=20) String phone) { }
    public record LoginRequest(@Email @Size(max=254) String email, @NotBlank String password) { }
    public record PasswordRequest(@NotBlank String currentPassword, @NotBlank @Size(min=8,max=100) String newPassword) { }

    @PostMapping("/register")
    ResponseEntity<?> register(@Valid @RequestBody RegisterRequest input, HttpServletRequest request) {
        var credentials = auth.register(Map.of("name",input.name(),"email",input.email(),"password",input.password(),"phone",input.phone()==null?"":input.phone()), request.getHeader("User-Agent"), request.getRemoteAddr());
        return ResponseEntity.status(201).header(HttpHeaders.SET_COOKIE, cookie((String)credentials.get("refreshToken")).toString()).body(ApiEnvelope.of(withoutRefresh(credentials)));
    }

    @PostMapping("/login")
    ResponseEntity<?> login(@Valid @RequestBody LoginRequest input, HttpServletRequest request) {
        var credentials = auth.login(Map.of("email",input.email(),"password",input.password()), request.getHeader("User-Agent"), request.getRemoteAddr());
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, cookie((String)credentials.get("refreshToken")).toString()).body(ApiEnvelope.of(withoutRefresh(credentials)));
    }

    @PostMapping("/refresh")
    ResponseEntity<?> refresh(@CookieValue(name="shoes_store_refresh",required=false) String token, HttpServletRequest request) {
        var credentials = auth.refresh(token, request.getHeader("User-Agent"), request.getRemoteAddr());
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, cookie((String)credentials.get("refreshToken")).toString()).body(ApiEnvelope.of(withoutRefresh(credentials)));
    }

    @PostMapping("/logout")
    ResponseEntity<?> logout(@CookieValue(name="shoes_store_refresh",required=false) String token) {
        auth.logout(token);
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, clearCookie().toString()).body(ApiEnvelope.of(Map.of("loggedOut",true)));
    }

    @GetMapping("/me")
    ApiEnvelope<?> me(Authentication authentication) { return ApiEnvelope.of(auth.user(((UserPrincipal)authentication.getPrincipal()).id())); }

    @PostMapping("/logout-all")
    ApiEnvelope<?> logoutAll(Authentication authentication) { auth.logoutAll(((UserPrincipal)authentication.getPrincipal()).id()); return ApiEnvelope.of(Map.of("loggedOut",true)); }

    @PostMapping("/change-password")
    ResponseEntity<?> changePassword(@Valid @RequestBody PasswordRequest input, Authentication authentication, HttpServletRequest request) {
        var result = auth.changePassword(((UserPrincipal)authentication.getPrincipal()).id(), Map.of("currentPassword",input.currentPassword(),"newPassword",input.newPassword()), request.getHeader("User-Agent"), request.getRemoteAddr());
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE,cookie((String)result.get("refreshToken")).toString()).body(ApiEnvelope.of(withoutRefresh(result)));
    }

    private ResponseCookie cookie(String value) { return ResponseCookie.from("shoes_store_refresh",value).httpOnly(true).secure(false).sameSite("Lax").path("/api/v1/auth").maxAge(Duration.ofDays(refreshDays)).build(); }
    private ResponseCookie clearCookie() { return ResponseCookie.from("shoes_store_refresh","").httpOnly(true).secure(false).sameSite("Lax").path("/api/v1/auth").maxAge(Duration.ZERO).build(); }
    private Map<String,Object> withoutRefresh(Map<String,Object> value) { return Map.of("user",value.get("user"),"accessToken",value.get("accessToken")); }
}
