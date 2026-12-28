package vn.solestudio.shoesstore.auth;

public record UserPrincipal(String id, String role, int tokenVersion) { }
