package br.com.raizes.service;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import br.com.raizes.dto.AuditoriaFiltroDTO;
import br.com.raizes.dto.AuditoriaResponseDTO;
import br.com.raizes.entity.LogAuditoria;
import br.com.raizes.entity.LogAuditoria.Acao;
import br.com.raizes.entity.Unidade;
import br.com.raizes.entity.Usuario;
import br.com.raizes.exception.ResourceNotFoundException;
import br.com.raizes.repository.LogAuditoriaRepository;
import br.com.raizes.repository.UsuarioRepository;
import br.com.raizes.security.SecurityPrincipal;

@Service
public class AuditoriaService {

    private static final int TAMANHO_MAXIMO_PAGINA = 100;

    private final LogAuditoriaRepository logRepository;
    private final UsuarioRepository usuarioRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public AuditoriaService(
            LogAuditoriaRepository logRepository,
            UsuarioRepository usuarioRepository) {
        this.logRepository = logRepository;
        this.usuarioRepository = usuarioRepository;
    }

    @Transactional
    public void registrar(
            Acao acao,
            String entidade,
            Long registroId,
            Long unidadeId,
            Map<String, ?> dadosAnteriores,
            Map<String, ?> dadosNovos) {
        validarCamposSeguros(dadosAnteriores);
        validarCamposSeguros(dadosNovos);

        String email = SecurityPrincipal.getEmailObrigatorio();
        Usuario responsavel = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Usuário autenticado não encontrado para auditoria."));

        LogAuditoria log = new LogAuditoria();
        log.setUsuario(responsavel);
        if (unidadeId != null) {
            Unidade unidade = new Unidade();
            unidade.setId(unidadeId);
            log.setUnidade(unidade);
        }
        log.setAcao(acao);
        log.setEntidade(entidade);
        log.setRegistroId(registroId);
        log.setDadosAnteriores(serializar(dadosAnteriores));
        log.setDadosNovos(serializar(dadosNovos));
        log.setIpOrigem(ipOrigem());
        log.setDataCriacao(LocalDateTime.now());
        logRepository.save(log);
    }

    @Transactional(readOnly = true)
    public Page<AuditoriaResponseDTO> consultar(
            AuditoriaFiltroDTO filtro,
            Pageable pageable) {
        exigirAdministrador();
        if (filtro.desde() != null && filtro.ate() != null
                && filtro.desde().isAfter(filtro.ate())) {
            throw new IllegalArgumentException(
                    "O início do período não pode ser posterior ao fim.");
        }

        String entidade = filtro.entidade() == null || filtro.entidade().isBlank()
                ? null
                : filtro.entidade().trim();
        int pagina = Math.max(pageable.getPageNumber(), 0);
        int tamanho = Math.max(1,
                Math.min(pageable.getPageSize(), TAMANHO_MAXIMO_PAGINA));
        Pageable paginaSegura = PageRequest.of(
                pagina,
                tamanho,
                Sort.by(Sort.Direction.DESC, "dataCriacao"));

        return logRepository.buscarComFiltros(
                        filtro.usuarioId(),
                        filtro.unidadeId(),
                        filtro.acao(),
                        entidade,
                        filtro.registroId(),
                        filtro.desde(),
                        filtro.ate(),
                        paginaSegura)
                .map(this::paraResposta);
    }

    private JsonNode serializar(Map<String, ?> dados) {
        return dados == null ? null : objectMapper.valueToTree(dados);
    }

    private void validarCamposSeguros(Object valor) {
        if (valor instanceof Map<?, ?> mapa) {
            mapa.forEach((chave, conteudo) -> {
                if (chave != null
                        && campoCredencial(chave.toString())) {
                    throw new IllegalArgumentException(
                            "Dados de auditoria não podem conter credenciais.");
                }
                validarCamposSeguros(conteudo);
            });
        } else if (valor instanceof Iterable<?> valores) {
            valores.forEach(this::validarCamposSeguros);
        }
    }

    private String normalizar(String chave) {
        return chave.replaceAll("[^A-Za-z0-9]", "")
                .toLowerCase(Locale.ROOT);
    }

    private boolean campoCredencial(String chave) {
        String normalizada = normalizar(chave);
        return normalizada.contains("senha")
                || normalizada.contains("password")
                || normalizada.contains("token")
                || normalizada.contains("jwt")
                || normalizada.contains("secret")
                || normalizada.contains("credential")
                || normalizada.contains("authorization");
    }

    private String ipOrigem() {
        RequestAttributes atributos = RequestContextHolder.getRequestAttributes();
        if (atributos instanceof ServletRequestAttributes servletAtributos) {
            return servletAtributos.getRequest().getRemoteAddr();
        }
        return null;
    }

    private AuditoriaResponseDTO paraResposta(LogAuditoria log) {
        return new AuditoriaResponseDTO(
                log.getId(),
                log.getUsuario() == null ? null : log.getUsuario().getId(),
                log.getUnidade() == null ? null : log.getUnidade().getId(),
                log.getAcao(),
                log.getEntidade(),
                log.getRegistroId(),
                paraRespostaJson(log.getDadosAnteriores()),
                paraRespostaJson(log.getDadosNovos()),
                log.getIpOrigem(),
                log.getDataCriacao());
    }

    private Object paraRespostaJson(JsonNode dados) {
        return dados == null ? null : objectMapper.convertValue(dados, Object.class);
    }

    private void exigirAdministrador() {
        if (!SecurityPrincipal.temPerfil("ADMINISTRADOR")) {
            throw new AccessDeniedException(
                    "A consulta exige o perfil ADMINISTRADOR.");
        }
    }
}
