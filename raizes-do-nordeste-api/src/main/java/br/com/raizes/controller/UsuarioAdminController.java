package br.com.raizes.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.raizes.dto.AtivacaoRequestDTO;
import br.com.raizes.dto.AtualizarPerfisUsuarioRequestDTO;
import br.com.raizes.dto.AtualizarUsuarioRequestDTO;
import br.com.raizes.dto.PerfilResponseDTO;
import br.com.raizes.dto.UsuarioCadastroRequestDTO;
import br.com.raizes.dto.UsuarioResponseDTO;
import br.com.raizes.service.UsuarioAdminService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/admin")
@SecurityRequirement(name = "bearerAuth")
public class UsuarioAdminController {

    private final UsuarioAdminService usuarioAdminService;

    public UsuarioAdminController(UsuarioAdminService usuarioAdminService) {
        this.usuarioAdminService = usuarioAdminService;
    }

    @PostMapping("/usuarios")
    public ResponseEntity<UsuarioResponseDTO> cadastrar(
            @Valid @RequestBody UsuarioCadastroRequestDTO dados) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(usuarioAdminService.cadastrar(dados));
    }

    @GetMapping("/usuarios")
    public List<UsuarioResponseDTO> listar() {
        return usuarioAdminService.listar();
    }

    @GetMapping("/usuarios/{id}")
    public UsuarioResponseDTO buscarPorId(@PathVariable Long id) {
        return usuarioAdminService.buscarPorId(id);
    }

    @PutMapping("/usuarios/{id}")
    public UsuarioResponseDTO atualizar(
            @PathVariable Long id,
            @Valid @RequestBody AtualizarUsuarioRequestDTO dados) {
        return usuarioAdminService.atualizar(id, dados);
    }

    @PatchMapping("/usuarios/{id}/ativacao")
    public UsuarioResponseDTO atualizarAtivacao(
            @PathVariable Long id,
            @Valid @RequestBody AtivacaoRequestDTO dados) {
        return usuarioAdminService.atualizarAtivacao(id, dados.ativo());
    }

    @GetMapping("/perfis")
    public List<PerfilResponseDTO> listarPerfis() {
        return usuarioAdminService.listarPerfis();
    }

    @GetMapping("/usuarios/{id}/perfis")
    public List<PerfilResponseDTO> listarPerfisDoUsuario(@PathVariable Long id) {
        return usuarioAdminService.listarPerfisDoUsuario(id);
    }

    @PutMapping("/usuarios/{id}/perfis")
    public UsuarioResponseDTO atualizarPerfis(
            @PathVariable Long id,
            @Valid @RequestBody AtualizarPerfisUsuarioRequestDTO dados) {
        return usuarioAdminService.atualizarPerfis(id, dados);
    }
}
