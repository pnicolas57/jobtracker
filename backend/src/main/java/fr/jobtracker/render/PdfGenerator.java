package fr.jobtracker.render;

import java.util.Map;

/** Conversion HTML → PDF côté serveur. */
public interface PdfGenerator {

    /** Le moteur est-il configuré et joignable ? */
    boolean available();

    /**
     * @param indexHtml page HTML complète
     * @param assets    fichiers référencés par la page par leur simple nom (CSS, polices)
     * @return un PDF A4 (une ou deux pages)
     */
    byte[] htmlToPdf(String indexHtml, Map<String, byte[]> assets);

    /** Génération impossible (moteur arrêté, désactivé, délai dépassé...) → 503. */
    class PdfUnavailableException extends RuntimeException {
        public PdfUnavailableException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
