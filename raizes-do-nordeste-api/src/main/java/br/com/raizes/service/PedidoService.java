package br.com.raizes.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.raizes.dto.CriarPedidoRequestDTO;
import br.com.raizes.dto.EnderecoPedidoResponseDTO;
import br.com.raizes.dto.ItemPedidoRequestDTO;
import br.com.raizes.dto.ItemPedidoResponseDTO;
import br.com.raizes.dto.PedidoResponseDTO;
import br.com.raizes.entity.ItemPedido;
import br.com.raizes.entity.EnderecoPedido;
import br.com.raizes.entity.EnderecoUsuario;
import br.com.raizes.entity.LogAuditoria.Acao;
import br.com.raizes.entity.Pedido;
import br.com.raizes.entity.PrecoProduto;
import br.com.raizes.entity.Produto;
import br.com.raizes.entity.Unidade;
import br.com.raizes.entity.Usuario;
import br.com.raizes.exception.BusinessRuleException;
import br.com.raizes.exception.ResourceNotFoundException;
import br.com.raizes.repository.PedidoRepository;
import br.com.raizes.repository.PrecoProdutoRepository;
import br.com.raizes.repository.ProdutoRepository;
import br.com.raizes.repository.UnidadeRepository;
import br.com.raizes.repository.UsuarioRepository;
import br.com.raizes.repository.UsuarioUnidadeRepository;
import br.com.raizes.security.SecurityPrincipal;

@Service
public class PedidoService {

    private final PedidoRepository pedidoRepository;
    private final ProdutoRepository produtoRepository;
    private final PrecoProdutoRepository precoProdutoRepository;
    private final UnidadeRepository unidadeRepository;
    private final UsuarioRepository usuarioRepository;
    private final UsuarioUnidadeRepository usuarioUnidadeRepository;
    private final EstoqueService estoqueService;
    private final EnderecoService enderecoService;
    private final PromocaoService promocaoService;
    private final AuditoriaService auditoriaService;

    public PedidoService(
            PedidoRepository pedidoRepository,
            ProdutoRepository produtoRepository,
            PrecoProdutoRepository precoProdutoRepository,
            UnidadeRepository unidadeRepository,
            UsuarioRepository usuarioRepository,
            UsuarioUnidadeRepository usuarioUnidadeRepository,
            EstoqueService estoqueService,
            EnderecoService enderecoService,
            PromocaoService promocaoService,
            AuditoriaService auditoriaService) {
        this.pedidoRepository = pedidoRepository;
        this.produtoRepository = produtoRepository;
        this.precoProdutoRepository = precoProdutoRepository;
        this.unidadeRepository = unidadeRepository;
        this.usuarioRepository = usuarioRepository;
        this.usuarioUnidadeRepository = usuarioUnidadeRepository;
        this.estoqueService = estoqueService;
        this.enderecoService = enderecoService;
        this.promocaoService = promocaoService;
        this.auditoriaService = auditoriaService;
    }

