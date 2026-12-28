package vn.solestudio.shoesstore.api;

import java.util.Map;

public record ApiEnvelope<T>(boolean success, T data, Map<String, Object> meta) {
    public static <T> ApiEnvelope<T> of(T data) { return new ApiEnvelope<>(true, data, null); }
    public static <T> ApiEnvelope<T> page(T data, Map<String, Object> meta) { return new ApiEnvelope<>(true, data, meta); }
}
