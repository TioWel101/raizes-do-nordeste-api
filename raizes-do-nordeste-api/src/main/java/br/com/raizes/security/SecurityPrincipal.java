package br.com.raizes.security;

import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public final class SecurityPrincipal {

    private SecurityPrincipal() {
    }

    public static String getEmailObrigatorio() {
        Authentication authentication = SecurityContextHolder
                .getContext()
                .getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication.getPrincipal().equals("anonymousUser")) {
            throw new IllegalStateException("Usuário autenticado não encontrado.");
        }

        return authentication.getName();
    }

    public static Set<String> getPerfis() {
        Authentication authentication = SecurityContextHolder
                .getContext()
                .getAuthentication();

        if (authentication == null) {
            return Set.of();
        }

        return authentication.getAuthorities()
                .stream()
                .map(authority -> authority.getAuthority())
                .map(SecurityPrincipal::normalizarRole)
                .collect(Collectors.toSet());
    }

    public static boolean temPerfil(String perfil) {
        return getPerfis().contains(normalizarRole(perfil));
    }

    private static String normalizarRole(String role) {
        return role.startsWith("ROLE_") ? role.substring(5) : role;
    }
}
