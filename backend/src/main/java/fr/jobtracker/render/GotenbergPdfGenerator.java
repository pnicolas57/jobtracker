package fr.jobtracker.render;

import fr.jobtracker.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * Génération PDF par Gotenberg (route Chromium HTML → PDF).
 * Une seule conversion à la fois : la VM est petite, Chromium est gourmand.
 * Documentation : https://gotenberg.dev/docs/routes#html-file-into-pdf-route
 */
@Component
public class GotenbergPdfGenerator implements PdfGenerator {

    private static final Logger log = LoggerFactory.getLogger(GotenbergPdfGenerator.class);
    private static final String HTML_TO_PDF = "/forms/chromium/convert/html";
    private static final String HEALTH = "/health";
    /** Expression attendue avant l'impression : le template la passe à true une fois le texte ajusté. */
    static final String READY_EXPRESSION = "window.cvReady === true";

    private final AppProperties.Gotenberg config;
    private final RestClient restClient;
    private final RestClient healthClient;
    private final Semaphore oneAtATime = new Semaphore(1, true);

    public GotenbergPdfGenerator(AppProperties properties) {
        this.config = properties.gotenberg();
        this.restClient = client(config.connectTimeout(), config.readTimeout());
        this.healthClient = client(Duration.ofSeconds(2), Duration.ofSeconds(3));
    }

    private RestClient client(Duration connect, Duration read) {
        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(connect)
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(read);
        return RestClient.builder().baseUrl(config.url()).requestFactory(factory).build();
    }

    @Override
    public boolean available() {
        if (!config.enabled()) {
            return false;
        }
        try {
            healthClient.get().uri(HEALTH).retrieve().toBodilessEntity();
            return true;
        } catch (RestClientException e) {
            log.debug("Gotenberg indisponible : {}", e.getMessage());
            return false;
        }
    }

    @Override
    public byte[] htmlToPdf(String indexHtml, Map<String, byte[]> assets) {
        if (!config.enabled()) {
            throw new PdfUnavailableException("Génération PDF serveur désactivée (app.gotenberg.enabled=false)", null);
        }
        // Corps multipart construit à la main (MultipartBodyBuilder dépend de Reactive Streams)
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("files", filePart("index.html", indexHtml.getBytes(StandardCharsets.UTF_8), MediaType.TEXT_HTML));
        assets.forEach((name, content) -> body.add("files", filePart(name, content, MediaType.APPLICATION_OCTET_STREAM)));
        // A4 sans marge : le template gère ses marges
        body.add("paperWidth", "21cm");
        body.add("paperHeight", "29.7cm");
        body.add("marginTop", "0");
        body.add("marginBottom", "0");
        body.add("marginLeft", "0");
        body.add("marginRight", "0");
        body.add("preferCssPageSize", "true");
        body.add("printBackground", "true");
        body.add("waitForExpression", READY_EXPRESSION);
        body.add("nativePages", "1");

        boolean acquired = false;
        try {
            acquired = oneAtATime.tryAcquire(config.readTimeout().toMillis(), TimeUnit.MILLISECONDS);
            if (!acquired) {
                throw new PdfUnavailableException("Une autre génération PDF est en cours, réessayez", null);
            }
            long start = System.currentTimeMillis();
            byte[] pdf = restClient.post()
                    .uri(HTML_TO_PDF)
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(body)
                    .retrieve()
                    .body(byte[].class);
            if (pdf == null || pdf.length == 0) {
                throw new PdfUnavailableException("Réponse vide de Gotenberg (" + config.url() + ")", null);
            }
            log.info("PDF généré par Gotenberg : {} Ko en {} ms", pdf.length / 1024, System.currentTimeMillis() - start);
            return pdf;
        } catch (RestClientException e) {
            throw new PdfUnavailableException("Gotenberg injoignable ou en erreur (" + config.url() + ") : "
                    + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new PdfUnavailableException("Génération interrompue", e);
        } finally {
            if (acquired) {
                oneAtATime.release();
            }
        }
    }

    private static HttpEntity<byte[]> filePart(String filename, byte[] content, MediaType type) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentDispositionFormData("files", filename);
        headers.setContentType(type);
        return new HttpEntity<>(content, headers);
    }
}
