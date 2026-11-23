package br.com.raizes.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.raizes.dto.PrecoProdutoRequestDTO;
import br.com.raizes.dto.PrecoProdutoResponseDTO;
import br.com.raizes.entity.PrecoProduto;
import br.com.raizes.entity.Produto;
import br.com.raizes.exception.BusinessRuleException;
import br.com.raizes.exception.ResourceNotFoundException;
import br.com.raizes.repository.PrecoProdutoRepository;
import br.com.raizes.repository.ProdutoRepository;
import br.com.raizes.security.SecurityPrincipal;

@Service
public class PrecoProdutoService {

    private final PrecoProdutoRepository precoProdutoRepository;
    private final ProdutoRepository produtoRepository;

    public PrecoProdutoService(
            PrecoProdutoRepository precoProdutoRepository,
            ProdutoRepository produtoRepository) {
        this.precoProdutoRepository = precoProdutoRepository;
        this.produtoRepository = produtoRepository;
    }

    @Transactional(readOnly = true)
    public List<PrecoProdutoResponseDTO> listar(Long produtoId) {
        if (!produtoRepository.existsById(produtoId)) {
            throw new ResourceNotFoundException("Produto não encontrado.");
        }
        return precoProdutoRepository
                .findByProdutoIdOrderByInicioVigenciaDesc(produtoId)
                .stream()
                .map(this::paraResponse)
                .toList();
    }

    @Transactional
    public PrecoProdutoResponseDTO cadastrar(
            Long produtoId,
            PrecoProdutoRequestDTO dados) {
        if (!SecurityPrincipal.temPerfil("ADMINISTRADOR")) {
            throw new AccessDeniedException(
                    "Somente administrador pode alterar preços.");
        }

        Produto produto = produtoRepository.findById(produtoId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Produto não encontrado."));

        if (!produto.getAtivo()) {
            throw new BusinessRuleException("Não é possível alterar preço de produto inativo.");
        }
        if (dados.fimVigencia() != null
                && !dados.fimVigencia().isAfter(dados.inicioVigencia())) {
            throw new BusinessRuleException(
                    "A vigência final deve ser posterior à vigência inicial.");
        }

        validarSobreposicao(produtoId, dados.inicioVigencia(), dados.fimVigencia());

        PrecoProduto preco = new PrecoProduto();
        preco.setProduto(produto);
        preco.setValor(dados.valor().setScale(2));
        preco.setInicioVigencia(dados.inicioVigencia());
        preco.setFimVigencia(dados.fimVigencia());

        return paraResponse(precoProdutoRepository.save(preco));
    }

    private void validarSobreposicao(
            Long produtoId,
            LocalDateTime inicio,
            LocalDateTime fim) {
        for (PrecoProduto existente : precoProdutoRepository
                .findByProdutoIdOrderByInicioVigenciaDesc(produtoId)) {
            LocalDateTime existenteInicio = existente.getInicioVigencia();
            LocalDateTime existenteFim = existente.getFimVigencia();

            boolean novoTerminaAntes = fim != null
                    && !fim.isAfter(existenteInicio);
            boolean novoComecaDepois = existenteFim != null
                    && !inicio.isBefore(existenteFim);
            boolean existeFimAposInicio =
                    !novoTerminaAntes && !novoComecaDepois;

            if (existeFimAposInicio) {
                throw new BusinessRuleException(
                        "Existe conflito com uma vigência de preço já cadastrada.");
            }
        }
    }

    private PrecoProdutoResponseDTO paraResponse(PrecoProduto preco) {
        return new PrecoProdutoResponseDTO(
                preco.getId(),
                preco.getProduto().getId(),
                preco.getValor(),
                preco.getInicioVigencia(),
                preco.getFimVigencia(),
                preco.getDataCriacao());
    }
}
