package vn.solestudio.shoesstore.api;

import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import vn.solestudio.shoesstore.auth.UserPrincipal;
import vn.solestudio.shoesstore.service.ChatService;

@RestController
@RequestMapping("/api/v1/chat")
public class ChatController {
    private final ChatService chat;
    public ChatController(ChatService chat){this.chat=chat;}
    private String user(Authentication auth){return ((UserPrincipal)auth.getPrincipal()).id();}
    private int limit(String raw){try{return Math.max(1,Math.min(100,Integer.parseInt(raw)));}catch(Exception ex){return 40;}}
    @GetMapping("/me") @PreAuthorize("hasRole('CUSTOMER')") ApiEnvelope<?> mine(Authentication auth){return ApiEnvelope.of(chat.mine(user(auth)));}
    @PostMapping("/me") @PreAuthorize("hasRole('CUSTOMER')") ApiEnvelope<?> create(Authentication auth){return ApiEnvelope.of(chat.createMine(user(auth)));}
    @GetMapping("/me/messages") @PreAuthorize("hasRole('CUSTOMER')") Map<String,Object> mineMessages(Authentication auth,@RequestParam(required=false) String before,@RequestParam(defaultValue="40") String limit){var result=chat.listMineMessages(user(auth),before,limit(limit));return Map.of("success",true,"data",result.get("items"),"meta",Map.of("pagination",result.get("pagination")));}
    @PostMapping("/me/messages") @PreAuthorize("hasRole('CUSTOMER')") ApiEnvelope<?> sendMine(Authentication auth,@RequestBody Map<String,Object> body){return ApiEnvelope.of(chat.sendMine(user(auth),String.valueOf(body.get("content"))));}
    @PatchMapping("/me/{conversationId}/read") @PreAuthorize("hasRole('CUSTOMER')") ApiEnvelope<?> markMine(@PathVariable String conversationId,Authentication auth){return ApiEnvelope.of(chat.markRead(conversationId,user(auth),"customer"));}
    @GetMapping("/admin/conversations") @PreAuthorize("hasRole('ADMIN')") Map<String,Object> conversations(@RequestParam Map<String,String> query){var result=chat.listConversations(query);return Map.of("success",true,"data",result.get("items"),"meta",Map.of("pagination",result.get("pagination")));}
    @GetMapping("/admin/conversations/{conversationId}/messages") @PreAuthorize("hasRole('ADMIN')") Map<String,Object> adminMessages(@PathVariable String conversationId,@RequestParam(required=false) String before,@RequestParam(defaultValue="40") String limit){var result=chat.listAdminMessages(conversationId,before,limit(limit));return Map.of("success",true,"data",result.get("items"),"meta",Map.of("pagination",result.get("pagination")));}
    @PostMapping("/admin/conversations/{conversationId}/messages") @PreAuthorize("hasRole('ADMIN')") ApiEnvelope<?> sendAdmin(@PathVariable String conversationId,Authentication auth,@RequestBody Map<String,Object> body){return ApiEnvelope.of(chat.sendAdmin(conversationId,user(auth),String.valueOf(body.get("content"))));}
    @PatchMapping("/admin/conversations/{conversationId}/read") @PreAuthorize("hasRole('ADMIN')") ApiEnvelope<?> markAdmin(@PathVariable String conversationId,Authentication auth){return ApiEnvelope.of(chat.markRead(conversationId,user(auth),"admin"));}
    @PatchMapping("/admin/conversations/{conversationId}/status") @PreAuthorize("hasRole('ADMIN')") ApiEnvelope<?> updateStatus(@PathVariable String conversationId,@RequestBody Map<String,Object> body){return ApiEnvelope.of(chat.updateStatus(conversationId,String.valueOf(body.get("status"))));}
}
