package br.com.raizes.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.raizes.dto.PrecoProdutoRequestDTO;
import br.com.raizes.dto.PrecoProdutoResponseDTO;
import br.com.raizes.service.PrecoProdutoService;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

@RestController
@RequestMapping("/api/v1/produtos/{produtoId}/precos")
@SecurityRequirement(name = "bearerAuth")
public class PrecoProdutoController {

    private final PrecoProdutoService precoProdutoService;

    public PrecoProdutoController(PrecoProdutoService precoProdutoService) {
        this.precoProdutoService = precoProdutoService;
    }

    @GetMapping
    public ResponseEntity<List<PrecoProdutoResponseDTO>> listar(
            @PathVariable Long produtoId) {
        return ResponseEntity.ok(precoProdutoService.listar(produtoId));
    }

    @PostMapping
    public ResponseEntity<PrecoProdutoResponseDTO> cadastrar(
            @PathVariable Long produtoId,
            @Valid @RequestBody PrecoProdutoRequestDTO dados) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(precoProdutoService.cadastrar(produtoId, dados));
    }
}
