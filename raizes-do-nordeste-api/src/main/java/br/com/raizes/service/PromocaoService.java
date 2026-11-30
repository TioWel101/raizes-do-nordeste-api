package br.com.raizes.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.raizes.dto.PromocaoRequestDTO;
import br.com.raizes.dto.PromocaoResponseDTO;
import br.com.raizes.entity.Produto;
import br.com.raizes.entity.Promocao;
import br.com.raizes.entity.Promocao.TipoDesconto;
import br.com.raizes.entity.PromocaoProduto;
import br.com.raizes.entity.LogAuditoria.Acao;
import br.com.raizes.exception.BusinessRuleException;
import br.com.raizes.exception.ConflictException;
import br.com.raizes.exception.ResourceNotFoundException;
import br.com.raizes.repository.ProdutoRepository;
import br.com.raizes.repository.PromocaoProdutoRepository;
import br.com.raizes.repository.PromocaoRepository;
import br.com.raizes.security.SecurityPrincipal;

@Service
public class PromocaoService {

    private static final BigDecimal CEM = new BigDecimal("100");

    private final PromocaoRepository promocaoRepository;
    private final PromocaoProdutoRepository promocaoProdutoRepository;
    private final ProdutoRepository produtoRepository;
    private final AuditoriaService auditoriaService;

    public PromocaoService(
            PromocaoRepository promocaoRepository,
            PromocaoProdutoRepository promocaoProdutoRepository,
            ProdutoRepository produtoRepository,
            AuditoriaService auditoriaService) {
        this.promocaoRepository = promocaoRepository;
        this.promocaoProdutoRepository = promocaoProdutoRepository;
        this.produtoRepository = produtoRepository;
        this.auditoriaService = auditoriaService;
    }

    @Transactional(readOnly = true)
    public List<PromocaoResponseDTO> listar() {
        exigirAdministrador();
        return promocaoRepository.findAll().stream()
                .map(this::paraResposta)
                .toList();
    }

    @Transactional(readOnly = true)
    public PromocaoResponseDTO buscarPorId(Long id) {
        exigirAdministrador();
        return paraResposta(buscarPromocao(id));
    }

    @Transactional
    public PromocaoResponseDTO cadastrar(PromocaoRequestDTO dados) {
        exigirAdministrador();
        validarDados(dados);

        Promocao promocao = new Promocao();
        aplicarDados(promocao, dados);
        promocao.setAtiva(true);
        Promocao salva = promocaoRepository.save(promocao);
        auditoriaService.registrar(
                Acao.INSERT,
                "Promocao",
                salva.getId(),
                null,
                null,
                resumo(salva));
        return paraResposta(salva);
    }

    @Transactional
    public PromocaoResponseDTO atualizar(Long id, PromocaoRequestDTO dados) {
        exigirAdministrador();
        validarDados(dados);
        Promocao promocao = buscarPromocao(id);
        Map<String, ?> anterior = resumo(promocao);
        aplicarDados(promocao, dados);
        Promocao salva = promocaoRepository.save(promocao);
        auditoriaService.registrar(
                Acao.UPDATE,
                "Promocao",
                salva.getId(),
                null,
                anterior,
                resumo(salva));
        return paraResposta(salva);
    }

    @Transactional
    public PromocaoResponseDTO atualizarAtivacao(Long id, boolean ativa) {
        exigirAdministrador();
        Promocao promocao = buscarPromocao(id);
        boolean ativaAnterior = promocao.getAtiva();
        promocao.setAtiva(ativa);
        Promocao salva = promocaoRepository.save(promocao);
        auditoriaService.registrar(
                Acao.UPDATE,
                "Promocao",
                salva.getId(),
                null,
                Map.of("ativa", ativaAnterior),
                Map.of("ativa", salva.getAtiva()));
        return paraResposta(salva);
    }

