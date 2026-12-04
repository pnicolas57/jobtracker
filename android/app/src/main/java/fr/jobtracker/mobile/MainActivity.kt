package fr.jobtracker.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

private val Grenat = Color(0xFF7B1E3A)

private val Colors = lightColorScheme(
    primary = Grenat,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF6E3E8),
    onPrimaryContainer = Color(0xFF3B0A1A),
    secondary = Color(0xFF8C5A66),
)

class MainActivity : ComponentActivity() {

    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = Colors) {
                Surface(Modifier.fillMaxSize()) { App(vm) }
            }
        }
    }
}

@Composable
private fun App(vm: AppViewModel) {
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm.message) {
        val text = vm.message ?: return@LaunchedEffect
        snackbar.showSnackbar(text)
        vm.message = null
    }
    when (val screen = vm.screen) {
        Screen.Login -> LoginScreen(vm, snackbar)
        Screen.Projects -> ProjectsScreen(vm, snackbar)
        is Screen.Editor -> EditorScreen(vm, screen.project, snackbar)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Bar(title: String, onBack: (() -> Unit)? = null, actions: @Composable () -> Unit = {}) {
    TopAppBar(
        title = { Text(title, maxLines = 1) },
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour") }
            }
        },
        actions = { actions() },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Grenat,
            titleContentColor = Color.White,
            navigationIconContentColor = Color.White,
            actionIconContentColor = Color.White,
        ),
    )
}

// ---------------------------------------------------------------- Connexion

@Composable
private fun LoginScreen(vm: AppViewModel, snackbar: SnackbarHostState) {
    Scaffold(topBar = { Bar("Job Tracker — CV") }, snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        Column(
            Modifier.padding(padding).padding(24.dp).fillMaxSize().imePadding().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Connexion", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(
                value = vm.username, onValueChange = { vm.username = it },
                label = { Text("Identifiant") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = vm.password, onValueChange = { vm.password = it },
                label = { Text("Mot de passe") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = vm::login,
                enabled = !vm.busy && vm.username.isNotBlank() && vm.password.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (vm.busy) CircularProgressIndicator(Modifier.width(20.dp).height(20.dp), color = Color.White, strokeWidth = 2.dp)
                else Text("Se connecter")
            }
        }
    }
}

// ---------------------------------------------------------------- Projets

@Composable
private fun ProjectsScreen(vm: AppViewModel, snackbar: SnackbarHostState) {
    var confirmLogout by remember { mutableStateOf(false) }
    BackHandler { confirmLogout = true }
    Scaffold(
        topBar = {
            Bar("Mes CV", actions = {
                IconButton(onClick = vm::refresh) { Icon(Icons.Filled.Refresh, contentDescription = "Actualiser") }
                TextButton(onClick = { confirmLogout = true }) { Text("Déconnexion", color = Color.White) }
            })
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (vm.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            val withCv = vm.projects.filter { it.hasContent }
            if (withCv.isEmpty() && !vm.busy) {
                Text("Aucun CV importé. L'import se fait depuis l'application web.", Modifier.padding(24.dp))
            }
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(withCv, key = { it.id }) { project ->
                    Card(Modifier.fillMaxWidth().clickable(enabled = !vm.busy) { vm.open(project) }) {
                        Column(Modifier.padding(16.dp)) {
                            Text(project.name, style = MaterialTheme.typography.titleMedium)
                            val details = listOfNotNull(
                                project.owner,
                                if (project.versionCount > 0) "${project.versionCount} version(s)" else null,
                            )
                            if (details.isNotEmpty()) {
                                Text(details.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("Se déconnecter ?") },
            confirmButton = { TextButton(onClick = { confirmLogout = false; vm.logout() }) { Text("Déconnexion") } },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("Annuler") } },
        )
    }
}

// ---------------------------------------------------------------- Éditeur

@Composable
private fun EditorScreen(vm: AppViewModel, project: Project, snackbar: SnackbarHostState) {
    val draft = vm.draft ?: return
    var confirmLeave by remember { mutableStateOf(false) }
    var showErrors by remember { mutableStateOf(false) }
    LaunchedEffect(vm.errors) { if (vm.errors.isNotEmpty()) showErrors = true }
    BackHandler { confirmLeave = true }

    Scaffold(
        topBar = {
            Bar(project.name, onBack = { confirmLeave = true }, actions = {
                if (vm.lastPdf != null) {
                    IconButton(onClick = vm::sharePdf) { Icon(Icons.Filled.Share, contentDescription = "Partager le PDF") }
                }
            })
        },
        bottomBar = { EditorActions(vm) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize().imePadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                if (vm.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (draft.owner.isNotBlank()) Text(draft.owner, style = MaterialTheme.typography.titleLarge)
            }
            item { Section("En-tête") }
            item {
                OutlinedTextField(
                    value = draft.headline, onValueChange = { draft.headline = it },
                    label = { Text("Titre") }, modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                OutlinedTextField(
                    value = draft.summary, onValueChange = { draft.summary = it },
                    label = { Text("Accroche (**gras** possible)") }, minLines = 4, modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                OutlinedTextField(
                    value = draft.availability, onValueChange = { draft.availability = it },
                    label = { Text("Disponibilité") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
            }

            if (draft.experiences.isNotEmpty()) item { Section("Expériences") }
            draft.experiences.forEach { exp ->
                item {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(vertical = 4.dp)) {
                            ToggleRow(exp.toggle, bold = true)
                            if (exp.toggle.visible) {
                                exp.items.forEach { ToggleRow(it, indent = true) }
                            }
                        }
                    }
                }
            }

            if (draft.skillCategories.isNotEmpty()) item { Section("Compétences") }
            items(draft.skillCategories) { ToggleRow(it) }

            if (draft.languages.isNotEmpty()) item { Section("Langues") }
            items(draft.languages) { ToggleRow(it) }

            if (draft.educations.isNotEmpty()) item { Section("Formations") }
            items(draft.educations) { ToggleRow(it) }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text("Quitter ce CV ?") },
            text = { Text("Les modifications non enregistrées seront perdues.") },
            confirmButton = { TextButton(onClick = { confirmLeave = false; vm.closeEditor() }) { Text("Quitter") } },
            dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text("Rester") } },
        )
    }
    if (showErrors) {
        AlertDialog(
            onDismissRequest = { showErrors = false },
            title = { Text("CV invalide") },
            text = { Text(vm.errors.joinToString("\n") { "• $it" }) },
            confirmButton = { TextButton(onClick = { showErrors = false; vm.errors = emptyList() }) { Text("OK") } },
        )
    }
}

@Composable
private fun EditorActions(vm: AppViewModel) {
    var picker by remember { mutableStateOf(false) }
    Surface(tonalElevation = 3.dp, shadowElevation = 8.dp) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val current = vm.templates.firstOrNull { it.name == vm.template }
            OutlinedButton(onClick = { picker = true }, enabled = vm.templateGroups.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
                ColorDot(current?.color)
                Spacer(Modifier.width(8.dp))
                Text("Modèle : " + (current?.label ?: vm.template), Modifier.weight(1f), maxLines = 1)
                Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = vm::save, enabled = !vm.busy, modifier = Modifier.weight(1f)) { Text("Enregistrer") }
                Button(onClick = vm::generatePdf, enabled = !vm.busy && vm.template.isNotBlank(), modifier = Modifier.weight(1f)) {
                    Text("Générer le PDF")
                }
            }
        }
    }
    if (picker) {
        TemplatePicker(vm.templateGroups, vm.template, onDismiss = { picker = false }) {
            vm.chooseTemplate(it)
            picker = false
        }
    }
}

