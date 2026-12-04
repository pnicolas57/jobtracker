package fr.jobtracker.mobile

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.CookieHandler
import java.net.CookieManager
import java.net.CookiePolicy
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Erreur renvoyée par l'API (format ProblemDetail : « detail » et, pour un CV invalide, « errors »). */
class ApiException(val status: Int, message: String, val errors: List<String> = emptyList()) : Exception(message)

data class Project(val id: Long, val name: String, val owner: String?, val hasContent: Boolean, val versionCount: Long)

data class Template(val name: String, val label: String, val description: String, val color: String?)

/** Groupe de modèles (thème), tel que renvoyé par GET /api/templates/groups. */
data class TemplateGroup(val id: String, val label: String, val description: String, val templates: List<Template>)

data class Pdf(val filename: String, val bytes: ByteArray)

/**
 * Client minimal de l'API REST jobtracker (mêmes appels que l'interface Angular).
 * La session Spring est gardée dans un cookie (JOBTRACKER_SESSION) par le CookieManager du processus.
 */
class Api(baseUrl: String) {

    private val base = baseUrl.trim().trimEnd('/')

    init {
        if (CookieHandler.getDefault() == null) {
            CookieHandler.setDefault(CookieManager(null, CookiePolicy.ACCEPT_ALL))
        }
    }

    suspend fun login(username: String, password: String) {
        val form = "username=" + URLEncoder.encode(username, "UTF-8") +
                "&password=" + URLEncoder.encode(password, "UTF-8")
        val status = call("POST", "/api/auth/login", form.toByteArray(), "application/x-www-form-urlencoded").first
        if (status == 401) throw ApiException(401, "Identifiant ou mot de passe incorrect")
    }

    suspend fun logout() {
        runCatching { call("POST", "/api/auth/logout") }
    }

    suspend fun projects(): List<Project> {
        val array = JSONArray(text("GET", "/api/projects"))
        return (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            Project(
                id = o.getLong("id"),
                name = o.optString("name"),
                owner = if (o.isNull("owner")) null else o.optString("owner"),
                hasContent = o.optBoolean("hasContent"),
                versionCount = o.optLong("versionCount"),
            )
        }
    }

    /** Contenu courant du CV (format cv.json) ; null si le projet est vide. */
    suspend fun cv(projectId: Long): JSONObject? {
        val (status, body) = call("GET", "/api/projects/$projectId/cv")
        return if (status == 204 || body.isEmpty()) null else JSONObject(String(body, Charsets.UTF_8))
    }

    suspend fun saveCv(projectId: Long, cv: JSONObject): JSONObject =
        JSONObject(text("PUT", "/api/projects/$projectId/cv", cv.toString().toByteArray(), JSON))

    /**
     * Modèles rangés par thème. Repli sur la liste à plat (un seul groupe) si le serveur
     * ne connaît pas encore /api/templates/groups (ancienne version du backend).
     */
    suspend fun templateGroups(): List<TemplateGroup> = try {
        val array = JSONArray(text("GET", "/api/templates/groups"))
        (0 until array.length()).map { i ->
            val g = array.getJSONObject(i)
            TemplateGroup(g.optString("id"), g.optString("label"), g.optString("description"), templateList(g.optJSONArray("templates")))
        }.filter { it.templates.isNotEmpty() }
    } catch (e: ApiException) {
        if (e.status == 401 || e.status == 0) throw e
        listOf(TemplateGroup("tous", "Modèles", "", templateList(JSONArray(text("GET", "/api/templates")))))
    }

    private fun templateList(array: JSONArray?): List<Template> {
        if (array == null) return emptyList()
        return (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            Template(
                o.optString("name"), o.optString("label"), o.optString("description"),
                if (o.isNull("color")) null else o.optString("color").takeIf { it.isNotBlank() },
            )
        }
    }

    /** PDF du brouillon (non enregistré) avec le template choisi. */
    suspend fun pdf(projectId: Long, template: String, draft: JSONObject): Pdf = withContext(Dispatchers.IO) {
        val connection = open("POST", "/api/projects/$projectId/render/$template/pdf", draft.toString().toByteArray(), JSON)
        try {
            val status = connection.responseCode
            if (status >= 400) throw apiError(status, connection.errorStream?.readBytes())
            val disposition = connection.getHeaderField("Content-Disposition").orEmpty()
            val filename = Regex("filename\\*=UTF-8''([^;]+)").find(disposition)?.groupValues?.get(1)
                ?.let { java.net.URLDecoder.decode(it, "UTF-8") }
                ?: Regex("filename=\"([^\"]+)\"").find(disposition)?.groupValues?.get(1)
                ?: "CV_$template.pdf"
            Pdf(filename, connection.inputStream.readBytes())
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun text(method: String, path: String, body: ByteArray? = null, type: String? = null): String =
        String(call(method, path, body, type).second, Charsets.UTF_8)

    private suspend fun call(
        method: String, path: String, body: ByteArray? = null, type: String? = null,
    ): Pair<Int, ByteArray> = withContext(Dispatchers.IO) {
        val connection = open(method, path, body, type)
        try {
            val status = connection.responseCode
            if (status >= 400) {
                if (status == 401 && path == "/api/auth/login") return@withContext status to ByteArray(0)
                throw apiError(status, connection.errorStream?.readBytes())
            }
            status to (if (status == 204) ByteArray(0) else connection.inputStream.readBytes())
        } finally {
            connection.disconnect()
        }
    }

    private fun open(method: String, path: String, body: ByteArray?, type: String?): HttpURLConnection {
        val connection = try {
            URL(base + path).openConnection() as HttpURLConnection
        } catch (e: Exception) {
            throw ApiException(0, "Adresse du serveur invalide : $base")
        }
        connection.requestMethod = method
        connection.connectTimeout = 10_000
        connection.readTimeout = 120_000 // la génération d'un PDF peut prendre du temps sur la VM
        connection.setRequestProperty("Accept", "application/json, application/pdf, */*")
        if (body != null) {
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", type ?: JSON)
            try {
                connection.outputStream.use { it.write(body) }
            } catch (e: java.io.IOException) {
                throw unreachable(e)
            }
        } else {
            try {
                connection.connect()
            } catch (e: java.io.IOException) {
                throw unreachable(e)
            }
        }
        return connection
    }

    private fun unreachable(e: Exception) = ApiException(
        0,
        "Serveur injoignable. Vérifiez la connexion Internet du téléphone.\n${e.message ?: ""}",
    )

    private fun apiError(status: Int, body: ByteArray?): ApiException {
        if (status == 401) return ApiException(401, "Session expirée : reconnectez-vous")
        val json = body?.let { runCatching { JSONObject(String(it, Charsets.UTF_8)) }.getOrNull() }
        val detail = json?.optString("detail")?.takeIf { it.isNotBlank() }
            ?: when (status) {
                503 -> "Génération PDF indisponible (Gotenberg ne répond pas)"
                else -> "Erreur $status"
            }
        val errors = json?.optJSONArray("errors")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()
        return ApiException(status, detail, errors)
    }

    private companion object {
        const val JSON = "application/json; charset=utf-8"
    }
}
