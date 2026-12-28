package vn.solestudio.shoesstore.api;

import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import vn.solestudio.shoesstore.auth.UserPrincipal;
import vn.solestudio.shoesstore.service.OrderService;

@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {
    private final OrderService orders;
    public OrderController(OrderService orders){this.orders=orders;}
    private String user(Authentication auth){return ((UserPrincipal)auth.getPrincipal()).id();}
    @GetMapping Map<String,Object> list(Authentication auth,@RequestParam Map<String,String> query){var result=orders.listMine(user(auth),query);return Map.of("success",true,"data",result.get("items"),"meta",Map.of("pagination",result.get("pagination")));}
    @PostMapping ApiEnvelope<?> create(Authentication auth,@RequestBody Map<String,Object> input,@RequestHeader(name="Idempotency-Key",required=false) String key){return ApiEnvelope.of(orders.create(user(auth),input,key));}
    @GetMapping("/admin/list") @PreAuthorize("hasRole('ADMIN')") Map<String,Object> listAdmin(@RequestParam Map<String,String> query){var result=orders.listAdmin(query);return Map.of("success",true,"data",result.get("items"),"meta",Map.of("pagination",result.get("pagination")));}
    @PatchMapping("/admin/{id}/status") @PreAuthorize("hasRole('ADMIN')") ApiEnvelope<?> status(@PathVariable String id,@RequestBody Map<String,Object> body,Authentication auth){return ApiEnvelope.of(orders.updateStatus(id,String.valueOf(body.get("status")),String.valueOf(body.getOrDefault("note","")),user(auth)));}
    @PatchMapping("/admin/{id}/payment") @PreAuthorize("hasRole('ADMIN')") ApiEnvelope<?> payment(@PathVariable String id,@RequestBody Map<String,Object> body,Authentication auth){return ApiEnvelope.of(orders.updatePayment(id,String.valueOf(body.get("paymentStatus")),String.valueOf(body.getOrDefault("note","")),user(auth)));}
    @PatchMapping("/{id}/cancel") ApiEnvelope<?> cancel(@PathVariable String id,Authentication auth){return ApiEnvelope.of(orders.cancelMine(user(auth),id));}
    @GetMapping("/{id}") ApiEnvelope<?> get(@PathVariable String id,Authentication auth){return ApiEnvelope.of(orders.getMine(user(auth),id));}
}
