package com.byj.app.data

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * 业务仓库：一一对应 docs/API.md 里的接口。
 * 所有网络调用都在 Api 内部切到 IO 线程。
 */
object Repo {

    suspend fun siteConfig(): SiteConfig =
        Api.data("GET", "/system/site-config").toSiteConfig()

    suspend fun captcha(): Captcha =
        Api.data("GET", "/auth/captcha").toCaptcha()

    suspend fun login(account: String, password: String, code: String, uuid: String?): String {
        val body = buildJsonObject {
            put("account", account.trim())
            put("password", password)
            if (code.isNotBlank()) put("code", code.trim())
            if (!uuid.isNullOrBlank()) put("uuid", uuid)
            put("rememberDevice", false)
        }
        val data = Api.data("POST", "/auth/login", body = body).obj()
        val token = data.str("token") ?: data.str("accessToken")
        ?: throw ApiException(-1, "登录响应缺少 token")
        Session.saveToken(token)
        return token
    }

    suspend fun sendLoginEmailCode(account: String): String =
        Api.envelope(
            "POST", "/auth/email-code",
            body = buildJsonObject { put("account", account.trim()) }
        ).str("msg") ?: "验证码已发送"

    suspend fun loginByCode(account: String, emailCode: String): String {
        val body = buildJsonObject {
            put("account", account.trim())
            put("emailCode", emailCode.trim())
        }
        val data = Api.data("POST", "/auth/login-by-code", body = body).obj()
        val token = data.str("token") ?: data.str("accessToken")
        ?: throw ApiException(-1, "登录响应缺少 token")
        Session.saveToken(token)
        return token
    }

    suspend fun logout() {
        runCatching { Api.envelope("POST", "/auth/logout", body = buildJsonObject { }) }
        Session.clear()
    }

    suspend fun info(): User = Api.data("GET", "/auth/info").toUser()

    suspend fun userCenter(): User = Api.data("GET", "/user/center").toUser()

    suspend fun superior(): SuperiorInfo = Api.data("GET", "/user/center/superior").toSuperiorInfo()

    suspend fun changePassword(oldPassword: String, newPassword: String): String =
        Api.envelope(
            "PUT", "/user/center/password",
            body = buildJsonObject {
                put("oldPassword", oldPassword)
                put("newPassword", newPassword)
            }
        ).str("msg") ?: "密码已修改"

    suspend fun sendBindEmailCode(email: String): String =
        Api.envelope(
            "POST", "/user/center/email/code",
            body = buildJsonObject { put("email", email.trim()) }
        ).str("msg") ?: "验证码已发送"

    suspend fun bindEmail(email: String, code: String): String =
        Api.envelope(
            "PUT", "/user/center/email",
            body = buildJsonObject {
                put("email", email.trim())
                put("code", code.trim())
            }
        ).str("msg") ?: "邮箱已绑定"

    suspend fun apiKey(create: Boolean): String {
        val path = if (create) "/user/center/api-key" else "/user/center/api-key/reset"
        val data = Api.data("POST", path, body = buildJsonObject { }).obj()
        return data.str("key") ?: data.str("apiKey") ?: data.toString()
    }

    suspend fun homeStats(): HomeStats = Api.data("GET", "/home/order-stats").toHomeStats()

    suspend fun todo(): HomeTodo = Api.data("GET", "/home/todo").toHomeTodo()

    suspend fun rank(period: String = "month"): List<RankItem> =
        Api.data("GET", "/home/rank", mapOf("period" to period)).toRankList()

    suspend fun notices(page: Int = 1, size: Int = 10): List<Notice> =
        Api.data(
            "GET", "/notice/page",
            mapOf("pageNum" to page.toString(), "pageSize" to size.toString())
        ).obj().list("rows").map { it.toNotice() }

    suspend fun categories(scope: String? = null): List<Category> =
        Api.data("GET", "/course/categories", mapOf("scope" to scope))
            .arr().map { it.toCategory() }

    suspend fun courses(
        category: String = "all",
        keyword: String? = null,
        offset: Int = 0,
        limit: Int = 50,
        scope: String? = null,
    ): CoursePage = Api.data(
        "GET", "/course/query-courses/page",
        mapOf(
            "category" to category,
            "keyword" to keyword,
            "offset" to offset.toString(),
            "limit" to limit.toString(),
            "scope" to scope,
        )
    ).obj().toCoursePage()

    suspend fun directCourses(): List<Course> =
        Api.data("GET", "/course/direct-courses").let { el ->
            if (el is kotlinx.serialization.json.JsonArray) el.map { it.toCourse() }
            else el.obj().list("rows").map { it.toCourse() }
        }

