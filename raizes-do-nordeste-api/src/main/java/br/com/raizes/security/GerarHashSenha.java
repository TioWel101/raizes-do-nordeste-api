package br.com.raizes.security;

import java.util.Scanner;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

public class GerarHashSenha {

    public static void main(String[] args) {

        Scanner scanner = new Scanner(System.in);

        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

        System.out.print("Digite a senha de teste: ");
        String senha = scanner.nextLine();

        String hash = encoder.encode(senha);

        System.out.println("\nHash BCrypt gerado:");
        System.out.println(hash);

        scanner.close();
    }
}
