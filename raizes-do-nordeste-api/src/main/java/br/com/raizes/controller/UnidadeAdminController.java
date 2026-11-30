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
import br.com.raizes.dto.UnidadeRequestDTO;
import br.com.raizes.dto.UnidadeResponseDTO;
import br.com.raizes.service.UnidadeAdminService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/admin/unidades")
@SecurityRequirement(name = "bearerAuth")
public class UnidadeAdminController {

    private final UnidadeAdminService unidadeAdminService;

    public UnidadeAdminController(UnidadeAdminService unidadeAdminService) {
        this.unidadeAdminService = unidadeAdminService;
    }

    @PostMapping
    public ResponseEntity<UnidadeResponseDTO> cadastrar(
            @Valid @RequestBody UnidadeRequestDTO dados) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(unidadeAdminService.cadastrar(dados));
    }

    @GetMapping
    public List<UnidadeResponseDTO> listar() {
        return unidadeAdminService.listar();
    }

    @GetMapping("/{id}")
    public UnidadeResponseDTO buscarPorId(@PathVariable Long id) {
        return unidadeAdminService.buscarPorId(id);
    }

    @PutMapping("/{id}")
    public UnidadeResponseDTO atualizar(
            @PathVariable Long id,
            @Valid @RequestBody UnidadeRequestDTO dados) {
        return unidadeAdminService.atualizar(id, dados);
    }

    @PatchMapping("/{id}/ativacao")
    public UnidadeResponseDTO atualizarAtivacao(
            @PathVariable Long id,
            @Valid @RequestBody AtivacaoRequestDTO dados) {
        return unidadeAdminService.atualizarAtivacao(id, dados.ativo());
    }
}
