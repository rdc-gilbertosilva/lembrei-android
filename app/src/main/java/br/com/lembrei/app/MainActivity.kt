package br.com.lembrei.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject

private val Ink = Color(0xFF172033)
private val Blue = Color(0xFF315BE8)
private val Canvas = Color(0xFFF5F6FA)

data class ReminderTask(val id: Long, val title: String, val done: Boolean = false)

class MainActivity : ComponentActivity() {
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NotificationHelper.createChannel(this)

        val requested = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) requested += Manifest.permission.POST_NOTIFICATIONS
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requested += Manifest.permission.ACCESS_FINE_LOCATION
        }
        if (requested.isNotEmpty()) permissionLauncher.launch(requested.toTypedArray())

        setContent { LembreiApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LembreiApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var tasks by remember { mutableStateOf(loadTasks(context)) }
    var input by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf("Todas") }
    val tabs = listOf("Todas", "Hoje", "Próximas", "Atrasadas", "Concluídas")
    val shown = if (tab == "Concluídas") tasks.filter { it.done } else tasks.filter { !it.done }

    fun save(next: List<ReminderTask>) {
        tasks = next
        saveTasks(context, next)
    }

    MaterialTheme(colorScheme = lightColorScheme(primary = Blue, background = Canvas, surface = Color.White)) {
        Scaffold(
            containerColor = Canvas,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("Lembrei", fontWeight = FontWeight.Bold, color = Ink)
                            Text("Seu dia, mais leve.", style = MaterialTheme.typography.labelMedium, color = Color.Gray)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Canvas)
                )
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 20.dp)) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFE9EEFF))
                ) {
                    Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Não deixe para depois", fontWeight = FontWeight.Bold, color = Ink)
                            Spacer(Modifier.height(4.dp))
                            Text("Anote agora. O Lembrei ajuda você a cuidar do resto.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF58627A))
                        }
                        Icon(Icons.Default.Place, contentDescription = null, tint = Blue, modifier = Modifier.size(32.dp))
                    }
                }

                Spacer(Modifier.height(18.dp))
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("O que você precisa lembrar?") },
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = {
                            if (input.isNotBlank()) {
                                save(tasks + ReminderTask(System.currentTimeMillis(), input.trim()))
                                input = ""
                            }
                        }) {
                            Icon(Icons.Default.Add, contentDescription = "Adicionar tarefa", tint = Blue)
                        }
                    }
                )

                Spacer(Modifier.height(14.dp))
                ScrollableTabRow(
                    selectedTabIndex = tabs.indexOf(tab),
                    edgePadding = 0.dp,
                    containerColor = Canvas,
                    divider = {}
                ) {
                    tabs.forEach { item ->
                        Tab(selected = tab == item, onClick = { tab = item }, text = { Text(item, maxLines = 1) })
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text(if (tab == "Concluídas") "Concluídas" else "Suas tarefas", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Ink)
                Spacer(Modifier.height(8.dp))

                if (shown.isEmpty()) {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text("Tudo em dia por aqui.", color = Color.Gray)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(shown, key = { it.id }) { task ->
                            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                                Row(
                                    Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = { save(tasks.map { if (it.id == task.id) it.copy(done = !it.done) else it }) },
                                        modifier = Modifier.size(40.dp).background(if (task.done) Blue else Canvas, CircleShape)
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = "Concluir tarefa", tint = if (task.done) Color.White else Blue)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Text(task.title, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold, color = Ink)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun loadTasks(context: android.content.Context): List<ReminderTask> {
    val raw = context.getSharedPreferences("lembrei", 0).getString("tasks", "[]") ?: "[]"
    return try {
        val array = JSONArray(raw)
        (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            ReminderTask(item.getLong("id"), item.getString("title"), item.getBoolean("done"))
        }
    } catch (_: Exception) { emptyList() }
}

private fun saveTasks(context: android.content.Context, tasks: List<ReminderTask>) {
    val array = JSONArray()
    tasks.forEach { task ->
        array.put(JSONObject().put("id", task.id).put("title", task.title).put("done", task.done))
    }
    context.getSharedPreferences("lembrei", 0).edit().putString("tasks", array.toString()).apply()
}
