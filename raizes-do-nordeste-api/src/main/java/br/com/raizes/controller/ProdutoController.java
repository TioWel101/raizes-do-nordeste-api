package br.com.raizes.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.raizes.dto.ProdutoRequestDTO;
import br.com.raizes.dto.ProdutoResponseDTO;
import br.com.raizes.entity.Categoria;
import br.com.raizes.entity.Produto;
import br.com.raizes.repository.CategoriaRepository;
import br.com.raizes.service.ProdutoService;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

@RestController
@RequestMapping("/api/v1/produtos")
public class ProdutoController {

    private final ProdutoService produtoService;
    private final CategoriaRepository categoriaRepository;

    public ProdutoController(
            ProdutoService produtoService,
            CategoriaRepository categoriaRepository) {

        this.produtoService = produtoService;
        this.categoriaRepository = categoriaRepository;
    }

    @GetMapping
    public ResponseEntity<List<ProdutoResponseDTO>> listarTodos() {

        List<ProdutoResponseDTO> produtos =
                produtoService.listarTodos()
                        .stream()
                        .map(this::converterParaDTO)
                        .toList();

        return ResponseEntity.ok(produtos);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProdutoResponseDTO> buscarPorId(
            @PathVariable Long id) {

        Produto produto = produtoService.buscarPorId(id);

        return ResponseEntity.ok(converterParaDTO(produto));
    }

    @PostMapping
    @SecurityRequirement(name = "bearerAuth")
    public ResponseEntity<ProdutoResponseDTO> cadastrar(
            @Valid @RequestBody ProdutoRequestDTO dados) {

        Produto produto = new Produto();

        Categoria categoria = categoriaRepository
                .findById(dados.categoriaId())
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Categoria não encontrada."
                ));

        produto.setCategoria(categoria);
        produto.setNome(dados.nome());
        produto.setDescricao(dados.descricao());
        produto.setCodigo(dados.codigo());
        produto.setImagemUrl(dados.imagemUrl());

        Produto salvo = produtoService.cadastrar(produto);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(converterParaDTO(salvo));
    }

    @PutMapping("/{id}")
    @SecurityRequirement(name = "bearerAuth")
    public ResponseEntity<ProdutoResponseDTO> atualizar(
            @PathVariable Long id,
            @Valid @RequestBody ProdutoRequestDTO dados) {

        Produto produto = new Produto();

        Categoria categoria = categoriaRepository
                .findById(dados.categoriaId())
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Categoria não encontrada."
                ));

        produto.setCategoria(categoria);
        produto.setNome(dados.nome());
        produto.setDescricao(dados.descricao());
        produto.setCodigo(dados.codigo());
        produto.setImagemUrl(dados.imagemUrl());

        Produto atualizado = produtoService.atualizar(id, produto);

        return ResponseEntity.ok(converterParaDTO(atualizado));
    }

    @DeleteMapping("/{id}")
    @SecurityRequirement(name = "bearerAuth")
    public ResponseEntity<Void> desativar(@PathVariable Long id) {

        produtoService.desativar(id);

        return ResponseEntity.noContent().build();
    }

    private ProdutoResponseDTO converterParaDTO(Produto produto) {

        return new ProdutoResponseDTO(
                produto.getId(),
                produto.getCategoria().getId(),
                produto.getCategoria().getNome(),
                produto.getNome(),
                produto.getDescricao(),
                produto.getCodigo(),
                produto.getImagemUrl(),
                produto.getAtivo()
        );
    }
}
