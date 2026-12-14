package iam.dtos;

public class LogisticaDtos {
    public record Alta(String email) {}
    public record Activacion(String email, String password) {}
    public record Cuenta(String email, boolean activa) {}
}