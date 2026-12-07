package fr.sinapse.recouvrement.infrastructure.web;

import fr.sinapse.recouvrement.application.DeclarationService;
import fr.sinapse.recouvrement.domain.CalculException;
import fr.sinapse.recouvrement.domain.DeclarationDejaDeposeeException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/employeurs/{employeurId}/declarations")
@RequiredArgsConstructor
class DeclarationController {

    private final DeclarationService declarationService;
    private final SessionEmployeur sessionEmployeur;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    void deposer(@PathVariable String employeurId, @Valid @RequestBody DeclarationRequest request, HttpServletRequest httpRequest)
            throws CalculException, DeclarationDejaDeposeeException {
        sessionEmployeur.verifierAcces(httpRequest, employeurId);
        declarationService.deposer(request.toDeclaration(employeurId));
    }
}
