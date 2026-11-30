package br.com.raizes.dto;

import br.com.raizes.entity.Unidade.TipoUnidade;

public record UnidadeResponseDTO(
        Long id,
        String nome,
        String cnpj,
        TipoUnidade tipo,
        Long matrizId,
        String telefone,
        String email,
        String cep,
        String logradouro,
        String numero,
        String complemento,
        String bairro,
        String cidade,
        String estado,
        Boolean ativa
) {
}
