package br.com.raizes.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.raizes.dto.ConsentimentoResponseDTO;
import br.com.raizes.service.ConsentimentoService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

@RestController
@RequestMapping("/api/v1/admin/consentimentos/usuarios")
@SecurityRequirement(name = "bearerAuth")
public class ConsentimentoAdminController {

    private final ConsentimentoService consentimentoService;

    public ConsentimentoAdminController(ConsentimentoService consentimentoService) {
        this.consentimentoService = consentimentoService;
    }

    @GetMapping("/{usuarioId}")
    public List<ConsentimentoResponseDTO> listarDoUsuario(
            @PathVariable Long usuarioId) {
        return consentimentoService.listarConsentimentosDoUsuario(usuarioId);
    }
}
