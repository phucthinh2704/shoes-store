package vn.solestudio.shoesstore.service;

import tools.jackson.databind.ObjectMapper;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.postgresql.util.PGobject;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import vn.solestudio.shoesstore.auth.AuthService;

@Service
public class OrderService {
    private final JdbcTemplate jdbc;
    private final CatalogService catalog;
    private final CommerceService commerce;
    private final UserService users;
    private final ObjectMapper mapper;
    private final long shippingFee;
    private final long freeShippingThreshold;
    public OrderService(JdbcTemplate jdbc,CatalogService catalog,CommerceService commerce,UserService users,ObjectMapper mapper,
                        @Value("${app.shipping.fee:30000}") long shippingFee,
                        @Value("${app.shipping.free-threshold:1000000}") long freeShippingThreshold){this.jdbc=jdbc;this.catalog=catalog;this.commerce=commerce;this.users=users;this.mapper=mapper;this.shippingFee=shippingFee;this.freeShippingThreshold=freeShippingThreshold;}

    @Transactional
    public Map<String,Object> create(String userId,Map<String,Object> input,String idempotencyKey){
        if(idempotencyKey!=null&&!idempotencyKey.isBlank()){
            List<String> existing=jdbc.query("SELECT id FROM orders WHERE user_id=? AND idempotency_key=?",(rs,n)->rs.getString(1),userId,idempotencyKey);
            if(!existing.isEmpty())return order(existing.get(0),userId,false);
        }
        List<Map<String,Object>> cart=jdbc.query("SELECT ci.product_id AS \"productId\",ci.variant_id AS \"variantId\",ci.quantity,p.name,p.slug,p.images,p.status,pv.sku,pv.size,pv.color,pv.price,pv.stock,pv.is_active AS \"variantActive\" FROM carts c JOIN cart_items ci ON ci.cart_id=c.id JOIN products p ON p.id=ci.product_id JOIN product_variants pv ON pv.id=ci.variant_id WHERE c.user_id=? ORDER BY p.name,pv.size FOR UPDATE OF pv",(rs,n)->{
            Map<String,Object> row=new LinkedHashMap<>();var md=rs.getMetaData();for(int i=1;i<=md.getColumnCount();i++){Object value=rs.getObject(i);if(value instanceof PGobject pg){try{value=mapper.readValue(pg.getValue(),Object.class);}catch(Exception ignored){value=pg.getValue();}}row.put(md.getColumnLabel(i),value);}return row;
        },userId);
        if(cart.isEmpty())throw new ResponseStatusException(BAD_REQUEST,"Giỏ hàng đang trống.");
        Map<String,Object> address=shippingAddress(userId,input);
        long subtotal=0;
        for(Map<String,Object> item:cart){if(!"active".equals(item.get("status"))||!Boolean.TRUE.equals(item.get("variantActive")))throw new ResponseStatusException(CONFLICT,"Giỏ hàng có sản phẩm hoặc biến thể không còn bán.");int quantity=((Number)item.get("quantity")).intValue();int stock=((Number)item.get("stock")).intValue();if(stock<quantity)throw new ResponseStatusException(CONFLICT,"Số lượng trong kho không đủ để hoàn tất đơn hàng.");item.put("lineTotal",((Number)item.get("price")).longValue()*quantity);subtotal+=((Number)item.get("lineTotal")).longValue();}
        long discount=0;String couponId=null;String couponCode="";
        if(input.get("couponCode")!=null&&!String.valueOf(input.get("couponCode")).isBlank()){
            Map<String,Object> preview=commerce.previewCoupon(userId,String.valueOf(input.get("couponCode")));
            discount=((Number)preview.get("discountAmount")).longValue();
            Map<String,Object> coupon=commerce.findCoupon(String.valueOf(input.get("couponCode")));couponId=String.valueOf(coupon.get("_id"));couponCode=String.valueOf(coupon.get("code"));
        }
        long shipping=subtotal>=freeShippingThreshold?0:shippingFee;long total=Math.max(0,subtotal-discount+shipping);
        String id=AuthService.newId();Instant now=Instant.now();String payment=String.valueOf(input.get("paymentMethod"));String paymentStatus="cash_on_delivery".equals(payment)?"unpaid":"pending";
        String number="SH-"+LocalDate.now(ZoneOffset.UTC).format(DateTimeFormatter.BASIC_ISO_DATE)+"-"+UUID.randomUUID().toString().substring(0,8).toUpperCase();
        jdbc.update("INSERT INTO orders(id,order_number,user_id,recipient_name,phone,line1,line2,ward,district,city,country,postal_code,address_note,subtotal,shipping_fee,discount_amount,total,currency,coupon_id,coupon_code,payment_method,payment_status,status,note,idempotency_key,created_at,updated_at) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,'VND',?,?,?,?, 'placed',?,?,?,?)",
                id,number,userId,address.get("recipientName"),address.get("phone"),address.get("line1"),address.getOrDefault("line2",""),address.get("ward"),address.get("district"),address.get("city"),address.getOrDefault("country","Vietnam"),address.getOrDefault("postalCode",""),address.getOrDefault("note",""),subtotal,shipping,discount,total,couponId,couponCode,payment,paymentStatus,input.getOrDefault("note",""),idempotencyKey,Timestamp.from(now),Timestamp.from(now));
        int pos=0;
        for(Map<String,Object> item:cart){String productId=String.valueOf(item.get("productId")),variantId=String.valueOf(item.get("variantId"));int quantity=((Number)item.get("quantity")).intValue();
            Map<String,Object> product=catalog.productById(productId,true);String image="";if(product.get("images") instanceof List<?> imgs&&!imgs.isEmpty()&&imgs.get(0) instanceof Map<?,?> im)image=String.valueOf(im.containsKey("url")?im.get("url"):"");
            jdbc.update("UPDATE product_variants SET stock=stock-?,updated_at=now() WHERE id=? AND stock>=?",quantity,variantId,quantity);
            jdbc.update("UPDATE products SET sold_count=sold_count+?,updated_at=now() WHERE id=?",quantity,productId);
            jdbc.update("INSERT INTO order_items(order_id,position,product_id,variant_id,sku,product_name,product_slug,image,size,color,unit_price,quantity,line_total) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)",id,pos++,productId,variantId,item.get("sku"),item.get("name"),item.get("slug"),image,item.get("size"),item.get("color"),item.get("price"),quantity,item.get("lineTotal"));
        }
        jdbc.update("INSERT INTO order_status_history(order_id,position,status,note,changed_by,changed_at) VALUES (?,0,'placed','Khách hàng tạo đơn hàng.',?,?)",id,userId,Timestamp.from(now));
        jdbc.update("INSERT INTO order_payment_history(order_id,position,status,note,changed_by,changed_at) VALUES (?,?,?,'',?,?)",id,0,paymentStatus,userId,Timestamp.from(now));
        if(couponId!=null){jdbc.update("UPDATE coupons SET usage_count=usage_count+1,updated_at=now() WHERE id=?",couponId);jdbc.update("INSERT INTO coupon_redemptions(coupon_id,user_id,order_id) VALUES (?,?,?)",couponId,userId,id);}
        jdbc.update("DELETE FROM cart_items WHERE cart_id=(SELECT id FROM carts WHERE user_id=?)",userId);
        return order(id,userId,false);
    }

