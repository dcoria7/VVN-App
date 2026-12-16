package com.clicklocal.vvn.owner

import kotlinx.serialization.json.*
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** Private owner models deliberately separate from the public directory DTOs. */
data class OwnerPreview(val venueId: String, val name: String, val coverUrl: String?)
data class OwnerRecord(val id: String, val valuesJson: String) {
    fun text(key: String): String {
        val value = Json.parseToJsonElement(valuesJson).jsonObject[key] ?: return ""
        if (value is JsonNull) return ""
        if (value is JsonArray && key == "tags") return value.joinToString(", ") { it.jsonPrimitive.content }
        if(key in listOf("starts_at","ends_at") && value is JsonPrimitive) {
            return runCatching { Instant.parse(value.content).toLocalDateTime(TimeZone.of("America/Mexico_City")).date.toString() }.getOrElse { value.content }
        }
        return if (value is JsonPrimitive) value.content else value.toString()
    }
}
/**
 * Current open/closed state of the owner's venue as the public directory shows it.
 * [overrideUntil] is set while a manual change from today is still live.
 */
data class OwnerStatus(val isOpen: Boolean, val overrideUntil: String?, val hasHours: Boolean) {
    val title: String get() = if (isOpen) "Abierto ahora" else "Cerrado ahora"
    val note: String get() = when {
        !hasHours -> "No tienes horario: tu negocio se queda así hasta que lo cambies."
        overrideUntil != null -> "Lo cambiaste a mano hoy. Mañana vuelve a tu horario."
        else -> "Se calcula con tu horario. Si lo cambias aquí, mañana vuelve a tu horario."
    }
    companion object {
        fun fromJson(data: JsonObject, venue: JsonObject): OwnerStatus {
            val hasHours = (venue["opening_hours"] as? JsonArray)?.isNotEmpty() == true
            // Older APIs do not send effective_status: fall back to the stored status.
            val effective = (data["effective_status"] as? JsonPrimitive)?.contentOrNull
                ?: (venue["status"] as? JsonPrimitive)?.contentOrNull
            val until = (data["override_until"] as? JsonPrimitive)?.contentOrNull
            return OwnerStatus(effective == "open", until, hasHours)
        }
    }
}
data class OwnerDocument(
    val venue: OwnerRecord, val revision: Long,
    val menu: List<OwnerRecord>, val services: List<OwnerRecord>,
    val photos: List<OwnerRecord>, val promotions: List<OwnerRecord>,
    val status: OwnerStatus,
) {
    fun records(section: String): List<OwnerRecord> = when(section) {
        "menu" -> menu; "services" -> services; "photos" -> photos; "promotions" -> promotions; else -> emptyList()
    }
    companion object {
        fun fromJson(data: JsonObject): OwnerDocument {
            fun record(v: JsonObject) = OwnerRecord(v["id"]!!.jsonPrimitive.content, v.toString())
            fun list(key: String) = data[key]?.jsonArray?.map { record(it.jsonObject) }.orEmpty()
            val venue = data["venue"]!!.jsonObject
            return OwnerDocument(record(venue), data["revision"]!!.jsonPrimitive.long, list("menu"), list("services"), list("photos"), list("promotions"), OwnerStatus.fromJson(data, venue))
        }
    }
}
data class OwnerField(val key: String, val label: String, val kind: String = "text", val options: List<String> = emptyList())
data class OwnerSection(val key: String, val title: String, val subtitle: String, val collection: Boolean = false)
object OwnerForms {
    val sections = listOf(
        OwnerSection("info", "Información", "Nombre, categoría, descripción y etiquetas"),
        OwnerSection("contact", "Contacto", "WhatsApp, Instagram, sitio web y enlaces de pedidos"),
        OwnerSection("hours", "Horarios", "Días e intervalos de atención"),
        OwnerSection("branding", "Logo y portada", "Cómo se presenta tu negocio"),
        OwnerSection("photos", "Galería", "Hasta 10 fotos", true),
        OwnerSection("menu", "Menú y productos", "Productos, precios y disponibilidad", true),
        OwnerSection("services", "Servicios", "Precios y duración", true),
        OwnerSection("catalog", "Catálogo PDF", "Tu catálogo actualizado"),
        OwnerSection("promotions", "Promociones y cupones", "Ofertas, códigos y vigencias", true),
        OwnerSection("daily", "Novedad del día", "La foto aparece en la historia de Descubre."),
    )
    fun fields(section: String): List<OwnerField> {
        fun f(key: String, label: String, kind: String = "text", vararg options: String) = OwnerField(key,label,kind,options.toList())
        return when(section) {
            "info" -> listOf(f("name","Nombre del negocio *"),f("category","Categoría"),f("description","Descripción","multiline"),f("tags","Etiquetas separadas por coma"))
            "contact" -> listOf(
                f("phone", "WhatsApp", "phone"),
                f("instagram", "Instagram"),
                f("contact_cta", "Botón de contacto", "choice", "whatsapp", "website"),
                f("website_url", "Sitio web", "url"),
                f("rappi_url", "Rappi", "url"),
                f("didi_url", "DiDi Food", "url"),
                f("uber_eats_url", "Uber Eats", "url"),
            )
            "branding" -> listOf(f("logo_url","Logo","image"),f("cover_url","Portada","image"))
            "photos" -> listOf(f("url","Fotografía *","image"),f("order","Posición","integer"))
            "catalog" -> listOf(f("catalog_pdf_url","Catálogo","pdf"))
            "daily" -> listOf(f("daily_text","¿Qué hay de nuevo? (máximo 1,000 caracteres)","multiline"),f("daily_image_url","Foto del día","image"))
            "menu", "services" -> listOf(f("name","Nombre *"),f("description","Descripción","multiline"),f("price","Precio MXN","number"),f("image_url","Imagen","image")) + (if(section=="menu") listOf(f("category","Categoría")) else listOf(f("duration","Duración en minutos","integer"))) + listOf(f("is_available","Disponible","bool"),f("order","Posición","integer"))
            "promotions" -> listOf(f("kind","Tipo","choice","promo","coupon"),f("title","Título *"),f("description","Descripción","multiline"),f("discount_label","Descuento"),f("code","Código"),f("image_url","Imagen","image"),f("terms","Condiciones","multiline"),f("starts_at","Inicio (AAAA-MM-DD)","date"),f("ends_at","Fin (AAAA-MM-DD)","date"),f("is_active","Activa","bool"))
            else -> emptyList()
        }
    }
    fun optionLabel(value: String): String = when(value) {
        "whatsapp"->"WhatsApp";"website"->"Sitio web";"promo"->"Promoción";"coupon"->"Cupón";else->value
    }
    fun defaults(section: String): OwnerRecord = OwnerRecord("", buildJsonObject {
        fields(section).forEach { f ->
            when(f.kind) {
                "bool" -> put(f.key, f.key in listOf("is_available","is_active"))
                "integer" -> if(f.key=="order") put(f.key,0)
                "choice" -> put(f.key,f.options.first())
            }
        }
        if(section=="menu") put("category","General")
    }.toString())
    /** Only changed values are sent: existing admin images need not be re-uploaded. */
    @Throws(Exception::class)
    fun patch(section: String, original: OwnerRecord, values: Map<String,String>, creating: Boolean): String {
        val old = Json.parseToJsonElement(original.valuesJson).jsonObject
        return buildJsonObject {
            fields(section).forEach { field ->
                val text = values[field.key]?.trim() ?: original.text(field.key)
                if(!creating && text == original.text(field.key)) return@forEach
                val value: JsonElement = when(field.kind) {
                    "bool" -> JsonPrimitive(text=="true")
                    "integer" -> if(text.isBlank()) JsonNull else JsonPrimitive(text.toLongOrNull() ?: error("${field.label}: escribe un entero."))
                    "number" -> if(text.isBlank()) JsonNull else JsonPrimitive(text.replace(',','.').toDoubleOrNull() ?: error("${field.label}: escribe un número válido."))
                    else -> if(field.key=="tags") JsonArray(text.split(',').map(String::trim).filter(String::isNotEmpty).map(::JsonPrimitive))
                        else if(text.isBlank() && field.key !in listOf("description","name","title")) JsonNull else JsonPrimitive(text)
                }
                if(creating && value is JsonNull && old[field.key]==null) return@forEach
                put(field.key,value)
            }
        }.toString()
    }
    /** Section and body for the manual open/closed switch; the server keeps it until local midnight. */
    const val STATUS_SECTION = "hours"
    fun statusPatch(open: Boolean): String = buildJsonObject { put("status", if (open) "open" else "closed") }.toString()
    fun errorMessage(code: String): String = when(code) {
        "unauthorized" -> "Este teléfono ya no está vinculado a tu negocio. Pide un QR nuevo al administrador y escanéalo aquí."
        "pro_required" -> "El acceso Pro de tu negocio ya no está activo. Contacta al administrador para recuperarlo y recibir un QR nuevo."
        "conflict" -> "La ficha cambió mientras editabas. Recarga para revisar los cambios antes de guardar."
        "environment_mismatch" -> "El QR o servidor corresponde a otro ambiente."
        else -> "No se pudo completar la operación. Revisa tu conexión e intenta de nuevo."
    }
}
