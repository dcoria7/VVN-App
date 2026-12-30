package com.clicklocal.vvn.android.owner

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.exifinterface.media.ExifInterface
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.text.input.ImeAction
import com.clicklocal.vvn.android.common.rememberKeyboardDismissModifier
import com.clicklocal.vvn.android.common.QrScannerDialog
import com.clicklocal.vvn.android.theme.vvn
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.clicklocal.vvn.owner.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import java.io.ByteArrayOutputStream
import com.clicklocal.vvn.android.passport.passportApi
import com.clicklocal.vvn.android.passport.passportCredential
import kotlinx.coroutines.CancellationException

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnerScreen(onBack:()->Unit,onViewVenue:(String)->Unit,model:OwnerViewModel=viewModel()) {
    val scheme = MaterialTheme.colorScheme
    MaterialTheme(colorScheme = scheme.copy(
        primary = scheme.onSurface, onPrimary = scheme.surface,
        primaryContainer = scheme.surfaceVariant, onPrimaryContainer = scheme.onSurface,
        secondary = scheme.onSurfaceVariant, onSecondary = scheme.surface,
        tertiary = scheme.onSurfaceVariant,
    )) { OwnerContent(onBack, onViewVenue, model) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OwnerContent(onBack: () -> Unit, onViewVenue: (String) -> Unit, model: OwnerViewModel) {
    val context=LocalContext.current
    var scannerVisible by remember { mutableStateOf(false) }
    if (scannerVisible) QrScannerDialog(
        title = "Escanear QR de acceso",
        onDismiss = { scannerVisible = false },
        onCode = { scannerVisible = false; model.scan(it) },
    )
    var section by remember { mutableStateOf<OwnerSection?>(null) }
    var editing by remember { mutableStateOf<OwnerRecord?>(null) }
    var revision by remember { mutableLongStateOf(0) }
    var values by remember { mutableStateOf<Map<String,String>>(emptyMap()) }
    var initial by remember { mutableStateOf<Map<String,String>>(emptyMap()) }
    var discard by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var passport by remember { mutableStateOf(false) }
    var passportAvailable by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        try {
            val api = passportApi(context) ?: return@LaunchedEffect
            passportAvailable = api.passportMember("catalog", passportCredential(context), null, null, null) != null
        } catch (failure: CancellationException) { throw failure } catch (_: Exception) { }
    }
    if (passport) com.clicklocal.vvn.android.passport.PassportMerchantScreen(model.linkedSession) { passport = false }
    val doc=model.document
    LaunchedEffect(doc?.venue?.id) { section=null;editing=null;values=emptyMap();initial=emptyMap() }
    val dirty=editing!=null && values!=initial
    val focusManager=LocalFocusManager.current
    fun closeEditor(){editing=null;if(section?.collection!=true)section=null}
    fun goBack(){if(model.busy)return;if(dirty)discard=true else if(editing!=null)closeEditor() else if(section!=null)section=null else onBack()}
    fun edit(record:OwnerRecord) {
        editing=record;revision=doc!!.revision
        values=OwnerForms.fields(section!!.key).associate { it.key to record.text(it.key) } +
            if(section!!.key=="hours") mapOf("opening_hours" to record.text("opening_hours")) else emptyMap()
        if(record.id.isBlank() && "order" in values) {
            val next=(doc!!.records(section!!.key).maxOfOrNull { it.text("order").toIntOrNull() ?: 0 } ?: -1)+1
            values=values+("order" to next.toString())
        }
        initial=values;model.error=null;model.message=null
    }
    BackHandler { goBack() }
    if(discard)AlertDialog(onDismissRequest={discard=false},title={Text("¿Descartar cambios?")},text={Text("Tus cambios aún no se han guardado.")},confirmButton={TextButton(onClick={discard=false;closeEditor()}){Text("Descartar")}},dismissButton={TextButton(onClick={discard=false}){Text("Seguir editando")}})
    if(deleting)AlertDialog(onDismissRequest={deleting=false},title={Text("¿Eliminar este contenido?")},confirmButton={TextButton(onClick={deleting=false;model.save(section!!.key,revision,"{}",editing!!.id,true){closeEditor()}}){Text("Eliminar")}},dismissButton={TextButton(onClick={deleting=false}){Text("Cancelar")}})
    Scaffold(topBar={TopAppBar(title={Text(if(editing!=null)section?.title?:"Mi negocio" else if(section!=null)section!!.title else "Mi negocio")},navigationIcon={IconButton(onClick={goBack()},enabled=!model.busy){Icon(Icons.AutoMirrored.Outlined.ArrowBack,"Volver")}})},bottomBar={
        if(editing!=null)Surface(tonalElevation=3.dp){Button(onClick={
            focusManager.clearFocus()
            try{
                val s=section!!;val r=editing!!
                val patch=Json.parseToJsonElement(OwnerForms.patch(s.key,r,values,r.id.isBlank())).jsonObject.toMutableMap()
                if(s.key=="hours"&&values["opening_hours"]!=initial["opening_hours"])patch["opening_hours"]=values["opening_hours"].orEmpty().takeIf{it.isNotBlank()}?.let(Json::parseToJsonElement)?:JsonNull
                if(patch.isEmpty()){closeEditor()}else model.save(s.key,revision,JsonObject(patch).toString(),r.id.takeIf{it.isNotBlank()},false){closeEditor()}
            }catch(e:Exception){model.error=e.message}
        },enabled=!model.busy && (dirty || editing!!.id.isBlank()),modifier=Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp)){Text(if(model.busy)"Guardando…" else "Guardar cambios")}}
    }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).then(rememberKeyboardDismissModifier()),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
            if(model.busy)item{LinearProgressIndicator(Modifier.fillMaxWidth())}
            model.error?.let { error->item{
                Text(error,color=MaterialTheme.colorScheme.error)
                if (model.canRetryAccess) {
                    if(error.contains("Recarga",true)) TextButton(onClick={editing=null;section=null;model.load()},enabled=!model.busy){Text("Recargar ficha")}
                    else TextButton(onClick={model.load()},enabled=!model.busy){Text("Reintentar acceso")}
                }
            }}
            model.message?.let { text->item{Text(text, style=MaterialTheme.typography.bodyMedium, color=MaterialTheme.colorScheme.onSurface)} }
            if(doc==null) {
                item {
                    OutlinedCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Tu negocio, al día", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text("Actualiza tu ficha, fotos y promociones desde aquí.", style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (model.canScanAccess && model.preview == null) {
                                Text(model.relinkMessage ?: "Pide al administrador tu QR privado de acceso Pro.",
                                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                if(model.preview==null && passportAvailable) item {
                    TextButton(onClick = { passport = true }) { Text("Validar Pasaporte VVN") }
                }
                if(model.preview==null && model.canScanAccess)item {
                    Button(onClick = { scannerVisible = true }, enabled = !model.busy,
                        modifier = Modifier.fillMaxWidth()) { Text("Escanear QR de acceso") }
                }
                model.preview?.let { preview->
                    item{preview.coverUrl?.let { AsyncImage(it,preview.name,Modifier.fillMaxWidth().height(160.dp),contentScale=ContentScale.Crop) }}
                    item{Text(preview.name,style=MaterialTheme.typography.titleLarge);Text("Este teléfono podrá editar la ficha de tu negocio.")}
                    item{Button(onClick=model::claim,enabled=!model.busy,modifier=Modifier.fillMaxWidth()){Text("Vincular este teléfono")};TextButton(onClick=model::cancelPreview,enabled=!model.busy){Text("Cancelar")}}
                }
            } else if(editing!=null) {
                val record=editing!!;val current=section!!
                if(current.key=="hours")item{OwnerHoursEditor(values["opening_hours"].orEmpty()){values=values+("opening_hours" to it)}}
                val lastTextKey=OwnerForms.fields(current.key).lastOrNull{isOwnerTextField(it.kind)}?.key
                items(OwnerForms.fields(current.key),key={it.key}){field->
                    OwnerFieldView(field,values[field.key].orEmpty(),model.busy,isLastText=field.key==lastTextKey,onChange={values=values+(field.key to it)},onUpload={bytes,mime->model.upload(bytes,mime){url->values=values+(field.key to url)}})
                    if (field.key == "daily_image_url") {
                        Text(current.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if(record.id.isNotBlank() && current.collection)item{TextButton(onClick={deleting=true},enabled=!model.busy){Text("Eliminar",color=MaterialTheme.colorScheme.error)}}
                if(current.key=="daily")item{Text("Vista previa",style=MaterialTheme.typography.titleMedium);Text(values["daily_text"].orEmpty());values["daily_image_url"]?.takeIf{it.isNotBlank()}?.let{AsyncImage(it,"Foto del día",Modifier.fillMaxWidth().height(180.dp),contentScale=ContentScale.Crop)}}
            } else if(section?.collection==true) {
                val current=section!!
                item{Button(onClick={edit(OwnerForms.defaults(current.key))},enabled=!model.busy&&(current.key!="photos"||doc.photos.size<10)){Text("Agregar")}}
                items(doc.records(current.key),key={it.id}) { record->
                    OutlinedCard(onClick={edit(record)},modifier=Modifier.fillMaxWidth()){
                        Column(Modifier.padding(16.dp)){
                            if(current.key=="photos")AsyncImage(record.text("url"),"Fotografía",Modifier.fillMaxWidth().height(150.dp),contentScale=ContentScale.Crop)
                            Text(record.text(if(current.key=="promotions")"title" else "name").ifBlank{"Fotografía ${record.text("order")}"},style=MaterialTheme.typography.titleMedium)
                            Text("Editar",color=MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                if(doc.records(current.key).isEmpty())item{Text("Todavía no has agregado contenido aquí.")}
            } else {
                item {
                    OutlinedCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Tu ficha pública", style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(doc.venue.text("name"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text("Los cambios se publican al guardar.", style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            OutlinedButton(onClick = { onViewVenue(doc.venue.id) }) { Text("Ver ficha pública") }
                        }
                    }
                }
                item { OwnerStatusCard(doc, model) }
                item {
                    OutlinedCard(onClick = { passport = true }, modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(Modifier.padding(16.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text("Pasaporte VVN", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text("Crea el pasaporte de tu negocio y valida compras y canjes.",
                                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                item { Text("Administra tu ficha", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
                items(OwnerForms.sections.filter { s ->
                    val type=doc.venue.text("type")
                    (s.key!="menu"||type in listOf("food","both","product"))&&(s.key!="services"||type in listOf("service","both"))
                },key={it.key}) { s ->
                    OutlinedCard(onClick={section=s;if(!s.collection)edit(doc.venue)}, modifier=Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(Modifier.padding(16.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(s.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(s.subtitle, style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                item{TextButton(onClick=model::load,enabled=!model.busy){Text("Actualizar ficha")}}
            }
        }
    }
}

@Composable
private fun OwnerFieldView(field:OwnerField,value:String,busy:Boolean,isLastText:Boolean,onChange:(String)->Unit,onUpload:(ByteArray,String)->Unit) {
    val context=LocalContext.current;val focusManager=LocalFocusManager.current;val scope=rememberCoroutineScope()
    var fileError by remember { mutableStateOf<String?>(null) }
    var crop by remember { mutableStateOf<Bitmap?>(null) }
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null)scope.launch {
            fileError=null
            try{
                val data=withContext(Dispatchers.IO){context.contentResolver.openInputStream(uri)!!.use{input->
                    val max=if(field.kind=="pdf")80*1024*1024 else 8*1024*1024
                    val output=ByteArrayOutputStream();val buffer=ByteArray(8192);var total=0
                    while(true){val n=input.read(buffer);if(n<0)break;total+=n;check(total<=max){"El archivo supera el tamaño permitido."};output.write(buffer,0,n)};output.toByteArray()
                }}
                if(field.kind=="pdf")onUpload(data,"application/pdf")else{
                    val bitmap=withContext(Dispatchers.Default){
                        val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true};BitmapFactory.decodeByteArray(data,0,data.size,bounds)
                        check(bounds.outWidth>0 && bounds.outHeight>0){"No se pudo leer la imagen."}
                        var sample=1;while(maxOf(bounds.outWidth,bounds.outHeight)/sample>2400)sample*=2
                        val decoded=BitmapFactory.decodeByteArray(data,0,data.size,BitmapFactory.Options().apply{inSampleSize=sample})?:error("No se pudo leer la imagen.")
                        val exif=ExifInterface(data.inputStream());val matrix=android.graphics.Matrix()
                        if(exif.isFlipped)matrix.postScale(-1f,1f)
                        matrix.postRotate(exif.rotationDegrees.toFloat())
                        Bitmap.createBitmap(decoded,0,0,decoded.width,decoded.height,matrix,true)
                    }
                    if(field.key in listOf("logo_url","cover_url"))crop=bitmap else {
                        val converted=withContext(Dispatchers.Default){ByteArrayOutputStream().also{bitmap.compress(Bitmap.CompressFormat.JPEG,85,it)}.toByteArray()};onUpload(converted,"image/jpeg")
                    }
                }
            }catch(e:kotlinx.coroutines.CancellationException){throw e}catch(e:Exception){fileError=e.message}
        }
    }
    crop?.let { bitmap->OwnerCropDialog(bitmap,if(field.key=="logo_url")1f else 4f/3f,onDismiss={crop=null},onConfirm={bytes->crop=null;onUpload(bytes,"image/jpeg")}) }
    when(field.kind) {
        "bool" -> Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(field.label,Modifier.weight(1f));Switch(value=="true",onCheckedChange={onChange(it.toString())},enabled=!busy)}
        "choice" -> Column(Modifier.selectableGroup()) {
            Text(field.label, style = MaterialTheme.typography.labelLarge)
            field.options.forEach { option ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .selectable(selected = value == option, enabled = !busy, role = Role.RadioButton,
                            onClick = { onChange(option) }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = value == option, onClick = null, enabled = !busy)
                    Text(OwnerForms.optionLabel(option))
                }
            }
        }
        "date" -> Column {
            Text(field.label,style=MaterialTheme.typography.titleSmall)
            OutlinedButton(onClick={
                val calendar=java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("America/Mexico_City"))
                val parts=value.split('-').mapNotNull { it.toIntOrNull() }
                android.app.DatePickerDialog(context,{_,y,m,d->onChange("%04d-%02d-%02d".format(java.util.Locale.ROOT,y,m+1,d))},parts.getOrNull(0)?:calendar.get(java.util.Calendar.YEAR),(parts.getOrNull(1)?.minus(1))?:calendar.get(java.util.Calendar.MONTH),parts.getOrNull(2)?:calendar.get(java.util.Calendar.DAY_OF_MONTH)).show()
            },enabled=!busy){Text(value.ifBlank{"Elegir fecha"})}
            if(value.isNotBlank())TextButton(onClick={onChange("")},enabled=!busy){Text("Quitar fecha")}
        }
        "image", "pdf" -> Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
            Text(field.label,style=MaterialTheme.typography.titleSmall)
            if(value.isNotBlank()) {
                if(field.kind=="image")AsyncImage(value,field.label,Modifier.fillMaxWidth().height(150.dp),contentScale=ContentScale.Fit)else Text("PDF adjunto")
                TextButton(onClick={onChange("")},enabled=!busy){Text("Retirar archivo")}
            }
            OutlinedButton(onClick={picker.launch(if(field.kind=="pdf")arrayOf("application/pdf")else arrayOf("image/jpeg","image/png","image/webp"))},enabled=!busy){Text(if(value.isBlank())"Seleccionar archivo" else "Cambiar archivo")}
            fileError?.let{Text(it,color=MaterialTheme.colorScheme.error)}
        }
        else -> OutlinedTextField(value,onValueChange=onChange,label={Text(field.label)},enabled=!busy,modifier=Modifier.fillMaxWidth(),minLines=if(field.kind=="multiline")3 else 1,singleLine=field.kind!="multiline",keyboardOptions=KeyboardOptions(keyboardType=when(field.kind){"phone"->KeyboardType.Phone;"url"->KeyboardType.Uri;"number"->KeyboardType.Decimal;"integer"->KeyboardType.Number;else->KeyboardType.Text},imeAction=when{field.kind=="multiline"->ImeAction.Default;isLastText->ImeAction.Done;else->ImeAction.Next}),keyboardActions=KeyboardActions(onNext={focusManager.moveFocus(FocusDirection.Down)},onDone={focusManager.clearFocus()}),supportingText={if(field.kind=="date")Text("AAAA-MM-DD")})
    }
}

/** Tipos que se editan con un campo de texto (rama `else` de [OwnerFieldView]). */
private fun isOwnerTextField(kind:String)=kind !in setOf("bool","choice","date","image","pdf")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OwnerHoursEditor(value:String,onChange:(String)->Unit) {
    val days=runCatching{Json.parseToJsonElement(value).jsonArray}.getOrNull()
    fun defaults()=JsonArray(List(7){buildJsonObject{put("closed",false);put("open","09:00");put("close","18:00")}})
    fun update(index:Int,day:JsonObject){onChange(JsonArray((days?:defaults()).toMutableList().also{it[index]=day}).toString())}
    Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
            value = days != null, role = Role.Switch,
            onValueChange = { onChange(if (it) defaults().toString() else "null") },
        ), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Horario semanal"); Switch(days != null, onCheckedChange = null)
        }
        days?.forEachIndexed { index, element->
            val day=element.jsonObject;val closed=day["closed"]?.jsonPrimitive?.booleanOrNull==true
            val ranges=day["intervals"]?.jsonArray ?: JsonArray(listOf(buildJsonObject{put("open",day["open"]?:JsonPrimitive("09:00"));put("close",day["close"]?:JsonPrimitive("18:00"))}))
            fun setRanges(next:List<JsonElement>){update(index,JsonObject(day+mapOf("intervals" to JsonArray(next),"open" to next.first().jsonObject["open"]!!,"close" to next.first().jsonObject["close"]!!)))}
            Text(listOf("Lunes","Martes","Miércoles","Jueves","Viernes","Sábado","Domingo")[index],style=MaterialTheme.typography.titleSmall)
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                value = !closed, role = Role.Checkbox,
                onValueChange = { update(index, JsonObject(day + ("closed" to JsonPrimitive(!it)))) },
            ), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(!closed, onCheckedChange = null)
                Text(if (closed) "Cerrado" else "Abierto")
            }
            if(!closed)ranges.forEachIndexed { ri,range->
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    listOf("open" to "Abre", "close" to "Cierra").forEach { (key, label) ->
                        OwnerTimeField(
                            label = "${listOf("Lunes","Martes","Miércoles","Jueves","Viernes","Sábado","Domingo")[index]}, intervalo ${ri + 1}: $label",
                            value = range.jsonObject[key]!!.jsonPrimitive.content,
                            onChange = { time ->
                                setRanges(ranges.toMutableList().also {
                                    it[ri] = JsonObject(range.jsonObject + (key to JsonPrimitive(time)))
                                })
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if(ranges.size>1)TextButton(onClick={setRanges(ranges.filterIndexed{i,_->i!=ri})}){Text("Quitar")}
                }
            }
            if(!closed&&ranges.size<3)TextButton(onClick={setRanges(ranges+buildJsonObject{put("open","16:00");put("close","20:00")})}){Text("Agregar intervalo")}
            TextButton(onClick={onChange(JsonArray(List(7){day}).toString())}){Text("Copiar a todos los días")}
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OwnerTimeField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    var choosing by remember { mutableStateOf(false) }
    Column(modifier) {
        Text(label.substringAfter(": "), style = MaterialTheme.typography.labelMedium)
        OutlinedButton(onClick = { choosing = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics {
                contentDescription = "$label, $value"
            }) {
            Text(value)
        }
    }
    if (choosing) {
        val parts = value.split(':').mapNotNull(String::toIntOrNull)
        val picker = rememberTimePickerState(
            initialHour = parts.getOrNull(0)?.takeIf { it in 0..23 } ?: 9,
            initialMinute = parts.getOrNull(1)?.takeIf { it in 0..59 } ?: 0,
            is24Hour = true,
        )
        androidx.compose.ui.window.Dialog(onDismissRequest = { choosing = false }) {
            Surface(shape = RoundedCornerShape(28.dp)) {
                Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(label, style = MaterialTheme.typography.titleMedium)
                    TimePicker(state = picker)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { choosing = false }) { Text("Cancelar") }
                        TextButton(onClick = {
                            onChange("%02d:%02d".format(java.util.Locale.ROOT, picker.hour, picker.minute))
                            choosing = false
                        }) { Text("Aceptar") }
                    }
                }
            }
        }
    }
}

@Composable
private fun OwnerCropDialog(bitmap:Bitmap,ratio:Float,onDismiss:()->Unit,onConfirm:(ByteArray)->Unit) {
    var zoom by remember { mutableFloatStateOf(1f) }
    AlertDialog(onDismissRequest=onDismiss,title={Text("Ajustar imagen")},text={Column{
        Image(bitmap.asImageBitmap(),"Vista previa del recorte",Modifier.fillMaxWidth().aspectRatio(ratio).graphicsLayer{scaleX=zoom;scaleY=zoom;clip=true},contentScale=ContentScale.Crop)
        Text("Acercamiento");Slider(zoom,onValueChange={zoom=it},valueRange=1f..3f)
    }},confirmButton={TextButton(onClick={
        val width=minOf(bitmap.width.toFloat(),bitmap.height*ratio)/zoom;val height=width/ratio
        val cropped=Bitmap.createBitmap(bitmap,((bitmap.width-width)/2).toInt(),((bitmap.height-height)/2).toInt(),width.toInt().coerceAtLeast(1),height.toInt().coerceAtLeast(1))
        onConfirm(ByteArrayOutputStream().also{cropped.compress(Bitmap.CompressFormat.JPEG,85,it)}.toByteArray())
    }){Text("Usar recorte")}},dismissButton={TextButton(onClick=onDismiss){Text("Cancelar")}})
}

/**
 * Manual open/closed switch. The server keeps the change until local midnight when the
 * venue has a schedule; the switch follows the saved document, so a failed save reverts it.
 */
@Composable
private fun OwnerStatusCard(doc: OwnerDocument, model: OwnerViewModel) {
    val status = doc.status
    var saving by remember { mutableStateOf(false) }
    LaunchedEffect(model.busy) { if (!model.busy) saving = false }
    fun change(open: Boolean) {
        if (open == status.isOpen || model.busy) return
        saving = true
        model.save(OwnerForms.STATUS_SECTION, doc.revision, OwnerForms.statusPatch(open), null, false) {}
    }
    OutlinedCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .toggleable(value = status.isOpen, enabled = !model.busy, role = Role.Switch, onValueChange = ::change)
                    .semantics { stateDescription = status.title },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Estado de tu negocio", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(status.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                Switch(checked = status.isOpen, onCheckedChange = null, enabled = !model.busy,
                    colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.vvn.greenOnSurface,
                        checkedThumbColor = MaterialTheme.colorScheme.surface))
            }
            Text(if (saving && model.busy) "Guardando…" else status.note, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