    public Map<String,Object> listMine(String userId,Map<String,String> params){return list(userId,params,false);}
    public Map<String,Object> listAdmin(Map<String,String> params){return list(null,params,true);}
    private Map<String,Object> list(String userId,Map<String,String> params,boolean admin){int page=parse(params.get("page"),1,1,100000),limit=parse(params.get("limit"),10,1,100);List<Object> args=new ArrayList<>();StringBuilder where=new StringBuilder(" WHERE 1=1");if(userId!=null){where.append(" AND o.user_id=?");args.add(userId);}if(params.get("status")!=null&&!params.get("status").isBlank()){where.append(" AND o.status=?");args.add(params.get("status"));}if(admin&&params.get("paymentStatus")!=null&&!params.get("paymentStatus").isBlank()){where.append(" AND o.payment_status=?");args.add(params.get("paymentStatus"));}if(admin&&params.get("q")!=null&&!params.get("q").isBlank()){where.append(" AND o.order_number ILIKE ?");args.add("%"+params.get("q").trim()+"%");}
        Integer total=jdbc.queryForObject("SELECT count(*) FROM orders o"+where,Integer.class,args.toArray());args.add(limit);args.add((page-1)*limit);List<String> ids=jdbc.query("SELECT o.id FROM orders o"+where+" ORDER BY o.created_at DESC,o.id DESC LIMIT ? OFFSET ?",(rs,n)->rs.getString(1),args.toArray());List<Map<String,Object>> items=ids.stream().map(id->order(id,userId,admin)).toList();return Map.of("items",items,"pagination",pageMeta(total==null?0:total,page,limit));}
    public Map<String,Object> getMine(String userId,String orderId){return order(orderId,userId,false);}
    public Map<String,Object> getAdmin(String orderId){return order(orderId,null,true);}

