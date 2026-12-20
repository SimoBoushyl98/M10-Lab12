// Protection des opérations d'écriture par clé API (exercice 2 du Lab 11)
package com.example.productapi.security;

import com.example.productapi.dto.ErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Set;

/**
 * Exige {@code Authorization: Bearer <API_KEY>} sur POST, PUT, PATCH et DELETE.
 * Les GET restent publics, et si la clé configurée est vide aucun contrôle n'est fait.
 */
@Component
public class ApiKeyInterceptor implements HandlerInterceptor {

    private static final Set<String> WRITE_METHODS = Set.of("POST", "PUT", "PATCH", "DELETE");
    private static final String ERROR_MESSAGE = "Clé API manquante ou invalide";

    private final String apiKey;
    private final ObjectMapper objectMapper;

    /**
     * La clé vient de la propriété {@code app.api-key}, alimentée par la variable d'environnement API_KEY.
     */
    public ApiKeyInterceptor(@Value("${app.api-key:}") String apiKey, ObjectMapper objectMapper) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.objectMapper = objectMapper;
    }

    /**
     * Laisse passer la requête si elle est autorisée, sinon répond directement 401 en JSON.
     */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        if (apiKey.isEmpty() || !WRITE_METHODS.contains(request.getMethod())
                || hasValidKey(request.getHeader(HttpHeaders.AUTHORIZATION))) {
            return true;
        }

        // Réponse 401 écrite à la main : on est avant le contrôleur, l'advice global ne s'applique pas ici
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getWriter(), ErrorResponse.of(HttpStatus.UNAUTHORIZED.value(), ERROR_MESSAGE));
        return false;
    }

    // Comparaison à temps constant pour ne pas laisser deviner la clé en mesurant les temps de réponse
    private boolean hasValidKey(String authorizationHeader) {
        if (authorizationHeader == null) {
            return false;
        }
        byte[] expected = ("Bearer " + apiKey).getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, authorizationHeader.trim().getBytes(StandardCharsets.UTF_8));
    }
}
