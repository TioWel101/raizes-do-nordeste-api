package br.com.raizes.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.raizes.dto.EnderecoRequestDTO;
import br.com.raizes.dto.EnderecoResponseDTO;
import br.com.raizes.service.EnderecoService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/enderecos")
@SecurityRequirement(name = "bearerAuth")
public class EnderecoController {

    private final EnderecoService enderecoService;

    public EnderecoController(EnderecoService enderecoService) {
        this.enderecoService = enderecoService;
    }

    @PostMapping
    public ResponseEntity<EnderecoResponseDTO> cadastrar(
            @Valid @RequestBody EnderecoRequestDTO dados) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(enderecoService.cadastrarMeuEndereco(dados));
    }

    @GetMapping("/meus")
    public ResponseEntity<List<EnderecoResponseDTO>> listarMeusEnderecos() {
        return ResponseEntity.ok(enderecoService.listarMeusEnderecos());
    }
}
