package fr.jobtracker.web;

import fr.jobtracker.cv.document.CvValidationException;
import fr.jobtracker.render.PdfGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/**
 * Erreurs de l'API au format RFC 9457 (ProblemDetail). Le champ « detail » est affiché tel quel
 * dans l'interface ; « errors » liste les erreurs de validation d'un CV.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(NotFoundException.class)
    ProblemDetail notFound(NotFoundException e) {
        return problem(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(ConflictException.class)
    ProblemDetail conflict(ConflictException e) {
        return problem(HttpStatus.CONFLICT, e.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail badRequest(IllegalArgumentException e) {
        return problem(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ProblemDetail unreadable(HttpMessageNotReadableException e) {
        return problem(HttpStatus.BAD_REQUEST, "Requête illisible : JSON mal formé ou champ de type incorrect");
    }

    @ExceptionHandler(CvValidationException.class)
    ProblemDetail invalidCv(CvValidationException e) {
        ProblemDetail problem = problem(HttpStatusCode.valueOf(422), e.getMessage());
        problem.setProperty("errors", e.getErrors());
        return problem;
    }

    @ExceptionHandler(PdfGenerator.PdfUnavailableException.class)
    ProblemDetail pdfUnavailable(PdfGenerator.PdfUnavailableException e) {
        log.warn("PDF serveur indisponible : {}", e.getMessage());
        return problem(HttpStatus.SERVICE_UNAVAILABLE,
                e.getMessage() + ". Utilisez « Imprimer (navigateur) » en attendant.");
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ProblemDetail tooLarge(MaxUploadSizeExceededException e) {
        return problem(HttpStatusCode.valueOf(413), "Fichier trop volumineux (10 Mo maximum)");
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    ProblemDetail concurrent(OptimisticLockingFailureException e) {
        return problem(HttpStatus.CONFLICT, "Les données ont été modifiées entre-temps : rechargez la page");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail integrity(DataIntegrityViolationException e) {
        log.warn("Contrainte de base de données violée", e);
        return problem(HttpStatus.CONFLICT, "Donnée refusée par la base (doublon ou valeur hors limites)");
    }

    private static ProblemDetail problem(HttpStatusCode status, String detail) {
        return ProblemDetail.forStatusAndDetail(status, detail);
    }
}
