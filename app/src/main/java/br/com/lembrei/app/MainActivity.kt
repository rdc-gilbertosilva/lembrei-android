package br.com.lembrei.app

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.app.AlarmManager
import android.provider.Settings
import android.net.Uri
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val InterFamily = FontFamily(Font(R.font.inter))
private val LembreiTypography = Typography().let { t ->
    t.copy(
        displayLarge=t.displayLarge.copy(fontFamily=InterFamily),
        displayMedium=t.displayMedium.copy(fontFamily=InterFamily),
        displaySmall=t.displaySmall.copy(fontFamily=InterFamily),
        headlineLarge=t.headlineLarge.copy(fontFamily=InterFamily),
        headlineMedium=t.headlineMedium.copy(fontFamily=InterFamily),
        headlineSmall=t.headlineSmall.copy(fontFamily=InterFamily),
        titleLarge=t.titleLarge.copy(fontFamily=InterFamily),
        titleMedium=t.titleMedium.copy(fontFamily=InterFamily),
        titleSmall=t.titleSmall.copy(fontFamily=InterFamily),
        bodyLarge=t.bodyLarge.copy(fontFamily=InterFamily),
        bodyMedium=t.bodyMedium.copy(fontFamily=InterFamily),
        bodySmall=t.bodySmall.copy(fontFamily=InterFamily),
        labelLarge=t.labelLarge.copy(fontFamily=InterFamily),
        labelMedium=t.labelMedium.copy(fontFamily=InterFamily),
        labelSmall=t.labelSmall.copy(fontFamily=InterFamily)
    )
}
private data class LembreiPalette(val ink: Color, val primary: Color, val canvas: Color, val muted: Color, val card: Color, val soft: Color, val onAccent: Color)
private val LocalLembreiPalette = compositionLocalOf { LembreiPalette(Color(0xFF1F1130), Color(0xFF4A0D7A), Color(0xFFF4F1FF), Color(0xFF766B82), Color.White, Color(0xFFEDE5FA), Color(0xFF1F1130)) }
private val Ink: Color @Composable get() = LocalLembreiPalette.current.ink
private val Blue: Color @Composable get() = LocalLembreiPalette.current.primary
private val Canvas: Color @Composable get() = LocalLembreiPalette.current.canvas
private val Muted: Color @Composable get() = LocalLembreiPalette.current.muted

enum class TaskCategory(val label: String, val emoji: String) {
    GENERAL("Geral", "📌"), SHOPPING("Compras", "🛒"), PHARMACY("Farmácia", "💊"),
    HOME("Casa", "🏠"), WORK("Trabalho", "💼"), HEALTH("Saúde", "❤️"),
    FINANCE("Financeiro", "💳"), PERSONAL("Pessoal", "👤"), ERRANDS("Rua", "🚗")
}
enum class TaskPriority(val label: String) { LOW("Baixa"), NORMAL("Normal"), HIGH("Alta") }
enum class Recurrence(val label: String) { NONE("Não repetir"), DAILY("Diariamente"), WEEKLY("Semanalmente"), MONTHLY("Mensalmente") }

data class ReminderTask(
    val id: Long,
    val title: String,
    val category: TaskCategory = TaskCategory.GENERAL,
    val priority: TaskPriority = TaskPriority.NORMAL,
    val dueAt: Long? = null,
    val recurrence: Recurrence = Recurrence.NONE,
    val place: String = "",
    val isShoppingItem: Boolean = false,
    val done: Boolean = false
)

data class ParsedTask(
    val title: String,
    val category: TaskCategory,
    val priority: TaskPriority,
    val dueAt: Long?,
    val recurrence: Recurrence,
    val isShoppingItem: Boolean,
    val place: String
)

