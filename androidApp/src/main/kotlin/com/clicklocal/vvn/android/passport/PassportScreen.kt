package com.clicklocal.vvn.android.passport

import androidx.compose.foundation.border
import android.content.Context
import android.graphics.BitmapFactory
import android.os.SystemClock
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.clicklocal.vvn.BuildConfig
import com.clicklocal.vvn.android.theme.Brand
import com.clicklocal.vvn.android.VvnApplication
import com.clicklocal.vvn.android.owner.OwnerSessionStore
import com.clicklocal.vvn.data.PassportVenue
import com.clicklocal.vvn.data.PassportChallenge
import com.clicklocal.vvn.data.PassportResponse
import com.clicklocal.vvn.data.VvnApiException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun passportApi(context: Context) = (context.applicationContext as VvnApplication).api

private fun passportStore(context: Context) =
    OwnerSessionStore(context, "passport-member-${BuildConfig.VVN_ENVIRONMENT}")

/** Reads the credential without creating a Passport for someone who has not used it. */
internal suspend fun existingPassportCredential(context: Context): String? = withContext(Dispatchers.IO) {
    synchronized(OwnerSessionStore::class.java) {
        // An unreadable credential must not block the push subscription itself.
        runCatching { passportStore(context).read(preserveOnFailure = true)?.token }.getOrNull()
    }
}

internal suspend fun passportCredential(context: Context): String = withContext(Dispatchers.IO) {
    synchronized(OwnerSessionStore::class.java) {
        val store = passportStore(context)
        (store.read(preserveOnFailure = true) ?: store.create("")).token
    }
}

internal fun passportError(error: Exception) =
    (error as? VvnApiException)?.detail ?: "No se pudo completar la operación. Intenta de nuevo."