    suspend fun courseParams(cid: Long): List<ParamDef> =
        Api.data("GET", "/course/$cid/params").arr().map { it.toParamDef() }

    suspend fun courseExpand(cid: Long): CourseExpand =
        Api.data("GET", "/course/$cid/expand").toCourseExpand()

    suspend fun collect(cid: Long): Boolean {
        val env = Api.envelope("POST", "/course/$cid/collect", body = buildJsonObject { })
        val data = env["data"]
        return data?.obj()?.bool("collected")
            ?: data?.toString()?.trim('"')?.toBoolean()
            ?: false
    }

    suspend fun queryAccount(
        cid: Long, school: String, account: String, password: String
    ): AccountQuery {
        val body = buildJsonObject {
            put("cid", cid)
            put("school", school)
            put("account", account)
            put("password", password)
        }
        val r = Api.data("POST", "/order/query-courses", body = body).toAccountQuery()
        return r.copy(account = account, password = password)
    }

    suspend fun submit(
        cid: Long,
        accounts: List<AccountQuery>,
        params: Map<String, String>,
        remarks: List<String> = emptyList(),
        city: String? = null,
        config: Map<String, String> = emptyMap(),
    ): String {
        val body = buildJsonObject {
            put("cid", cid)
            put("accounts", buildJsonArray {
                accounts.filter { a -> a.subjects.any { it.checked } }.forEach { a ->
                    add(buildJsonObject {
                        put("school", a.school)
                        put("account", a.account)
                        put("password", a.password)
                        put("studentName", a.studentName ?: "")
                        put("subjects", buildJsonArray {
                            a.subjects.filter { it.checked }.forEach { s ->
                                add(buildJsonObject {
                                    put("id", s.id)
                                    put("name", s.name)
                                })
                            }
                        })
                    })
                }
            })
            put("params", jsonMap(params))
            if (remarks.isNotEmpty()) put("remarks", buildJsonArray { remarks.forEach { add(it) } })
            if (!city.isNullOrBlank()) put("city", city)
            if (config.isNotEmpty()) put("config", jsonMap(config))
        }
        return Api.envelope("POST", "/order/submit", body = body).str("msg") ?: "下单成功"
    }

    suspend fun submitDirect(
        cid: Long,
        content: String,
        params: Map<String, String>,
        remarks: List<String> = emptyList(),
        city: String? = null,
        config: Map<String, String> = emptyMap(),
    ): String {
        val body = buildJsonObject {
            put("cid", cid)
            put("content", content)
            put("params", jsonMap(params))
            if (remarks.isNotEmpty()) put("remarks", buildJsonArray { remarks.forEach { add(it) } })
            if (!city.isNullOrBlank()) put("city", city)
            if (config.isNotEmpty()) put("config", jsonMap(config))
        }
        return Api.envelope("POST", "/order/submit-direct", body = body).str("msg") ?: "下单成功"
    }

    suspend fun orders(
        page: Int,
        size: Int = 20,
        status: String? = null,
        keyword: String? = null,
    ): OrderPage {
        val q = mutableMapOf<String, String?>(
            "pageNum" to page.toString(),
            "pageSize" to size.toString(),
            "status" to status,
        )
        if (!keyword.isNullOrBlank()) {
            val k = keyword.trim()
            when {
                k.matches(Regex("^\\d{1,19}$")) && k.length >= 12 -> q["oid"] = k
                k.matches(Regex("^1\\d{10}$")) -> q["account"] = k
                k.matches(Regex("^[\\w@.\\-]+$")) && !k.contains("【") -> q["account"] = k
                else -> q["courseName"] = k
            }
        }
        return Api.data("GET", "/order/page", q).obj().toOrderPage()
    }

    suspend fun order(oid: String): JsonObject = Api.data("GET", "/order/$oid").obj()

    suspend fun orderLogs(oid: String): List<JsonElement> = Api.data("GET", "/order/$oid/logs").arr()

    suspend fun orderExpand(oid: String): CourseExpand {
        val d = Api.data("GET", "/order/$oid/expand").obj()["def"] ?: JsonObject(emptyMap())
        return d.toCourseExpand()
    }

    suspend fun orderExpandRaw(oid: String): JsonObject =
        Api.data("GET", "/order/$oid/expand").obj()

