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
data class OwnerDocument(
    val venue: OwnerRecord, val revision: Long,
    val menu: List<OwnerRecord>, val services: List<OwnerRecord>,
    val photos: List<OwnerRecord>, val promotions: List<OwnerRecord>,
) {
    fun records(section: String): List<OwnerRecord> = when(section) {
        "menu" -> menu; "services" -> services; "photos" -> photos; "promotions" -> promotions; else -> emptyList()
    }
    companion object {
        fun fromJson(data: JsonObject): OwnerDocument {
            fun record(v: JsonObject) = OwnerRecord(v["id"]!!.jsonPrimitive.content, v.toString())
            fun list(key: String) = data[key]?.jsonArray?.map { record(it.jsonObject) }.orEmpty()
            return OwnerDocument(record(data["venue"]!!.jsonObject), data["revision"]!!.jsonPrimitive.long, list("menu"), list("services"), list("photos"), list("promotions"))
        }
    }
}
data class OwnerField(val key: String, val label: String, val kind: String = "text", val options: List<String> = emptyList())
data class OwnerSection(val key: String, val title: String, val subtitle: String, val collection: Boolean = false)
object OwnerForms {
    val sections = listOf(
        OwnerSection("info", "Información", "Nombre, categoría y descripción"),
        OwnerSection("contact", "Contacto", "WhatsApp, redes y pedidos"),
        OwnerSection("location", "Ubicación", "Dirección e indicaciones"),
        OwnerSection("hours", "Horarios", "Días e intervalos de atención"),
        OwnerSection("branding", "Logo y portada", "Cómo se presenta tu negocio"),
        OwnerSection("photos", "Galería", "Hasta 10 fotos", true),
        OwnerSection("menu", "Menú y productos", "Productos, precios y disponibilidad", true),
        OwnerSection("services", "Servicios", "Precios y duración", true),
        OwnerSection("catalog", "Catálogo PDF", "Tu catálogo actualizado"),
        OwnerSection("promotions", "Promociones y cupones", "Ofertas, códigos y vigencias", true),
        OwnerSection("daily", "Novedad del día", "Texto y foto visibles durante 24 horas"),
    )
    fun fields(section: String): List<OwnerField> {
        fun f(key: String, label: String, kind: String = "text", vararg options: String) = OwnerField(key,label,kind,options.toList())
        return when(section) {
            "info" -> listOf(f("name","Nombre del negocio *"),f("type","Tipo","choice","food","service","both","product"),f("category","Categoría"),f("description","Descripción","multiline"),f("tags","Etiquetas separadas por coma"))
            "contact" -> listOf(f("phone","WhatsApp","phone"),f("instagram","Instagram"),f("contact_cta","Botón principal","choice","whatsapp","website"),f("website_url","Sitio web","url"),f("rappi_url","Rappi","url"),f("didi_url","DiDi Food","url"),f("uber_eats_url","Uber Eats","url"))
            "location" -> listOf(f("address","Dirección"),f("location_reference","Referencia *"),f("lat","Latitud","number"),f("lng","Longitud","number"),f("local_number","Local"),f("floor","Piso"),f("location_note","Indicaciones","multiline"),f("is_ambulatory","Negocio ambulante","bool"),f("is_closed_door","Ocultar dirección pública","bool"))
            "hours" -> listOf(f("status","Estado manual (hasta fin del día)","choice","open","closed"))
            "branding" -> listOf(f("logo_url","Logo","image"),f("cover_url","Portada","image"))
            "photos" -> listOf(f("url","Fotografía *","image"),f("order","Posición","integer"))
            "catalog" -> listOf(f("catalog_pdf_url","Catálogo","pdf"),f("catalog_updated_on","Fecha de actualización","date"))
            "daily" -> listOf(f("daily_text","¿Qué hay de nuevo? (máximo 1,000 caracteres)","multiline"),f("daily_image_url","Foto del día","image"))
            "menu", "services" -> listOf(f("name","Nombre *"),f("description","Descripción","multiline"),f("price","Precio MXN","number"),f("image_url","Imagen","image")) + (if(section=="menu") listOf(f("category","Categoría")) else listOf(f("duration","Duración en minutos","integer"))) + listOf(f("is_available","Disponible","bool"),f("order","Posición","integer"))
            "promotions" -> listOf(f("kind","Tipo","choice","promo","coupon"),f("title","Título *"),f("description","Descripción","multiline"),f("discount_label","Descuento"),f("code","Código"),f("image_url","Imagen","image"),f("terms","Condiciones","multiline"),f("starts_at","Inicio (AAAA-MM-DD)","date"),f("ends_at","Fin (AAAA-MM-DD)","date"),f("is_active","Activa","bool"))
            else -> emptyList()
        }
    }
    fun optionLabel(value: String): String = when(value) {
        "food"->"Alimentos";"service"->"Servicios";"both"->"Alimentos y servicios";"product"->"Productos"
        "whatsapp"->"WhatsApp";"website"->"Sitio web";"open"->"Abierto";"closed"->"Cerrado";"promo"->"Promoción";"coupon"->"Cupón";else->value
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
                        else if(text.isBlank() && field.key !in listOf("description","name","title","location_reference")) JsonNull else JsonPrimitive(text)
                }
                if(creating && value is JsonNull && old[field.key]==null) return@forEach
                put(field.key,value)
            }
        }.toString()
    }
    fun errorMessage(code: String): String = when(code) {
        "unauthorized", "pro_required" -> "Tu acceso ya no está activo. Solicita un nuevo QR al administrador."
        "conflict" -> "La ficha cambió mientras editabas. Recarga para revisar los cambios antes de guardar."
        "environment_mismatch" -> "El QR o servidor corresponde a otro ambiente."
        else -> "No se pudo completar la operación. Revisa tu conexión e intenta de nuevo."
    }
}
