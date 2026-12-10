package com.upnp.fakeCall.sms

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * 一条虚拟短信。
 *
 * 这条记录永远只属于 QCall 自己的本地存储；是否已经镜像进系统短信库由
 * [writtenToSystem] 标记。pendingWrite 表示"用户已确认要写入系统库，但当时还不是
 * 默认短信应用"，回到前台拿到角色后会自动补写，避免被系统弹窗打断后丢消息。
 */
data class VirtualSms(
    val id: String,
    val address: String,
    val body: String,
    val timestamp: Long,
    val incoming: Boolean,
    val writtenToSystem: Boolean = false,
    val pendingWrite: Boolean = false,
    /** 从通讯录选号码时记下的联系人名；纯手输号码时为空。 */
    val contactName: String = "",
    /**
     * 写进系统短信库后系统返回的那条记录的 uri。
     *
     * 存下来是为了"改了要能改回去、删了要能删掉"：没有它就只能靠 address+body+date
     * 去系统库里猜是哪一条，猜错就会动到别人的真实短信。老版本写入的消息没有这个字段，
     * 值为 null，界面上会如实告诉用户"系统里的那条需要你自己处理"。
     */
    val systemUri: String? = null
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("address", address)
        put("body", body)
        put("ts", timestamp)
        put("in", incoming)
        put("ws", writtenToSystem)
        put("pw", pendingWrite)
        put("cn", contactName)
        put("su", systemUri.orEmpty())
    }

    companion object {
        fun create(
            address: String,
            body: String,
            incoming: Boolean,
            pendingWrite: Boolean,
            contactName: String = "",
            timestamp: Long = System.currentTimeMillis()
        ): VirtualSms = VirtualSms(
            id = UUID.randomUUID().toString(),
            address = address,
            body = body,
            timestamp = timestamp,
            incoming = incoming,
            writtenToSystem = false,
            pendingWrite = pendingWrite,
            contactName = contactName
        )

        fun fromJson(o: JSONObject): VirtualSms = VirtualSms(
            id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
            address = o.optString("address"),
            body = o.optString("body"),
            timestamp = o.optLong("ts", System.currentTimeMillis()),
            incoming = o.optBoolean("in", true),
            writtenToSystem = o.optBoolean("ws", false),
            pendingWrite = o.optBoolean("pw", false),
            contactName = o.optString("cn"),
            systemUri = o.optString("su").ifBlank { null }
        )
    }
}

data class VirtualSmsThread(
    val address: String,
    val messages: List<VirtualSms>
) {
    val last: VirtualSms get() = messages.last()
    val count: Int get() = messages.size

    /** 会话里最近一次带联系人名的那条；没有就用空串（界面上退回显示号码）。 */
    val displayName: String
        get() = messages.lastOrNull { it.contactName.isNotBlank() }?.contactName.orEmpty()
}

/**
 * 虚拟短信本地仓库。
 *
 * 刻意不引入 Room：数据量是几十到几百条，单文件 JSON + SharedPreferences 足够，
 * 而且升级安装时随 backup 规则一起走，不会多一个 schema 迁移的维护负担。
 */
object VirtualSmsRepository {
    private const val PREFS_NAME = "qcall_virtual_sms"
    private const val KEY_MESSAGES = "messages"

    private var prefs: SharedPreferences? = null

    private val _threads = MutableStateFlow<List<VirtualSmsThread>>(emptyList())
    val threads: StateFlow<List<VirtualSmsThread>> = _threads.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        reload()
    }

    private fun reload() {
        _threads.value = group(readAll())
    }

    private fun readAll(): List<VirtualSms> {
        val raw = prefs?.getString(KEY_MESSAGES, null)
        if (raw.isNullOrBlank()) return emptyList()
        val out = ArrayList<VirtualSms>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                out.add(VirtualSms.fromJson(item))
            }
        }
        return out
    }

    private fun writeAll(list: List<VirtualSms>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        prefs?.edit()?.putString(KEY_MESSAGES, arr.toString())?.apply()
    }

    private fun group(list: List<VirtualSms>): List<VirtualSmsThread> {
        return list.groupBy { it.address }
            .map { (address, messages) ->
                VirtualSmsThread(address, messages.sortedBy { it.timestamp })
            }
            .filter { it.messages.isNotEmpty() }
            .sortedByDescending { it.last.timestamp }
    }

    fun all(): List<VirtualSms> = readAll()

    fun thread(address: String): VirtualSmsThread? =
        _threads.value.firstOrNull { it.address == address }

    fun append(message: VirtualSms) {
        val list = readAll().toMutableList()
        list.add(message)
        writeAll(list)
        _threads.value = group(list)
    }

    fun upsert(message: VirtualSms) {
        val list = readAll().toMutableList()
        val index = list.indexOfFirst { it.id == message.id }
        if (index >= 0) list[index] = message else list.add(message)
        writeAll(list)
        _threads.value = group(list)
    }

    fun pending(): List<VirtualSms> = _threads.value
        .flatMap { it.messages }
        .filter { it.pendingWrite }

    fun markWritten(message: VirtualSms, systemUri: String?): VirtualSms {
        val updated = message.copy(writtenToSystem = true, pendingWrite = false, systemUri = systemUri)
        upsert(updated)
        return updated
    }

    fun deleteThread(address: String) {
        val list = readAll().filterNot { it.address == address }
        writeAll(list)
        _threads.value = group(list)
    }

    fun deleteMessage(id: String) {
        val list = readAll().filterNot { it.id == id }
        writeAll(list)
        _threads.value = group(list)
    }

    fun clearAll() {
        prefs?.edit()?.remove(KEY_MESSAGES)?.apply()
        _threads.value = emptyList()
    }
}
