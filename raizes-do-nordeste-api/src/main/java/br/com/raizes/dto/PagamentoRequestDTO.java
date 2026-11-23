package br.com.raizes.dto;

import br.com.raizes.entity.Pagamento.MetodoPagamento;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PagamentoRequestDTO(
        @NotNull MetodoPagamento metodoPagamento,
        ResultadoSimulado resultadoSimulado,
        @Size(max = 255) String observacao
) {
    public enum ResultadoSimulado {
        APROVADO,
        RECUSADO
    }
}
