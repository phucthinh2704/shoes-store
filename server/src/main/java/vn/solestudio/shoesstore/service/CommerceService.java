package vn.solestudio.shoesstore.service;

import tools.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.postgresql.util.PGobject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import vn.solestudio.shoesstore.auth.AuthService;

@Service
public class CommerceService {
    private final JdbcTemplate jdbc;
    private final CatalogService catalog;
    private final ObjectMapper mapper;
    private final long shippingFee;
    private final long freeShippingThreshold;

    public CommerceService(JdbcTemplate jdbc,CatalogService catalog,ObjectMapper mapper,
                           @Value("${app.shipping.fee:30000}") long shippingFee,
                           @Value("${app.shipping.free-threshold:1000000}") long freeShippingThreshold){this.jdbc=jdbc;this.catalog=catalog;this.mapper=mapper;this.shippingFee=shippingFee;this.freeShippingThreshold=freeShippingThreshold;}

    @Transactional
    public Map<String,Object> cart(String userId){String cartId=ensureCart(userId);List<Map<String,Object>> raw=jdbc.query("SELECT ci.product_id,ci.variant_id,ci.quantity FROM cart_items ci WHERE ci.cart_id=? ORDER BY ci.variant_id",(rs,n)->Map.of("productId",rs.getString(1),"variantId",rs.getString(2),"quantity",rs.getInt(3)),cartId);
        List<Map<String,Object>> items=new ArrayList<>();long subtotal=0;int count=0;
        for(Map<String,Object> row:raw){String productId=String.valueOf(row.get("productId"));String variantId=String.valueOf(row.get("variantId"));int quantity=((Number)row.get("quantity")).intValue();Map<String,Object> product;
            try{product=catalog.productById(productId,false);}catch(Exception ex){continue;}
            Map<String,Object> variant=((List<Map<String,Object>>)product.get("variants")).stream().filter(v->variantId.equals(v.get("_id"))).findFirst().orElse(null);if(variant==null)continue;
            long line=((Number)variant.get("price")).longValue()*quantity;subtotal+=line;count+=quantity;
            Map<String,Object> variantView=new LinkedHashMap<>(variant);variantView.put("id",variant.get("_id"));items.add(Map.of("product",product,"variant",variantView,"quantity",quantity,"lineTotal",line));
        }
        long fee=subtotal>=freeShippingThreshold?0:shippingFee;
        return Map.of("_id",cartId,"items",items,"itemCount",count,"subtotal",subtotal,"shippingFee",fee,"freeShippingThreshold",freeShippingThreshold,"amountToFreeShipping",Math.max(0,freeShippingThreshold-subtotal));
    }

    @Transactional
    public Map<String,Object> addCartItem(String userId,Map<String,Object> input){String productId=String.valueOf(input.get("productId"));String variantId=String.valueOf(input.get("variantId"));int quantity=number(input.get("quantity"),1);if(quantity<1||quantity>99)throw new ResponseStatusException(BAD_REQUEST,"Số lượng phải nằm trong khoảng 1 đến 99.");
        Map<String,Object> variant=variant(productId,variantId);if(!Boolean.TRUE.equals(variant.get("isActive")))throw new ResponseStatusException(CONFLICT,"Biến thể này hiện không còn bán.");
        String cartId=ensureCart(userId);jdbc.update("INSERT INTO cart_items(cart_id,product_id,variant_id,quantity) VALUES (?,?,?,?) ON CONFLICT(cart_id,variant_id) DO UPDATE SET quantity=LEAST(99,cart_items.quantity+EXCLUDED.quantity)",cartId,productId,variantId,quantity);return cart(userId);
    }
    @Transactional
    public Map<String,Object> updateCartItem(String userId,String variantId,int quantity){if(quantity<1||quantity>99)throw new ResponseStatusException(BAD_REQUEST,"Số lượng phải nằm trong khoảng 1 đến 99.");String cartId=ensureCart(userId);int changed=jdbc.update("UPDATE cart_items SET quantity=? WHERE cart_id=? AND variant_id=?",quantity,cartId,variantId);if(changed==0)throw new ResponseStatusException(NOT_FOUND,"Không tìm thấy sản phẩm trong giỏ hàng.");return cart(userId);}
    @Transactional
    public Map<String,Object> removeCartItem(String userId,String variantId){String cartId=ensureCart(userId);jdbc.update("DELETE FROM cart_items WHERE cart_id=? AND variant_id=?",cartId,variantId);return cart(userId);}
    @Transactional
    public Map<String,Object> clearCart(String userId){String cartId=ensureCart(userId);jdbc.update("DELETE FROM cart_items WHERE cart_id=?",cartId);return cart(userId);}

