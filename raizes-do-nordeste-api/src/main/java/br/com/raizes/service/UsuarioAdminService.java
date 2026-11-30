package br.com.raizes.service;

import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.raizes.dto.AtualizarPerfisUsuarioRequestDTO;
import br.com.raizes.dto.AtualizarUsuarioRequestDTO;
import br.com.raizes.dto.PerfilResponseDTO;
import br.com.raizes.dto.UsuarioCadastroRequestDTO;
import br.com.raizes.dto.UsuarioResponseDTO;
import br.com.raizes.entity.Perfil;
import br.com.raizes.entity.Usuario;
import br.com.raizes.entity.LogAuditoria.Acao;
import br.com.raizes.exception.BusinessRuleException;
import br.com.raizes.exception.ConflictException;
import br.com.raizes.exception.ResourceNotFoundException;
import br.com.raizes.repository.PerfilRepository;
import br.com.raizes.repository.UsuarioRepository;
import br.com.raizes.repository.UsuarioUnidadeRepository;
import br.com.raizes.security.SecurityPrincipal;

@Service
public class UsuarioAdminService {

    private static final String PERFIL_CLIENTE = "CLIENTE";
    private static final Set<String> PERFIS_COM_VINCULO_OBRIGATORIO =
            Set.of("GERENTE", "ATENDENTE", "COZINHA");

    private final UsuarioRepository usuarioRepository;
    private final PerfilRepository perfilRepository;
    private final UsuarioUnidadeRepository usuarioUnidadeRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditoriaService auditoriaService;

    public UsuarioAdminService(
            UsuarioRepository usuarioRepository,
            PerfilRepository perfilRepository,
            UsuarioUnidadeRepository usuarioUnidadeRepository,
            PasswordEncoder passwordEncoder,
            AuditoriaService auditoriaService) {
        this.usuarioRepository = usuarioRepository;
        this.perfilRepository = perfilRepository;
        this.usuarioUnidadeRepository = usuarioUnidadeRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditoriaService = auditoriaService;
    }

    @Transactional(readOnly = true)
    public List<UsuarioResponseDTO> listar() {
        exigirAdministrador();
        return usuarioRepository.findAll().stream()
                .map(this::paraResposta)
                .toList();
    }

    @Transactional(readOnly = true)
    public UsuarioResponseDTO buscarPorId(Long id) {
        exigirAdministrador();
        return paraResposta(buscarUsuario(id));
    }

    @Transactional
    public UsuarioResponseDTO cadastrar(UsuarioCadastroRequestDTO dados) {
        exigirAdministrador();

        String email = normalizarEmail(dados.email());
        if (usuarioRepository.existsByEmail(email)) {
            throw new ConflictException("Já existe um usuário com esse e-mail.");
        }
        if (dados.senha().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BusinessRuleException(
                    "A senha deve ter no máximo 72 bytes para ser processada com BCrypt.");
        }

        Perfil perfilCliente = perfilRepository.findByNome(PERFIL_CLIENTE)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Perfil CLIENTE não encontrado."));

        Usuario usuario = new Usuario();
        usuario.setNome(dados.nome().trim());
        usuario.setEmail(email);
        usuario.setSenha(passwordEncoder.encode(dados.senha()));
        usuario.setTelefone(normalizarOpcional(dados.telefone()));
        usuario.setAtivo(true);
        usuario.getPerfis().add(perfilCliente);

        Usuario salvo = usuarioRepository.save(usuario);
        auditoriaService.registrar(
                Acao.INSERT,
                "Usuario",
                salvo.getId(),
                null,
                null,
                Map.of("ativo", salvo.getAtivo(), "perfis", nomesPerfis(salvo)));
        return paraResposta(salvo);
    }

    @Transactional
    public UsuarioResponseDTO atualizar(Long id, AtualizarUsuarioRequestDTO dados) {
        exigirAdministrador();
        Usuario usuario = buscarUsuario(id);
        String email = normalizarEmail(dados.email());
        String nome = dados.nome().trim();
        String telefone = normalizarOpcional(dados.telefone());

        usuarioRepository.findByEmail(email)
                .filter(existente -> !existente.getId().equals(id))
                .ifPresent(existente -> {
                    throw new ConflictException(
                            "Já existe outro usuário com esse e-mail.");
                });

        List<String> camposAtualizados = new java.util.ArrayList<>();
        if (!Objects.equals(usuario.getNome(), nome)) {
            camposAtualizados.add("nome");
        }
        if (!Objects.equals(usuario.getEmail(), email)) {
            camposAtualizados.add("email");
        }
        if (!Objects.equals(usuario.getTelefone(), telefone)) {
            camposAtualizados.add("telefone");
        }

        usuario.setNome(nome);
        usuario.setEmail(email);
        usuario.setTelefone(telefone);
        Usuario salvo = usuarioRepository.save(usuario);
        auditoriaService.registrar(
                Acao.UPDATE,
                "Usuario",
                salvo.getId(),
                null,
                null,
                Map.of("camposAtualizados", camposAtualizados));
        return paraResposta(salvo);
    }

