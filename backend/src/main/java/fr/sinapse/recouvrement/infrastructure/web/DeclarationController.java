package fr.sinapse.recouvrement.infrastructure.web;

import fr.sinapse.recouvrement.application.DeclarationService;
import fr.sinapse.recouvrement.domain.CalculException;
import fr.sinapse.recouvrement.domain.Declaration;
import fr.sinapse.recouvrement.domain.DeclarationDejaDeposeeException;
import fr.sinapse.recouvrement.domain.EmployeurInconnuException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/employeurs/{employeurId}/declarations")
@RequiredArgsConstructor
class DeclarationController {

    private final DeclarationService declarationService;
    private final SessionEmployeur sessionEmployeur;

    @PostMapping
    ResponseEntity<DepotResponse> deposer(@PathVariable String employeurId, @Valid @RequestBody DeclarationRequest request,
                                          HttpServletRequest httpRequest)
            throws CalculException, DeclarationDejaDeposeeException, EmployeurInconnuException {
        sessionEmployeur.verifierAcces(httpRequest, employeurId);
        Declaration declaration = request.toDeclaration(employeurId);
        boolean creee = declarationService.deposer(declaration);
        return ResponseEntity.status(creee ? HttpStatus.CREATED : HttpStatus.OK).body(DepotResponse.from(declaration));
    }
}
