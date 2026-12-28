package vn.solestudio.shoesstore.api;

import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import vn.solestudio.shoesstore.service.CatalogService;

@RestController
@RequestMapping("/api/v1")
public class CatalogController {
    private final CatalogService catalog;
    public CatalogController(CatalogService catalog) { this.catalog=catalog; }

    @GetMapping("/categories")
    ApiEnvelope<?> categories() { return ApiEnvelope.of(catalog.categories(false)); }
    @GetMapping("/categories/admin/list") @PreAuthorize("hasRole('ADMIN')")
    ApiEnvelope<?> categoriesAdmin() { return ApiEnvelope.page(catalog.categories(true),Map.of("pagination",Map.of("page",1,"limit",100,"total",catalog.categories(true).size(),"pages",1,"hasNextPage",false,"hasPreviousPage",false))); }
    @GetMapping("/categories/{slugOrId}")
    ApiEnvelope<?> category(@PathVariable String slugOrId) { return ApiEnvelope.of(catalog.category(slugOrId)); }
    @PostMapping("/categories") @PreAuthorize("hasRole('ADMIN')")
    ApiEnvelope<?> createCategory(@RequestBody Map<String,Object> input) { return ApiEnvelope.of(catalog.createCategory(input)); }
    @PatchMapping("/categories/{id}") @PreAuthorize("hasRole('ADMIN')")
    ApiEnvelope<?> updateCategory(@PathVariable String id,@RequestBody Map<String,Object> input) { return ApiEnvelope.of(catalog.updateCategory(id,input)); }
    @DeleteMapping("/categories/{id}") @PreAuthorize("hasRole('ADMIN')")
    ApiEnvelope<?> deleteCategory(@PathVariable String id) { catalog.deleteCategory(id); return ApiEnvelope.of(Map.of("deleted",true)); }

    @GetMapping("/products")
    ApiEnvelope<?> products(@RequestParam Map<String,String> query) {
        Map<String,Object> result=catalog.listProducts(query,false);
        return ApiEnvelope.page(result.get("items"),Map.of("pagination",result.get("pagination")));
    }
    @GetMapping("/products/admin/list") @PreAuthorize("hasRole('ADMIN')")
    ApiEnvelope<?> productsAdmin(@RequestParam Map<String,String> query) {
        Map<String,Object> result=catalog.listProducts(query,true);
        return ApiEnvelope.page(result.get("items"),Map.of("pagination",result.get("pagination")));
    }
    @GetMapping("/products/admin/{slugOrId}") @PreAuthorize("hasRole('ADMIN')")
    ApiEnvelope<?> productAdmin(@PathVariable String slugOrId) { return ApiEnvelope.of(catalog.product(slugOrId,true)); }
    @GetMapping("/products/{slugOrId}")
    ApiEnvelope<?> product(@PathVariable String slugOrId) { return ApiEnvelope.of(catalog.product(slugOrId,false)); }
    @PostMapping("/products") @PreAuthorize("hasRole('ADMIN')")
    ApiEnvelope<?> createProduct(@RequestBody Map<String,Object> input) { return ApiEnvelope.of(catalog.createProduct(input)); }
    @PatchMapping("/products/{id}") @PreAuthorize("hasRole('ADMIN')")
    ApiEnvelope<?> updateProduct(@PathVariable String id,@RequestBody Map<String,Object> input) { return ApiEnvelope.of(catalog.updateProduct(id,input)); }
    @DeleteMapping("/products/{id}") @PreAuthorize("hasRole('ADMIN')")
    ApiEnvelope<?> archiveProduct(@PathVariable String id) { catalog.archiveProduct(id); return ApiEnvelope.of(Map.of("archived",true)); }
}
