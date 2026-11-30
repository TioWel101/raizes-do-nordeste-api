package br.com.raizes.controller;

import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.raizes.dto.AuditoriaFiltroDTO;
import br.com.raizes.dto.AuditoriaPaginaResponseDTO;
import br.com.raizes.dto.AuditoriaResponseDTO;
import br.com.raizes.service.AuditoriaService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/admin/auditoria")
@SecurityRequirement(name = "bearerAuth")
public class AuditoriaAdminController {

    private final AuditoriaService auditoriaService;

    public AuditoriaAdminController(AuditoriaService auditoriaService) {
        this.auditoriaService = auditoriaService;
    }

    @GetMapping
    public AuditoriaPaginaResponseDTO consultar(
            @Valid @ModelAttribute AuditoriaFiltroDTO filtro,
            @PageableDefault(size = 50) Pageable pageable) {
        var resultado = auditoriaService.consultar(filtro, pageable);
        return new AuditoriaPaginaResponseDTO(
                resultado.getContent(),
                resultado.getNumber(),
                resultado.getSize(),
                resultado.getTotalElements(),
                resultado.getTotalPages());
    }
}
