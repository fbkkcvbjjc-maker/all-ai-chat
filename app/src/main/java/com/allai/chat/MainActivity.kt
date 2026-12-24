package com.allai.chat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    App()
                }
            }
        }
    }
}

data class Turn(
    val id: String,
    val question: String,
    val answers: Map<String, String> = emptyMap(),
    val errors: Map<String, String> = emptyMap(),
    val pending: Set<String> = emptySet()
)

@Composable
fun App() {
    val ctx = LocalContext.current
    val store = remember { AgentStore(ctx) }
    var agents by remember { mutableStateOf(store.load()) }
    var tab by remember { mutableStateOf(0) }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primaryContainer)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "شات كل الوكلاء",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { tab = if (tab == 0) 1 else 0 }) {
                Text(if (tab == 0) "الوكلاء" else "الشات")
            }
        }
        if (tab == 0) {
            ChatScreen(agents)
        } else {
            AgentsScreen(agents) { updated ->
                agents = updated
                store.save(updated)
            }
        }
    }
}

@Composable
fun ChatScreen(agents: List<Agent>) {
    val active = agents.filter { it.enabled }
    var turns by remember { mutableStateOf(listOf<Turn>()) }
    var input by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    LaunchedEffect(turns.size) {
        if (turns.isNotEmpty()) {
            listState.animateScrollToItem(turns.size - 1)
        }
    }

    fun send() {
        val text = input.trim()
        if (text.isEmpty() || active.isEmpty()) return
        input = ""
        val prev = turns
        val turnId = System.currentTimeMillis().toString()
        turns = turns + Turn(id = turnId, question = text, pending = active.map { it.id }.toSet())
        active.forEach { a ->
            scope.launch {
                val hist = ArrayList<Pair<String, String>>()
                prev.forEach { t ->
                    hist.add("user" to t.question)
                    t.answers[a.id]?.let { hist.add("assistant" to it) }
                }
                hist.add("user" to text)
                try {
                    val ans = Api.ask(a, hist)
                    turns = turns.map { t ->
                        if (t.id == turnId) t.copy(
                            answers = t.answers + (a.id to ans),
                            pending = t.pending - a.id
                        ) else t
                    }
                } catch (e: Exception) {
                    turns = turns.map { t ->
                        if (t.id == turnId) t.copy(
                            errors = t.errors + (a.id to (e.message ?: "خطأ")),
                            pending = t.pending - a.id
                        ) else t
                    }
                }
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        if (active.isEmpty()) {
            Text(
                "مفيش وكيل مفعّل — افتح «الوكلاء» وأضف وكيل أو فعّل واحد",
                modifier = Modifier.padding(16.dp)
            )
        }
        LazyColumn(
            Modifier
                .weight(1f)
                .fillMaxWidth(),
            state = listState,
            contentPadding = PaddingValues(12.dp)
        ) {
            items(turns, key = { it.id }) { turn ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                ) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                        Text(
                            turn.question,
                            color = Color.White,
                            modifier = Modifier
                                .background(Color(0xFF1E5A8A), RoundedCornerShape(12.dp))
                                .padding(10.dp)
                        )
                    }
                    val shown = active.filter {
                        it.id in turn.answers || it.id in turn.errors || it.id in turn.pending
                    }
                    shown.forEach { a ->
                        Card(
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                        ) {
                            Column(Modifier.padding(10.dp)) {
                                Text(
                                    a.name,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                when {
                                    turn.pending.contains(a.id) -> Text("...")
                                    turn.answers.containsKey(a.id) -> Text(turn.answers[a.id] ?: "")
                                    else -> Text(
                                        "خطأ: " + (turn.errors[a.id] ?: ""),
                                        color = Color(0xFFB00020)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("اكتب رسالتك…") },
                maxLines = 4
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = { send() },
                enabled = input.isNotBlank() && active.isNotEmpty()
            ) {
                Text("إرسال")
            }
        }
    }
}

@Composable
fun AgentsScreen(agents: List<Agent>, onChange: (List<Agent>) -> Unit) {
    var editing by remember { mutableStateOf<Agent?>(null) }
    var showPresets by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "الوكلاء",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = { showPresets = !showPresets }) { Text("قوالب جاهزة") }
            Spacer(Modifier.width(8.dp))
            Button(onClick = {
                editing = Agent("", "", "openai", "", "", "")
            }) { Text("+ وكيل") }
        }

        if (showPresets) {
            Column(Modifier.padding(top = 8.dp)) {
                Text("اختر مزوّدًا لإضافته، وبعدها حط مفتاح API", fontWeight = FontWeight.Bold)
                Presets.all.forEach { p ->
                    Card(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Row(
                            Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(p.name, fontWeight = FontWeight.Bold)
                                Text(p.model + " — " + p.hint, fontSize = 12.sp)
                            }
                            TextButton(onClick = {
                                val a = Agent("", p.name, p.kind, p.baseUrl, "", p.model)
                                editing = a
                                showPresets = false
                            }) { Text("إضافة") }
                        }
                    }
                }
            }
        }

        agents.forEach { a ->
            Card(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp)
            ) {
                Column(Modifier.padding(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(a.name, fontWeight = FontWeight.Bold)
                            Text(a.model + " · " + a.kind, fontSize = 12.sp)
                        }
                        Switch(checked = a.enabled, onCheckedChange = { v ->
                            onChange(agents.map { if (it.id == a.id) it.copy(enabled = v) else it })
                        })
                    }
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { editing = a }) { Text("تعديل") }
                        TextButton(onClick = { onChange(agents.filter { it.id != a.id }) }) { Text("حذف") }
                    }
                }
            }
        }
    }

    val ed = editing
    if (ed != null) {
        EditorDialog(
            initial = ed,
            onDismiss = { editing = null },
            onSave = { saved ->
                val exists = agents.any { it.id == saved.id && saved.id.isNotBlank() }
                if (exists) {
                    onChange(agents.map { if (it.id == saved.id) saved else it })
                } else {
                    onChange(agents + saved)
                }
                editing = null
            }
        )
    }
}

