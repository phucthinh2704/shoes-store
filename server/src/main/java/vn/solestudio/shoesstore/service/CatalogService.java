package vn.solestudio.shoesstore.service;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.postgresql.util.PGobject;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import vn.solestudio.shoesstore.auth.AuthService;

@Service
public class CatalogService {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public CatalogService(JdbcTemplate jdbc, ObjectMapper mapper) { this.jdbc=jdbc; this.mapper=mapper; }

    public List<Map<String,Object>> categories(boolean includeInactive) {
        String active = includeInactive ? "" : " WHERE c.is_active=true";
        return jdbc.query("SELECT c.id AS \"_id\",c.name,c.slug,c.description,c.image_url AS \"imageUrl\",c.parent_category_id AS \"parentCategoryId\",c.sort_order AS \"sortOrder\",c.is_active AS \"isActive\",c.created_at AS \"createdAt\",c.updated_at AS \"updatedAt\" FROM categories c"+active+" ORDER BY c.sort_order,c.name", (rs,n)->categoryRow(rs));
    }

    public Map<String,Object> category(String slugOrId) {
        List<Map<String,Object>> rows = jdbc.query("SELECT c.id AS \"_id\",c.name,c.slug,c.description,c.image_url AS \"imageUrl\",c.parent_category_id AS \"parentCategoryId\",c.sort_order AS \"sortOrder\",c.is_active AS \"isActive\",c.created_at AS \"createdAt\",c.updated_at AS \"updatedAt\" FROM categories c WHERE c.id=? OR c.slug=?", (rs,n)->categoryRow(rs), slugOrId,slugOrId);
        if(rows.isEmpty()) throw new ResponseStatusException(NOT_FOUND,"Không tìm thấy danh mục.");
        return rows.get(0);
    }

    public Map<String,Object> listProducts(Map<String,String> query, boolean admin) {
        List<Object> args = new ArrayList<>();
        StringBuilder where = new StringBuilder(admin ? " WHERE p.status <> 'archived'" : " WHERE p.status='active'");
        addText(where,args,query.get("q")," AND (p.name ILIKE ? OR p.brand ILIKE ? OR p.description ILIKE ?)", true);
        String category = query.get("categoryId");
        if(category==null) category=query.get("category");
        if(category!=null && !category.isBlank()) { where.append(" AND (p.category_id=? OR EXISTS (SELECT 1 FROM categories c WHERE c.id=p.category_id AND c.slug=?))"); args.add(category); args.add(category); }
        addNumber(where,args,query.get("minPrice")," AND p.max_price >= ?");
        addNumber(where,args,query.get("maxPrice")," AND p.min_price <= ?");
        if(!admin) {
            addVariantFilter(where,args,query.get("size"),"v.size=?");
            addVariantFilter(where,args,query.get("color"),"v.color ILIKE ?");
        }
        if(admin && query.get("status")!=null && !query.get("status").isBlank()) { where.append(" AND p.status=?"); args.add(query.get("status")); }
        int page = parseInt(query.get("page"),1,1,100000); int limit = parseInt(query.get("limit"),20,1,100);
        String order = switch(String.valueOf(query.getOrDefault("sort","newest"))) {
            case "price-asc","priceAsc" -> "p.min_price ASC,p.created_at DESC";
            case "price-desc","priceDesc" -> "p.max_price DESC,p.created_at DESC";
            case "popular" -> "p.sold_count DESC,p.created_at DESC";
            case "rating" -> "p.rating_average DESC,p.rating_count DESC";
            case "name" -> "p.name ASC";
            default -> "p.featured DESC,p.created_at DESC,p.id DESC";
        };
        Integer total = jdbc.queryForObject("SELECT count(*) FROM products p"+where, Integer.class, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args); pageArgs.add(limit); pageArgs.add((page-1)*limit);
        List<String> ids = jdbc.query("SELECT p.id FROM products p"+where+" ORDER BY "+order+" LIMIT ? OFFSET ?", (rs,n)->rs.getString(1), pageArgs.toArray());
        List<Map<String,Object>> items = ids.stream().map(id->productById(id,admin)).toList();
        return Map.of("items",items,"pagination",pagination(total==null?0:total,page,limit));
    }

    public Map<String,Object> product(String key, boolean admin) {
        List<String> ids=jdbc.query("SELECT id FROM products WHERE (id=? OR slug=?) AND (? OR status='active') ORDER BY CASE WHEN id=? THEN 0 ELSE 1 END LIMIT 1",(rs,n)->rs.getString(1),key,key,admin,key);
        if(ids.isEmpty()) throw new ResponseStatusException(NOT_FOUND,"Không tìm thấy sản phẩm.");
        return productById(ids.get(0),admin);
    }