class MainActivity : ComponentActivity() {
    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NotificationHelper.createChannel(this)
        val requested = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) requested += Manifest.permission.POST_NOTIFICATIONS
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) requested += Manifest.permission.ACCESS_FINE_LOCATION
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
    var selectedTab by remember { mutableStateOf("Todas") }
    var draft by remember { mutableStateOf<ParsedTask?>(null) }
    var editingId by remember { mutableStateOf<Long?>(null) }
    var pendingDeleteId by remember { mutableStateOf<Long?>(null) }
    var testNotificationResult by remember { mutableStateOf<String?>(null) }
    val tabs = listOf("Todas", "Hoje", "Próximas", "Atrasadas", "Concluídas")
    val today = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY,0); set(Calendar.MINUTE,0); set(Calendar.SECOND,0); set(Calendar.MILLISECOND,0) }.timeInMillis
    val tomorrow = today + 24L*60*60*1000
    val visible = when(selectedTab) {
        "Hoje" -> tasks.filter { !it.done && it.dueAt != null && it.dueAt in today until tomorrow }
        "Próximas" -> tasks.filter { !it.done && (it.dueAt == null || it.dueAt >= tomorrow) }
        "Atrasadas" -> tasks.filter { !it.done && it.dueAt != null && it.dueAt < today }
        "Concluídas" -> tasks.filter { it.done }
        else -> tasks.filter { !it.done }
    }
    fun save(next: List<ReminderTask>) { tasks = next; saveTasks(context,next); NotificationHelper.syncReminders(context,next) }
    LaunchedEffect(Unit) { NotificationHelper.syncReminders(context, tasks) }
    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) { input = spoken; draft = parseTask(spoken) }
    }

    val dark = isSystemInDarkTheme()
    val palette = if (dark) LembreiPalette(Color(0xFFF8F5FF), Color(0xFFC8FF57), Color(0xFF160D20), Color(0xFFC8BDD4), Color(0xFF251632), Color(0xFF352044), Color(0xFF1F1130))
    else LembreiPalette(Color(0xFF1F1130), Color(0xFF4A0D7A), Color(0xFFF4F1FF), Color(0xFF766B82), Color.White, Color(0xFFEDE5FA), Color(0xFF1F1130))
    MaterialTheme(
        colorScheme = if (dark) darkColorScheme(primary=palette.primary, onPrimary=palette.onAccent, background=palette.canvas, surface=palette.card, onSurface=palette.ink, secondary=palette.primary, onSecondary=palette.onAccent, secondaryContainer=palette.soft, onSecondaryContainer=palette.ink, surfaceVariant=palette.soft, onSurfaceVariant=palette.muted, outline=palette.muted) else lightColorScheme(primary=palette.primary, onPrimary=palette.onAccent, background=palette.canvas, surface=palette.card, onSurface=palette.ink, secondary=palette.primary, onSecondary=Color.White, secondaryContainer=palette.soft, onSecondaryContainer=palette.ink, surfaceVariant=palette.soft, onSurfaceVariant=palette.muted, outline=palette.muted),
        typography = LembreiTypography
    ) {
      CompositionLocalProvider(LocalLembreiPalette provides palette) {
        Scaffold(containerColor=Canvas, topBar={
            TopAppBar(title={ Column {
                Text("Lembrei",fontWeight=FontWeight.Medium,color=Ink)
                Text("Seu dia, mais leve.",style=MaterialTheme.typography.labelMedium,color=Muted)
            } },colors=TopAppBarDefaults.topAppBarColors(containerColor=Canvas))
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(horizontal=18.dp)) {
                Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(22.dp),colors=CardDefaults.cardColors(containerColor=LocalLembreiPalette.current.soft)) {
                    Row(Modifier.padding(18.dp),verticalAlignment=Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Não deixe para depois",fontWeight=FontWeight.Bold,color=Ink)
                            Spacer(Modifier.height(4.dp))
                            Text("Fale ou escreva. Eu organizo com você.",style=MaterialTheme.typography.bodySmall,color=Muted)
                        }
                        Icon(Icons.Default.Place,null,tint=Blue,modifier=Modifier.size(30.dp))
                    }
                }
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value=input,onValueChange={input=it; draft=null},modifier=Modifier.fillMaxWidth(),
                    placeholder={Text("Ex.: comprar leite amanhã às 18h")},
                    shape=RoundedCornerShape(16.dp),minLines=1,maxLines=3,
                    trailingIcon={
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            IconButton(onClick={
                                val intent=Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE,"pt-BR")
                                    putExtra(RecognizerIntent.EXTRA_PROMPT,"O que você precisa lembrar?")
                                }
                                try { voiceLauncher.launch(intent) } catch (_:Exception) { }
                            }) { Icon(Icons.Default.Mic,"Falar",tint=Blue) }
                            IconButton(onClick={ if(input.isNotBlank()) draft=parseTask(input) }) { Icon(Icons.Default.Add,"Interpretar tarefa",tint=Blue) }
                        }
                    }
                )
                if(draft!=null) {
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        DraftReview(draft!!, isEditing=editingId!=null, modifier=Modifier.heightIn(max=maxHeight * 0.62f), onUpdate={draft=it}, onCancel={draft=null}, onSave={
                            val d=draft!!
                            val newTask=ReminderTask(editingId ?: System.currentTimeMillis(),d.title,d.category,d.priority,d.dueAt,d.recurrence,d.place,d.isShoppingItem,false)
                            save(if(editingId==null) tasks+newTask else tasks.map { if(it.id==editingId) newTask else it })
                            input="";draft=null;editingId=null
                        })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Card(Modifier.fillMaxWidth(), colors=CardDefaults.cardColors(containerColor=LocalLembreiPalette.current.card)) {
                    Column(Modifier.padding(12.dp), verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        Text("Teste de notificações", color=Ink, style=MaterialTheme.typography.titleSmall)
                        Text("Verifique se o Android permite que o Lembrei envie alertas.", color=Muted, style=MaterialTheme.typography.bodySmall)
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            Button(onClick={
                                val granted = Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED
                                if (!granted) testNotificationResult="Permissão de notificações negada. Ative em Configurações do Android > Aplicativos > Lembrei > Notificações."
                                else { NotificationHelper.showTest(context); testNotificationResult="Solicitação enviada. Veja se a notificação apareceu na barra do Android." }
                            }) { Text("Enviar teste") }
                            Spacer(Modifier.width(10.dp))
                            TextButton(onClick={
                                if(Build.VERSION.SDK_INT>=31) {
                                    val am=context.getSystemService(AlarmManager::class.java)
                                    if(!am.canScheduleExactAlarms()) context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:"+context.packageName)))
                                    else testNotificationResult="Alarmes exatos já estão permitidos."
                                } else testNotificationResult="Este Android não exige acesso especial para alarmes exatos."
                            }) { Text("Ver acesso a alarmes") }
                        }
                        testNotificationResult?.let { Text(it, color=Muted, style=MaterialTheme.typography.bodySmall) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                ScrollableTabRow(selectedTabIndex=tabs.indexOf(selectedTab),edgePadding=0.dp,containerColor=Canvas,divider={}) {
                    tabs.forEach { t ->
                        val count=when(t) {
                            "Hoje"->tasks.count{!it.done&&it.dueAt!=null&&it.dueAt in today until tomorrow}
                            "Atrasadas"->tasks.count{!it.done&&it.dueAt!=null&&it.dueAt<today}
                            "Concluídas"->tasks.count{it.done}
                            else->if(t=="Todas")tasks.count{!it.done}else tasks.count{!it.done&&(it.dueAt==null||it.dueAt>=tomorrow)}
                        }
                        Tab(selected=selectedTab==t,onClick={selectedTab=t},text={Text("$t  $count",maxLines=1)})
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(if(selectedTab=="Concluídas")"Concluídas" else "Suas tarefas",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold,color=Ink)
                Spacer(Modifier.height(8.dp))
                if(visible.isEmpty()) Box(Modifier.fillMaxWidth().weight(1f),contentAlignment=Alignment.Center){Text("Tudo em dia por aqui.",color=Muted)}
                else LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(9.dp),contentPadding=PaddingValues(bottom=24.dp)) {
                    items(visible,key={it.id}) { task ->
                        Card(shape=RoundedCornerShape(16.dp),colors=CardDefaults.cardColors(containerColor=LocalLembreiPalette.current.card)) {
                            Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically) {
                                IconButton(onClick={save(tasks.map{if(it.id==task.id)it.copy(done=!it.done) else it})},modifier=Modifier.size(40.dp).background(if(task.done)Blue else LocalLembreiPalette.current.soft,CircleShape)) {
                                    Icon(Icons.Default.Check,"Concluir",tint=if(task.done)LocalLembreiPalette.current.onAccent else Blue)
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(task.title,fontWeight=FontWeight.Medium,color=Ink)
                                    Text("${task.category.emoji} ${task.category.label}  •  ${task.priority.label}" + (task.dueAt?.let{"  •  ${formatDate(it)}"} ?: "") + if(task.isShoppingItem)"  •  Item" else "",style=MaterialTheme.typography.labelSmall,color=Muted)
                                    if(task.place.isNotBlank()) Text("📍 ${task.place}",style=MaterialTheme.typography.labelSmall,color=Muted)
                                }
                                IconButton(onClick={editingId=task.id;input=task.title;draft=ParsedTask(task.title,task.category,task.priority,task.dueAt,task.recurrence,task.isShoppingItem,task.place)}) { Icon(Icons.Default.Edit,"Editar",tint=Blue) }
                                IconButton(onClick={pendingDeleteId=task.id}) { Icon(Icons.Default.Delete,"Excluir",tint=Muted) }
                            }
                        }
                    }
                }
            }
        }
        if(pendingDeleteId!=null) {
            AlertDialog(onDismissRequest={pendingDeleteId=null}, title={Text("Excluir tarefa?")}, text={Text("Esta ação não poderá ser desfeita.")}, confirmButton={TextButton(onClick={val id=pendingDeleteId;save(tasks.filterNot{it.id==id});pendingDeleteId=null}){Text("Excluir",color=Color(0xFFB3261E))}}, dismissButton={TextButton(onClick={pendingDeleteId=null}){Text("Cancelar")}})
        }
      }
    }
}

