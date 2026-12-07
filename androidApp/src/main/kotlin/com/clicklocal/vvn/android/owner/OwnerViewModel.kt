package com.clicklocal.vvn.android.owner

import android.app.Application
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.clicklocal.vvn.android.VvnApplication
import com.clicklocal.vvn.data.VvnApiException
import com.clicklocal.vvn.owner.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class OwnerViewModel(app: Application): AndroidViewModel(app) {
    private val api=(app as VvnApplication).api
    private val store=OwnerSessionStore(app)
    private var session by mutableStateOf(store.read())
    val linkedSession get() = session.takeIf { document != null }
    val canRetryAccess get() = session != null && api != null
    val canScanAccess get() = session == null
    var document by mutableStateOf<OwnerDocument?>(null); private set
    var preview by mutableStateOf<OwnerPreview?>(null); private set
    var busy by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null)
    var relinkMessage by mutableStateOf<String?>(null); private set
    var message by mutableStateOf<String?>(null)
    private var payload=""
    init { if(session!=null) load() }
    private fun perform(block:suspend ()->Unit) {
        if(busy)return
        viewModelScope.launch {
            busy=true;error=null
            try { check(api!=null){"El acceso no está disponible en esta versión de prueba."};block() }
            catch(e:CancellationException){throw e}
            catch(e:Exception){
                if (e is VvnApiException) {
                    val lostAccess = session != null && e.code in listOf("unauthorized", "pro_required")
                    val rejectedClaim = session?.pendingPayload?.isNotBlank() == true &&
                        e.code in listOf("invitation_unavailable", "device_linked", "already_linked")
                    if (lostAccess || rejectedClaim) {
                        store.clear()
                        session = null
                        document = null
                        preview = null
                    }
                    if (lostAccess) relinkMessage = OwnerForms.errorMessage(e.code)
                    else error = e.detail ?: OwnerForms.errorMessage(e.code)
                } else {
                    error = e.message ?: "No se pudo completar la operación."
                }
            } finally {busy=false}
        }
    }
    fun load()=perform {
        val s=session ?: return@perform
        // Complete a previously confirmed claim whose response was interrupted.
        if(s.pendingPayload.isNotBlank()) {api!!.ownerClaim(s.pendingPayload,s.token,s.device);session=s.copy(pendingPayload="").also(store::save)}
        document=api!!.ownerRead(s.token,s.device)
    }
    fun scan(value:String)=perform {
        if(session!=null) { error="Este dispositivo ya tiene una vinculación. Solicita su revocación al administrador.";return@perform }
        preview=api!!.ownerPreview(value);payload=value
        relinkMessage = null
    }
    fun cancelPreview(){preview=null;payload=""}
    fun claim()=perform {
        val s=session ?: store.create(payload).also {session=it}
        api!!.ownerClaim(payload,s.token,s.device)
        session=s.copy(pendingPayload="").also(store::save);preview=null;payload=""
        document=api.ownerRead(s.token,s.device)
    }
    fun save(section:String,revision:Long,json:String,itemId:String?,delete:Boolean,onSaved:()->Unit)=perform {
        val s=session ?: error("Escanea un nuevo QR.")
        api!!.ownerSave(s.token,s.device,section,revision,json,itemId,delete)
        message="Cambios guardados";onSaved()
        document=api.ownerRead(s.token,s.device)
    }
    fun upload(bytes:ByteArray,mime:String,onUploaded:(String)->Unit)=perform {
        val s=session ?: error("Escanea un nuevo QR.")
        onUploaded(api!!.ownerUpload(s.token,s.device,bytes,mime))
    }
}
