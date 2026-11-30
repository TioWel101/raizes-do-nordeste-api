package br.com.raizes.dto;

public record EnderecoResponseDTO(
        Long id,
        String apelido,
        String cep,
        String logradouro,
        String numero,
        String complemento,
        String bairro,
        String cidade,
        String estado,
        String referencia,
        Boolean principal,
        Boolean ativo
) {
}