    @Transactional
    public List<Map<String,Object>> wishlist(String userId){String id=ensureWishlist(userId);List<String> products=jdbc.query("SELECT product_id FROM wishlist_items WHERE wishlist_id=? ORDER BY position",(rs,n)->rs.getString(1),id);return products.stream().map(productId->{try{return catalog.productById(productId,false);}catch(Exception ex){return null;}}).filter(java.util.Objects::nonNull).toList();}
    @Transactional
    public List<Map<String,Object>> addWishlist(String userId,String productId){catalog.productById(productId,false);String id=ensureWishlist(userId);int position=jdbc.queryForObject("SELECT count(*) FROM wishlist_items WHERE wishlist_id=?",Integer.class,id);jdbc.update("INSERT INTO wishlist_items(wishlist_id,product_id,position) VALUES (?,?,?) ON CONFLICT(wishlist_id,product_id) DO NOTHING",id,productId,position);return wishlist(userId);}
    @Transactional
    public List<Map<String,Object>> removeWishlist(String userId,String productId){String id=ensureWishlist(userId);jdbc.update("DELETE FROM wishlist_items WHERE wishlist_id=? AND product_id=?",id,productId);return wishlist(userId);}
    @Transactional
    public void clearWishlist(String userId){String id=ensureWishlist(userId);jdbc.update("DELETE FROM wishlist_items WHERE wishlist_id=?",id);}

    public Map<String,Object> previewCoupon(String userId,String code){Map<String,Object> cart=cart(userId);long subtotal=((Number)cart.get("subtotal")).longValue();Map<String,Object> coupon=findCoupon(code);
        if(!Boolean.TRUE.equals(coupon.get("isActive")))throw new ResponseStatusException(BAD_REQUEST,"Mã giảm giá hiện không hoạt động.");
        Instant now=Instant.now();if(toInstant(coupon.get("startsAt")).isAfter(now)||toInstant(coupon.get("expiresAt")).isBefore(now))throw new ResponseStatusException(BAD_REQUEST,"Mã giảm giá chưa có hiệu lực hoặc đã hết hạn.");
        if(subtotal<((Number)coupon.get("minSubtotal")).longValue())throw new ResponseStatusException(BAD_REQUEST,"Đơn hàng chưa đạt giá trị tối thiểu của mã giảm giá.");
        if(coupon.get("usageLimit")!=null&&((Number)coupon.get("usageCount")).intValue()>=((Number)coupon.get("usageLimit")).intValue())throw new ResponseStatusException(BAD_REQUEST,"Mã giảm giá đã hết lượt sử dụng.");
        Integer uses=jdbc.queryForObject("SELECT count(*) FROM orders WHERE user_id=? AND coupon_code=? AND status<>'cancelled'",Integer.class,userId,coupon.get("code"));if(uses>=((Number)coupon.get("perUserLimit")).intValue())throw new ResponseStatusException(BAD_REQUEST,"Bạn đã dùng mã giảm giá này đủ số lần.");
        List<String> productIds=stringList(coupon.get("productIds"));List<String> categoryIds=stringList(coupon.get("categoryIds"));boolean restricted=!productIds.isEmpty()||!categoryIds.isEmpty();long eligible=0;
        for(Object raw:(List<?>)cart.get("items")){if(!(raw instanceof Map<?,?> item))continue;Map<?,?> product=(Map<?,?>)item.get("product");Map<?,?> category=(Map<?,?>)product.get("category");String productId=String.valueOf(product.get("_id"));String categoryId=String.valueOf(category.get("_id"));if(!restricted||productIds.contains(productId)||categoryIds.contains(categoryId))eligible+=((Number)item.get("lineTotal")).longValue();}
        if(eligible<=0)throw new ResponseStatusException(BAD_REQUEST,"Mã giảm giá không áp dụng cho sản phẩm trong giỏ.");
        long value=((Number)coupon.get("value")).longValue();long discount="percentage".equals(coupon.get("discountType"))?(eligible*value/100):Math.min(value,eligible);if(coupon.get("maxDiscount")!=null)discount=Math.min(discount,((Number)coupon.get("maxDiscount")).longValue());discount=Math.min(eligible,discount);
        return Map.of("code",coupon.get("code"),"discountType",coupon.get("discountType"),"value",value,"eligibleAmount",eligible,"discountAmount",discount,"subtotal",subtotal,"totalAfterDiscount",Math.max(0,subtotal-discount));
    }

