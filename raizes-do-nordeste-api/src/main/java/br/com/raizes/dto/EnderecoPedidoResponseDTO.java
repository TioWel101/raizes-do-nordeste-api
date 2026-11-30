package br.com.raizes.dto;

public record EnderecoPedidoResponseDTO(
        String cep,
        String logradouro,
        String numero,
        String complemento,
        String bairro,
        String cidade,
        String estado,
        String referencia
) {
}
