package br.com.raizes.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.raizes.dto.ConsentimentoRequestDTO;
import br.com.raizes.dto.ConsentimentoResponseDTO;
import br.com.raizes.entity.Consentimento;
import br.com.raizes.entity.LogAuditoria.Acao;
import br.com.raizes.entity.Usuario;
import br.com.raizes.exception.ConflictException;
import br.com.raizes.exception.ResourceNotFoundException;
import br.com.raizes.repository.ConsentimentoRepository;
import br.com.raizes.repository.UsuarioRepository;
import br.com.raizes.security.SecurityPrincipal;

@Service
public class ConsentimentoService {

    private final ConsentimentoRepository consentimentoRepository;
    private final UsuarioRepository usuarioRepository;
    private final AuditoriaService auditoriaService;

    public ConsentimentoService(
            ConsentimentoRepository consentimentoRepository,
            UsuarioRepository usuarioRepository,
            AuditoriaService auditoriaService) {
        this.consentimentoRepository = consentimentoRepository;
        this.usuarioRepository = usuarioRepository;
        this.auditoriaService = auditoriaService;
    }

    @Transactional
    public ConsentimentoResponseDTO registrarMeuConsentimento(
            ConsentimentoRequestDTO dados) {
        Usuario usuario = bloquearUsuarioAutenticado();
        LocalDateTime agora = LocalDateTime.now();

        Consentimento consentimento = new Consentimento();
        consentimento.setUsuario(usuario);
        consentimento.setTipoConsentimento(dados.tipoConsentimento());
        consentimento.setVersaoTermo(dados.versaoTermo());
        consentimento.setConcedido(dados.concedido());
        consentimento.setDataConsentimento(agora);
        consentimento.setOrigem(dados.origem());
        consentimento.setDataCriacao(agora);

        Consentimento salvo = consentimentoRepository.save(consentimento);
        auditoriaService.registrar(
                Acao.INSERT,
                "Consentimento",
                salvo.getId(),
                null,
                null,
                resumo(salvo));
        return paraResposta(salvo);
    }

    @Transactional(readOnly = true)
    public List<ConsentimentoResponseDTO> listarMeusConsentimentos() {
        Usuario usuario = usuarioAutenticado();
        return listarConsentimentos(usuario.getId());
    }

    @Transactional
    public ConsentimentoResponseDTO revogarMeuConsentimento(Long consentimentoId) {
        Usuario usuario = bloquearUsuarioAutenticado();
        Consentimento consentimento = consentimentoRepository
                .findByIdAndUsuarioIdParaAtualizacao(
                        consentimentoId, usuario.getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Consentimento não encontrado."));

        if (!consentimento.isConcedido()
                || consentimento.getDataRevogacao() != null) {
            throw new ConflictException(
                    "Somente um consentimento concedido e ativo pode ser revogado.");
        }

        Map<String, ?> anterior = resumo(consentimento);
        consentimento.setDataRevogacao(LocalDateTime.now());
        Consentimento salvo = consentimentoRepository.save(consentimento);
        auditoriaService.registrar(
                Acao.UPDATE,
                "Consentimento",
                salvo.getId(),
                null,
                anterior,
                resumo(salvo));
        return paraResposta(salvo);
    }

    @Transactional(readOnly = true)
    public boolean possuiConsentimentoVigente(
            Long usuarioId,
            Consentimento.TipoConsentimento tipoConsentimento) {
        return consentimentoRepository
                .findFirstByUsuarioIdAndTipoConsentimentoOrderByDataCriacaoDescIdDesc(
                        usuarioId, tipoConsentimento)
                .filter(consentimento -> consentimento.getVersaoTermo() != null
                        && !consentimento.getVersaoTermo().isBlank())
                .filter(Consentimento::isConcedido)
                .filter(consentimento -> consentimento.getDataRevogacao() == null)
                .isPresent();
    }

    @Transactional(readOnly = true)
    public List<ConsentimentoResponseDTO> listarConsentimentosDoUsuario(
            Long usuarioId) {
        exigirAdministrador();
        if (!usuarioRepository.existsById(usuarioId)) {
            throw new ResourceNotFoundException("Usuário não encontrado.");
        }
        return listarConsentimentos(usuarioId);
    }

    private List<ConsentimentoResponseDTO> listarConsentimentos(Long usuarioId) {
        return consentimentoRepository
                .findByUsuarioIdOrderByDataCriacaoDesc(usuarioId)
                .stream()
                .map(this::paraResposta)
                .toList();
    }

    private ConsentimentoResponseDTO paraResposta(Consentimento consentimento) {
        return new ConsentimentoResponseDTO(
                consentimento.getId(),
                consentimento.getTipoConsentimento(),
                consentimento.getVersaoTermo(),
                consentimento.isConcedido(),
                consentimento.getDataConsentimento(),
                consentimento.getDataRevogacao(),
                consentimento.getOrigem(),
                consentimento.getDataCriacao());
    }

    private Map<String, ?> resumo(Consentimento consentimento) {
        return Map.of(
                "tipoConsentimento", consentimento.getTipoConsentimento().name(),
                "versaoTermo", consentimento.getVersaoTermo(),
                "concedido", consentimento.isConcedido(),
                "dataConsentimento", consentimento.getDataConsentimento().toString(),
                "dataRevogacao", consentimento.getDataRevogacao() == null
                        ? ""
                        : consentimento.getDataRevogacao().toString(),
                "origem", consentimento.getOrigem().name());
    }

    private Usuario usuarioAutenticado() {
        String email = SecurityPrincipal.getEmailObrigatorio();
        return usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Usuário autenticado não encontrado."));
    }

    private Usuario bloquearUsuarioAutenticado() {
        Usuario usuario = usuarioAutenticado();
        return usuarioRepository.findByIdParaAtualizacao(usuario.getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Usuário autenticado não encontrado."));
    }

    private void exigirAdministrador() {
        if (!SecurityPrincipal.temPerfil("ADMINISTRADOR")) {
            throw new AccessDeniedException(
                    "A consulta exige o perfil ADMINISTRADOR.");
        }
    }
}
