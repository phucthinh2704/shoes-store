package vn.solestudio.shoesstore.api;

import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import vn.solestudio.shoesstore.auth.UserPrincipal;
import vn.solestudio.shoesstore.service.CommerceService;

@RestController
@RequestMapping("/api/v1")
public class CommerceController {
    private final CommerceService commerce;
    public CommerceController(CommerceService commerce){this.commerce=commerce;}
    private String user(Authentication auth){return ((UserPrincipal)auth.getPrincipal()).id();}

    @GetMapping("/cart") ApiEnvelope<?> cart(Authentication auth){return ApiEnvelope.of(commerce.cart(user(auth)));}
    @PostMapping("/cart/items") ApiEnvelope<?> addCart(Authentication auth,@RequestBody Map<String,Object> body){return ApiEnvelope.of(commerce.addCartItem(user(auth),body));}
    @PatchMapping("/cart/items/{variantId}") ApiEnvelope<?> updateCart(Authentication auth,@PathVariable String variantId,@RequestBody Map<String,Object> body){return ApiEnvelope.of(commerce.updateCartItem(user(auth),variantId,((Number)body.getOrDefault("quantity",1)).intValue()));}
    @DeleteMapping("/cart/items/{variantId}") ApiEnvelope<?> removeCart(Authentication auth,@PathVariable String variantId){return ApiEnvelope.of(commerce.removeCartItem(user(auth),variantId));}
    @DeleteMapping("/cart") ApiEnvelope<?> clearCart(Authentication auth){return ApiEnvelope.of(commerce.clearCart(user(auth)));}

    @GetMapping("/wishlist") ApiEnvelope<?> wishlist(Authentication auth){return ApiEnvelope.of(commerce.wishlist(user(auth)));}
    @PostMapping("/wishlist") ApiEnvelope<?> addWishlist(Authentication auth,@RequestBody Map<String,Object> body){return ApiEnvelope.of(commerce.addWishlist(user(auth),String.valueOf(body.get("productId"))));}
    @DeleteMapping("/wishlist/{productId}") ApiEnvelope<?> removeWishlist(Authentication auth,@PathVariable String productId){return ApiEnvelope.of(commerce.removeWishlist(user(auth),productId));}
    @DeleteMapping("/wishlist") ApiEnvelope<?> clearWishlist(Authentication auth){commerce.clearWishlist(user(auth));return ApiEnvelope.of(Map.of("cleared",true));}

    @PostMapping("/coupons/validate") ApiEnvelope<?> previewCoupon(Authentication auth,@RequestBody Map<String,Object> body){return ApiEnvelope.of(commerce.previewCoupon(user(auth),String.valueOf(body.get("code"))));}
    @GetMapping("/coupons/admin/list") @PreAuthorize("hasRole('ADMIN')") ApiEnvelope<?> coupons(@RequestParam Map<String,String> query){Map<String,Object> result=commerce.listCoupons(query);return ApiEnvelope.page(result.get("items"),Map.of("pagination",result.get("pagination")));}
    @PostMapping("/coupons") @PreAuthorize("hasRole('ADMIN')") ApiEnvelope<?> createCoupon(@RequestBody Map<String,Object> body){return ApiEnvelope.of(commerce.createCoupon(body));}
    @PatchMapping("/coupons/{id}") @PreAuthorize("hasRole('ADMIN')") ApiEnvelope<?> updateCoupon(@PathVariable String id,@RequestBody Map<String,Object> body){return ApiEnvelope.of(commerce.updateCoupon(id,body));}
    @DeleteMapping("/coupons/{id}") @PreAuthorize("hasRole('ADMIN')") ApiEnvelope<?> disableCoupon(@PathVariable String id){commerce.disableCoupon(id);return ApiEnvelope.of(Map.of("disabled",true));}
}