    @Transactional
    public PromocaoResponseDTO associarProduto(Long promocaoId, Long produtoId) {
        exigirAdministrador();
        Promocao promocao = buscarPromocao(promocaoId);
        Produto produto = produtoRepository.findById(produtoId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Produto não encontrado."));
        if (promocaoProdutoRepository
                .existsByPromocaoIdAndProdutoId(promocaoId, produtoId)) {
            throw new ConflictException(
                    "O produto já está associado a essa promoção.");
        }

        List<Long> produtosAnteriores = listarProdutosIds(promocaoId);
        PromocaoProduto associacao = new PromocaoProduto();
        associacao.setPromocao(promocao);
        associacao.setProduto(produto);
        promocaoProdutoRepository.save(associacao);
        List<Long> produtosNovos = new java.util.ArrayList<>(produtosAnteriores);
        produtosNovos.add(produtoId);
        produtosNovos.sort(Long::compareTo);
        auditoriaService.registrar(
                Acao.UPDATE,
                "Promocao",
                promocao.getId(),
                null,
                Map.of("produtosIds", produtosAnteriores),
                Map.of("produtosIds", produtosNovos));
        return paraResposta(promocao);
    }

    @Transactional
    public PromocaoResponseDTO removerProduto(Long promocaoId, Long produtoId) {
        exigirAdministrador();
        Promocao promocao = buscarPromocao(promocaoId);
        PromocaoProduto associacao = promocaoProdutoRepository
                .findByPromocaoIdAndProdutoId(promocaoId, produtoId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Associação entre promoção e produto não encontrada."));
        List<Long> produtosAnteriores = listarProdutosIds(promocaoId);
        promocaoProdutoRepository.delete(associacao);
        List<Long> produtosNovos = new java.util.ArrayList<>(produtosAnteriores);
        produtosNovos.remove(produtoId);
        auditoriaService.registrar(
                Acao.UPDATE,
                "Promocao",
                promocao.getId(),
                null,
                Map.of("produtosIds", produtosAnteriores),
                Map.of("produtosIds", produtosNovos));
        return paraResposta(promocao);
    }

    @Transactional(readOnly = true)
    public BigDecimal calcularDesconto(
            Long promocaoId,
            Map<Long, BigDecimal> subtotalPorProduto) {
        Promocao promocao = promocaoRepository
                .buscarVigente(promocaoId, LocalDateTime.now())
                .orElseThrow(() -> erroPromocaoIndisponivel(promocaoId));

        Set<Long> produtosParticipantes = promocaoProdutoRepository
                .findByPromocaoId(promocaoId)
                .stream()
                .map(associacao -> associacao.getProduto().getId())
                .collect(Collectors.toSet());

        BigDecimal subtotalElegivel = subtotalPorProduto.entrySet().stream()
                .filter(item -> produtosParticipantes.contains(item.getKey()))
                .map(Map.Entry::getValue)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        if (subtotalElegivel.signum() <= 0) {
            throw new BusinessRuleException(
                    "A promoção não se aplica aos produtos do pedido.");
        }

        BigDecimal desconto = promocao.getTipoDesconto() == TipoDesconto.PERCENTUAL
                ? subtotalElegivel
                        .multiply(promocao.getValorDesconto())
                        .divide(CEM, 2, RoundingMode.HALF_UP)
                : promocao.getValorDesconto().min(subtotalElegivel)
                        .setScale(2, RoundingMode.HALF_UP);

        return desconto.min(subtotalElegivel).setScale(2, RoundingMode.HALF_UP);
    }

    private RuntimeException erroPromocaoIndisponivel(Long promocaoId) {
        if (!promocaoRepository.existsById(promocaoId)) {
            return new ResourceNotFoundException("Promoção não encontrada.");
        }
        return new BusinessRuleException(
                "A promoção está inativa ou fora do período de vigência.");
    }

    private Promocao buscarPromocao(Long id) {
        return promocaoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Promoção não encontrada."));
    }

    private void validarDados(PromocaoRequestDTO dados) {
        if (dados.dataFim() == null
                || dados.dataInicio() == null
                || !dados.dataFim().isAfter(dados.dataInicio())) {
            throw new BusinessRuleException(
                    "A data final deve ser posterior à data inicial.");
        }
        if (dados.valorDesconto() == null || dados.valorDesconto().signum() <= 0) {
            throw new BusinessRuleException(
                    "O valor do desconto deve ser maior que zero.");
        }
        if (dados.tipoDesconto() == TipoDesconto.PERCENTUAL
                && dados.valorDesconto().compareTo(CEM) > 0) {
            throw new BusinessRuleException(
                    "O desconto percentual não pode ultrapassar 100%.");
        }
    }

    private void aplicarDados(Promocao promocao, PromocaoRequestDTO dados) {
        promocao.setNome(dados.nome().trim());
        promocao.setDescricao(
                dados.descricao() == null || dados.descricao().isBlank()
                        ? null
                        : dados.descricao().trim());
        promocao.setTipoDesconto(dados.tipoDesconto());
        promocao.setValorDesconto(dados.valorDesconto().setScale(2));
        promocao.setDataInicio(dados.dataInicio());
        promocao.setDataFim(dados.dataFim());
    }

    private PromocaoResponseDTO paraResposta(Promocao promocao) {
        List<Long> produtosIds = promocaoProdutoRepository
                .findByPromocaoId(promocao.getId())
                .stream()
                .map(associacao -> associacao.getProduto().getId())
                .sorted()
                .toList();
        return new PromocaoResponseDTO(
                promocao.getId(),
                promocao.getNome(),
                promocao.getDescricao(),
                promocao.getTipoDesconto(),
                promocao.getValorDesconto(),
                promocao.getDataInicio(),
                promocao.getDataFim(),
                promocao.getAtiva(),
                promocao.getDataCriacao(),
                promocao.getDataAtualizacao(),
                produtosIds);
    }

    private List<Long> listarProdutosIds(Long promocaoId) {
        return promocaoProdutoRepository.findByPromocaoId(promocaoId).stream()
                .map(associacao -> associacao.getProduto().getId())
                .sorted()
                .toList();
    }

    private Map<String, ?> resumo(Promocao promocao) {
        return Map.of(
                "nome", promocao.getNome(),
                "tipoDesconto", promocao.getTipoDesconto().name(),
                "valorDesconto", promocao.getValorDesconto(),
                "dataInicio", promocao.getDataInicio().toString(),
                "dataFim", promocao.getDataFim().toString(),
                "ativa", promocao.getAtiva());
    }

    private void exigirAdministrador() {
        if (!SecurityPrincipal.temPerfil("ADMINISTRADOR")) {
            throw new AccessDeniedException(
                    "A operação exige o perfil ADMINISTRADOR.");
        }
    }
}
