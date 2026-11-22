package br.com.raizes.service;

import br.com.raizes.dto.LoginRequestDTO;
import br.com.raizes.dto.LoginResponseDTO;
import br.com.raizes.security.JwtService;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(
            AuthenticationManager authenticationManager,
            JwtService jwtService) {

        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    public LoginResponseDTO login(LoginRequestDTO dados) {

        try {

            var autenticacao = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                    dados.email(),
                    dados.senha()
                )
            );

            UserDetails usuario = (UserDetails) autenticacao.getPrincipal();

            String token = jwtService.gerarToken(usuario);

            return new LoginResponseDTO(token, "Bearer");

        } catch (AuthenticationException exception) {

            throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "E-mail ou senha inválidos."
            );
        }
    }
}
