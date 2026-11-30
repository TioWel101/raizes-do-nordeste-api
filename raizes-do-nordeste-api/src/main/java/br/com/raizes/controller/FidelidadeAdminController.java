package br.com.raizes.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.raizes.dto.SaldoFidelidadeResponseDTO;
import br.com.raizes.dto.TransacaoFidelidadeResponseDTO;
import br.com.raizes.service.FidelidadeService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

@RestController
@RequestMapping("/api/v1/admin/fidelidade/clientes")
@SecurityRequirement(name = "bearerAuth")
public class FidelidadeAdminController {

    private final FidelidadeService fidelidadeService;

    public FidelidadeAdminController(FidelidadeService fidelidadeService) {
        this.fidelidadeService = fidelidadeService;
    }

    @GetMapping("/{usuarioId}")
    public SaldoFidelidadeResponseDTO consultarSaldo(
            @PathVariable Long usuarioId) {
        return fidelidadeService.consultarSaldoDoCliente(usuarioId);
    }

    @GetMapping("/{usuarioId}/historico")
    public List<TransacaoFidelidadeResponseDTO> listarHistorico(
            @PathVariable Long usuarioId) {
        return fidelidadeService.listarHistoricoDoCliente(usuarioId);
    }
}