    @Transactional
    public PedidoResponseDTO criar(CriarPedidoRequestDTO dados) {
        validarDescontoManual(dados.valorDesconto());
        Usuario usuario = usuarioAutenticado();
        Unidade unidade = unidadeRepository.findById(dados.unidadeId())
                .orElseThrow(() -> new ResourceNotFoundException("Unidade não encontrada."));

        if (!unidade.getAtiva()) {
            throw new BusinessRuleException("A unidade está inativa.");
        }

        validarAcessoCriacaoPedido(usuario, unidade.getId());
        EnderecoUsuario enderecoEntrega = null;
        if (dados.modalidadeAtendimento()
                == Pedido.ModalidadeAtendimento.DELIVERY) {
            if (dados.enderecoId() == null) {
                throw new BusinessRuleException(
                        "Pedidos na modalidade DELIVERY exigem um endereço.");
            }
            enderecoEntrega = enderecoService.buscarEnderecoParaEntrega(
                    dados.enderecoId(), usuario.getId());
        }

        Map<Long, ItemPedidoRequestDTO> itensAgrupados = agruparItens(dados.itens());
        Pedido pedido = new Pedido();
        pedido.setUnidade(unidade);
        pedido.setUsuario(usuario);
        pedido.setCodigo(gerarCodigoUnico());
        pedido.setCanalPedido(dados.canalPedido());
        pedido.setModalidadeAtendimento(dados.modalidadeAtendimento());
        pedido.setObservacao(dados.observacao());
        pedido.setStatus(Pedido.StatusPedido.AGUARDANDO_PAGAMENTO);

        LocalDateTime momento = LocalDateTime.now();
        BigDecimal subtotal = BigDecimal.ZERO;
        Map<Long, BigDecimal> subtotalPorProduto = new LinkedHashMap<>();

        for (ItemPedidoRequestDTO itemDto : itensAgrupados.values()) {
            Produto produto = produtoRepository.findById(itemDto.produtoId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Produto não encontrado: " + itemDto.produtoId()));

            if (!produto.getAtivo()) {
                throw new BusinessRuleException("O produto está inativo: " + produto.getNome());
            }

            PrecoProduto preco = precoProdutoRepository
                    .findPrecoVigente(produto.getId(), momento)
                    .orElseThrow(() -> new BusinessRuleException(
                            "Não existe preço vigente para o produto: " + produto.getNome()));

            BigDecimal precoUnitario = preco.getValor().setScale(2);
            ItemPedido item = new ItemPedido();
            item.setProduto(produto);
            item.setQuantidade(itemDto.quantidade());
            item.setPrecoUnitario(precoUnitario);
            item.setObservacao(itemDto.observacao());
            pedido.adicionarItem(item);
            BigDecimal subtotalProduto = precoUnitario.multiply(
                    BigDecimal.valueOf(itemDto.quantidade()));
            subtotal = subtotal.add(subtotalProduto);
            subtotalPorProduto.merge(produto.getId(), subtotalProduto, BigDecimal::add);
        }

        BigDecimal subtotalFinal = subtotal.setScale(2);
        if (subtotalFinal.signum() <= 0) {
            throw new BusinessRuleException(
                    "O valor do pedido deve ser maior que zero.");
        }

        BigDecimal desconto = dados.promocaoId() == null
                ? BigDecimal.ZERO.setScale(2)
                : promocaoService.calcularDesconto(
                        dados.promocaoId(), subtotalPorProduto);
        if (desconto.signum() < 0 || desconto.compareTo(subtotalFinal) > 0) {
            throw new BusinessRuleException(
                    "O desconto calculado não pode ser superior ao subtotal.");
        }
        BigDecimal total = subtotalFinal.subtract(desconto).setScale(2);
        if (total.signum() <= 0) {
            throw new BusinessRuleException(
                    "O valor do pedido deve ser maior que zero.");
        }

        pedido.setValorSubtotal(subtotalFinal);
        pedido.setValorDesconto(desconto);
        pedido.setValorTotal(total);

        for (ItemPedidoRequestDTO itemDto : itensAgrupados.values()) {
            estoqueService.reservarParaPedido(
                    unidade.getId(),
                    itemDto.produtoId(),
                    itemDto.quantidade(),
                    usuario.getId(),
                    "Reserva para pedido " + pedido.getCodigo());
        }

        Pedido salvo = pedidoRepository.save(pedido);
        if (enderecoEntrega != null) {
            enderecoService.criarSnapshotDoPedido(salvo, enderecoEntrega);
        }
        Map<String, Object> dadosAuditados = new LinkedHashMap<>();
        dadosAuditados.put("status", salvo.getStatus().name());
        dadosAuditados.put("valorTotal", salvo.getValorTotal());
        if (dados.promocaoId() != null) {
            dadosAuditados.put("promocaoId", dados.promocaoId());
        }
        auditoriaService.registrar(
                Acao.INSERT,
                "Pedido",
                salvo.getId(),
                unidade.getId(),
                null,
                dadosAuditados);
        return paraResponse(salvo);
    }

    private void validarDescontoManual(BigDecimal descontoInformado) {
        if (descontoInformado != null && descontoInformado.signum() != 0) {
            throw new BusinessRuleException(
                    "O valor do desconto é calculado exclusivamente pelo servidor.");
        }
    }

    @Transactional(readOnly = true)
    public PedidoResponseDTO buscarPorId(Long id) {
        Pedido pedido = pedidoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido não encontrado."));
        validarLeituraPedido(pedido);
        return paraResponse(pedido);
    }

    @Transactional(readOnly = true)
    public List<PedidoResponseDTO> listarMeusPedidos() {
        Usuario usuario = usuarioAutenticado();
        return pedidoRepository.findByUsuarioIdOrderByDataPedidoDesc(usuario.getId())
                .stream()
                .map(this::paraResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PedidoResponseDTO> listarPorUnidade(Long unidadeId) {
        Usuario usuario = usuarioAutenticado();
        validarAcessoListagemPorUnidade(usuario, unidadeId);
        unidadeRepository.findById(unidadeId)
                .orElseThrow(() -> new ResourceNotFoundException("Unidade não encontrada."));
        return pedidoRepository.findByUnidadeIdOrderByDataPedidoDesc(unidadeId)
                .stream()
                .map(this::paraResponse)
                .toList();
    }

    private Map<Long, ItemPedidoRequestDTO> agruparItens(
            List<ItemPedidoRequestDTO> itens) {
        Map<Long, ItemPedidoRequestDTO> agrupados = new LinkedHashMap<>();
        for (ItemPedidoRequestDTO item : itens) {
            if (item.quantidade() == null || item.quantidade() <= 0) {
                throw new BusinessRuleException(
                        "A quantidade do produto deve ser maior que zero.");
            }
            agrupados.merge(
                    item.produtoId(),
                    item,
                    (existente, novo) -> new ItemPedidoRequestDTO(
                            existente.produtoId(),
                            existente.quantidade() + novo.quantidade(),
                            novo.observacao()));
        }
        return agrupados;
    }

    private Usuario usuarioAutenticado() {
        String email = SecurityPrincipal.getEmailObrigatorio();
        return usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Usuário autenticado não encontrado."));
    }

    private void validarLeituraPedido(Pedido pedido) {
        Usuario usuario = usuarioAutenticado();
        if (SecurityPrincipal.temPerfil("ADMINISTRADOR")) {
            return;
        }
        if (pedido.getUsuario().getId().equals(usuario.getId())) {
            return;
        }
        if (SecurityPrincipal.temPerfil("CLIENTE")) {
            throw new AccessDeniedException(
                    "Clientes só podem consultar os próprios pedidos.");
        }
        validarAcessoLeituraPorUnidade(usuario, pedido.getUnidade().getId());
    }

    private void validarAcessoCriacaoPedido(
            Usuario usuario,
            Long unidadeId) {
        if (SecurityPrincipal.temPerfil("ADMINISTRADOR")) {
            return;
        }

        if (SecurityPrincipal.temPerfil("GERENTE")
                || SecurityPrincipal.temPerfil("ATENDENTE")
                || SecurityPrincipal.temPerfil("COZINHA")) {
            if (!usuarioUnidadeRepository.existeVinculoAtivo(
                    usuario.getId(), unidadeId)) {
                throw new org.springframework.security.access.AccessDeniedException(
                        "Usuário não possui acesso à unidade.");
            }
            return;
        }

        if (SecurityPrincipal.temPerfil("CLIENTE")) {
            return;
        }

        throw new org.springframework.security.access.AccessDeniedException(
                "Usuário não possui perfil autorizado.");
    }

    private void validarAcessoListagemPorUnidade(
            Usuario usuario,
            Long unidadeId) {
        if (SecurityPrincipal.temPerfil("ADMINISTRADOR")) {
            return;
        }
        if (SecurityPrincipal.temPerfil("CLIENTE")) {
            throw new AccessDeniedException(
                    "Clientes só podem consultar os próprios pedidos.");
        }
        validarAcessoLeituraPorUnidade(usuario, unidadeId);
    }

    private void validarAcessoLeituraPorUnidade(
            Usuario usuario,
            Long unidadeId) {
        if (SecurityPrincipal.temPerfil("ADMINISTRADOR")) {
            return;
        }
        if (SecurityPrincipal.temPerfil("GERENTE")
                || SecurityPrincipal.temPerfil("ATENDENTE")
                || SecurityPrincipal.temPerfil("COZINHA")) {
            if (!usuarioUnidadeRepository.existeVinculoAtivo(
                    usuario.getId(), unidadeId)) {
                throw new AccessDeniedException(
                        "Usuário não possui acesso à unidade.");
            }
            return;
        }
        throw new AccessDeniedException(
                "Usuário não possui perfil autorizado.");
    }

    private String gerarCodigoUnico() {
        String codigo;
        do {
            codigo = "RDN-" + UUID.randomUUID()
                    .toString()
                    .replace("-", "")
                    .substring(0, 20)
                    .toUpperCase();
        } while (pedidoRepository.existsByCodigo(codigo));
        return codigo;
    }

    PedidoResponseDTO paraResponse(Pedido pedido) {
        List<ItemPedidoResponseDTO> itens = pedido.getItens()
                .stream()
                .map(item -> new ItemPedidoResponseDTO(
                        item.getId(),
                        item.getProduto().getId(),
                        item.getProduto().getNome(),
                        item.getQuantidade(),
                        item.getPrecoUnitario(),
                        item.getObservacao()))
                .toList();

        return new PedidoResponseDTO(
                pedido.getId(),
                pedido.getCodigo(),
                pedido.getUnidade().getId(),
                pedido.getUsuario().getId(),
                pedido.getCanalPedido(),
                pedido.getModalidadeAtendimento(),
                pedido.getStatus(),
                pedido.getValorSubtotal(),
                pedido.getValorDesconto(),
                pedido.getValorTotal(),
                pedido.getObservacao(),
                pedido.getDataPedido(),
                pedido.getDataAtualizacao(),
                itens,
                paraResposta(pedido.getEnderecoEntrega()));
    }

    private EnderecoPedidoResponseDTO paraResposta(EnderecoPedido endereco) {
        if (endereco == null) {
            return null;
        }
        return new EnderecoPedidoResponseDTO(
                endereco.getCep(),
                endereco.getLogradouro(),
                endereco.getNumero(),
                endereco.getComplemento(),
                endereco.getBairro(),
                endereco.getCidade(),
                endereco.getEstado(),
                endereco.getReferencia());
    }
}
