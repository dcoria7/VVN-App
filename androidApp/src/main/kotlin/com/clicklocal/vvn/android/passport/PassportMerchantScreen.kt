package com.clicklocal.vvn.android.passport

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import com.clicklocal.vvn.android.common.rememberKeyboardDismissModifier
import com.clicklocal.vvn.android.common.QrScannerDialog
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.clicklocal.vvn.BuildConfig
import com.clicklocal.vvn.android.owner.OwnerSessionStore
import com.clicklocal.vvn.data.PassportResponse
import com.clicklocal.vvn.data.VvnApiException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PassportMerchantScreen(owner: OwnerSessionStore.Session?, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { OwnerSessionStore(context, "passport-merchant-${BuildConfig.VVN_ENVIRONMENT}") }
    var access by remember { mutableStateOf(owner) }
    var overview by remember { mutableStateOf<PassportResponse?>(null) }
    var preview by remember { mutableStateOf<PassportResponse?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var kind by remember { mutableStateOf("purchase") }
    var payload by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf(emptySet<String>()) }
    var configuring by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var condition by remember { mutableStateOf("") }
    var reward by remember { mutableStateOf("") }
    var end by remember { mutableStateOf("") }
    var choosingEnd by remember { mutableStateOf(false) }
    var target by remember { mutableStateOf("4") }
    var scanning by remember { mutableStateOf(false) }

    suspend fun request(op: String, type: String? = null, code: String? = null): PassportResponse {
        val credentials = checkNotNull(access)
        val api = checkNotNull(passportApi(context))
        return api.passportMerchant(op, credentials.token, credentials.device, type, code, selected.sorted(),
            title, condition, reward, target.toIntOrNull() ?: 0, end)
    }

    suspend fun claim(code: String) {
        if (access == null) access = withContext(Dispatchers.IO) { store.create(code) }
        request("claim", code = code)
        val current = checkNotNull(access).copy(pendingPayload = "")
        withContext(Dispatchers.IO) { store.save(current) }
        access = current
    }

    suspend fun perform(action: suspend () -> Unit) {
        if (busy) return
        busy = true; error = null
        try {
            action()
        } catch (failure: CancellationException) { throw failure } catch (failure: Exception) {
            error = passportError(failure)
            if (owner == null && overview == null && (failure as? VvnApiException)?.code in listOf("unauthorized", "conflict", "invalid")) {
                withContext(Dispatchers.IO) { store.clear() }
                access = null
            }
        } finally { busy = false }
    }

    suspend fun completed(response: PassportResponse) {
        message = if (kind == "redeem") "Beneficio canjeado" else
            "Compra validada · " + response.entries.joinToString(" · ") { it.title }
        preview = null; payload = null
        overview = request("history")
    }

    suspend fun load() = perform {
        access?.pendingPayload?.takeIf { it.isNotBlank() }?.let { claim(it) }
        overview = request("history")
    }

    fun acceptCode(type: String, code: String) {
        scope.launch { perform {
            if (type == "access") {
                claim(code)
                overview = request("history")
            } else {
                val response = request("preview", type, code)
                if (response.status == "confirmed") completed(response)
                else { payload = code; preview = response; selected = emptySet() }
            }
        } }
    }
    fun scan(type: String) {
        kind = type; message = null; error = null; scanning = true
    }
    LaunchedEffect(Unit) {
        if (access == null) access = withContext(Dispatchers.IO) { store.read() }
        if (access != null) load()
    }

    Dialog(onDismissRequest = { if (!busy) onClose() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(topBar = { TopAppBar(title = { Text("Pasaporte VVN") },
            navigationIcon = { TextButton(onClick = onClose, enabled = !busy) { Text("Volver") } }) }) { padding ->
            val focusManager = LocalFocusManager.current
            LazyColumn(Modifier.fillMaxSize().padding(padding).then(rememberKeyboardDismissModifier()), contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                error?.let { text -> item { Text(text, color = MaterialTheme.colorScheme.error) } }
                message?.let { text -> item { Text(text, style = MaterialTheme.typography.titleMedium) } }
                if (busy) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                val current = preview
                val dashboard = overview
                if (current != null) {
                    item { Text(if (kind == "purchase") "Revisar compra" else "Revisar canje", style = MaterialTheme.typography.titleLarge) }
                    if (current.entries.isEmpty()) item { Text("Esta compra no suma sellos en este negocio.") }
                    items(current.entries, key = { it.id }) { entry ->
                        Row {
                            if (kind == "purchase") Checkbox(checked = entry.id in selected, enabled = !busy,
                                onCheckedChange = { selected = if (it) selected + entry.id else selected - entry.id })
                            Column(Modifier.padding(vertical = 8.dp)) {
                                Text(entry.title, style = MaterialTheme.typography.titleMedium)
                                Text(entry.condition)
                            }
                        }
                    }
                    if (current.entries.isNotEmpty()) item {
                        Button(enabled = !busy && (kind != "purchase" || selected.isNotEmpty()), onClick = {
                            scope.launch { perform { completed(request("confirm", kind, payload)) } }
                        }) { Text(if (kind == "purchase") "Confirmar compra" else "Confirmar canje") }
                    }
                    item { TextButton(enabled = !busy, onClick = { preview = null; payload = null; error = null }) { Text("Volver") } }
                } else if (configuring) {
                    item { OutlinedTextField(title, { title = it }, label = { Text("Nombre del reto") }, singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)) }
                    item { OutlinedTextField(condition, { condition = it }, label = { Text("Compra elegible") }) }
                    item { OutlinedTextField(reward, { reward = it }, label = { Text("Premio") }, singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)) }
                    item { OutlinedTextField(target, { target = it }, label = { Text("Número de compras") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)) }
                    item {
                        Text("Vigente hasta", style = MaterialTheme.typography.labelLarge)
                        OutlinedButton(onClick = { focusManager.clearFocus(); choosingEnd = true },
                            enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .semantics { contentDescription = "Vigente hasta, ${end.ifEmpty { "Elegir fecha" }}" }) {
                            Text(end.ifEmpty { "Elegir fecha" })
                        }
                    }
                    item {
                        Button(enabled = !busy && title.isNotBlank() && condition.isNotBlank() && reward.isNotBlank() && target.toIntOrNull() in 2..12 && runCatching { LocalDate.parse(end) }.isSuccess,
                            onClick = { focusManager.clearFocus(); scope.launch { perform {
                                request("configure"); configuring = false; message = "Reto publicado"
                            } } }) { Text("Publicar pasaporte") }
                        TextButton(enabled = !busy, onClick = { configuring = false; error = null }) { Text("Cancelar") }
                    }
                } else if (dashboard != null) {
                    item { Button(onClick = { scan("purchase") }, enabled = !busy) { Text("Validar compra") } }
                    item { OutlinedButton(onClick = { scan("redeem") }, enabled = !busy) { Text("Validar canje") } }
                    if (dashboard.canConfigure) item { TextButton(onClick = { configuring = true }, enabled = !busy) { Text("Crear pasaporte VVN") } }
                    item { Text("Historial", style = MaterialTheme.typography.titleMedium) }
                    if (dashboard.history.isEmpty()) item { Text("Aún no hay operaciones.") }
                    items(dashboard.history) { row ->
                        Column {
                            Text(if (row.kind == "purchase") "Compra validada" else "Beneficio canjeado")
                            Text(row.date)
                            Text(row.entries.joinToString(" · ") { it.title })
                        }
                    }
                } else if (access == null) {
                    item { Text("Vincula el dispositivo autorizado para validar el Pasaporte general.") }
                    item { Button(onClick = { scan("access") }, enabled = !busy) { Text("Escanear QR de acceso") } }
                } else item {
                    Button(onClick = { scope.launch { load() } }, enabled = !busy) { Text("Actualizar acceso") }
                }
            }
        }
    }
    if (choosingEnd) {
        val initial = runCatching { LocalDate.parse(end).toEpochDay() * 86_400_000L }.getOrNull()
        val picker = rememberDatePickerState(initialSelectedDateMillis = initial)
        DatePickerDialog(
            onDismissRequest = { choosingEnd = false },
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let {
                        end = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()
                    }
                    choosingEnd = false
                }, enabled = picker.selectedDateMillis != null) { Text("Aceptar") }
            },
            dismissButton = { TextButton(onClick = { choosingEnd = false }) { Text("Cancelar") } },
        ) { DatePicker(state = picker) }
    }
    if (scanning) QrScannerDialog(
        title = if (kind == "access") "Escanear QR de acceso" else if (kind == "purchase") "Validar compra" else "Validar canje",
        onDismiss = { scanning = false },
        onCode = { code -> scanning = false; acceptCode(kind, code) },
    )
}
