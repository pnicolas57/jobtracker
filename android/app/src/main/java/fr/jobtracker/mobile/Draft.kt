package fr.jobtracker.mobile

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

/** Élément affichable ou masqué (case « Visible » du cv.json ; absent = visible). */
class Toggle(val label: String, val detail: String, visible: Boolean) {
    var visible by mutableStateOf(visible)
}

class ExperienceDraft(val toggle: Toggle, val items: List<Toggle>)

/**
 * Brouillon modifiable sur le téléphone : titre, accroche, disponibilité et cases « Visible ».
 * Le reste du cv.json est conservé tel quel : [toJson] repart du document d'origine.
 */
class Draft(private val original: JSONObject) {

    private val profile = original.optJSONObject("profile") ?: JSONObject()

    var headline by mutableStateOf(profile.optString("headline"))
    var summary by mutableStateOf(profile.optString("summary"))
    var availability by mutableStateOf(profile.optString("availability"))

    val skillCategories: List<Toggle> = list("skillCategories") { o ->
        val skills = o.optJSONArray("skills")
        val names = if (skills == null) "" else (0 until skills.length()).joinToString(", ") { skills.optString(it) }
        Toggle(o.optString("name"), names, o.visible())
    }

    val languages: List<Toggle> = list("languages") { o ->
        Toggle(o.optString("name"), listOf(o.optString("level"), o.optString("cefr")).filter { it.isNotBlank() }.joinToString(" · "), o.visible())
    }

    val experiences: List<ExperienceDraft> = list("experiences") { o ->
        val period = o.optString("start") + " → " + (if (o.isNull("end") || o.optString("end").isBlank()) "aujourd'hui" else o.optString("end"))
        val items = o.optJSONArray("items")
        ExperienceDraft(
            Toggle(o.optString("jobTitle"), listOf(o.optString("company"), period).filter { it.isNotBlank() }.joinToString(" · "), o.visible()),
            if (items == null) emptyList() else (0 until items.length()).map { i ->
                val item = items.getJSONObject(i)
                Toggle(item.optString("text").replace("**", ""), "", item.visible())
            },
        )
    }

    val educations: List<Toggle> = list("educations") { o ->
        Toggle(o.optString("title"), listOf(o.optString("institution"), o.optString("date")).filter { it.isNotBlank() }.joinToString(" · "), o.visible())
    }

    val owner: String = original.optJSONObject("person")?.let { "${it.optString("firstName")} ${it.optString("lastName")}".trim() }.orEmpty()

    /** cv.json complet avec les modifications du brouillon. */
    fun toJson(): JSONObject {
        val json = JSONObject(original.toString())
        val p = json.optJSONObject("profile") ?: JSONObject().also { json.put("profile", it) }
        p.putText("headline", headline)
        p.putText("summary", summary)
        p.putText("availability", availability)
        apply(json.optJSONArray("skillCategories"), skillCategories)
        apply(json.optJSONArray("languages"), languages)
        apply(json.optJSONArray("experiences"), experiences.map { it.toggle })
        apply(json.optJSONArray("educations"), educations)
        val array = json.optJSONArray("experiences")
        experiences.forEachIndexed { i, exp -> apply(array?.optJSONObject(i)?.optJSONArray("items"), exp.items) }
        return json
    }

    private fun <T> list(key: String, map: (JSONObject) -> T): List<T> {
        val array = original.optJSONArray(key) ?: return emptyList()
        return (0 until array.length()).map { map(array.getJSONObject(it)) }
    }

    private fun apply(array: JSONArray?, toggles: List<Toggle>) {
        if (array == null) return
        toggles.forEachIndexed { i, t -> array.optJSONObject(i)?.put("visible", t.visible) }
    }

    private fun JSONObject.putText(key: String, value: String) {
        if (value.isBlank()) remove(key) else put(key, value.trim())
    }

    private fun JSONObject.visible() = !has("visible") || isNull("visible") || optBoolean("visible", true)
}