    public Map<String,Object> productById(String id, boolean admin) {
        String sql="SELECT p.id AS \"_id\",p.name,p.slug,p.short_description AS \"shortDescription\",p.description,p.brand,p.category_id AS \"categoryId\",p.gender,p.tags,p.images,p.status,p.featured,p.min_price AS \"minPrice\",p.max_price AS \"maxPrice\",p.rating_average AS \"ratingAverage\",p.rating_count AS \"ratingCount\",p.sold_count AS \"soldCount\",p.created_at AS \"createdAt\",p.updated_at AS \"updatedAt\" FROM products p WHERE p.id=?"+(admin?"":" AND p.status='active'");
        List<Map<String,Object>> found=jdbc.query(sql,(rs,n)->productBase(rs),id);
        if(found.isEmpty()) throw new ResponseStatusException(NOT_FOUND,"Không tìm thấy sản phẩm.");
        Map<String,Object> product=found.get(0);
        product.put("category",category(String.valueOf(product.remove("categoryId"))));
        product.put("variants",jdbc.query("SELECT id AS \"_id\",sku,size,color,color_hex AS \"colorHex\",price,compare_at_price AS \"compareAtPrice\",stock,is_active AS \"isActive\" FROM product_variants WHERE product_id=?"+(admin?"":" AND is_active=true")+" ORDER BY size,color,sku",(rs,n)->row(rs),id));
        return product;
    }

    @Transactional
    public Map<String,Object> createProduct(Map<String,Object> input) {
        String id=AuthService.newId(); Instant now=Instant.now();
        String slug=String.valueOf(input.getOrDefault("slug",slug(String.valueOf(input.get("name")))));
        String categoryId=categoryId(input.get("category"));
        jdbc.update("INSERT INTO products(id,name,slug,short_description,description,brand,category_id,gender,tags,images,status,featured,min_price,max_price,created_at,updated_at) VALUES (?,?,?,?,?,?,?,?,?::jsonb,?::jsonb,?,?,?,?,?,?)",
                id,input.get("name"),slug,input.getOrDefault("shortDescription",""),input.get("description"),input.get("brand"),categoryId,input.getOrDefault("gender","unisex"),json(input.getOrDefault("tags",List.of())),json(input.getOrDefault("images",List.of())),input.getOrDefault("status","draft"),Boolean.TRUE.equals(input.get("featured")),0,0,Timestamp.from(now),Timestamp.from(now));
        if(input.get("variants") instanceof List<?> variants) for(Object value:variants) if(value instanceof Map<?,?> variant) insertVariant(id,variant);
        updatePriceRange(id);
        return productById(id,true);
    }

    @Transactional
    public Map<String,Object> updateProduct(String id, Map<String,Object> input) {
        productById(id,true);
        Map<String,Object> old=productById(id,true);
        jdbc.update("UPDATE products SET name=?,slug=?,short_description=?,description=?,brand=?,category_id=?,gender=?,tags=?::jsonb,images=?::jsonb,status=?,featured=?,updated_at=now() WHERE id=?",
                input.getOrDefault("name",old.get("name")),input.getOrDefault("slug",old.get("slug")),input.getOrDefault("shortDescription",old.get("shortDescription")),input.getOrDefault("description",old.get("description")),input.getOrDefault("brand",old.get("brand")),input.containsKey("category")?categoryId(input.get("category")):((Map<?,?>)old.get("category")).get("_id"),input.getOrDefault("gender",old.get("gender")),json(input.getOrDefault("tags",old.get("tags"))),json(input.getOrDefault("images",old.get("images"))),input.getOrDefault("status",old.get("status")),input.getOrDefault("featured",old.get("featured")),id);
        if(input.get("variants") instanceof List<?> variants) {
            for(Object value:variants) if(value instanceof Map<?,?> variant) {
                Object variantId=variant.get("_id");
                if(variantId==null) insertVariant(id,variant);
                else jdbc.update("UPDATE product_variants SET sku=?,size=?,color=?,color_hex=?,price=?,compare_at_price=?,stock=?,is_active=?,updated_at=now() WHERE id=? AND product_id=?",variant.get("sku"),variant.get("size"),variant.get("color"),value(variant,"colorHex",""),variant.get("price"),variant.get("compareAtPrice"),value(variant,"stock",0),value(variant,"isActive",true),variantId,id);
            }
        }
        updatePriceRange(id);
        return productById(id,true);
    }

    @Transactional
    public void archiveProduct(String id) { productById(id,true); jdbc.update("UPDATE products SET status='archived',updated_at=now() WHERE id=?",id); }

    @Transactional
    public Map<String,Object> createCategory(Map<String,Object> input) {
        String id=AuthService.newId(); String slug=String.valueOf(input.getOrDefault("slug",slug(String.valueOf(input.get("name")))));
        jdbc.update("INSERT INTO categories(id,name,slug,description,image_url,parent_category_id,sort_order,is_active) VALUES (?,?,?,?,?,?,?,?)",id,input.get("name"),slug,input.getOrDefault("description",""),input.getOrDefault("imageUrl",""),input.get("parentCategory"),input.getOrDefault("sortOrder",0),input.getOrDefault("isActive",true));
        return category(id);
    }

