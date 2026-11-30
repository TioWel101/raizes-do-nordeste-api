package br.com.raizes.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.raizes.dto.AtivacaoRequestDTO;
import br.com.raizes.dto.PromocaoProdutoRequestDTO;
import br.com.raizes.dto.PromocaoRequestDTO;
import br.com.raizes.dto.PromocaoResponseDTO;
import br.com.raizes.service.PromocaoService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/admin/promocoes")
@SecurityRequirement(name = "bearerAuth")
public class PromocaoAdminController {

    private final PromocaoService promocaoService;

    public PromocaoAdminController(PromocaoService promocaoService) {
        this.promocaoService = promocaoService;
    }

    @PostMapping
    public ResponseEntity<PromocaoResponseDTO> cadastrar(
            @Valid @RequestBody PromocaoRequestDTO dados) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(promocaoService.cadastrar(dados));
    }

    @GetMapping
    public List<PromocaoResponseDTO> listar() {
        return promocaoService.listar();
    }

    @GetMapping("/{id}")
    public PromocaoResponseDTO buscarPorId(@PathVariable Long id) {
        return promocaoService.buscarPorId(id);
    }

    @PutMapping("/{id}")
    public PromocaoResponseDTO atualizar(
            @PathVariable Long id,
            @Valid @RequestBody PromocaoRequestDTO dados) {
        return promocaoService.atualizar(id, dados);
    }

    @PatchMapping("/{id}/ativacao")
    public PromocaoResponseDTO atualizarAtivacao(
            @PathVariable Long id,
            @Valid @RequestBody AtivacaoRequestDTO dados) {
        return promocaoService.atualizarAtivacao(id, dados.ativo());
    }

    @PostMapping("/{id}/produtos")
    public PromocaoResponseDTO associarProduto(
            @PathVariable Long id,
            @Valid @RequestBody PromocaoProdutoRequestDTO dados) {
        return promocaoService.associarProduto(id, dados.produtoId());
    }

    @DeleteMapping("/{id}/produtos/{produtoId}")
    public PromocaoResponseDTO removerProduto(
            @PathVariable Long id,
            @PathVariable Long produtoId) {
        return promocaoService.removerProduto(id, produtoId);
    }
}