    public Map<String,Object> listCoupons(Map<String,String> query){int page=Math.max(1,number(query.get("page"),1));int limit=Math.max(1,Math.min(100,number(query.get("limit"),20)));String q=query.getOrDefault("q","");String active=query.get("isActive");String where=" WHERE (?='' OR code ILIKE ?) AND (?='' OR is_active::text=?)";String like="%"+q+"%";Integer total=jdbc.queryForObject("SELECT count(*) FROM coupons"+where,Integer.class,q,like,active==null?"":active,active==null?"":active);List<Map<String,Object>> rows=jdbc.query("SELECT id AS \"_id\",code,discount_type AS \"discountType\",value,min_subtotal AS \"minSubtotal\",max_discount AS \"maxDiscount\",usage_limit AS \"usageLimit\",per_user_limit AS \"perUserLimit\",usage_count AS \"usageCount\",starts_at AS \"startsAt\",expires_at AS \"expiresAt\",product_ids AS \"productIds\",category_ids AS \"categoryIds\",is_active AS \"isActive\",created_at AS \"createdAt\" FROM coupons"+where+" ORDER BY created_at DESC LIMIT ? OFFSET ?",(rs,n)->row(rs),q,like,active==null?"":active,active==null?"":active,limit,(page-1)*limit);return Map.of("items",rows,"pagination",pagination(total,page,limit));}
    @Transactional
    public Map<String,Object> createCoupon(Map<String,Object> input){String id=AuthService.newId();jdbc.update("INSERT INTO coupons(id,code,discount_type,value,min_subtotal,max_discount,usage_limit,per_user_limit,usage_count,starts_at,expires_at,product_ids,category_ids,is_active) VALUES (?,?,?,?,?,?,?,?,0,?,?,?,?,?)",id,String.valueOf(input.get("code")).toUpperCase(),input.get("discountType"),input.get("value"),input.getOrDefault("minSubtotal",0),input.get("maxDiscount"),input.get("usageLimit"),input.getOrDefault("perUserLimit",1),input.get("startsAt"),input.get("expiresAt"),json(input.getOrDefault("productIds",List.of())),json(input.getOrDefault("categoryIds",List.of())),input.getOrDefault("isActive",true));return findCoupon(String.valueOf(input.get("code")));}
    @Transactional
    public Map<String,Object> updateCoupon(String id,Map<String,Object> input){Map<String,Object> old=jdbc.queryForMap("SELECT id AS \"_id\",code,discount_type AS \"discountType\",value,min_subtotal AS \"minSubtotal\",max_discount AS \"maxDiscount\",usage_limit AS \"usageLimit\",per_user_limit AS \"perUserLimit\",usage_count AS \"usageCount\",starts_at AS \"startsAt\",expires_at AS \"expiresAt\",is_active AS \"isActive\" FROM coupons WHERE id=?",id);jdbc.update("UPDATE coupons SET code=?,discount_type=?,value=?,min_subtotal=?,max_discount=?,usage_limit=?,per_user_limit=?,starts_at=?,expires_at=?,is_active=?,updated_at=now() WHERE id=?",input.getOrDefault("code",old.get("code")),input.getOrDefault("discountType",old.get("discountType")),input.getOrDefault("value",old.get("value")),input.getOrDefault("minSubtotal",old.get("minSubtotal")),input.getOrDefault("maxDiscount",old.get("maxDiscount")),input.getOrDefault("usageLimit",old.get("usageLimit")),input.getOrDefault("perUserLimit",old.get("perUserLimit")),input.getOrDefault("startsAt",old.get("startsAt")),input.getOrDefault("expiresAt",old.get("expiresAt")),input.getOrDefault("isActive",old.get("isActive")),id);return jdbc.queryForMap("SELECT id AS \"_id\",code,discount_type AS \"discountType\",value,min_subtotal AS \"minSubtotal\",max_discount AS \"maxDiscount\",usage_limit AS \"usageLimit\",per_user_limit AS \"perUserLimit\",usage_count AS \"usageCount\",starts_at AS \"startsAt\",expires_at AS \"expiresAt\",is_active AS \"isActive\" FROM coupons WHERE id=?",id);}
    @Transactional
    public void disableCoupon(String id){if(jdbc.update("UPDATE coupons SET is_active=false,updated_at=now() WHERE id=?",id)==0)throw new ResponseStatusException(NOT_FOUND,"Không tìm thấy mã giảm giá.");}

