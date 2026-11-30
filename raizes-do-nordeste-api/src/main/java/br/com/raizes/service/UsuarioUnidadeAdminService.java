package br.com.raizes.service;

import java.util.List;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.raizes.dto.UsuarioUnidadeResponseDTO;
import br.com.raizes.entity.Unidade;
import br.com.raizes.entity.Usuario;
import br.com.raizes.entity.UsuarioUnidade;
import br.com.raizes.entity.UsuarioUnidadeId;
import br.com.raizes.exception.BusinessRuleException;
import br.com.raizes.exception.ConflictException;
import br.com.raizes.exception.ResourceNotFoundException;
import br.com.raizes.repository.UnidadeRepository;
import br.com.raizes.repository.UsuarioRepository;
import br.com.raizes.repository.UsuarioUnidadeRepository;
import br.com.raizes.security.SecurityPrincipal;

@Service
public class UsuarioUnidadeAdminService {

    private final UsuarioRepository usuarioRepository;
    private final UnidadeRepository unidadeRepository;
    private final UsuarioUnidadeRepository usuarioUnidadeRepository;

    public UsuarioUnidadeAdminService(
            UsuarioRepository usuarioRepository,
            UnidadeRepository unidadeRepository,
            UsuarioUnidadeRepository usuarioUnidadeRepository) {
        this.usuarioRepository = usuarioRepository;
        this.unidadeRepository = unidadeRepository;
        this.usuarioUnidadeRepository = usuarioUnidadeRepository;
    }

    @Transactional(readOnly = true)
    public List<UsuarioUnidadeResponseDTO> listarUnidadesDoUsuario(Long usuarioId) {
        exigirAdministrador();
        buscarUsuario(usuarioId);
        return usuarioUnidadeRepository.listarPorUsuario(usuarioId).stream()
                .map(this::paraResposta)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<UsuarioUnidadeResponseDTO> listarUsuariosDaUnidade(Long unidadeId) {
        exigirAdministrador();
        buscarUnidade(unidadeId);
        return usuarioUnidadeRepository.listarPorUnidade(unidadeId).stream()
                .map(this::paraResposta)
                .toList();
    }

    @Transactional
    public UsuarioUnidadeResponseDTO vincular(Long usuarioId, Long unidadeId) {
        exigirAdministrador();
        Usuario usuario = buscarUsuario(usuarioId);
        Unidade unidade = buscarUnidade(unidadeId);
        validarAtivos(usuario, unidade);

        UsuarioUnidadeId id = new UsuarioUnidadeId();
        id.setUsuarioId(usuarioId);
        id.setUnidadeId(unidadeId);

        return usuarioUnidadeRepository.findById(id)
                .map(vinculo -> reativarExistente(vinculo))
                .orElseGet(() -> criarVinculo(id, usuario, unidade));
    }

    @Transactional
    public void desativar(Long usuarioId, Long unidadeId) {
        exigirAdministrador();
        UsuarioUnidadeId id = new UsuarioUnidadeId();
        id.setUsuarioId(usuarioId);
        id.setUnidadeId(unidadeId);

        UsuarioUnidade vinculo = usuarioUnidadeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Vínculo entre usuário e unidade não encontrado."));
        if (Boolean.TRUE.equals(vinculo.getAtivo())
                && usuarioPossuiPerfilComVinculoObrigatorio(vinculo.getUsuario())
                && usuarioUnidadeRepository.contarVinculosAtivosPorUsuario(usuarioId) <= 1) {
            throw new BusinessRuleException(
                    "Remova o perfil de gerente/funcionário antes de desativar o último vínculo.");
        }
        vinculo.setAtivo(false);
        usuarioUnidadeRepository.save(vinculo);
    }

    private UsuarioUnidadeResponseDTO reativarExistente(UsuarioUnidade vinculo) {
        if (Boolean.TRUE.equals(vinculo.getAtivo())) {
            throw new ConflictException(
                    "O usuário já possui vínculo ativo com essa unidade.");
        }
        vinculo.setAtivo(true);
        return paraResposta(usuarioUnidadeRepository.save(vinculo));
    }

    private UsuarioUnidadeResponseDTO criarVinculo(
            UsuarioUnidadeId id,
            Usuario usuario,
            Unidade unidade) {
        UsuarioUnidade vinculo = new UsuarioUnidade();
        vinculo.setId(id);
        vinculo.setUsuario(usuario);
        vinculo.setUnidade(unidade);
        vinculo.setAtivo(true);
        return paraResposta(usuarioUnidadeRepository.save(vinculo));
    }

    private void validarAtivos(Usuario usuario, Unidade unidade) {
        if (!Boolean.TRUE.equals(usuario.getAtivo())) {
            throw new BusinessRuleException(
                    "Não é possível vincular um usuário inativo.");
        }
        if (!Boolean.TRUE.equals(unidade.getAtiva())) {
            throw new BusinessRuleException(
                    "Não é possível vincular uma unidade inativa.");
        }
    }

    private Usuario buscarUsuario(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Usuário não encontrado."));
    }

    private Unidade buscarUnidade(Long id) {
        return unidadeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Unidade não encontrada."));
    }

    private UsuarioUnidadeResponseDTO paraResposta(UsuarioUnidade vinculo) {
        return new UsuarioUnidadeResponseDTO(
                vinculo.getUsuario().getId(),
                vinculo.getUsuario().getNome(),
                vinculo.getUnidade().getId(),
                vinculo.getUnidade().getNome(),
                vinculo.getAtivo(),
                vinculo.getDataVinculo());
    }

    private boolean usuarioPossuiPerfilComVinculoObrigatorio(Usuario usuario) {
        return usuario.getPerfis().stream()
                .map(perfil -> perfil.getNome())
                .anyMatch(nome -> "GERENTE".equals(nome)
                        || "ATENDENTE".equals(nome)
                        || "COZINHA".equals(nome));
    }

    private void exigirAdministrador() {
        if (!SecurityPrincipal.temPerfil("ADMINISTRADOR")) {
            throw new AccessDeniedException(
                    "A operação exige o perfil ADMINISTRADOR.");
        }
    }
}
