package vn.solestudio.shoesstore.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
public class AdminService {
    private final JdbcTemplate jdbc;
    public AdminService(JdbcTemplate jdbc){this.jdbc=jdbc;}

    public Map<String,Object> dashboard(){
        Integer orders=jdbc.queryForObject("SELECT count(*) FROM orders",Integer.class);
        Integer pending=jdbc.queryForObject("SELECT count(*) FROM orders WHERE status='placed'",Integer.class);
        Long revenue=jdbc.queryForObject("SELECT COALESCE(sum(total),0) FROM orders WHERE payment_status='paid' AND status<>'cancelled'",Long.class);
        Integer paidOrders=jdbc.queryForObject("SELECT count(*) FROM orders WHERE payment_status='paid' AND status<>'cancelled'",Integer.class);
        Integer customers=jdbc.queryForObject("SELECT count(*) FROM users WHERE role='customer' AND is_active",Integer.class);
        Integer activeProducts=jdbc.queryForObject("SELECT count(*) FROM products WHERE status='active'",Integer.class);
        List<Map<String,Object>> byStatus=jdbc.query("SELECT status,count(*) AS count FROM orders GROUP BY status ORDER BY status",(rs,n)->Map.of(rs.getString("status"),rs.getLong("count")));
        Map<String,Object> status=new LinkedHashMap<>();byStatus.forEach(status::putAll);
        List<Map<String,Object>> lowStock=jdbc.query("SELECT p.id AS \"productId\",p.name,p.slug,v.sku,v.size,v.color,v.stock FROM products p JOIN product_variants v ON v.product_id=p.id WHERE p.status='active' AND v.is_active AND v.stock<=5 ORDER BY v.stock,p.name LIMIT 25",(rs,n)->row(rs));
        List<Map<String,Object>> top=jdbc.query("SELECT oi.product_id AS \"productId\",max(oi.product_name) AS name,max(oi.product_slug) AS slug,sum(oi.quantity) AS \"unitsSold\",sum(oi.line_total) AS revenue FROM order_items oi JOIN orders o ON o.id=oi.order_id WHERE o.status<>'cancelled' GROUP BY oi.product_id ORDER BY sum(oi.quantity) DESC LIMIT 10",(rs,n)->row(rs));
        return Map.of("orders",Map.of("total",orders,"awaitingConfirmation",pending,"byStatus",status),"revenue",Map.of("paidVnd",revenue,"paidOrders",paidOrders),"customers",customers,"activeProducts",activeProducts,"lowStockThreshold",5,"lowStock",lowStock,"topProducts",top);
    }

    public Map<String,Object> customers(Map<String,String> query){int page=parse(query.get("page"),1,1,100000),limit=parse(query.get("limit"),20,1,100);String q=query.getOrDefault("q","");String active=query.getOrDefault("isActive","");List<Object> args=new ArrayList<>(List.of(q,"%"+q+"%",active,active));String where=" WHERE role='customer' AND (?='' OR name ILIKE ? OR email ILIKE ? OR phone ILIKE ?)";args=new ArrayList<>(List.of(q,"%"+q+"%","%"+q+"%","%"+q+"%",active,active));where+=" AND (?='' OR is_active::text=?)";Integer total=jdbc.queryForObject("SELECT count(*) FROM users"+where,Integer.class,args.toArray());args.add(limit);args.add((page-1)*limit);List<Map<String,Object>> rows=jdbc.query("SELECT id AS \"_id\",name,email,phone,role,is_active AS \"isActive\",created_at AS \"createdAt\" FROM users"+where+" ORDER BY created_at DESC,id DESC LIMIT ? OFFSET ?",(rs,n)->row(rs),args.toArray());return Map.of("items",rows,"pagination",pageMeta(total==null?0:total,page,limit));}

    @Transactional
    public Map<String,Object> updateUser(String adminId,String targetId,Map<String,Object> input){Map<String,Object> existing;try{existing=jdbc.queryForMap("SELECT id AS \"_id\",name,email,phone,role,is_active AS \"isActive\",token_version AS \"tokenVersion\" FROM users WHERE id=?",targetId);}catch(Exception ex){throw new ResponseStatusException(NOT_FOUND,"Không tìm thấy tài khoản.");}boolean self=adminId.equals(targetId);if(self&&("customer".equals(input.get("role"))||Boolean.FALSE.equals(input.get("isActive"))))throw new ResponseStatusException(BAD_REQUEST,"Không thể tự hạ quyền hoặc khóa tài khoản đang sử dụng.");boolean changed=false;String role=String.valueOf(input.getOrDefault("role",existing.get("role")));boolean active=Boolean.TRUE.equals(input.getOrDefault("isActive",existing.get("isActive")));if(!role.equals(existing.get("role"))||active!=Boolean.TRUE.equals(existing.get("isActive")))changed=true;jdbc.update("UPDATE users SET role=?,is_active=?,token_version=token_version+?,updated_at=now() WHERE id=?",role,active,changed?1:0,targetId);if(changed)jdbc.update("UPDATE refresh_sessions SET revoked_at=COALESCE(revoked_at,now()),updated_at=now() WHERE user_id=?",targetId);return jdbc.queryForMap("SELECT id AS \"_id\",name,email,phone,role,is_active AS \"isActive\",created_at AS \"createdAt\" FROM users WHERE id=?",targetId);}

    private Map<String,Object> row(java.sql.ResultSet rs)throws java.sql.SQLException{Map<String,Object> map=new LinkedHashMap<>();var md=rs.getMetaData();for(int i=1;i<=md.getColumnCount();i++)map.put(md.getColumnLabel(i),rs.getObject(i));return map;}
    private static int parse(String text,int fallback,int min,int max){try{return Math.min(max,Math.max(min,Integer.parseInt(text)));}catch(Exception ex){return fallback;}}
    private static Map<String,Object> pageMeta(int total,int page,int limit){int pages=(int)Math.ceil((double)total/limit);return Map.of("page",page,"limit",limit,"total",total,"pages",pages,"hasNextPage",page<pages,"hasPreviousPage",page>1);}
}
