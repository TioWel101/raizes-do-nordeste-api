package br.com.raizes.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.raizes.dto.AtualizarStatusPedidoRequestDTO;
import br.com.raizes.dto.CriarPedidoRequestDTO;
import br.com.raizes.dto.PagamentoRequestDTO;
import br.com.raizes.dto.PagamentoResponseDTO;
import br.com.raizes.dto.PedidoResponseDTO;
import br.com.raizes.service.PagamentoService;
import br.com.raizes.service.PedidoService;
import br.com.raizes.service.PedidoStatusService;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

@RestController
@RequestMapping("/api/v1/pedidos")
@SecurityRequirement(name = "bearerAuth")
public class PedidoController {

    private final PedidoService pedidoService;
    private final PagamentoService pagamentoService;
    private final PedidoStatusService pedidoStatusService;

    public PedidoController(
            PedidoService pedidoService,
            PagamentoService pagamentoService,
            PedidoStatusService pedidoStatusService) {
        this.pedidoService = pedidoService;
        this.pagamentoService = pagamentoService;
        this.pedidoStatusService = pedidoStatusService;
    }

    @PostMapping
    public ResponseEntity<PedidoResponseDTO> criar(
            @Valid @RequestBody CriarPedidoRequestDTO dados) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(pedidoService.criar(dados));
    }

    @GetMapping("/{id}")
    public ResponseEntity<PedidoResponseDTO> buscarPorId(
            @PathVariable Long id) {
        return ResponseEntity.ok(pedidoService.buscarPorId(id));
    }

    @GetMapping("/meus")
    public ResponseEntity<List<PedidoResponseDTO>> listarMeusPedidos() {
        return ResponseEntity.ok(pedidoService.listarMeusPedidos());
    }

    @GetMapping("/unidades/{unidadeId}")
    public ResponseEntity<List<PedidoResponseDTO>> listarPorUnidade(
            @PathVariable Long unidadeId) {
        return ResponseEntity.ok(pedidoService.listarPorUnidade(unidadeId));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<PedidoResponseDTO> atualizarStatus(
            @PathVariable Long id,
            @Valid @RequestBody AtualizarStatusPedidoRequestDTO dados) {
        return ResponseEntity.ok(
                pedidoStatusService.atualizarStatus(id, dados));
    }

    @PostMapping("/{id}/pagamentos")
    public ResponseEntity<PagamentoResponseDTO> processarPagamento(
            @PathVariable Long id,
            @Valid @RequestBody PagamentoRequestDTO dados) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(pagamentoService.processar(id, dados));
    }

    @GetMapping("/{id}/pagamentos")
    public ResponseEntity<List<PagamentoResponseDTO>> listarPagamentos(
            @PathVariable Long id) {
        return ResponseEntity.ok(pagamentoService.listarPorPedido(id));
    }
}
