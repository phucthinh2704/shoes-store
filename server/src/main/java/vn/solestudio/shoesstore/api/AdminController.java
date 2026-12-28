package vn.solestudio.shoesstore.api;

import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import vn.solestudio.shoesstore.auth.UserPrincipal;
import vn.solestudio.shoesstore.service.AdminService;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {
    private final AdminService admin;
    public AdminController(AdminService admin){this.admin=admin;}
    @GetMapping("/dashboard") ApiEnvelope<?> dashboard(){return ApiEnvelope.of(admin.dashboard());}
    @GetMapping("/customers") Map<String,Object> customers(@RequestParam Map<String,String> query){var result=admin.customers(query);return Map.of("success",true,"data",result.get("items"),"meta",Map.of("pagination",result.get("pagination")));}
    @PatchMapping("/users/{id}") ApiEnvelope<?> updateUser(@PathVariable String id,@RequestBody Map<String,Object> body,Authentication authentication){return ApiEnvelope.of(admin.updateUser(((UserPrincipal)authentication.getPrincipal()).id(),id,body));}
}
