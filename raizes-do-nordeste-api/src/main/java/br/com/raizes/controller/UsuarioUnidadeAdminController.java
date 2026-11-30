package br.com.raizes.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.com.raizes.dto.UsuarioUnidadeResponseDTO;
import br.com.raizes.service.UsuarioUnidadeAdminService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

@RestController
@RequestMapping("/api/v1/admin")
@SecurityRequirement(name = "bearerAuth")
public class UsuarioUnidadeAdminController {

    private final UsuarioUnidadeAdminService usuarioUnidadeAdminService;

    public UsuarioUnidadeAdminController(
            UsuarioUnidadeAdminService usuarioUnidadeAdminService) {
        this.usuarioUnidadeAdminService = usuarioUnidadeAdminService;
    }

    @GetMapping("/usuarios/{usuarioId}/unidades")
    public List<UsuarioUnidadeResponseDTO> listarUnidadesDoUsuario(
            @PathVariable Long usuarioId) {
        return usuarioUnidadeAdminService.listarUnidadesDoUsuario(usuarioId);
    }

    @GetMapping("/unidades/{unidadeId}/usuarios")
    public List<UsuarioUnidadeResponseDTO> listarUsuariosDaUnidade(
            @PathVariable Long unidadeId) {
        return usuarioUnidadeAdminService.listarUsuariosDaUnidade(unidadeId);
    }

    @PutMapping("/usuarios/{usuarioId}/unidades/{unidadeId}")
    public UsuarioUnidadeResponseDTO vincular(
            @PathVariable Long usuarioId,
            @PathVariable Long unidadeId) {
        return usuarioUnidadeAdminService.vincular(usuarioId, unidadeId);
    }

    @DeleteMapping("/usuarios/{usuarioId}/unidades/{unidadeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desativar(
            @PathVariable Long usuarioId,
            @PathVariable Long unidadeId) {
        usuarioUnidadeAdminService.desativar(usuarioId, unidadeId);
    }
}