    suspend fun orderExpandUpdate(
        oid: String,
        remarks: List<String>,
        city: String,
        config: Map<String, String>,
    ): String =
        Api.envelope(
            "POST", "/order/$oid/expand",
            body = buildJsonObject {
                put("remarks", buildJsonArray { remarks.forEach { add(it) } })
                if (city.isNotBlank()) put("city", city)
                put("config", jsonMap(config))
            }
        ).str("msg") ?: "修改成功"

    suspend fun orderDock(oid: String): String =
        Api.envelope("POST", "/order/$oid/dock", body = buildJsonObject { }).str("msg") ?: "同步成功"

    suspend fun orderFastFlush(oid: String): String =
        Api.envelope("POST", "/order/$oid/fast-flush", body = buildJsonObject { }).str("msg") ?: "补刷请求已提交"

    suspend fun refresh(oids: List<String>): String =
        Api.envelope(
            "POST", "/order/refresh",
            body = buildJsonObject { put("oids", buildJsonArray { oids.forEach { add(it) } }) }
        ).str("msg") ?: "已提交"

    suspend fun retry(oids: List<String>): String =
        Api.envelope(
            "POST", "/order/retry",
            body = buildJsonObject { put("oids", buildJsonArray { oids.forEach { add(it) } }) }
        ).str("msg") ?: "已提交"

    suspend fun cancelOrders(oids: List<String>): String =
        Api.envelope(
            "POST", "/order/cancel",
            body = buildJsonObject { put("oids", buildJsonArray { oids.forEach { add(it) } }) }
        ).str("msg") ?: "已取消"

    suspend fun deleteOrders(oids: List<String>): String =
        Api.envelope(
            "POST", "/order/delete",
            body = buildJsonObject { put("oids", buildJsonArray { oids.forEach { add(it) } }) }
        ).str("msg") ?: "已删除"

    suspend fun refundOrders(oids: List<String>): String =
        Api.envelope(
            "POST", "/order/refund",
            body = buildJsonObject { put("oids", buildJsonArray { oids.forEach { add(it) } }) }
        ).str("msg") ?: "已提交退款"

    suspend fun orderStop(oid: String): String =
        Api.envelope("POST", "/order/$oid/stop", body = buildJsonObject { }).str("msg") ?: "已停止"

    suspend fun orderPassword(oid: String, password: String): String =
        Api.envelope(
            "POST", "/order/$oid/password",
            body = buildJsonObject { put("password", password) }
        ).str("msg") ?: "已提交"

    suspend fun orderPriority(oid: String): String =
        Api.envelope("POST", "/order/$oid/priority", body = buildJsonObject { }).str("msg") ?: "已加急"

    suspend fun orderInstant(oid: String): String =
        Api.envelope("POST", "/order/$oid/instant", body = buildJsonObject { }).str("msg") ?: "已提交"

    suspend fun orderExamRetry(oid: String): String =
        Api.envelope("POST", "/order/$oid/exam-retry", body = buildJsonObject { }).str("msg") ?: "已提交"

    suspend fun cardUse(content: String): String =
        Api.envelope(
            "POST", "/finance/card/use",
            body = buildJsonObject { put("content", content) }
        ).str("msg") ?: "充值成功"

    suspend fun cardQuery(content: String): String {
        val data = Api.data(
            "POST", "/finance/card/query",
            body = buildJsonObject { put("content", content) }
        )
        return data.toString()
    }

    suspend fun rechargeConfig(): RechargeConfig =
        Api.data("GET", "/finance/recharge/config").toRechargeConfig()

    suspend fun rechargePay(money: Double, type: String): JsonObject =
        Api.data(
            "POST", "/finance/recharge/pay",
            body = buildJsonObject {
                put("money", money)
                put("type", type)
                put("returnUrl", "http://13.14.52:0000/app/pay")
            }
        ).obj()

    suspend fun rechargeRecords(page: Int = 1, size: Int = 20): List<RechargeRecord> =
        Api.data(
            "GET", "/finance/recharge/records",
            mapOf("pageNum" to page.toString(), "pageSize" to size.toString())
        ).let { el ->
            if (el is kotlinx.serialization.json.JsonArray) el.map { it.toRechargeRecord() }
            else el.obj().list("rows").map { it.toRechargeRecord() }
        }

    suspend fun cardRecords(page: Int = 1, size: Int = 20): List<CardRecord> =
        Api.data(
            "GET", "/finance/card/records",
            mapOf("pageNum" to page.toString(), "pageSize" to size.toString())
        ).let { el ->
            if (el is kotlinx.serialization.json.JsonArray) el.map { it.toCardRecord() }
            else el.obj().list("rows").map { it.toCardRecord() }
        }

