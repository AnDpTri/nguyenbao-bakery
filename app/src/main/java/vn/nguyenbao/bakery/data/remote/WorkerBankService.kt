package vn.nguyenbao.bakery.data.remote

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import vn.nguyenbao.bakery.domain.model.BankLink
import vn.nguyenbao.bakery.domain.model.BankState
import vn.nguyenbao.bakery.domain.model.BankTx
import vn.nguyenbao.bakery.domain.repository.BankRepository

/** Danh sách đọc từ Firestore (chỉ chủ tiệm), thao tác gọi máy chủ Cloudflare (cloudflare/src/bank.js). */
class WorkerBankService(baseUrl: String) : BankRepository {
    private val base = baseUrl.trimEnd('/')
    override val available = base.isNotBlank()
    override val canSimulate = false

    override fun recent(): Flow<List<BankTx>> = callbackFlow {
        val reg = FirebaseFirestore.getInstance().collection("bankTx").orderBy("at", Query.Direction.DESCENDING).limit(60).addSnapshotListener { s, _ ->
            trySend(s?.documents.orEmpty().map { d ->
                BankTx(d.id, d.getLong("at") ?: 0, d.getLong("amount") ?: 0, d.getString("gateway").orEmpty(), d.getString("content").orEmpty(), d.getString("ref").orEmpty(),
                    runCatching { BankState.valueOf(d.getString("state").orEmpty()) }.getOrDefault(BankState.UNMATCHED), d.getString("orderId").orEmpty(), d.getString("reason").orEmpty(),
                    d.getString("by").orEmpty(), d.getBoolean("test") == true)
            })
        }
        awaitClose { reg.remove() }
    }

    override suspend fun check(): Result<BankLink> = call("/bank/status", null).map { BankLink(it.optBoolean("secret"), it.optBoolean("live"), it.optLong("lastAt")) }
    override suspend fun assign(txId: String, orderId: String) = call("/bank/assign", JSONObject().put("tx", txId).put("order", orderId)).map { }
    override suspend fun ignore(txId: String, reason: String) = call("/bank/assign", JSONObject().put("tx", txId).put("ignore", reason)).map { }

    private class Told(msg: String) : Exception(msg)

    private suspend fun call(path: String, body: JSONObject?): Result<JSONObject> = try {
        if (!available) throw Told("Bản app này chưa có địa chỉ máy chủ.")
        val token = FirebaseAuth.getInstance().currentUser?.getIdToken(false)?.await()?.token ?: throw Told("Bạn cần đăng nhập.")
        withContext(Dispatchers.IO) {
            val con = (URL(base + path).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000; readTimeout = 30_000
                setRequestProperty("Authorization", "Bearer $token")
            }
            try {
                if (body != null) { con.requestMethod = "POST"; con.doOutput = true; con.setRequestProperty("Content-Type", "application/json"); con.outputStream.use { it.write(body.toString().toByteArray()) } }
                if (con.responseCode != 200) throw Told(runCatching { JSONObject(con.errorStream.bufferedReader().readText()).getString("error") }.getOrDefault("Máy chủ đang gặp lỗi, bạn thử lại sau."))
                Result.success(JSONObject(con.inputStream.bufferedReader().readText()))
            } finally { con.disconnect() }
        }
    } catch (e: CancellationException) { throw e
    } catch (e: Told) { Result.failure(e)
    } catch (e: Exception) { Log.w("Bank", path, e); Result.failure(Exception("Không gọi được máy chủ. Kiểm tra mạng rồi thử lại.")) }
}
