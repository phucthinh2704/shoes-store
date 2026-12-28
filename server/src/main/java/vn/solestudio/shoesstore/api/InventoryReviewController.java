package vn.solestudio.shoesstore.api;

import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import vn.solestudio.shoesstore.auth.UserPrincipal;
import vn.solestudio.shoesstore.service.InventoryReviewService;

@RestController
@RequestMapping("/api/v1")
public class InventoryReviewController {
    private final InventoryReviewService service;
    public InventoryReviewController(InventoryReviewService service){this.service=service;}
    @GetMapping("/inventory/movements") @PreAuthorize("hasRole('ADMIN')") Map<String,Object> movements(@RequestParam Map<String,String> query){var result=service.movements(query);return Map.of("success",true,"data",result.get("items"),"meta",Map.of("pagination",result.get("pagination")));}
    @PostMapping("/inventory/products/{productId}/variants/{variantId}/adjust") @PreAuthorize("hasRole('ADMIN')") ApiEnvelope<?> adjust(@PathVariable String productId,@PathVariable String variantId,@RequestBody Map<String,Object> body,Authentication authentication){return ApiEnvelope.of(service.adjust(productId,variantId,((Number)body.getOrDefault("delta",0)).intValue(),String.valueOf(body.getOrDefault("reason","Điều chỉnh kho")),((UserPrincipal)authentication.getPrincipal()).id()));}
    @GetMapping("/reviews/product/{productId}") Map<String,Object> productReviews(@PathVariable String productId,@RequestParam Map<String,String> query){var result=service.productReviews(productId,query);return Map.of("success",true,"data",result.get("items"),"meta",Map.of("pagination",result.get("pagination")));}
    @PostMapping("/reviews") ApiEnvelope<?> createReview(@RequestBody Map<String,Object> body,Authentication authentication){return ApiEnvelope.of(service.createReview(((UserPrincipal)authentication.getPrincipal()).id(),body));}
    @DeleteMapping("/reviews/{reviewId}") ApiEnvelope<?> deleteReview(@PathVariable String reviewId,Authentication authentication){service.deleteReview(((UserPrincipal)authentication.getPrincipal()).id(),reviewId);return ApiEnvelope.of(Map.of("deleted",true));}
    @GetMapping("/reviews/admin/list") @PreAuthorize("hasRole('ADMIN')") Map<String,Object> adminReviews(@RequestParam Map<String,String> query){var result=service.adminReviews(query);return Map.of("success",true,"data",result.get("items"),"meta",Map.of("pagination",result.get("pagination")));}
    @PatchMapping("/reviews/admin/{reviewId}") @PreAuthorize("hasRole('ADMIN')") ApiEnvelope<?> moderate(@PathVariable String reviewId,@RequestBody Map<String,Object> body,Authentication authentication){return ApiEnvelope.of(service.moderate(reviewId,body,((UserPrincipal)authentication.getPrincipal()).id()));}
}
