package fr.sinapse.recouvrement.infrastructure.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

@Component
class SessionEmployeur {

    private static final String EMPLOYEUR_CONNECTE = "employeurConnecte";

    void ouvrir(HttpServletRequest request, String employeurId) {
        request.getSession().setAttribute(EMPLOYEUR_CONNECTE, employeurId);
        // Prevents session fixation: a session id known before login must not stay valid after it.
        request.changeSessionId();
    }

    void fermer(HttpServletRequest request) {
        Optional.ofNullable(request.getSession(false)).ifPresent(session -> session.removeAttribute(EMPLOYEUR_CONNECTE));
    }

    void verifierAcces(HttpServletRequest request, String employeurId) {
        String employeurConnecte = employeurConnecte(request)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Aucun employeur connecté"));
        if (!employeurConnecte.equals(employeurId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès refusé à l'employeur " + employeurId);
        }
    }

    private Optional<String> employeurConnecte(HttpServletRequest request) {
        return Optional.ofNullable(request.getSession(false))
                .map(session -> (String) session.getAttribute(EMPLOYEUR_CONNECTE));
    }
}