    @Transactional
    public UsuarioResponseDTO atualizarAtivacao(Long id, boolean ativo) {
        exigirAdministrador();
        Usuario usuario = buscarUsuario(id);
        boolean ativoAnterior = usuario.getAtivo();
        usuario.setAtivo(ativo);
        Usuario salvo = usuarioRepository.save(usuario);
        auditoriaService.registrar(
                Acao.UPDATE,
                "Usuario",
                salvo.getId(),
                null,
                Map.of("ativo", ativoAnterior),
                Map.of("ativo", salvo.getAtivo()));
        return paraResposta(salvo);
    }

    @Transactional(readOnly = true)
    public List<PerfilResponseDTO> listarPerfis() {
        exigirAdministrador();
        return perfilRepository.findAll().stream()
                .sorted(Comparator.comparing(Perfil::getNome))
                .map(this::paraResposta)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PerfilResponseDTO> listarPerfisDoUsuario(Long usuarioId) {
        exigirAdministrador();
        return buscarUsuario(usuarioId).getPerfis().stream()
                .sorted(Comparator.comparing(Perfil::getNome))
                .map(this::paraResposta)
                .toList();
    }

    @Transactional
    public UsuarioResponseDTO atualizarPerfis(
            Long usuarioId,
            AtualizarPerfisUsuarioRequestDTO dados) {
        exigirAdministrador();
        Usuario usuario = buscarUsuario(usuarioId);
        Set<Long> ids = dados.perfilIds();
        List<Perfil> perfis = perfilRepository.findAllById(ids);
        if (perfis.size() != ids.size()) {
            throw new ResourceNotFoundException(
                    "Um ou mais perfis informados não foram encontrados.");
        }
        boolean exigeVinculoAtivo = perfis.stream()
                .map(Perfil::getNome)
                .anyMatch(PERFIS_COM_VINCULO_OBRIGATORIO::contains);
        if (exigeVinculoAtivo
                && !usuarioUnidadeRepository.existeVinculoAtivoParaUsuario(usuarioId)) {
            throw new BusinessRuleException(
                    "Perfis de gerente e funcionário exigem vínculo ativo com uma unidade.");
        }

        List<String> perfisAnteriores = nomesPerfis(usuario);
        usuario.getPerfis().clear();
        usuario.getPerfis().addAll(perfis);
        Usuario salvo = usuarioRepository.save(usuario);
        auditoriaService.registrar(
                Acao.UPDATE,
                "Usuario",
                salvo.getId(),
                null,
                Map.of("perfis", perfisAnteriores),
                Map.of("perfis", nomesPerfis(salvo)));
        return paraResposta(salvo);
    }

    private Usuario buscarUsuario(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Usuário não encontrado."));
    }

    private UsuarioResponseDTO paraResposta(Usuario usuario) {
        List<PerfilResponseDTO> perfis = usuario.getPerfis().stream()
                .sorted(Comparator.comparing(Perfil::getNome))
                .map(this::paraResposta)
                .toList();
        return new UsuarioResponseDTO(
                usuario.getId(),
                usuario.getNome(),
                usuario.getEmail(),
                usuario.getTelefone(),
                usuario.getAtivo(),
                perfis);
    }

    private PerfilResponseDTO paraResposta(Perfil perfil) {
        return new PerfilResponseDTO(
                perfil.getId(),
                perfil.getNome(),
                perfil.getDescricao());
    }

    private List<String> nomesPerfis(Usuario usuario) {
        return usuario.getPerfis().stream()
                .map(Perfil::getNome)
                .sorted()
                .toList();
    }

    private String normalizarEmail(String email) {
        return email.trim().toLowerCase(java.util.Locale.ROOT);
    }

    private String normalizarOpcional(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    private void exigirAdministrador() {
        if (!SecurityPrincipal.temPerfil("ADMINISTRADOR")) {
            throw new AccessDeniedException(
                    "A operação exige o perfil ADMINISTRADOR.");
        }
    }
}
