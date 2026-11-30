package br.com.raizes.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.com.raizes.dto.ConsentimentoRequestDTO;
import br.com.raizes.dto.ConsentimentoResponseDTO;
import br.com.raizes.service.ConsentimentoService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/consentimentos")
@SecurityRequirement(name = "bearerAuth")
public class ConsentimentoController {

    private final ConsentimentoService consentimentoService;

    public ConsentimentoController(ConsentimentoService consentimentoService) {
        this.consentimentoService = consentimentoService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ConsentimentoResponseDTO registrar(
            @Valid @RequestBody ConsentimentoRequestDTO dados) {
        return consentimentoService.registrarMeuConsentimento(dados);
    }

    @GetMapping("/meus")
    public List<ConsentimentoResponseDTO> listarMeus() {
        return consentimentoService.listarMeusConsentimentos();
    }

    @PatchMapping("/{consentimentoId}/revogar")
    public ConsentimentoResponseDTO revogar(
            @PathVariable Long consentimentoId) {
        return consentimentoService.revogarMeuConsentimento(consentimentoId);
    }
}
