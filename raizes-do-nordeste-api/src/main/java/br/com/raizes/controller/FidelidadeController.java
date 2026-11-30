package br.com.raizes.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.raizes.dto.SaldoFidelidadeResponseDTO;
import br.com.raizes.dto.TransacaoFidelidadeResponseDTO;
import br.com.raizes.service.FidelidadeService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

@RestController
@RequestMapping("/api/v1/fidelidade")
@SecurityRequirement(name = "bearerAuth")
public class FidelidadeController {

    private final FidelidadeService fidelidadeService;

    public FidelidadeController(FidelidadeService fidelidadeService) {
        this.fidelidadeService = fidelidadeService;
    }

    @GetMapping("/meu-saldo")
    public SaldoFidelidadeResponseDTO consultarMeuSaldo() {
        return fidelidadeService.consultarMeuSaldo();
    }

    @GetMapping("/meu-historico")
    public List<TransacaoFidelidadeResponseDTO> listarMeuHistorico() {
        return fidelidadeService.listarMeuHistorico();
    }
}