/** Choix du modèle : arbre des thèmes (le thème du modèle actuel est ouvert), comme dans l'appli web. */
@Composable
private fun TemplatePicker(groups: List<TemplateGroup>, selected: String, onDismiss: () -> Unit, onSelect: (String) -> Unit) {
    val single = groups.size == 1
    var open by remember {
        mutableStateOf(setOfNotNull(groups.firstOrNull { g -> g.templates.any { it.name == selected } }?.id))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choisir un modèle") },
        text = {
            LazyColumn {
                groups.forEach { group ->
                    val expanded = single || group.id in open
                    if (!single) {
                        item(key = "g-" + group.id) {
                            Row(
                                Modifier.fillMaxWidth()
                                    .clickable { open = if (expanded) open - group.id else open + group.id }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(group.label, style = MaterialTheme.typography.titleSmall, color = Grenat, fontWeight = FontWeight.Bold)
                                    if (group.description.isNotBlank()) {
                                        Text(group.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                                    }
                                }
                                Text("${group.templates.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Icon(
                                    if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                    contentDescription = if (expanded) "Replier" else "Déplier",
                                )
                            }
                            HorizontalDivider()
                        }
                    }
                    if (expanded) {
                        items(group.templates, key = { "t-" + it.name }) { t ->
                            val isSelected = t.name == selected
                            Row(
                                Modifier.fillMaxWidth()
                                    .clickable { onSelect(t.name) }
                                    .padding(start = if (single) 0.dp else 12.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ColorDot(t.color)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(t.label, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal)
                                    if (t.description.isNotBlank()) {
                                        Text(t.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                                    }
                                }
                                if (isSelected) Icon(Icons.Filled.Check, contentDescription = "Modèle actuel", tint = Grenat)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fermer") } },
    )
}

/** Pastille de la couleur principale du modèle (champ « color » de l'API). */
@Composable
private fun ColorDot(hex: String?) {
    val color = remember(hex) {
        // #abc → #aabbcc (parseColor n'accepte pas la forme courte)
        val full = if (hex != null && hex.length == 4) "#" + hex.drop(1).map { "$it$it" }.joinToString("") else hex
        runCatching { Color(android.graphics.Color.parseColor(full)) }.getOrDefault(Color.LightGray)
    }
    Box(Modifier.size(16.dp).clip(CircleShape).background(color))
}

@Composable
private fun Section(title: String) {
    Column(Modifier.padding(top = 16.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = Grenat, fontWeight = FontWeight.Bold)
        HorizontalDivider(color = Grenat.copy(alpha = 0.3f))
    }
}

@Composable
private fun ToggleRow(toggle: Toggle, bold: Boolean = false, indent: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().clickable { toggle.visible = !toggle.visible }
            .padding(start = if (indent) 24.dp else 0.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = toggle.visible, onCheckedChange = { toggle.visible = it })
        Column(Modifier.weight(1f)) {
            val color = if (toggle.visible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            Text(
                toggle.label,
                style = if (indent) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
                color = color,
            )
            if (toggle.detail.isNotBlank()) {
                Text(toggle.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            }
        }
    }
}
