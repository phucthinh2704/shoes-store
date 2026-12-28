package vn.solestudio.shoesstore.service;

import java.time.Instant;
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
import vn.solestudio.shoesstore.auth.AuthService;

@Service
public class UserService {
    private final JdbcTemplate jdbc;
    private final AuthService auth;
    public UserService(JdbcTemplate jdbc,AuthService auth){this.jdbc=jdbc;this.auth=auth;}

    public Map<String,Object> profile(String id){
        Map<String,Object> user=new LinkedHashMap<>(auth.user(id));
        user.put("addresses",addresses(id)); return user;
    }
    public List<Map<String,Object>> addresses(String id){
        return jdbc.query("SELECT id AS \"_id\",label,recipient_name AS \"recipientName\",phone,line1,line2,ward,district,city,country,postal_code AS \"postalCode\",note,is_default AS \"isDefault\",created_at AS \"createdAt\",updated_at AS \"updatedAt\" FROM user_addresses WHERE user_id=? ORDER BY is_default DESC,created_at",(rs,n)->{
            Map<String,Object> row=new LinkedHashMap<>();var meta=rs.getMetaData();for(int i=1;i<=meta.getColumnCount();i++)row.put(meta.getColumnLabel(i),rs.getObject(i));return row;
        },id);
    }
    @Transactional
    public Map<String,Object> updateProfile(String id,Map<String,Object> input){
        jdbc.update("UPDATE users SET name=COALESCE(?,name),phone=COALESCE(?,phone),updated_at=now() WHERE id=?",input.get("name"),input.get("phone"),id);
        return profile(id);
    }
    @Transactional
    public Map<String,Object> addAddress(String userId,Map<String,Object> input){
        int count=jdbc.queryForObject("SELECT count(*) FROM user_addresses WHERE user_id=?",Integer.class,userId);
        if(count>=20)throw new ResponseStatusException(BAD_REQUEST,"Tài khoản không được có quá 20 địa chỉ.");
        boolean makeDefault=Boolean.TRUE.equals(input.get("isDefault"))||count==0;
        if(makeDefault)jdbc.update("UPDATE user_addresses SET is_default=false WHERE user_id=?",userId);
        String id=AuthService.newId();
        jdbc.update("INSERT INTO user_addresses(id,user_id,label,recipient_name,phone,line1,line2,ward,district,city,country,postal_code,note,is_default) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)",id,userId,input.getOrDefault("label","Nhà riêng"),input.get("recipientName"),input.get("phone"),input.get("line1"),input.getOrDefault("line2",""),input.get("ward"),input.get("district"),input.get("city"),input.getOrDefault("country","Vietnam"),input.getOrDefault("postalCode",""),input.getOrDefault("note",""),makeDefault);
        return addresses(userId).stream().filter(row->id.equals(row.get("_id"))).findFirst().orElseThrow();
    }
    @Transactional
    public Map<String,Object> updateAddress(String userId,String addressId,Map<String,Object> input){
        findAddress(userId,addressId);
        if(Boolean.TRUE.equals(input.get("isDefault")))jdbc.update("UPDATE user_addresses SET is_default=false WHERE user_id=?",userId);
        jdbc.update("UPDATE user_addresses SET label=COALESCE(?,label),recipient_name=COALESCE(?,recipient_name),phone=COALESCE(?,phone),line1=COALESCE(?,line1),line2=COALESCE(?,line2),ward=COALESCE(?,ward),district=COALESCE(?,district),city=COALESCE(?,city),country=COALESCE(?,country),postal_code=COALESCE(?,postal_code),note=COALESCE(?,note),is_default=COALESCE(?,is_default),updated_at=now() WHERE id=? AND user_id=?",input.get("label"),input.get("recipientName"),input.get("phone"),input.get("line1"),input.get("line2"),input.get("ward"),input.get("district"),input.get("city"),input.get("country"),input.get("postalCode"),input.get("note"),input.get("isDefault"),addressId,userId);
        ensureDefault(userId); return findAddress(userId,addressId);
    }
    @Transactional
    public Map<String,Object> setDefault(String userId,String addressId){findAddress(userId,addressId);jdbc.update("UPDATE user_addresses SET is_default=(id=?) WHERE user_id=?",addressId,userId);return findAddress(userId,addressId);}
    @Transactional
    public void deleteAddress(String userId,String addressId){Map<String,Object> address=findAddress(userId,addressId);jdbc.update("DELETE FROM user_addresses WHERE id=? AND user_id=?",addressId,userId);if(Boolean.TRUE.equals(address.get("isDefault")))ensureDefault(userId);}

    private Map<String,Object> findAddress(String userId,String addressId){return addresses(userId).stream().filter(row->addressId.equals(row.get("_id"))).findFirst().orElseThrow(()->new ResponseStatusException(NOT_FOUND,"Không tìm thấy địa chỉ."));}
    private void ensureDefault(String userId){Integer count=jdbc.queryForObject("SELECT count(*) FROM user_addresses WHERE user_id=? AND is_default",Integer.class,userId);if(count==0)jdbc.update("UPDATE user_addresses SET is_default=true WHERE id=(SELECT id FROM user_addresses WHERE user_id=? ORDER BY created_at LIMIT 1)",userId);}
}
