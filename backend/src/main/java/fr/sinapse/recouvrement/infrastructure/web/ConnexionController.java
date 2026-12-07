package fr.sinapse.recouvrement.infrastructure.web;

import fr.sinapse.recouvrement.application.ConnexionService;
import fr.sinapse.recouvrement.domain.EmployeurInconnuException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/connexion")
@RequiredArgsConstructor
class ConnexionController {

    private final ConnexionService connexionService;
    private final SessionEmployeur sessionEmployeur;

    @PostMapping
    ConnexionResponse connecter(@Valid @RequestBody ConnexionRequest request, HttpServletRequest httpRequest)
            throws EmployeurInconnuException {
        sessionEmployeur.fermer(httpRequest);
        connexionService.connecter(request.employeurId());
        sessionEmployeur.ouvrir(httpRequest, request.employeurId());
        return new ConnexionResponse(request.employeurId());
    }
}
