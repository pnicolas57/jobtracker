package fr.jobtracker.mobile

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

sealed interface Screen {
    data object Login : Screen
    data object Projects : Screen
    data class Editor(val project: Project) : Screen
}

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("jobtracker", Context.MODE_PRIVATE)
    private var api: Api? = null

    var username by mutableStateOf(prefs.getString("username", "") ?: "")
    var password by mutableStateOf("")

    var screen by mutableStateOf<Screen>(Screen.Login)
        private set
    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
    var errors by mutableStateOf<List<String>>(emptyList())

    var projects by mutableStateOf<List<Project>>(emptyList())
        private set
    var templateGroups by mutableStateOf<List<TemplateGroup>>(emptyList())
        private set
    val templates: List<Template> get() = templateGroups.flatMap { it.templates }
    var template by mutableStateOf(prefs.getString("template", "") ?: "")
    var draft by mutableStateOf<Draft?>(null)
        private set
    var lastPdf by mutableStateOf<Uri?>(null)
        private set

    fun login() = action {
        val client = Api(SERVER_URL)
        client.login(username.trim(), password)
        api = client
        password = ""
        prefs.edit().putString("username", username.trim()).apply()
        loadProjects()
        screen = Screen.Projects
    }

    fun logout() {
        val client = api
        api = null
        screen = Screen.Login
        viewModelScope.launch { client?.logout() }
    }

    fun refresh() = action { loadProjects() }

    fun open(project: Project) = action {
        val client = requireApi()
        val json = client.cv(project.id) ?: throw ApiException(204, "Ce projet n'a pas encore de CV (import à faire depuis l'appli web)")
        templateGroups = client.templateGroups() // rechargé à chaque ouverture : nouveaux modèles visibles sans relancer l'appli
        if (templates.none { it.name == template }) template = templates.firstOrNull()?.name ?: ""
        draft = Draft(json)
        lastPdf = null
        screen = Screen.Editor(project)
    }

    fun closeEditor() {
        draft = null
        screen = Screen.Projects
        refresh()
    }

    fun chooseTemplate(name: String) {
        template = name
        prefs.edit().putString("template", name).apply()
    }

    fun save() = action {
        val editor = screen as? Screen.Editor ?: return@action
        val saved = requireApi().saveCv(editor.project.id, draft!!.toJson())
        draft = Draft(saved)
        message = "CV enregistré"
    }

    fun generatePdf() = action {
        val editor = screen as? Screen.Editor ?: return@action
        val pdf = requireApi().pdf(editor.project.id, template, draft!!.toJson())
        val uri = PdfFiles.store(getApplication(), pdf)
        lastPdf = uri
        message = "PDF enregistré dans Téléchargements : ${pdf.filename}"
        PdfFiles.open(getApplication(), uri)
    }

    fun sharePdf() {
        lastPdf?.let { PdfFiles.share(getApplication(), it) }
    }

    private suspend fun loadProjects() {
        projects = requireApi().projects()
    }

    private fun requireApi(): Api = api ?: throw ApiException(401, "Session expirée : reconnectez-vous")

    /** Lance une action réseau : indicateur d'attente, message d'erreur, retour à la connexion si 401. */
    private fun action(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        errors = emptyList()
        viewModelScope.launch {
            try {
                block()
            } catch (e: ApiException) {
                message = e.message
                errors = e.errors
                if (e.status == 401 && screen != Screen.Login) {
                    api = null
                    screen = Screen.Login
                }
            } catch (e: Exception) {
                message = "Erreur : ${e.message ?: e.javaClass.simpleName}"
            } finally {
                busy = false
            }
        }
    }

    companion object {
        /** Adresse du serveur (Caddy + Let's Encrypt sur la VM), la même à la maison et depuis Internet. */
        const val SERVER_URL = "https://pierrenicolas57.freeboxos.fr"
    }
}
