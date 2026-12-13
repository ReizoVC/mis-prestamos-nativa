package pe.reizo.prestamos.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import pe.reizo.prestamos.BuildConfig
import pe.reizo.prestamos.core.esVersionMasNueva
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class Novedad(val version: String, val url: String)

/**
 * Actualizaciones fuera de Play Store: los APK nuevos se suben a la carpeta privada "actualizaciones" de la nube
 * (Supabase Storage) con el nombre MisPrestamos-X.Y.Z.apk. Solo la cuenta de la app puede verlos.
 * La app descarga el más nuevo y se lo entrega al instalador de Android, que solo lo acepta encima
 * si está firmado con la misma llave.
 */
object Actualizaciones {
    private val nombre = Regex("""MisPrestamos-(\d+(?:\.\d+)*)\.apk""")

    private fun abrir(direccion: String, nube: Nube, token: String): HttpURLConnection =
        (URL(direccion).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("apikey", nube.llavePublica)
            setRequestProperty("Authorization", "Bearer $token")
        }

    /** Devuelve la versión publicada si es más nueva que la instalada. Sin internet o sin versiones: null. */
    suspend fun buscar(nube: Nube): Novedad? = withContext(Dispatchers.IO) {
        if (!nube.configurada) return@withContext null
        try {
            val c = abrir("${nube.direccion}/storage/v1/object/list/actualizaciones", nube, nube.token())
            try {
                c.requestMethod = "POST"
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write("""{"prefix":"","limit":1000}""".toByteArray()) }
                if (c.responseCode != 200) return@withContext null
                val lista = JSONArray(c.inputStream.bufferedReader().use { it.readText() })
                var mejor: Pair<String, String>? = null
                for (i in 0 until lista.length()) {
                    val archivo = lista.getJSONObject(i).getString("name")
                    val version = nombre.matchEntire(archivo)?.groupValues?.get(1) ?: continue
                    if (esVersionMasNueva(version, mejor?.first ?: BuildConfig.VERSION_NAME)) mejor = version to archivo
                }
                mejor?.let { (version, archivo) ->
                    Novedad(version, "${nube.direccion}/storage/v1/object/authenticated/actualizaciones/$archivo")
                }
            } finally {
                c.disconnect()
            }
        } catch (e: Exception) {
            null
        }
    }

    /** Descarga el APK a la carpeta temporal de la app. `avance` va de 0 a 1. */
    suspend fun descargar(ctx: Context, nube: Nube, novedad: Novedad, avance: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val carpeta = File(ctx.cacheDir, "actualizacion").apply { mkdirs() }
        val destino = File(carpeta, "mis-prestamos.apk")
        val c = abrir(novedad.url, nube, nube.token())
        try {
            if (c.responseCode != 200) throw IOException("Descarga: ${c.responseCode}")
            val total = c.contentLengthLong
            var leido = 0L
            c.inputStream.use { entrada ->
                destino.outputStream().use { salida ->
                    val bloque = ByteArray(64 * 1024)
                    while (true) {
                        val n = entrada.read(bloque)
                        if (n < 0) break
                        salida.write(bloque, 0, n)
                        leido += n
                        if (total > 0) avance(leido.toFloat() / total)
                    }
                }
            }
            destino
        } finally {
            c.disconnect()
        }
    }

    /** Abre el instalador de Android con el APK descargado. Android pide confirmar. */
    fun instalar(ctx: Context, apk: File) {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.archivos", apk)
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}
