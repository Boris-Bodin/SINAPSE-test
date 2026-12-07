package fr.sinapse.recouvrement.infrastructure.web;

import fr.sinapse.recouvrement.domain.CalculException;
import fr.sinapse.recouvrement.domain.DeclarationDejaDeposeeException;
import fr.sinapse.recouvrement.domain.EmployeurInconnuException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
class ApiExceptionHandler {

    @ExceptionHandler(EmployeurInconnuException.class)
    ProblemDetail employeurInconnu(EmployeurInconnuException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(DeclarationDejaDeposeeException.class)
    ProblemDetail declarationDejaDeposee(DeclarationDejaDeposeeException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }

    @ExceptionHandler(CalculException.class)
    ProblemDetail calculImpossible(CalculException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage());
    }
}
