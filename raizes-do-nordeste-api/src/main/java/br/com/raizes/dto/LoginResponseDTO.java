package br.com.raizes.dto;

public record LoginResponseDTO(
    String token,
    String tipo
) {}
