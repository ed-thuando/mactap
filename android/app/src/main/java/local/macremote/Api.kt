package local.macremote

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object Api {
    /** Blocking. GET /volume when path is null, else POST path. Returns (http code, JSON body). */
    fun call(host: String, token: String, path: String?): Pair<Int, JSONObject> {
        val base = if (host.startsWith("http")) host else "http://$host"
        val c = URL(base.trimEnd('/') + (path ?: "/volume")).openConnection() as HttpURLConnection
        c.requestMethod = if (path == null) "GET" else "POST"
        c.connectTimeout = 3000; c.readTimeout = 5000
        c.setRequestProperty("X-Token", token)
        val code = c.responseCode
        val body = (if (code < 400) c.inputStream else c.errorStream).bufferedReader().readText()
        return code to JSONObject(body)
    }
}