    @Transactional
    public Map<String,Object> cancelMine(String userId,String orderId){Map<String,Object> order=order(orderId,userId,false);String status=String.valueOf(order.get("status"));if(!List.of("placed","confirmed").contains(status))throw new ResponseStatusException(CONFLICT,"Chỉ có thể hủy đơn hàng trước khi bắt đầu xử lý.");if("paid".equals(order.get("paymentStatus")))throw new ResponseStatusException(CONFLICT,"Đơn đã thanh toán. Hãy liên hệ cửa hàng để được hỗ trợ.");restock(orderId);addStatus(orderId,"cancelled","Khách hàng hủy đơn.",userId);jdbc.update("UPDATE orders SET status='cancelled',updated_at=now() WHERE id=?",orderId);return order(orderId,userId,false);}

    @Transactional
    public Map<String,Object> updateStatus(String orderId,String next,String note,String adminId){Map<String,Object> order=order(orderId,null,true);String current=String.valueOf(order.get("status"));Map<String,List<String>> allowed=Map.of("placed",List.of("confirmed","cancelled"),"confirmed",List.of("processing","cancelled"),"processing",List.of("shipped","cancelled"),"shipped",List.of("delivered"),"delivered",List.of(),"cancelled",List.of());if(!allowed.getOrDefault(current,List.of()).contains(next))throw new ResponseStatusException(CONFLICT,"Không thể chuyển trạng thái đơn hàng.");if("cancelled".equals(next)){if("paid".equals(order.get("paymentStatus")))throw new ResponseStatusException(CONFLICT,"Đơn đã thanh toán; cần hoàn tiền trước khi hủy.");restock(orderId);}jdbc.update("UPDATE orders SET status=?,shipped_at=CASE WHEN ?='shipped' THEN now() ELSE shipped_at END,delivered_at=CASE WHEN ?='delivered' THEN now() ELSE delivered_at END,updated_at=now() WHERE id=?",next,next,next,orderId);addStatus(orderId,next,note,adminId);return order(orderId,null,true);}

    @Transactional
    public Map<String,Object> updatePayment(String orderId,String next,String note,String adminId){Map<String,Object> order=order(orderId,null,true);String current=String.valueOf(order.get("paymentStatus"));Map<String,List<String>> allowed=Map.of("unpaid",List.of("paid"),"pending",List.of("paid","failed"),"failed",List.of("pending","paid"),"paid",List.of("refunded"),"refunded",List.of());if(!allowed.getOrDefault(current,List.of()).contains(next))throw new ResponseStatusException(CONFLICT,"Không thể chuyển trạng thái thanh toán.");if("cancelled".equals(order.get("status"))&& !"refunded".equals(next))throw new ResponseStatusException(CONFLICT,"Không thể cập nhật thanh toán cho đơn đã hủy.");jdbc.update("UPDATE orders SET payment_status=?,updated_at=now() WHERE id=?",next,orderId);Integer pos=jdbc.queryForObject("SELECT COALESCE(max(position),-1)+1 FROM order_payment_history WHERE order_id=?",Integer.class,orderId);jdbc.update("INSERT INTO order_payment_history(order_id,position,status,note,changed_by,changed_at) VALUES (?,?,?,?,?,now())",orderId,pos,next,note==null?"":note,adminId);return order(orderId,null,true);}