    suspend fun works(page: Int = 1, size: Int = 20, status: String? = null): WorkPage =
        Api.data(
            "GET", "/work/page",
            mapOf(
                "pageNum" to page.toString(),
                "pageSize" to size.toString(),
                "status" to status,
            )
        ).obj().toWorkPage()

    suspend fun work(gid: String): WorkTicket =
        Api.data("GET", "/work/$gid").toWorkTicket()

    suspend fun uploadImage(path: String, bytes: ByteArray, filename: String, mime: String): String {
        val data = Api.uploadFile(path, "file", filename, mime, bytes).obj()
        return data.str("url") ?: data.str("path")
        ?: throw ApiException(-1, "上传成功但未返回图片地址")
    }

    suspend fun uploadTicketImage(bytes: ByteArray, filename: String, mime: String): String =
        uploadImage("/file/upload/ticket-image", bytes, filename, mime)

    suspend fun uploadChatImage(bytes: ByteArray, filename: String, mime: String): String =
        uploadImage("/file/upload/chat-image", bytes, filename, mime)

    suspend fun workCreate(
        type: String,
        orderId: String,
        content: String,
        images: List<String> = emptyList(),
    ): String =
        Api.envelope(
            "POST", "/work",
            body = buildJsonObject {
                put("type", type)
                if (orderId.isNotBlank()) put("orderId", orderId.trim())
                put("content", content)
                if (images.isNotEmpty()) put("images", buildJsonArray { images.forEach { add(it) } })
            }
        ).str("msg") ?: "工单已提交"

    suspend fun workAnswer(
        gid: String,
        content: String,
        images: List<String> = emptyList(),
    ): String =
        Api.envelope(
            "POST", "/work/$gid/answer",
            body = buildJsonObject {
                put("content", content)
                if (images.isNotEmpty()) put("images", buildJsonArray { images.forEach { add(it) } })
            }
        ).str("msg") ?: "已回复"

    suspend fun workClose(gid: String): String =
        Api.envelope("POST", "/work/$gid/close", body = buildJsonObject { }).str("msg") ?: "已关闭"

    suspend fun chatState(): ChatState =
        Api.data("GET", "/chat-hall/state").toChatState()

    suspend fun chatMessages(afterId: String? = null): List<ChatMessage> =
        Api.data(
            "GET", "/chat-hall/messages",
            mapOf("afterId" to afterId?.takeIf { it.isNotBlank() }),
        ).obj().list("messages").map { it.toChatMessage() }

    suspend fun chatSend(
        content: String,
        replyToId: String? = null,
        images: List<String> = emptyList(),
    ): List<ChatMessage> {
        val body = buildJsonObject {
            put("content", content)
            put("images", buildJsonArray { images.forEach { add(it) } })
            if (!replyToId.isNullOrBlank()) put("replyToId", replyToId)
        }
        val data = Api.data("POST", "/chat-hall/messages", body = body)
        val msgs = data.obj().list("messages").map { it.toChatMessage() }
        return msgs
    }

    suspend fun chatRecall(id: String): String =
        Api.envelope("POST", "/chat-hall/messages/$id/recall", body = buildJsonObject { }).str("msg") ?: "已撤回"

    // ----------------------------------------------------------- 抽奖转盘

    suspend fun wheel(): WheelState =
        Api.data("GET", "/wheel").toWheelState()

    suspend fun wheelSpin(): WheelSpinResult =
        Api.data("POST", "/wheel/spin", body = buildJsonObject { }).toWheelSpinResult()

    suspend fun wheelSpinTen(): WheelTenResult =
        Api.data("POST", "/wheel/spin-ten", body = buildJsonObject { }).toWheelTenResult()

    // ----------------------------------------------------------- 参数序列化

    private fun jsonMap(m: Map<String, String>) = buildJsonObject {
        m.forEach { (k, v) -> put(k, v) }
    }
}

/** 与前端 H() 一致：空值、默认值不下发。 */
fun buildParams(defs: List<ParamDef>, values: Map<String, String>): Map<String, String> {
    val out = mutableMapOf<String, String>()
    defs.forEach { d ->
        val v = (values[d.name] ?: "").trim()
        if (v.isEmpty()) return@forEach
        if (d.type != "seq" && d.type != "text" && v == d.default.trim()) return@forEach
        out[d.name] = v
    }
    return out
}

fun defaultParamValues(defs: List<ParamDef>): Map<String, String> =
    defs.associate { it.name to it.default }