    @Transactional
    public Map<String,Object> updateCategory(String id,Map<String,Object> input) {
        category(id);
        jdbc.update("UPDATE categories SET name=COALESCE(?,name),slug=COALESCE(?,slug),description=COALESCE(?,description),image_url=COALESCE(?,image_url),parent_category_id=COALESCE(?,parent_category_id),sort_order=COALESCE(?,sort_order),is_active=COALESCE(?,is_active),updated_at=now() WHERE id=?",input.get("name"),input.get("slug"),input.get("description"),input.get("imageUrl"),input.get("parentCategory"),input.get("sortOrder"),input.get("isActive"),id);
        return category(id);
    }

    @Transactional
    public void deleteCategory(String id) {
        category(id);
        Integer usage=jdbc.queryForObject("SELECT count(*) FROM products WHERE category_id=?",Integer.class,id);
        if(usage!=null&&usage>0) throw new ResponseStatusException(CONFLICT,"Danh mục đang được sản phẩm sử dụng.");
        jdbc.update("DELETE FROM categories WHERE id=?",id);
    }

    private Map<String,Object> productBase(ResultSet rs) throws SQLException {
        Map<String,Object> map=row(rs);
        map.put("tags",readJson(map.get("tags"),new TypeReference<List<Object>>(){}));
        map.put("images",readJson(map.get("images"),new TypeReference<List<Object>>(){}));
        map.put("featured",rs.getBoolean("featured"));
        return map;
    }
    private Map<String,Object> categoryRow(ResultSet rs) throws SQLException {
        Map<String,Object> value=row(rs); Object parent=value.remove("parentCategoryId");
        value.put("parentCategory",parent==null?null:Map.of("_id",parent)); return value;
    }
    private Map<String,Object> row(ResultSet rs) throws SQLException {
        Map<String,Object> value=new LinkedHashMap<>(); var meta=rs.getMetaData();
        for(int i=1;i<=meta.getColumnCount();i++) value.put(meta.getColumnLabel(i),rs.getObject(i));
        return value;
    }
    private Object readJson(Object value,TypeReference<?> type) {
        try { String text=value instanceof PGobject pg?pg.getValue():String.valueOf(value); return mapper.readValue(text,type); }
        catch(Exception ex) { return List.of(); }
    }
    private String json(Object value) { try { return mapper.writeValueAsString(value==null?List.of():value); } catch(Exception ex) { throw new IllegalArgumentException(ex); } }
    private void insertVariant(String productId,Map<?,?> v) {
        jdbc.update("INSERT INTO product_variants(id,product_id,sku,size,color,color_hex,price,compare_at_price,stock,is_active) VALUES (?,?,?,?,?,?,?,?,?,?)",AuthService.newId(),productId,v.get("sku"),v.get("size"),v.get("color"),value(v,"colorHex",""),v.get("price"),v.get("compareAtPrice"),value(v,"stock",0),value(v,"isActive",true));
    }
    private void updatePriceRange(String id) { jdbc.update("UPDATE products SET min_price=COALESCE((SELECT min(price) FROM product_variants WHERE product_id=? AND is_active),0),max_price=COALESCE((SELECT max(price) FROM product_variants WHERE product_id=? AND is_active),0),updated_at=now() WHERE id=?",id,id,id); }
    private String categoryId(Object category) { if(category instanceof Map<?,?> map) return String.valueOf(map.containsKey("_id")?map.get("_id"):map.get("id")); return String.valueOf(category); }
    private static Object value(Map<?,?> map,String key,Object fallback){return map.containsKey(key)?map.get(key):fallback;}
    private static void addText(StringBuilder where,List<Object> args,String value,String clause,boolean wild) { if(value!=null&&!value.isBlank()) { where.append(clause); String term=wild?"%"+value.trim()+"%":value.trim(); args.add(term); if(clause.contains("OR")){args.add(term);args.add(term);} } }
    private static void addNumber(StringBuilder where,List<Object> args,String value,String clause) { if(value!=null&&!value.isBlank()) { try { where.append(clause); args.add(Long.parseLong(value)); } catch(NumberFormatException ignored) { } } }
    private static void addVariantFilter(StringBuilder where,List<Object> args,String value,String predicate) { if(value!=null&&!value.isBlank()) { where.append(" AND EXISTS (SELECT 1 FROM product_variants v WHERE v.product_id=p.id AND v.is_active=true AND ").append(predicate).append(")"); args.add(predicate.contains("ILIKE")?"%"+value+"%":value); } }
    private static int parseInt(String value,int fallback,int min,int max) { try{return Math.max(min,Math.min(max,Integer.parseInt(value)));}catch(Exception ex){return fallback;} }
    private static Map<String,Object> pagination(int total,int page,int limit) { int pages=(int)Math.ceil((double)total/limit); return Map.of("page",page,"limit",limit,"total",total,"pages",pages,"hasNextPage",page<pages,"hasPreviousPage",page>1); }
    private static String slug(String text) { return text.toLowerCase().replaceAll("[^a-z0-9]+","-").replaceAll("^-|-$",""); }
}
