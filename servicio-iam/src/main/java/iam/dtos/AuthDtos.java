package iam.dtos;

import com.fasterxml.jackson.databind.JsonNode;

public class AuthDtos {
    public record RegistroDonanteLocal(String tipo, JsonNode datos, String password) {}
    public record RegistroEntidadLocal(JsonNode datos, String password) {}
    public record LoginRequest(String email, String password) {}
    public record GoogleLoginRequest(String token) {}
    public record GoogleDonorRegistrationRequest(String token, String tipo, JsonNode datos) {}
    public record GoogleBeneficiaryRegistrationRequest(String token, JsonNode datos) {}
    public record UserDTO(Long id, String email, String role, String name, String picture) {}
    public record AuthResponse(String token, UserDTO user) {}
}