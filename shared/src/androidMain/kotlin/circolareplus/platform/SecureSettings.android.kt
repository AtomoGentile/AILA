package circolareplus.platform

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.russhwolf.settings.Settings
import com.russhwolf.settings.SharedPreferencesSettings
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** AES-GCM values, with a non-exportable key in Android Keystore. Excluded from backup. */
actual fun createSecureSettings(): Settings? {
 val context=AndroidAppContext.require()
 val prefs=SharedPreferencesSettings(context.getSharedPreferences("aila_secrets",0))
 val nullSentinel=Any()
 val cache=java.util.concurrent.ConcurrentHashMap<String,Any>()
 val keyLock=Any()
 return object:Settings by prefs {
  @Volatile private var cachedKey:SecretKey?=null
  private fun secretKey():SecretKey {
   cachedKey?.let{return it}
   return synchronized(keyLock) {
    cachedKey?.let{return@synchronized it}
    val store=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
    val key=(store.getKey("aila.account.secrets.v1",null) as? SecretKey)
     ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply{
      init(KeyGenParameterSpec.Builder("aila.account.secrets.v1",KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
       .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
       .setRandomizedEncryptionRequired(true).build())
     }.generateKey()
    cachedKey=key
    key
   }
  }
  override fun putString(key:String,value:String){
   val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,secretKey())
   cipher.updateAAD(key.encodeToByteArray())
   val data=cipher.iv+cipher.doFinal(value.encodeToByteArray())
   prefs.putString(key,Base64.encodeToString(data,Base64.NO_WRAP))
   cache[key]=value
  }
  override fun getStringOrNull(key:String):String? {
   cache[key]?.let{return if(it===nullSentinel) null else it as String}
   val encoded=prefs.getStringOrNull(key)
   if(encoded==null){cache[key]=nullSentinel;return null}
   val bytes=Base64.decode(encoded,Base64.NO_WRAP)
   require(bytes.size>=28){"Archivio credenziali non disponibile"}
   val cipher=Cipher.getInstance("AES/GCM/NoPadding")
   cipher.init(Cipher.DECRYPT_MODE,secretKey(),GCMParameterSpec(128,bytes.copyOfRange(0,12)))
   cipher.updateAAD(key.encodeToByteArray())
   val decoded=cipher.doFinal(bytes.copyOfRange(12,bytes.size)).decodeToString()
   cache[key]=decoded
   return decoded
  }
  override fun getString(key:String,defaultValue:String):String=getStringOrNull(key)?:defaultValue
  override fun remove(key:String){cache.remove(key);prefs.remove(key)}
  override fun clear(){cache.clear();prefs.clear()}
 }
}