@Composable
private fun DraftReview(d:ParsedTask, isEditing:Boolean=false, modifier:Modifier=Modifier, onUpdate:(ParsedTask)->Unit,onCancel:()->Unit,onSave:()->Unit) {
    val context=androidx.compose.ui.platform.LocalContext.current
    var confirmSave by remember { mutableStateOf(false) }
    Card(modifier.fillMaxWidth(),shape=RoundedCornerShape(18.dp),colors=CardDefaults.cardColors(containerColor=LocalLembreiPalette.current.card),elevation=CardDefaults.cardElevation(2.dp)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(14.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("Confira antes de salvar",fontWeight=FontWeight.Bold,color=Ink,modifier=Modifier.weight(1f))
                IconButton(onClick=onCancel){Icon(Icons.Default.Close,"Cancelar")}
            }
            OutlinedTextField(value=d.title,onValueChange={onUpdate(d.copy(title=it))},modifier=Modifier.fillMaxWidth(),label={Text("Tarefa ou item")})
            Text("Categoria",style=MaterialTheme.typography.labelLarge,color=Muted)
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                TaskCategory.values().forEach { c -> FilterChip(selected=d.category==c,onClick={onUpdate(d.copy(category=c))},label={Text(c.label)}, colors=FilterChipDefaults.filterChipColors(selectedContainerColor=Color(0xFFC8FF57), selectedLabelColor=Color(0xFF1F1130), selectedLeadingIconColor=Color(0xFF1F1130), containerColor=LocalLembreiPalette.current.soft, labelColor=LocalLembreiPalette.current.ink)) }
            }
            Text("Prioridade",style=MaterialTheme.typography.labelLarge,color=Muted)
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) { TaskPriority.values().forEach{p->FilterChip(selected=d.priority==p,onClick={onUpdate(d.copy(priority=p))},label={Text(p.label)}, colors=FilterChipDefaults.filterChipColors(selectedContainerColor=Color(0xFFC8FF57), selectedLabelColor=Color(0xFF1F1130), containerColor=LocalLembreiPalette.current.soft, labelColor=LocalLembreiPalette.current.ink))} }
            Row(verticalAlignment=Alignment.CenterVertically) {
                AssistChip(onClick={
                    val now=Calendar.getInstance()
                    DatePickerDialog(context,{_,y,m,day->
                        val cal=Calendar.getInstance().apply { set(y,m,day,9,0,0);set(Calendar.MILLISECOND,0) }
                        TimePickerDialog(context,{_,h,min->cal.set(Calendar.HOUR_OF_DAY,h);cal.set(Calendar.MINUTE,min);onUpdate(d.copy(dueAt=cal.timeInMillis))},9,0,true).show()
                    },now.get(Calendar.YEAR),now.get(Calendar.MONTH),now.get(Calendar.DAY_OF_MONTH)).show()
                },label={Text(d.dueAt?.let{formatDate(it)}?:"Adicionar data/horário")},leadingIcon={Icon(Icons.Default.Schedule,null)})
                if(d.dueAt!=null) TextButton(onClick={onUpdate(d.copy(dueAt=null))}){Text("Remover")}
            }
            Text("Repetição",style=MaterialTheme.typography.labelLarge,color=Muted)
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) { Recurrence.values().forEach{r->FilterChip(selected=d.recurrence==r,onClick={onUpdate(d.copy(recurrence=r))},label={Text(r.label)}, colors=FilterChipDefaults.filterChipColors(selectedContainerColor=Color(0xFFC8FF57), selectedLabelColor=Color(0xFF1F1130), containerColor=LocalLembreiPalette.current.soft, labelColor=LocalLembreiPalette.current.ink))} }
            OutlinedTextField(value=d.place,onValueChange={onUpdate(d.copy(place=it))},modifier=Modifier.fillMaxWidth(),label={Text("Local (opcional)")},singleLine=true)
            Row(verticalAlignment=Alignment.CenterVertically) {
                Checkbox(checked=d.isShoppingItem,onCheckedChange={onUpdate(d.copy(isShoppingItem=it))})
                Text("É um item de lista de compras")
            }
            Button(onClick={if(isEditing) confirmSave=true else onSave()},modifier=Modifier.fillMaxWidth(),enabled=d.title.isNotBlank(),shape=RoundedCornerShape(12.dp)){Text(if(isEditing)"Salvar edição" else "Salvar tarefa")}
            if(confirmSave) AlertDialog(onDismissRequest={confirmSave=false}, title={Text("Salvar alterações?")}, text={Text("Deseja realmente atualizar esta tarefa?")}, confirmButton={TextButton(onClick={confirmSave=false;onSave()}){Text("Salvar")}}, dismissButton={TextButton(onClick={confirmSave=false}){Text("Continuar editando")}})
        }
    }
}

