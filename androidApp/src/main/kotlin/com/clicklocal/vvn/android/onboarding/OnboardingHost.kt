package com.clicklocal.vvn.android.onboarding

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.clicklocal.vvn.R
import com.clicklocal.vvn.android.VvnApplication
import com.clicklocal.vvn.android.common.VvnLogo
import com.clicklocal.vvn.android.passport.PassportOnboardingIllustration
import kotlinx.coroutines.launch

/** Owns the permission launcher through onboarding and the home fallback. */
@Composable
fun OnboardingHost(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("onboarding", Context.MODE_PRIVATE) }
    val push = (context.applicationContext as VvnApplication).push
    var completed by rememberSaveable { mutableStateOf(prefs.getBoolean("completed_v1", false)) }
    val pager = rememberPagerState(pageCount = { 4 })
    val scope = rememberCoroutineScope()
    var legacyConsent by rememberSaveable { mutableStateOf(false) }
    // Step three tells the user that accepting also counts opened notifications. The home
    // fallback shows no such text, so a grant there keeps measurement off.
    var measureOnGrant by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) push.setEnabled(measureOpens = measureOnGrant)
    }
    LaunchedEffect(completed, pager.settledPage) {
        if ((!completed && pager.settledPage != 2) || !push.available || prefs.getBoolean("notifications_asked_v1", false)) {
            return@LaunchedEffect
        }
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            return@LaunchedEffect // Preserve existing consent, including a previous opt-out in More.
        }
        prefs.edit().putBoolean("notifications_asked_v1", true).apply()
        measureOnGrant = !completed
        if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        else legacyConsent = true
    }
    if (legacyConsent) {
        AlertDialog(
            onDismissRequest = { legacyConsent = false },
            title = { Text("Notificaciones de VVN") },
            text = { Text("¿Quieres recibir avisos sobre novedades y promociones de tu zona? También contaremos qué avisos abres, sin tu nombre ni ubicación. Puedes cambiarlo en Más.") },
            confirmButton = { TextButton(onClick = { legacyConsent = false; push.setEnabled(measureOpens = true) }) { Text("Activar") } },
            dismissButton = { TextButton(onClick = { legacyConsent = false }) { Text("Ahora no") } },
        )
    }
    if (completed) {
        content()
        return
    }
    fun finish() {
        prefs.edit().putBoolean("completed_v1", true).apply()
        completed = true
    }
    BackHandler {
        if (pager.currentPage > 0) scope.launch { pager.animateScrollToPage(pager.currentPage - 1) }
        else finish()
    }
    val titles = listOf("Encuentra lo que necesitas", "Descubre algo nuevo", "Entérate a tiempo", "Tus compras suman")
    val descriptions = listOf(
        "Explora negocios de tu zona, consulta horarios y contáctalos fácilmente.",
        "Mira historias, encuentra promociones y conoce a los emprendedores de tu zona.",
        "Recibe avisos sobre novedades y promociones de tu zona. Si los activas, también contaremos qué avisos abres, sin tu nombre ni ubicación. Puedes cambiarlo en Más.",
        "Conoce los retos de Pasaporte VVN y reúne sellos con tus compras en negocios participantes.",
    )
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                VvnLogo()
                Spacer(Modifier.weight(1f))
                TextButton(onClick = ::finish, modifier = Modifier.testTag("onboarding-skip")) { Text("Omitir") }
            }
            HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { index ->
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    OnboardingIllustration(index)
                    Text(titles[index], style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Text(descriptions[index], style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.clearAndSetSemantics { contentDescription = "Paso ${pager.currentPage + 1} de 4" }, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(4) { index ->
                        Box(Modifier.size(8.dp).background(if (index == pager.currentPage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, CircleShape))
                    }
                }
                Button(onClick = {
                    if (pager.currentPage == 3) finish()
                    else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("onboarding-next")) {
                    Text(if (pager.currentPage == 3) "Empezar" else "Siguiente")
                }
                if (pager.currentPage == 2) TextButton(onClick = { scope.launch { pager.animateScrollToPage(3) } }) { Text("Ahora no") }
            }
        }
    }
}

@Composable
private fun OnboardingIllustration(page: Int) {
    when (page) {
        0 -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                VenuePhoto(R.drawable.onboarding_imperial, "Imperial Fitness", null, Modifier.weight(1f))
                VenuePhoto(R.drawable.onboarding_dany, "Dany Pizza", "Plaza Punto Capital Norte", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                VenuePhoto(R.drawable.onboarding_bubbles, "Bubbles Pets", "Carrara Living", Modifier.weight(1f))
                VenuePhoto(R.drawable.onboarding_seven, "7-Eleven", null, Modifier.weight(1f))
            }
        }
        1 -> Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf(R.drawable.onboarding_dany, R.drawable.onboarding_bubbles, R.drawable.onboarding_imperial).forEach { photo ->
                    Image(painterResource(photo), contentDescription = null, contentScale = ContentScale.Crop,
                        modifier = Modifier.size(84.dp).border(2.dp, MaterialTheme.colorScheme.primary, CircleShape).padding(5.dp).clip(CircleShape))
                }
            }
            PreviewCard("Promociones", "Consulta las ofertas vigentes")
            PreviewCard("Zona emprendedores", "Conoce lo que se hace cerca de ti")
        }
        2 -> Column(Modifier.padding(vertical = 36.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            PreviewCard("Vive Valle Norte", "Novedades cerca de ti")
            PreviewCard("Vive Valle Norte", "Promociones de tu zona")
        }
        else -> Box(Modifier.padding(vertical = 32.dp).clearAndSetSemantics {
            contentDescription = "Pasaporte VVN. Ilustración de una libreta de sellos."
        }) { PassportOnboardingIllustration() }
    }
}

@Composable
private fun VenuePhoto(photo: Int, name: String, plaza: String?, modifier: Modifier) {
    Box(modifier.height(136.dp).clip(RoundedCornerShape(18.dp))) {
        Image(painterResource(photo), contentDescription = name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        if (plaza != null) Text(plaza, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.align(Alignment.BottomStart).padding(6.dp).background(MaterialTheme.colorScheme.surface, CircleShape).padding(6.dp))
    }
}

@Composable
private fun PreviewCard(title: String, detail: String) {
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