    private Map<String,Object> order(String orderId,String owner,boolean admin){String sql="SELECT o.id AS \"_id\",o.order_number AS \"orderNumber\",o.user_id AS \"userId\",o.recipient_name AS \"recipientName\",o.phone,o.line1,o.line2,o.ward,o.district,o.city,o.country,o.postal_code AS \"postalCode\",o.address_note AS \"addressNote\",o.subtotal,o.shipping_fee AS \"shippingFee\",o.discount_amount AS \"discountAmount\",o.total,o.currency,o.coupon_id AS \"couponId\",o.coupon_code AS \"couponCode\",o.payment_method AS \"paymentMethod\",o.payment_status AS \"paymentStatus\",o.status,o.note,o.idempotency_key AS \"idempotencyKey\",o.shipped_at AS \"shippedAt\",o.delivered_at AS \"deliveredAt\",o.created_at AS \"createdAt\",o.updated_at AS \"updatedAt\" FROM orders o WHERE o.id=?"+(owner==null?"":" AND o.user_id=?");List<Map<String,Object>> found=owner==null?jdbc.query(sql,(rs,n)->row(rs),orderId):jdbc.query(sql,(rs,n)->row(rs),orderId,owner);if(found.isEmpty())throw new ResponseStatusException(NOT_FOUND,"Không tìm thấy đơn hàng.");Map<String,Object> value=found.get(0);value.remove("userId");value.put("shippingAddress",shippingSnapshot(value));for(String key:List.of("recipientName","phone","line1","line2","ward","district","city","country","postalCode","addressNote"))value.remove(key);value.put("items",jdbc.query("SELECT product_id AS product,variant_id AS \"variantId\",sku,product_name AS \"productName\",product_slug AS \"productSlug\",image,size,color,unit_price AS \"unitPrice\",quantity,line_total AS \"lineTotal\" FROM order_items WHERE order_id=? ORDER BY position",(rs,n)->row(rs),orderId));value.put("statusHistory",jdbc.query("SELECT status,note,changed_by AS \"changedBy\",changed_at AS \"changedAt\" FROM order_status_history WHERE order_id=? ORDER BY position",(rs,n)->row(rs),orderId));value.put("paymentHistory",jdbc.query("SELECT status,note,changed_by AS \"changedBy\",changed_at AS \"changedAt\" FROM order_payment_history WHERE order_id=? ORDER BY position",(rs,n)->row(rs),orderId));if(admin)value.put("user",jdbc.queryForMap("SELECT id AS \"_id\",name,email,phone FROM users WHERE id=?",jdbc.queryForObject("SELECT user_id FROM orders WHERE id=?",String.class,orderId)));return value;}
    private Map<String,Object> shippingSnapshot(Map<String,Object> source){Map<String,Object> a=new LinkedHashMap<>();a.put("recipientName",source.get("recipientName"));for(String k:List.of("phone","line1","line2","ward","district","city","country","postalCode"))a.put(k,source.get(k));a.put("note",source.get("addressNote"));return a;}
    private Map<String,Object> shippingAddress(String userId,Map<String,Object> input){if(input.get("shippingAddress") instanceof Map<?,?> address){Map<String,Object> a=new LinkedHashMap<>();for(String k:List.of("recipientName","phone","line1","line2","ward","district","city","country","postalCode","note"))if(address.containsKey(k))a.put(k,address.get(k));return a;}if(input.get("addressId")!=null)return users.addresses(userId).stream().filter(a->String.valueOf(a.get("_id")).equals(String.valueOf(input.get("addressId")))).findFirst().orElseThrow(()->new ResponseStatusException(BAD_REQUEST,"Không tìm thấy địa chỉ giao hàng đã lưu."));throw new ResponseStatusException(BAD_REQUEST,"Cần cung cấp địa chỉ giao hàng.");}
    private void restock(String orderId){List<Map<String,Object>> items=jdbc.query("SELECT product_id,variant_id,quantity FROM order_items WHERE order_id=?",(rs,n)->Map.of("productId",rs.getString(1),"variantId",rs.getString(2),"quantity",rs.getInt(3)),orderId);for(Map<String,Object> item:items){jdbc.update("UPDATE product_variants SET stock=stock+?,updated_at=now() WHERE id=?",item.get("quantity"),item.get("variantId"));jdbc.update("UPDATE products SET sold_count=GREATEST(0,sold_count-?),updated_at=now() WHERE id=?",item.get("quantity"),item.get("productId"));}String couponId=jdbc.queryForObject("SELECT coupon_id FROM orders WHERE id=?",String.class,orderId);if(couponId!=null){jdbc.update("UPDATE coupons SET usage_count=GREATEST(0,usage_count-1),updated_at=now() WHERE id=?",couponId);jdbc.update("DELETE FROM coupon_redemptions WHERE coupon_id=? AND order_id=?",couponId,orderId);}}
    private void addStatus(String orderId,String status,String note,String actor){Integer position=jdbc.queryForObject("SELECT COALESCE(max(position),-1)+1 FROM order_status_history WHERE order_id=?",Integer.class,orderId);jdbc.update("INSERT INTO order_status_history(order_id,position,status,note,changed_by,changed_at) VALUES (?,?,?,?,?,now())",orderId,position,status,note==null?"":note,actor);}
    private Map<String,Object> row(java.sql.ResultSet rs)throws java.sql.SQLException{Map<String,Object> map=new LinkedHashMap<>();var md=rs.getMetaData();for(int i=1;i<=md.getColumnCount();i++)map.put(md.getColumnLabel(i),rs.getObject(i));return map;}
    private static int parse(String text,int fallback,int min,int max){try{return Math.min(max,Math.max(min,Integer.parseInt(text)));}catch(Exception ex){return fallback;}}
    private static Map<String,Object> pageMeta(int total,int page,int limit){int pages=(int)Math.ceil((double)total/limit);return Map.of("page",page,"limit",limit,"total",total,"pages",pages,"hasNextPage",page<pages,"hasPreviousPage",page>1);}
}