@Composable
fun EditorDialog(initial: Agent, onDismiss: () -> Unit, onSave: (Agent) -> Unit) {
    var name by remember { mutableStateOf(initial.name) }
    var kind by remember { mutableStateOf(initial.kind) }
    var baseUrl by remember { mutableStateOf(initial.baseUrl) }
    var apiKey by remember { mutableStateOf(initial.apiKey) }
    var model by remember { mutableStateOf(initial.model) }
    var system by remember { mutableStateOf(initial.system) }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                val id = if (initial.id.isBlank()) System.currentTimeMillis().toString() else initial.id
                onSave(
                    Agent(
                        id = id,
                        name = name.trim().ifBlank { "وكيل" },
                        kind = kind,
                        baseUrl = baseUrl.trim(),
                        apiKey = apiKey.trim(),
                        model = model.trim(),
                        system = system
                    )
                )
            }) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
        title = { Text("بيانات الوكيل") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(name, { name = it }, label = { Text("الاسم") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                Text("نوع الـ API", fontWeight = FontWeight.Bold)
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    listOf(
                        "openai" to "OpenAI متوافق",
                        "anthropic" to "Anthropic",
                        "gemini" to "Gemini"
                    ).forEach { (k, label) ->
                        FilterChip(
                            selected = kind == k,
                            onClick = { kind = k },
                            label = { Text(label, fontSize = 11.sp) },
                            modifier = Modifier.padding(end = 4.dp)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    baseUrl,
                    { baseUrl = it },
                    label = { Text("رابط الـ API (Base URL)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    apiKey,
                    { apiKey = it },
                    label = { Text("مفتاح API") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    model,
                    { model = it },
                    label = { Text("اسم الموديل") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    system,
                    { system = it },
                    label = { Text("تعليمات للنظام (اختياري)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    )
}