private fun parseTask(raw:String):ParsedTask {
    var title=raw.trim().replace(Regex("\\s+")," ")
    val lower=title.lowercase(Locale("pt","BR"))
    var priority=when { listOf("urgente","prioridade alta","muito importante","o quanto antes").any{lower.contains(it)}->TaskPriority.HIGH; listOf("sem pressa","quando puder").any{lower.contains(it)}->TaskPriority.LOW; else->TaskPriority.NORMAL }
    var recurrence=when { lower.contains("todo dia")||lower.contains("diariamente")||lower.contains("todos os dias")->Recurrence.DAILY; lower.contains("toda semana")||lower.contains("semanalmente")->Recurrence.WEEKLY; lower.contains("todo mês")||lower.contains("mensalmente")->Recurrence.MONTHLY; else->Recurrence.NONE }
    val shopping=listOf("comprar ","compra ","mercado","supermercado","lista de compras").any{lower.contains(it)}
    val category=when {
        listOf("farmácia","remédio","medicamento","drogaria").any{lower.contains(it)}->TaskCategory.PHARMACY
        shopping->TaskCategory.SHOPPING
        listOf("trabalho","reunião","cliente","projeto").any{lower.contains(it)}->TaskCategory.WORK
        listOf("médico","consulta","terapia","exame","saúde").any{lower.contains(it)}->TaskCategory.HEALTH
        listOf("conta","boleto","pagar","banco","pix").any{lower.contains(it)}->TaskCategory.FINANCE
        listOf("casa","limpar","lavar","consertar").any{lower.contains(it)}->TaskCategory.HOME
        listOf("buscar","retirar","passar em","ir ao","ir à").any{lower.contains(it)}->TaskCategory.ERRANDS
        else->TaskCategory.PERSONAL
    }
    val cal=Calendar.getInstance()
    var due:Long?=null
    when {
        lower.contains("depois de amanhã")->cal.add(Calendar.DAY_OF_YEAR,2)
        lower.contains("amanhã")->cal.add(Calendar.DAY_OF_YEAR,1)
        lower.contains("hoje")->Unit
        else->{
            val date=Regex("(\\d{1,2})/(\\d{1,2})(?:/(\\d{2,4}))?").find(lower)
            if(date!=null){val day=date.groupValues[1].toInt();val month=date.groupValues[2].toInt()-1;val year=date.groupValues[3].takeIf{it.isNotBlank()}?.toInt()?.let{if(it<100)2000+it else it}?:cal.get(Calendar.YEAR);cal.set(year,month,day)}
        }
    }
    val time=Regex("(?:às?\\s*)(\\d{1,2})(?::(\\d{2}))?\\s*(h|horas)?").find(lower)
    if(lower.contains("amanhã")||lower.contains("hoje")||lower.contains("depois de amanhã")||due!=null||time!=null){
        if(time!=null){cal.set(Calendar.HOUR_OF_DAY,time.groupValues[1].toInt().coerceIn(0,23));cal.set(Calendar.MINUTE,time.groupValues[2].takeIf{it.isNotBlank()}?.toInt()?:0)}
        else {cal.set(Calendar.HOUR_OF_DAY,9);cal.set(Calendar.MINUTE,0)}
        cal.set(Calendar.SECOND,0);cal.set(Calendar.MILLISECOND,0);due=cal.timeInMillis
    }
    title=title.replace(Regex("(?i)\\b(amanhã|depois de amanhã|hoje|urgente|prioridade alta|muito importante|o quanto antes|sem pressa|quando puder|todo dia|diariamente|todos os dias|toda semana|semanalmente|todo mês|mensalmente|às?\\s*\\d{1,2}(?::\\d{2})?\\s*(?:h|horas)?)\\b"),"").replace(Regex("\\s+")," ").trim().trim(',', '.', '-', ' ')
    if(title.isBlank()) title=raw.trim()
    return ParsedTask(title,category,priority,due,recurrence,shopping,"")
}