@Composable
fun PassportEntryPoint(venueId: String? = null, onVenue: (String) -> Unit = {}) {
    val context = LocalContext.current
    var data by remember(venueId) { mutableStateOf<PassportResponse?>(null) }
    var destination by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(destination, venueId) {
        if (destination != null) return@LaunchedEffect
        try {
            val api = passportApi(context) ?: return@LaunchedEffect
            data = api.passportCatalog(passportCredential(context), challengeId = null, venueId = venueId)
        } catch (error: CancellationException) { throw error } catch (_: Exception) { }
    }
    val challenges = data?.challenges.orEmpty()
    if (venueId != null) {
        // Ficha del negocio: portada de su reto propio y aviso si participa en la ruta general.
        val own = challenges.firstOrNull { it.venueId == venueId }
        val general = challenges.firstOrNull { it.venueId == null && it.venues.any { venue -> venue.id == venueId } }
        if (own != null || general != null) {
            Column(Modifier.fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                own?.let { challenge ->
                    Box(Modifier.testTag("venue-passport-card")) {
                        PassportCoverCard(challenge, onOpen = { destination = challenge.id })
                    }
                }
                general?.let { challenge ->
                    challenge.venues.firstOrNull { it.id == venueId }?.let { venue ->
                        PassportGeneralNotice(challenge, venue, onOpen = { destination = challenge.id })
                    }
                }
            }
        }
    } else if (challenges.isNotEmpty()) {
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // La primera ruta general de la API (premio listo o mayor avance) va en grande; las demás, en filas.
            val generals = challenges.filter { it.venueId == null }
            generals.firstOrNull()?.let { challenge ->
                PassportCoverCard(challenge, onOpen = { destination = challenge.id })
            }
            generals.drop(1).forEach { challenge ->
                key(challenge.id) { PassportCompactRow(challenge, onOpen = { destination = challenge.id }) }
            }
            Box(Modifier.fillMaxWidth().testTag("passport-businesses-entry")
                .clickable(role = Role.Button) { destination = "businesses" }) {
                PassportPaper(compact = true, decorated = false) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 24.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Pasaportes de negocios", modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
    destination?.let { initial ->
        PassportPanel(initial, onClose = { destination = null }, onVenue = { id -> destination = null; onVenue(id) })
    }
}

/** `initial` es "businesses" (la lista) o el id del pasaporte que se abre. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PassportPanel(initial: String, onClose: () -> Unit, onVenue: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var destination by remember { mutableStateOf(initial) }
    var challenges by remember { mutableStateOf<List<PassportChallenge>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var issuing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<String?>(null) }
    var qr by remember { mutableStateOf<MemberQR?>(null) }
    val challenge = challenges.firstOrNull { it.id == destination }

    suspend fun load() {
        loading = true; error = null
        try {
            val api = checkNotNull(passportApi(context))
            val id = destination.takeIf { it != "businesses" }
            val loaded = api.passportCatalog(passportCredential(context), challengeId = id, venueId = null)?.challenges.orEmpty()
            // Al abrir uno desde la lista se conserva el resto para poder volver a ella.
            challenges = if (id == null) loaded else {
                val fresh = loaded.firstOrNull { it.id == id }
                if (fresh != null && challenges.any { it.id == id }) challenges.map { if (it.id == id) fresh else it }
                else challenges.filter { it.id != id } + listOfNotNull(fresh)
            }
        } catch (failure: CancellationException) { throw failure } catch (failure: Exception) {
            error = passportError(failure)
        } finally { loading = false }
    }

    fun issue(kind: String, id: String) {
        if (issuing) return
        issuing = true
        scope.launch {
            try {
                val api = checkNotNull(passportApi(context))
                val response = checkNotNull(api.passportMember("issue", passportCredential(context), kind, id, null))
                qr = MemberQR(checkNotNull(response.payload), checkNotNull(response.image), kind, id,
                    SystemClock.elapsedRealtime() + response.expiresIn * 1000L)
                error = null
            } catch (failure: CancellationException) { throw failure } catch (failure: Exception) {
                error = passportError(failure)
            } finally { issuing = false }
        }
    }

    fun back() { if (destination != initial) destination = initial else onClose() }
    LaunchedEffect(Unit) { load() }
    Dialog(onDismissRequest = ::back, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) {
        BackHandler { back() }
        Scaffold(
            topBar = { TopAppBar(
                title = { Text(if (destination == "businesses") "Pasaportes de negocios" else "Pasaporte VVN") },
                navigationIcon = { TextButton(onClick = ::back) { Text("Volver") } },
            ) },
            bottomBar = {
                if (challenge != null && !challenge.redeemed) {
                    val redeem = challenge.progress >= challenge.target
                    Button(onClick = { issue(if (redeem) "redeem" else "purchase", challenge.id) },
                        enabled = !issuing, modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp)) {
                        Text(if (redeem) "Canjear beneficio" else "Mostrar mi QR")
                    }
                }
            },
        ) { padding ->
            LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                result?.let { message -> item { Text(message, style = MaterialTheme.typography.titleMedium) } }
                error?.let { message -> item {
                    Text(message, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = { scope.launch { load() } }) { Text("Reintentar") }
                } }
                if (loading) item {
                    Column(Modifier.fillMaxWidth().heightIn(min = 120.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
                        CircularProgressIndicator()
                        Text("Cargando pasaportes")
                    }
                }
                if (challenge != null) {
                    item {
                        PassportPaper {
                            PassportHeading()
                            Text(challenge.title, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().semantics { heading() })
                            PassportProgress(challenge)
                            Surface(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f), shape = RoundedCornerShape(12.dp), border = androidx.compose.foundation.BorderStroke(0.6.dp, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.22f))) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Cómo completar tu pasaporte", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                                        modifier = Modifier.semantics { heading() })
                                    Text(if (challenge.venueId == null)
                                        "Compra en ${challenge.target} negocios distintos y muestra tu QR en caja para recibir un sello."
                                        else "Completa ${challenge.target} compras y muestra tu QR en caja para recibir tus sellos.")
                                    Text("Compra elegible en cada negocio", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(challenge.condition, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (challenge.venueId == null) {
                                Text("Tus sellos", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.fillMaxWidth().semantics { heading() }, textAlign = TextAlign.Center)
                                PassportStamps(challenge, onVenue)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f))
                            Surface(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.035f), shape = RoundedCornerShape(12.dp),
                                border = androidx.compose.foundation.BorderStroke(0.6.dp, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.22f))) {
                                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Tu premio", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    Text(challenge.reward, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                    Text("Canje en ${challenge.rewardVenue}")
                                    Text("Hasta el ${passportDate(challenge.endsOn)}")
                                }
                            }
                            if (challenge.redeemed) Text("✓ Beneficio canjeado", color = MaterialTheme.colorScheme.primary)
                            Text("Tu progreso se guarda en este teléfono.", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth())
                        }
                    }
                } else if (destination == "businesses") {
                    val businesses = challenges.filter { it.venueId != null }
                    items(businesses, key = { it.id }) { business ->
                        PassportCoverCard(business, onOpen = { destination = business.id })
                    }
                    if (!loading && error == null && businesses.isEmpty()) item { Text("Por el momento no hay retos disponibles.") }
                } else if (!loading && error == null) item { Text("Por el momento no hay retos disponibles.") }
            }
        }
        qr?.let { current ->
            PassportQRCode(current, challenge, issuing, error, onClose = { qr = null },
                onRenew = { issue(current.kind, current.challengeId) }) { response ->
                result = if (current.kind == "redeem") "Beneficio canjeado" else
                    response.entries.joinToString("\n") { "${it.title} · ${it.progress ?: 0} sellos" }
                qr = null
                load()
            }
        }
    }
}

@Composable
private fun PassportHeading(title: String = "PASAPORTE") {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
    }
}

@Composable
private fun PassportPaper(compact: Boolean = false, decorated: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    val dark = isSystemInDarkTheme()
    val paper = if (dark) Color(0xFF292A26) else Color(0xFFF8F1DF)
    val edge = if (dark) Color(0xFF20221F) else Color(0xFFE8DCC0)
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val shape = RoundedCornerShape(14.dp)
    Box(Modifier.fillMaxWidth().padding(horizontal = if (decorated) 3.dp else 0.dp)
        .padding(top = if (decorated) 5.dp else 0.dp, bottom = if (decorated) 9.dp else 0.dp)
        .shadow(6.dp, RoundedCornerShape(if (decorated) 19.dp else 14.dp))
        .then(if (decorated) Modifier.background(Brush.linearGradient(listOf(Brand.Green, Brand.GreenDark)), RoundedCornerShape(19.dp))
            .padding(start = 3.dp, top = 5.dp, end = 3.dp, bottom = 7.dp) else Modifier)) {
        Box(Modifier.fillMaxWidth()
            .then(if (decorated) Modifier.background(edge, RoundedCornerShape(15.dp)).padding(bottom = 3.dp) else Modifier)) {
            Box(Modifier.fillMaxWidth()
                .background(Brush.linearGradient(0f to edge, 0.07f to paper, 0.85f to paper, 1f to edge), shape)) {
                Canvas(Modifier.matchParentSize()) {
                    val grain = (if (dark) Color.White else Color(0xFF795548)).copy(alpha = if (dark) 0.035f else 0.065f)
                    repeat(650) { index ->
                        val x = ((index * 73 + 19) % 997) / 997f * size.width
                        val y = ((index * 157 + 41) % 991) / 991f * size.height
                        drawCircle(grain, radius = 0.35.dp.toPx(), center = Offset(x, y))
                    }
                    if (decorated) drawRoundRect(ink.copy(alpha = 0.22f), topLeft = Offset(5.dp.toPx(), 5.dp.toPx()),
                        size = androidx.compose.ui.geometry.Size(size.width - 10.dp.toPx(), size.height - 10.dp.toPx()),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(10.dp.toPx()),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(0.6.dp.toPx()))
                }
                Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = if (compact) 12.dp else 24.dp),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 18.dp), content = content)
            }
        }
    }
}

/** Portada compacta de la libreta: Descubre (ruta general principal) y lista de pasaportes de negocios. */
@Composable
private fun PassportCoverCard(challenge: PassportChallenge, onOpen: () -> Unit) {
    PassportPaper(compact = true) {
        PassportHeading()
        if (LocalDensity.current.fontScale > 1.4f) {
            PassportCoverSummary(challenge)
            PassportStampStrip(challenge)
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                PassportCoverSummary(challenge, Modifier.weight(1f))
                PassportStampStrip(challenge, Modifier.weight(1f))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onOpen) {
                Text("Ver pasaporte ›", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

/** Fila de una ruta general secundaria en Descubre: nombre, premio y avance. */
@Composable
private fun PassportCompactRow(challenge: PassportChallenge, onOpen: () -> Unit) {
    Box(Modifier.fillMaxWidth().testTag("passport-general-row")
        .clickable(role = Role.Button, onClickLabel = "Abrir el pasaporte", onClick = onOpen)) {
        PassportPaper(compact = true, decorated = false) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (LocalDensity.current.fontScale > 1.4f) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        PassportCompactSummary(challenge)
                        PassportCompactProgress(challenge)
                    }
                } else {
                    PassportCompactSummary(challenge, Modifier.weight(1f))
                    PassportCompactProgress(challenge)
                }
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun PassportCompactSummary(challenge: PassportChallenge, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(challenge.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(challenge.reward, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Un círculo por sello, lleno si ya se consiguió. «Canjeado» evita que una ruta
 * terminada parezca tener un premio pendiente.
 */
@Composable
private fun PassportCompactProgress(challenge: PassportChallenge) {
    val stampedColor = MaterialTheme.colorScheme.primary
    val emptyColor = MaterialTheme.colorScheme.onSurfaceVariant
    if (challenge.redeemed) {
        Text("Canjeado", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = emptyColor)
    } else if (challenge.showsProgressDots) {
        val dotSize = 12.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
        Row(Modifier.clearAndSetSemantics { contentDescription = challenge.progressLabel },
            horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(challenge.target) { index ->
                val stamped = index < challenge.progress
                Box(Modifier.size(dotSize)
                    .background(if (stamped) stampedColor else Color.Transparent, CircleShape)
                    .border(1.5.dp, if (stamped) stampedColor else emptyColor, CircleShape))
            }
        }
    } else {
        Text(challenge.progressLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
            color = stampedColor)
    }
}

/** Tarjeta compacta de la ruta general en la ficha de un negocio participante. */
@Composable
private fun PassportGeneralNotice(challenge: PassportChallenge, venue: PassportVenue, onOpen: () -> Unit) {
    Box(Modifier.testTag("venue-passport-general")) {
        PassportPaper(compact = true) {
            PassportHeading("PASAPORTE · ${challenge.title.uppercase()}")
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                PassportStampFace(venue, Modifier.size(68.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)), compact = true)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(if (venue.stamped) "Ya tienes el sello de este negocio" else "Tu compra aquí suma un sello",
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("${challenge.progressLabel} · Premio: ${challenge.reward}",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onOpen) {
                    Text("Ver pasaporte ›", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}


@Composable
private fun PassportCoverSummary(challenge: PassportChallenge, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(challenge.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        if (challenge.venueId != null) {
            Text(challenge.rewardVenue, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(challenge.reward, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        PassportProgress(challenge, compact = true)
    }
}

@Composable
private fun PassportStampStrip(challenge: PassportChallenge, modifier: Modifier = Modifier) {
    val stampSize = 68.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
    LazyRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(challenge.coverStamps, key = { it.id }) { venue ->
            PassportStampFace(venue, Modifier.size(stampSize), compact = true)
        }
    }
}

@Composable
private fun PassportStamps(challenge: PassportChallenge, onVenue: ((String) -> Unit)? = null) {
    val columns = if (LocalDensity.current.fontScale > 1.4f) 1 else 3
    challenge.venues.chunked(columns).forEach { venues ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            venues.forEach { venue ->
                PassportStampFace(venue, Modifier.weight(1f).aspectRatio(1f), onVenue)
            }
            repeat(columns - venues.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun PassportStampFace(venue: PassportVenue, modifier: Modifier, onVenue: ((String) -> Unit)? = null, compact: Boolean = false) {
    val borderColor = if (venue.stamped) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
    Surface(shape = CircleShape,
        color = if (venue.stamped) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent,
        contentColor = if (venue.stamped) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        modifier = modifier.semantics(mergeDescendants = true) {
            stateDescription = if (venue.stamped) "Sello conseguido" else "Sin sello"
        }.then(if (onVenue != null) Modifier.clickable(role = Role.Button) { onVenue(venue.id) } else Modifier)) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(Modifier.matchParentSize().padding(2.dp)) {
                drawCircle(borderColor, style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = 1.5.dp.toPx(),
                    pathEffect = if (venue.stamped) null else androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                        floatArrayOf(5.dp.toPx(), 4.dp.toPx()))))
            }
            Column(Modifier.padding(if (compact) 2.dp else 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (venue.stamped) Text("✓", modifier = Modifier.clearAndSetSemantics { })
                Text(venue.name, style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center)
            }
        }
    }
}

private fun passportDate(raw: String): String = try {
    LocalDate.parse(raw).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("es-MX")))
} catch (_: Exception) { raw }

@Composable
private fun PassportProgress(challenge: PassportChallenge, compact: Boolean = false) {
    Box(Modifier.fillMaxWidth(), contentAlignment = if (compact) Alignment.CenterStart else Alignment.Center) {
        Surface(shape = RoundedCornerShape(50), color = Brand.Green) {
            Text(challenge.progressLabel, fontWeight = FontWeight.SemiBold,
                color = Color.White, style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = if (compact) 10.dp else 18.dp, vertical = if (compact) 4.dp else 7.dp))
        }
    }
}

private data class MemberQR(val payload: String, val image: String, val kind: String, val challengeId: String, val deadline: Long)

@Composable
private fun PassportQRCode(code: MemberQR, challenge: PassportChallenge?, issuing: Boolean, generationError: String?, onClose: () -> Unit,
                           onRenew: () -> Unit, confirmed: suspend (PassportResponse) -> Unit) {
    val context = LocalContext.current
    var remaining by remember(code.payload) { mutableLongStateOf(code.deadline - SystemClock.elapsedRealtime()) }
    var statusError by remember(code.payload) { mutableStateOf(false) }
    val bitmap = remember(code.image) {
        val bytes = Base64.decode(code.image, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }
    LaunchedEffect(code.payload) {
        while (remaining > 0) {
            delay(1000)
            remaining = code.deadline - SystemClock.elapsedRealtime()
        }
    }
    LaunchedEffect(code.payload) {
        val api = passportApi(context) ?: return@LaunchedEffect
        do {
            try {
                val response = api.passportMember("status", passportCredential(context), null, null, code.payload)
                if (response?.status == "confirmed") { confirmed(response); return@LaunchedEffect }
                statusError = false
                if (response?.status == "expired") { remaining = 0; return@LaunchedEffect }
            } catch (failure: CancellationException) { throw failure } catch (_: Exception) {
                statusError = true
            }
            if (remaining <= 0 && !statusError) break
            delay(if (remaining > 0) 5000 else 10000)
        } while (true)
    }
    AlertDialog(onDismissRequest = onClose, title = { Text(if (code.kind == "purchase") "QR de compra" else "Canjear beneficio") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (remaining > 0) {
                    if (bitmap != null) Image(bitmap, "Código QR", modifier = Modifier.size(240.dp))
                    if (code.kind == "redeem" && challenge != null) {
                        Text(challenge.reward, style = MaterialTheme.typography.titleMedium)
                        Text("Canje en ${challenge.rewardVenue}")
                    }
                    Text("Muestra este código en caja.")
                    Text("Vence en ${(remaining + 999) / 1000} s")
                } else Text("El código venció.")
                if (statusError) Text("Esperando conexión para comprobar el resultado.")
                generationError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        }, confirmButton = {
            if (remaining <= 0 && !statusError) TextButton(onClick = onRenew, enabled = !issuing) { Text("Generar otro código") }
        }, dismissButton = { TextButton(onClick = onClose) { Text("Cerrar") } })
}

/** Offline illustration, never presented as a member's actual progress. */
@Composable
fun PassportOnboardingIllustration() {
    PassportPaper {
        Text("PASAPORTE VVN", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(3) {
                Box(Modifier.weight(1f).aspectRatio(1f).border(2.5.dp, MaterialTheme.colorScheme.primary, CircleShape), contentAlignment = Alignment.Center) {
                    Text("VVN", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
        Text("En negocios participantes", style = MaterialTheme.typography.bodyMedium)
    }
}
