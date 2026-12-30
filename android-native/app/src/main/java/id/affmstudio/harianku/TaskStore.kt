package id.affmstudio.harianku

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class HariankuTask(
    val id: Long,
    val title: String,
    val completed: Boolean = false
)

object TaskStore {
    private const val PREFS = "harianku_local"
    private const val KEY_TASKS = "tasks"

    fun load(context: Context): List<HariankuTask> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_TASKS, "[]") ?: "[]"
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    add(
                        HariankuTask(
                            id = item.optLong("id"),
                            title = item.optString("title"),
                            completed = item.optBoolean("completed")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun save(context: Context, tasks: List<HariankuTask>) {
        val array = JSONArray()
        tasks.forEach { task ->
            array.put(
                JSONObject()
                    .put("id", task.id)
                    .put("title", task.title)
                    .put("completed", task.completed)
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TASKS, array.toString())
            .apply()
    }
}