private fun formatDate(time:Long):String=SimpleDateFormat("dd/MM 'às' HH:mm",Locale("pt","BR")).format(Date(time))

private fun loadTasks(context:android.content.Context):List<ReminderTask> {
    val raw=context.getSharedPreferences("lembrei",0).getString("tasks","[]")?:"[]"
    return try { val a=JSONArray(raw);(0 until a.length()).map{ i->val o=a.getJSONObject(i);ReminderTask(o.getLong("id"),o.getString("title"),TaskCategory.values().getOrElse(o.optInt("category")){TaskCategory.GENERAL},TaskPriority.values().getOrElse(o.optInt("priority")){TaskPriority.NORMAL},if(o.isNull("dueAt"))null else o.optLong("dueAt"),Recurrence.values().getOrElse(o.optInt("recurrence")){Recurrence.NONE},o.optString("place"),o.optBoolean("shopping"),o.optBoolean("done"))} } catch(_:Exception){emptyList()}
}
private fun saveTasks(context:android.content.Context,tasks:List<ReminderTask>) {
    val a=JSONArray()
    tasks.forEach{t->a.put(JSONObject().put("id",t.id).put("title",t.title).put("category",t.category.ordinal).put("priority",t.priority.ordinal).put("dueAt",t.dueAt?:JSONObject.NULL).put("recurrence",t.recurrence.ordinal).put("place",t.place).put("shopping",t.isShoppingItem).put("done",t.done))}
    context.getSharedPreferences("lembrei",0).edit().putString("tasks",a.toString()).apply()
}