    public Map<String,Object> variant(String productId,String variantId){try{return jdbc.queryForMap("SELECT id AS \"_id\",product_id AS \"productId\",sku,size,color,color_hex AS \"colorHex\",price,compare_at_price AS \"compareAtPrice\",stock,is_active AS \"isActive\" FROM product_variants WHERE id=? AND product_id=?",variantId,productId);}catch(Exception ex){throw new ResponseStatusException(NOT_FOUND,"Không tìm thấy biến thể.");}}
    public Map<String,Object> findCoupon(String code){try{return jdbc.queryForMap("SELECT id AS \"_id\",code,discount_type AS \"discountType\",value,min_subtotal AS \"minSubtotal\",max_discount AS \"maxDiscount\",usage_limit AS \"usageLimit\",per_user_limit AS \"perUserLimit\",usage_count AS \"usageCount\",starts_at AS \"startsAt\",expires_at AS \"expiresAt\",product_ids AS \"productIds\",category_ids AS \"categoryIds\",is_active AS \"isActive\" FROM coupons WHERE upper(code)=upper(?)",code);}catch(Exception ex){throw new ResponseStatusException(NOT_FOUND,"Mã giảm giá không hợp lệ.");}}
    private String ensureCart(String userId){List<String> ids=jdbc.query("SELECT id FROM carts WHERE user_id=?",(rs,n)->rs.getString(1),userId);if(!ids.isEmpty())return ids.get(0);String id=AuthService.newId();jdbc.update("INSERT INTO carts(id,user_id) VALUES (?,?) ON CONFLICT(user_id) DO NOTHING",id,userId);return jdbc.queryForObject("SELECT id FROM carts WHERE user_id=?",String.class,userId);}
    private String ensureWishlist(String userId){List<String> ids=jdbc.query("SELECT id FROM wishlists WHERE user_id=?",(rs,n)->rs.getString(1),userId);if(!ids.isEmpty())return ids.get(0);String id=AuthService.newId();jdbc.update("INSERT INTO wishlists(id,user_id) VALUES (?,?) ON CONFLICT(user_id) DO NOTHING",id,userId);return jdbc.queryForObject("SELECT id FROM wishlists WHERE user_id=?",String.class,userId);}
    private String json(Object value){try{return mapper.writeValueAsString(value==null?List.of():value);}catch(Exception ex){throw new IllegalArgumentException(ex);}}
    private List<String> stringList(Object value){try{Object parsed=value instanceof PGobject pg?mapper.readValue(pg.getValue(),Object.class):value;if(parsed instanceof List<?> list)return list.stream().map(String::valueOf).toList();}catch(Exception ignored){}return List.of();}
    private static Instant toInstant(Object value){if(value instanceof Instant instant)return instant;if(value instanceof OffsetDateTime time)return time.toInstant();if(value instanceof java.sql.Timestamp time)return time.toInstant();return Instant.parse(String.valueOf(value));}
    private Map<String,Object> row(java.sql.ResultSet rs)throws java.sql.SQLException{Map<String,Object> map=new LinkedHashMap<>();var meta=rs.getMetaData();for(int i=1;i<=meta.getColumnCount();i++){Object value=rs.getObject(i);if(value instanceof PGobject pg){try{value=mapper.readValue(pg.getValue(),Object.class);}catch(Exception ignored){value=pg.getValue();}}map.put(meta.getColumnLabel(i),value);}return map;}
    private static int number(Object value,int fallback){try{return Integer.parseInt(String.valueOf(value));}catch(Exception ex){return fallback;}}
    private static Map<String,Object> pagination(int total,int page,int limit){int pages=(int)Math.ceil((double)total/limit);return Map.of("page",page,"limit",limit,"total",total,"pages",pages,"hasNextPage",page<pages,"hasPreviousPage",page>1);}
}
