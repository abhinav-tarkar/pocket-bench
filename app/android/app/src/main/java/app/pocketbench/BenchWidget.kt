package app.pocketbench

import android.content.Context
import android.content.Intent
import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.RowScope
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONException
import org.json.JSONObject

private val Context.news by preferencesDataStore(name = "widget")
private val LAST = stringPreferencesKey("last")
private val MADE = longPreferencesKey("made")
private val LOOKED = longPreferencesKey("looked")

/** Called by the page when a tool opens or a file is saved. It stores two short values and redraws: no page, worker or AI is started. */
object WidgetNews {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @JvmStatic
    fun push(context: Context, json: String) {
        val o = try { JSONObject(json) } catch (e: JSONException) { return }
        scope.launch {
            context.news.edit {
                it[LAST] = o.optString("last", "").take(60)
                it[MADE] = o.optLong("made", 0L)
            }
            BenchGlance().updateAll(context)
        }
    }

    suspend fun look(context: Context) {
        context.news.edit { it[LOOKED] = System.currentTimeMillis() }
        BenchGlance().updateAll(context)
    }

    suspend fun now(context: Context): Preferences = context.news.data.first()

    fun flow(context: Context) = context.news.data
}

private class Tool(val id: String, val name: String, val icon: Int)

private val TOOLS = listOf(
    Tool("image-text", "Read text", R.drawable.i_text),
    Tool("remove-background", "Cut out", R.drawable.i_cut),
    Tool("images-to-pdf", "Photo to PDF", R.drawable.i_pdf),
    Tool("qr-read", "Scan QR", R.drawable.i_qr),
)

private val SMALL = DpSize(110.dp, 50.dp)
private val WIDE = DpSize(230.dp, 50.dp)
private val MEDIUM = DpSize(230.dp, 105.dp)
private val TALL = DpSize(230.dp, 150.dp)

class BenchGlance : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(SMALL, WIDE, MEDIUM, TALL))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val start = WidgetNews.now(context)
        provideContent {
            val news by WidgetNews.flow(context).collectAsState(start)
            GlanceTheme { Bench(news) }
        }
    }
}

@Composable
private fun Bench(news: Preferences) {
    val context = LocalContext.current
    val size = LocalSize.current
    val ink = GlanceTheme.colors.onSurface
    Column(modifier = GlanceModifier.fillMaxSize().appWidgetBackground().background(GlanceTheme.colors.widgetBackground).cornerRadius(22.dp).padding(12.dp)) {
        if (size.height >= MEDIUM.height) {
            Row(modifier = GlanceModifier.fillMaxWidth().height(32.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Pocket Bench", modifier = GlanceModifier.defaultWeight().clickable(actionStartActivity(home(context))),
                    style = TextStyle(color = ink, fontSize = 15.sp, fontWeight = FontWeight.Bold), maxLines = 1,
                )
                Image(
                    provider = ImageProvider(R.drawable.i_refresh), contentDescription = "Refresh",
                    modifier = GlanceModifier.width(40.dp).height(32.dp).padding(horizontal = 8.dp, vertical = 4.dp).clickable(actionRunCallback<Refresh>()),
                    colorFilter = ColorFilter.tint(GlanceTheme.colors.primary),
                )
            }
        }
        Row(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
            val shown = if (size.width >= WIDE.width) TOOLS else TOOLS.take(2)
            shown.forEachIndexed { i, t ->
                if (i > 0) Spacer(GlanceModifier.width(6.dp))
                ToolButton(t, context)
            }
        }
        if (size.height >= TALL.height) {
            val last = news[LAST].orEmpty()
            val made = news[MADE] ?: 0L
            val room = Formatter.formatShortFileSize(context, context.filesDir.usableSpace)
            Spacer(GlanceModifier.height(6.dp))
            Text(
                text = if (last.isEmpty()) "Pick a tool to start" else "Last used: $last" + if (made > 0) " · $made ${if (made == 1L) "file" else "files"} saved" else "",
                style = TextStyle(color = ink, fontSize = 13.sp), maxLines = 1,
            )
            Text(text = "AI tools built in · $room free", style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp), maxLines = 1)
        }
    }
}

@Composable
private fun RowScope.ToolButton(t: Tool, context: Context) {
    Column(
        modifier = GlanceModifier.defaultWeight().fillMaxHeight().background(GlanceTheme.colors.secondaryContainer).cornerRadius(14.dp).padding(4.dp)
            .semantics { contentDescription = t.name }.clickable(actionStartActivity(Links.tool(context, t.id))),
        verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            provider = ImageProvider(t.icon), contentDescription = null, modifier = GlanceModifier.size(24.dp),
            colorFilter = ColorFilter.tint(GlanceTheme.colors.onSecondaryContainer),
        )
        Text(text = t.name, style = TextStyle(color = GlanceTheme.colors.onSecondaryContainer, fontSize = 12.sp, textAlign = TextAlign.Center), maxLines = 2)
    }
}

private fun home(c: Context) = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(c, "app.pocketbench.MainActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

/** The refresh button: only the free space is read again. */
class Refresh : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) = WidgetNews.look(context)
}

/** The same class name as in the light app, so a widget already on the home screen stays there after an update. */
class BenchWidget : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BenchGlance()
}
