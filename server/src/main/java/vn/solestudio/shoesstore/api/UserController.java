package vn.solestudio.shoesstore.api;

import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import vn.solestudio.shoesstore.auth.UserPrincipal;
import vn.solestudio.shoesstore.service.UserService;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {
    private final UserService users;
    public UserController(UserService users){this.users=users;}
    @GetMapping("/me") ApiEnvelope<?> profile(Authentication auth){return ApiEnvelope.of(users.profile(((UserPrincipal)auth.getPrincipal()).id()));}
    @PatchMapping("/me") ApiEnvelope<?> update(Authentication auth,@RequestBody Map<String,Object> body){return ApiEnvelope.of(users.updateProfile(((UserPrincipal)auth.getPrincipal()).id(),body));}
    @PostMapping("/me/addresses") ApiEnvelope<?> addAddress(Authentication auth,@RequestBody Map<String,Object> body){return ApiEnvelope.of(users.addAddress(((UserPrincipal)auth.getPrincipal()).id(),body));}
    @PatchMapping("/me/addresses/{id}") ApiEnvelope<?> updateAddress(Authentication auth,@PathVariable String id,@RequestBody Map<String,Object> body){return ApiEnvelope.of(users.updateAddress(((UserPrincipal)auth.getPrincipal()).id(),id,body));}
    @PatchMapping("/me/addresses/{id}/default") ApiEnvelope<?> setDefault(Authentication auth,@PathVariable String id){return ApiEnvelope.of(users.setDefault(((UserPrincipal)auth.getPrincipal()).id(),id));}
    @DeleteMapping("/me/addresses/{id}") ApiEnvelope<?> deleteAddress(Authentication auth,@PathVariable String id){users.deleteAddress(((UserPrincipal)auth.getPrincipal()).id(),id);return ApiEnvelope.of(Map.of("deleted",true));}
}
