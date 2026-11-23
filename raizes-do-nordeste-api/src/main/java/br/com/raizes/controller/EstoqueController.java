package br.com.raizes.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import br.com.raizes.dto.EstoqueRequestDTO;
import br.com.raizes.dto.EstoqueResponseDTO;
import br.com.raizes.entity.EstoqueUnidade;
import br.com.raizes.service.EstoqueService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/unidades/{unidadeId}/estoque")
public class EstoqueController {

    private final EstoqueService estoqueService;

    public EstoqueController(EstoqueService estoqueService) {
        this.estoqueService = estoqueService;
    }

    // CONSULTAR TODOS OS ESTOQUES DA UNIDADE
    @GetMapping
    public ResponseEntity<List<EstoqueResponseDTO>> listar(
            @PathVariable Long unidadeId) {

        List<EstoqueResponseDTO> response = estoqueService
                .listarEstoqueDaUnidade(unidadeId)
                .stream()
                .map(this::converterParaDTO)
                .toList();

        return ResponseEntity.ok(response);
    }

    // CONSULTAR ESTOQUE DE UM PRODUTO
    @GetMapping("/{produtoId}")
    public ResponseEntity<EstoqueResponseDTO> consultar(
            @PathVariable Long unidadeId,
            @PathVariable Long produtoId) {

        EstoqueUnidade estoque = estoqueService.consultarEstoque(
                unidadeId, produtoId
        );

        return ResponseEntity.ok(converterParaDTO(estoque));
    }

    // REGISTRAR ENTRADA
    @PostMapping("/entradas")
    public ResponseEntity<EstoqueResponseDTO> registrarEntrada(
            @PathVariable Long unidadeId,
            @Valid @RequestBody EstoqueRequestDTO dados) {

        EstoqueUnidade estoque = estoqueService.registrarEntrada(
                unidadeId,
                dados.produtoId(),
                dados.quantidade(),
                dados.usuarioId(),
                dados.observacao()
        );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(converterParaDTO(estoque));
    }

    // RESERVAR ESTOQUE
    @PostMapping("/reservas")
    public ResponseEntity<EstoqueResponseDTO> reservar(
            @PathVariable Long unidadeId,
            @Valid @RequestBody EstoqueRequestDTO dados) {

        EstoqueUnidade estoque = estoqueService.reservarEstoque(
                unidadeId,
                dados.produtoId(),
                dados.quantidade(),
                dados.usuarioId(),
                dados.observacao()
        );

        return ResponseEntity.ok(converterParaDTO(estoque));
    }

    // LIBERAR RESERVA
    @PostMapping("/liberacoes")
    public ResponseEntity<EstoqueResponseDTO> liberarReserva(
            @PathVariable Long unidadeId,
            @Valid @RequestBody EstoqueRequestDTO dados) {

        EstoqueUnidade estoque = estoqueService.liberarReserva(
                unidadeId,
                dados.produtoId(),
                dados.quantidade(),
                dados.usuarioId(),
                dados.observacao()
        );

        return ResponseEntity.ok(converterParaDTO(estoque));
    }

    // REGISTRAR SAÍDA DEFINITIVA
    @PostMapping("/saidas")
    public ResponseEntity<EstoqueResponseDTO> registrarSaida(
            @PathVariable Long unidadeId,
            @Valid @RequestBody EstoqueRequestDTO dados) {

        EstoqueUnidade estoque = estoqueService.registrarSaida(
                unidadeId,
                dados.produtoId(),
                dados.quantidade(),
                dados.usuarioId(),
                dados.observacao()
        );

        return ResponseEntity.ok(converterParaDTO(estoque));
    }

    // CONVERTER ENTIDADE PARA DTO
    private EstoqueResponseDTO converterParaDTO(
            EstoqueUnidade estoque) {

        int quantidadeLivre = estoque.getQuantidadeDisponivel()
                - estoque.getQuantidadeReservada();

        return new EstoqueResponseDTO(
                estoque.getId(),
                estoque.getUnidade().getId(),
                estoque.getUnidade().getNome(),
                estoque.getProduto().getId(),
                estoque.getProduto().getNome(),
                estoque.getQuantidadeDisponivel(),
                estoque.getQuantidadeReservada(),
                quantidadeLivre,
                estoque.getEstoqueMinimo(),
                estoque.getDataAtualizacao()
        );
    }
}
