package br.com.raizes.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.raizes.dto.EnderecoRequestDTO;
import br.com.raizes.dto.EnderecoResponseDTO;
import br.com.raizes.entity.EnderecoPedido;
import br.com.raizes.entity.EnderecoUsuario;
import br.com.raizes.entity.Pedido;
import br.com.raizes.entity.Usuario;
import br.com.raizes.exception.BusinessRuleException;
import br.com.raizes.exception.ResourceNotFoundException;
import br.com.raizes.repository.EnderecoPedidoRepository;
import br.com.raizes.repository.EnderecoUsuarioRepository;
import br.com.raizes.repository.UsuarioRepository;
import br.com.raizes.security.SecurityPrincipal;

@Service
public class EnderecoService {

    private final EnderecoUsuarioRepository enderecoUsuarioRepository;
    private final EnderecoPedidoRepository enderecoPedidoRepository;
    private final UsuarioRepository usuarioRepository;

    public EnderecoService(
            EnderecoUsuarioRepository enderecoUsuarioRepository,
            EnderecoPedidoRepository enderecoPedidoRepository,
            UsuarioRepository usuarioRepository) {
        this.enderecoUsuarioRepository = enderecoUsuarioRepository;
        this.enderecoPedidoRepository = enderecoPedidoRepository;
        this.usuarioRepository = usuarioRepository;
    }

    @Transactional
    public EnderecoResponseDTO cadastrarMeuEndereco(EnderecoRequestDTO dados) {
        Usuario usuario = usuarioAutenticado();
        EnderecoUsuario endereco = new EnderecoUsuario();
        endereco.setUsuario(usuario);
        endereco.setApelido(normalizarOpcional(dados.apelido()));
        endereco.setCep(dados.cep());
        endereco.setLogradouro(dados.logradouro().trim());
        endereco.setNumero(dados.numero().trim());
        endereco.setComplemento(normalizarOpcional(dados.complemento()));
        endereco.setBairro(dados.bairro().trim());
        endereco.setCidade(dados.cidade().trim());
        endereco.setEstado(dados.estado());
        endereco.setReferencia(normalizarOpcional(dados.referencia()));
        endereco.setPrincipal(false);
        endereco.setAtivo(true);
        return paraResposta(enderecoUsuarioRepository.save(endereco));
    }

    @Transactional(readOnly = true)
    public List<EnderecoResponseDTO> listarMeusEnderecos() {
        Usuario usuario = usuarioAutenticado();
        return enderecoUsuarioRepository
                .findByUsuarioIdAndAtivoTrueOrderByPrincipalDescDataCriacaoDesc(
                        usuario.getId())
                .stream()
                .map(this::paraResposta)
                .toList();
    }

    @Transactional(readOnly = true)
    public EnderecoUsuario buscarEnderecoParaEntrega(
            Long enderecoId,
            Long usuarioId) {
        if (enderecoId == null) {
            throw new BusinessRuleException(
                    "Pedidos na modalidade DELIVERY exigem um endereço.");
        }
        return enderecoUsuarioRepository
                .findByIdAndUsuarioIdAndAtivoTrue(enderecoId, usuarioId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Endereço ativo do cliente não encontrado."));
    }

    @Transactional
    public EnderecoPedido criarSnapshotDoPedido(
            Pedido pedido,
            EnderecoUsuario origem) {
        Long usuarioPedidoId = pedido.getUsuario() == null
                ? null
                : pedido.getUsuario().getId();
        Long usuarioEnderecoId = origem.getUsuario() == null
                ? null
                : origem.getUsuario().getId();
        if (usuarioPedidoId == null || !usuarioPedidoId.equals(usuarioEnderecoId)) {
            throw new BusinessRuleException(
                    "O endereço de entrega deve pertencer ao cliente do pedido.");
        }

        EnderecoPedido snapshot = new EnderecoPedido();
        snapshot.setPedido(pedido);
        snapshot.setCep(origem.getCep());
        snapshot.setLogradouro(origem.getLogradouro());
        snapshot.setNumero(origem.getNumero());
        snapshot.setComplemento(origem.getComplemento());
        snapshot.setBairro(origem.getBairro());
        snapshot.setCidade(origem.getCidade());
        snapshot.setEstado(origem.getEstado());
        snapshot.setReferencia(origem.getReferencia());

        EnderecoPedido salvo = enderecoPedidoRepository.save(snapshot);
        pedido.setEnderecoEntrega(salvo);
        return salvo;
    }

    private EnderecoResponseDTO paraResposta(EnderecoUsuario endereco) {
        return new EnderecoResponseDTO(
                endereco.getId(),
                endereco.getApelido(),
                endereco.getCep(),
                endereco.getLogradouro(),
                endereco.getNumero(),
                endereco.getComplemento(),
                endereco.getBairro(),
                endereco.getCidade(),
                endereco.getEstado(),
                endereco.getReferencia(),
                endereco.getPrincipal(),
                endereco.getAtivo());
    }

    private Usuario usuarioAutenticado() {
        String email = SecurityPrincipal.getEmailObrigatorio();
        return usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Usuário autenticado não encontrado."));
    }

    private String normalizarOpcional(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }
}
