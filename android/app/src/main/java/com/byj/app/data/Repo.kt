package com.byj.app.data

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object Repo {

    suspend fun siteConfig(): SiteConfig =
        Api.data("GET", Sec.p(0)).toSiteConfig()

    suspend fun captcha(): Captcha =
        Api.data("GET", Sec.p(1)).toCaptcha()

    suspend fun login(account: String, password: String, code: String, uuid: String?): String {
        val body = buildJsonObject {
            put(Sec.f(0), account.trim())
            put(Sec.f(1), password)
            if (code.isNotBlank()) put(Sec.f(2), code.trim())
            if (!uuid.isNullOrBlank()) put(Sec.f(3), uuid)
            put(Sec.f(4), false)
        }
        val data = Api.data("POST", Sec.p(2), body = body).obj()
        val token = data.str("token") ?: data.str("accessToken")
        ?: throw ApiException(-1, "登录响应缺少 token")
        Session.saveToken(token)
        return token
    }

    suspend fun sendLoginEmailCode(account: String): String =
        Api.envelope(
            "POST", Sec.p(4),
            body = buildJsonObject { put(Sec.f(0), account.trim()) }
        ).str("msg") ?: "验证码已发送"

    suspend fun loginByCode(account: String, emailCode: String): String {
        val body = buildJsonObject {
            put(Sec.f(0), account.trim())
            put(Sec.f(5), emailCode.trim())
        }
        val data = Api.data("POST", Sec.p(3), body = body).obj()
        val token = data.str("token") ?: data.str("accessToken")
        ?: throw ApiException(-1, "登录响应缺少 token")
        Session.saveToken(token)
        return token
    }

    suspend fun logout() {
        runCatching { Api.envelope("POST", Sec.p(5), body = buildJsonObject { }) }
        Session.clear()
    }

    suspend fun info(): User = Api.data("GET", Sec.p(6)).toUser()

    suspend fun userCenter(): User = Api.data("GET", Sec.p(7)).toUser()

    suspend fun superior(): SuperiorInfo = Api.data("GET", Sec.p(13)).toSuperiorInfo()

    suspend fun changePassword(oldPassword: String, newPassword: String): String =
        Api.envelope(
            "PUT", Sec.p(8),
            body = buildJsonObject {
                put(Sec.f(6), oldPassword)
                put(Sec.f(7), newPassword)
            }
        ).str("msg") ?: "密码已修改"

    suspend fun sendBindEmailCode(email: String): String =
        Api.envelope(
            "POST", Sec.p(9),
            body = buildJsonObject { put(Sec.f(8), email.trim()) }
        ).str("msg") ?: "验证码已发送"

    suspend fun bindEmail(email: String, code: String): String =
        Api.envelope(
            "PUT", Sec.p(10),
            body = buildJsonObject {
                put(Sec.f(8), email.trim())
                put(Sec.f(2), code.trim())
            }
        ).str("msg") ?: "邮箱已绑定"

    suspend fun apiKey(create: Boolean): String {
        val path = if (create) Sec.p(11) else Sec.p(12)
        val data = Api.data("POST", path, body = buildJsonObject { }).obj()
        return data.str("key") ?: data.str("apiKey") ?: data.toString()
    }

    suspend fun homeStats(): HomeStats = Api.data("GET", Sec.p(45)).toHomeStats()

    suspend fun todo(): HomeTodo = Api.data("GET", Sec.p(46)).toHomeTodo()

    suspend fun rank(period: String = "month"): List<RankItem> =
        Api.data("GET", Sec.p(47), mapOf(Sec.f(31) to period)).toRankList()

    suspend fun notices(page: Int = 1, size: Int = 10): List<Notice> =
        Api.data(
            "GET", Sec.p(48),
            mapOf(Sec.f(33) to page.toString(), Sec.f(34) to size.toString())
        ).obj().list("rows").map { it.toNotice() }

    suspend fun categories(scope: String? = null): List<Category> =
        Api.data("GET", Sec.p(41), mapOf(Sec.f(40) to scope))
            .arr().map { it.toCategory() }

    suspend fun courses(
        category: String = "all",
        keyword: String? = null,
        offset: Int = 0,
        limit: Int = 50,
        scope: String? = null,
    ): CoursePage = Api.data(
        "GET", Sec.p(42),
        mapOf(
            Sec.f(41) to category,
            Sec.f(32) to keyword,
            Sec.f(42) to offset.toString(),
            Sec.f(43) to limit.toString(),
            Sec.f(40) to scope,
        )
    ).obj().toCoursePage()

    suspend fun directCourses(): List<Course> =
        Api.data("GET", Sec.p(43)).let { el ->
            if (el is kotlinx.serialization.json.JsonArray) el.map { it.toCourse() }
            else el.obj().list("rows").map { it.toCourse() }
        }

    suspend fun courseParams(cid: Long): List<ParamDef> =
        Api.data("GET", Sec.course(cid, 59)).arr().map { it.toParamDef() }

    suspend fun courseExpand(cid: Long): CourseExpand =
        Api.data("GET", Sec.course(cid, 49)).toCourseExpand()

    suspend fun collect(cid: Long): Boolean {
        val env = Api.envelope("POST", Sec.course(cid, 58), body = buildJsonObject { })
        val data = env["data"]
        return data?.obj()?.bool("collected")
            ?: data?.toString()?.trim('"')?.toBoolean()
            ?: false
    }

    suspend fun queryAccount(
        cid: Long, school: String, account: String, password: String
    ): AccountQuery {
        val body = buildJsonObject {
            put(Sec.f(9), cid)
            put(Sec.f(10), school)
            put(Sec.f(0), account)
            put(Sec.f(1), password)
        }
        val r = Api.data("POST", Sec.p(14), body = body).toAccountQuery()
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
            put(Sec.f(9), cid)
            put(Sec.f(11), buildJsonArray {
                accounts.filter { a -> a.subjects.any { it.checked } }.forEach { a ->
                    add(buildJsonObject {
                        put(Sec.f(10), a.school)
                        put(Sec.f(0), a.account)
                        put(Sec.f(1), a.password)
                        put(Sec.f(12), a.studentName ?: "")
                        put(Sec.f(13), buildJsonArray {
                            a.subjects.filter { it.checked }.forEach { s ->
                                add(buildJsonObject {
                                    put(Sec.f(25), s.id)
                                    put(Sec.f(26), s.name)
                                })
                            }
                        })
                    })
                }
            })
            put(Sec.f(14), jsonMap(params))
            if (remarks.isNotEmpty()) put(Sec.f(15), buildJsonArray { remarks.forEach { add(it) } })
            if (!city.isNullOrBlank()) put(Sec.f(16), city)
            if (config.isNotEmpty()) put(Sec.f(17), jsonMap(config))
        }
        return Api.envelope("POST", Sec.p(15), body = body).str("msg") ?: "下单成功"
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
            put(Sec.f(9), cid)
            put(Sec.f(18), content)
            put(Sec.f(14), jsonMap(params))
            if (remarks.isNotEmpty()) put(Sec.f(15), buildJsonArray { remarks.forEach { add(it) } })
            if (!city.isNullOrBlank()) put(Sec.f(16), city)
            if (config.isNotEmpty()) put(Sec.f(17), jsonMap(config))
        }
        return Api.envelope("POST", Sec.p(16), body = body).str("msg") ?: "下单成功"
    }

    suspend fun orders(
        page: Int,
        size: Int = 20,
        status: String? = null,
        keyword: String? = null,
    ): OrderPage {
        val q = mutableMapOf<String, String?>(
            Sec.f(33) to page.toString(),
            Sec.f(34) to size.toString(),
            Sec.f(35) to status,
        )
        if (!keyword.isNullOrBlank()) {
            val k = keyword.trim()
            when {
                k.matches(Regex("^\\d{1,19}$")) && k.length >= 12 -> q[Sec.f(36)] = k
                k.matches(Regex("^1\\d{10}$")) -> q[Sec.f(0)] = k
                k.matches(Regex("^[\\w@.\\-]+$")) && !k.contains("【") -> q[Sec.f(0)] = k
                else -> q[Sec.f(37)] = k
            }
        }
        return Api.data("GET", Sec.p(17), q).obj().toOrderPage()
    }

    suspend fun order(oid: String): JsonObject = Api.data("GET", Sec.orderDetail(oid)).obj()

    suspend fun orderLogs(oid: String): List<JsonElement> = Api.data("GET", Sec.order(oid, 57)).arr()

    suspend fun orderExpand(oid: String): CourseExpand {
        val d = Api.data("GET", Sec.order(oid, 49)).obj()["def"] ?: JsonObject(emptyMap())
        return d.toCourseExpand()
    }

    suspend fun orderExpandRaw(oid: String): JsonObject =
        Api.data("GET", Sec.order(oid, 49)).obj()

    suspend fun orderExpandUpdate(
        oid: String,
        remarks: List<String>,
        city: String,
        config: Map<String, String>,
    ): String =
        Api.envelope(
            "POST", Sec.order(oid, 49),
            body = buildJsonObject {
                put(Sec.f(15), buildJsonArray { remarks.forEach { add(it) } })
                if (city.isNotBlank()) put(Sec.f(16), city)
                put(Sec.f(17), jsonMap(config))
            }
        ).str("msg") ?: "修改成功"

    suspend fun orderDock(oid: String): String =
        Api.envelope("POST", Sec.order(oid, 50), body = buildJsonObject { }).str("msg") ?: "同步成功"

    suspend fun orderFastFlush(oid: String): String =
        Api.envelope("POST", Sec.order(oid, 51), body = buildJsonObject { }).str("msg") ?: "补刷请求已提交"

    suspend fun refresh(oids: List<String>): String =
        Api.envelope(
            "POST", Sec.p(19),
            body = buildJsonObject { put(Sec.f(24), buildJsonArray { oids.forEach { add(it) } }) }
        ).str("msg") ?: "已提交"

    suspend fun retry(oids: List<String>): String =
        Api.envelope(
            "POST", Sec.p(20),
            body = buildJsonObject { put(Sec.f(24), buildJsonArray { oids.forEach { add(it) } }) }
        ).str("msg") ?: "已提交"

    suspend fun cancelOrders(oids: List<String>): String =
        Api.envelope(
            "POST", Sec.p(21),
            body = buildJsonObject { put(Sec.f(24), buildJsonArray { oids.forEach { add(it) } }) }
        ).str("msg") ?: "已取消"

    suspend fun deleteOrders(oids: List<String>): String =
        Api.envelope(
            "POST", Sec.p(22),
            body = buildJsonObject { put(Sec.f(24), buildJsonArray { oids.forEach { add(it) } }) }
        ).str("msg") ?: "已删除"

    suspend fun refundOrders(oids: List<String>): String =
        Api.envelope(
            "POST", Sec.p(23),
            body = buildJsonObject { put(Sec.f(24), buildJsonArray { oids.forEach { add(it) } }) }
        ).str("msg") ?: "已提交退款"

    suspend fun orderStop(oid: String): String =
        Api.envelope("POST", Sec.order(oid, 53), body = buildJsonObject { }).str("msg") ?: "已停止"

    suspend fun orderPassword(oid: String, password: String): String =
        Api.envelope(
            "POST", Sec.order(oid, 52),
            body = buildJsonObject { put(Sec.f(1), password) }
        ).str("msg") ?: "已提交"

    suspend fun orderPriority(oid: String): String =
        Api.envelope("POST", Sec.order(oid, 54), body = buildJsonObject { }).str("msg") ?: "已加急"

    suspend fun orderInstant(oid: String): String =
        Api.envelope("POST", Sec.order(oid, 55), body = buildJsonObject { }).str("msg") ?: "已提交"

    suspend fun orderExamRetry(oid: String): String =
        Api.envelope("POST", Sec.order(oid, 56), body = buildJsonObject { }).str("msg") ?: "已提交"

    suspend fun cardUse(content: String): String =
        Api.envelope(
            "POST", Sec.p(24),
            body = buildJsonObject { put(Sec.f(18), content) }
        ).str("msg") ?: "充值成功"

    suspend fun cardQuery(content: String): String {
        val data = Api.data(
            "POST", Sec.p(25),
            body = buildJsonObject { put(Sec.f(18), content) }
        )
        return data.toString()
    }

    suspend fun rechargeConfig(): RechargeConfig =
        Api.data("GET", Sec.p(26)).toRechargeConfig()

    suspend fun rechargePay(money: Double, type: String): JsonObject =
        Api.data(
            "POST", Sec.p(27),
            body = buildJsonObject {
                put(Sec.f(19), money)
                put(Sec.f(20), type)
                put(Sec.f(21), "http://13.14.52:0000/app/pay")
            }
        ).obj()

    suspend fun rechargeRecords(page: Int = 1, size: Int = 20): List<RechargeRecord> =
        Api.data(
            "GET", Sec.p(28),
            mapOf(Sec.f(33) to page.toString(), Sec.f(34) to size.toString())
        ).let { el ->
            if (el is kotlinx.serialization.json.JsonArray) el.map { it.toRechargeRecord() }
            else el.obj().list("rows").map { it.toRechargeRecord() }
        }

    suspend fun cardRecords(page: Int = 1, size: Int = 20): List<CardRecord> =
        Api.data(
            "GET", Sec.p(29),
            mapOf(Sec.f(33) to page.toString(), Sec.f(34) to size.toString())
        ).let { el ->
            if (el is kotlinx.serialization.json.JsonArray) el.map { it.toCardRecord() }
            else el.obj().list("rows").map { it.toCardRecord() }
        }

    suspend fun works(page: Int = 1, size: Int = 20, status: String? = null): WorkPage =
        Api.data(
            "GET", Sec.p(34),
            mapOf(
                Sec.f(33) to page.toString(),
                Sec.f(34) to size.toString(),
                Sec.f(35) to status,
            )
        ).obj().toWorkPage()

    suspend fun work(gid: String): WorkTicket =
        Api.data("GET", Sec.workDetail(gid)).toWorkTicket()

    suspend fun uploadImage(path: String, bytes: ByteArray, filename: String, mime: String): String {
        val data = Api.uploadFile(path, "file", filename, mime, bytes).obj()
        return data.str("url") ?: data.str("path")
        ?: throw ApiException(-1, "上传成功但未返回图片地址")
    }

    suspend fun uploadTicketImage(bytes: ByteArray, filename: String, mime: String): String =
        uploadImage(Sec.p(36), bytes, filename, mime)

    suspend fun uploadChatImage(bytes: ByteArray, filename: String, mime: String): String =
        uploadImage(Sec.p(37), bytes, filename, mime)

    suspend fun workCreate(
        type: String,
        orderId: String,
        content: String,
        images: List<String> = emptyList(),
    ): String =
        Api.envelope(
            "POST", Sec.p(33),
            body = buildJsonObject {
                put(Sec.f(20), type)
                if (orderId.isNotBlank()) put(Sec.f(23), orderId.trim())
                put(Sec.f(18), content)
                if (images.isNotEmpty()) put(Sec.f(22), buildJsonArray { images.forEach { add(it) } })
            }
        ).str("msg") ?: "工单已提交"

    suspend fun workAnswer(
        gid: String,
        content: String,
        images: List<String> = emptyList(),
    ): String =
        Api.envelope(
            "POST", Sec.workDetail(gid) + Sec.p(60),
            body = buildJsonObject {
                put(Sec.f(18), content)
                if (images.isNotEmpty()) put(Sec.f(22), buildJsonArray { images.forEach { add(it) } })
            }
        ).str("msg") ?: "已回复"

    suspend fun workClose(gid: String): String =
        Api.envelope("POST", Sec.workDetail(gid) + Sec.p(61), body = buildJsonObject { }).str("msg") ?: "已关闭"

    suspend fun chatState(): ChatState =
        Api.data("GET", Sec.p(38)).toChatState()

    suspend fun chatMessages(afterId: String? = null): List<ChatMessage> =
        Api.data(
            "GET", Sec.p(39),
            mapOf(Sec.f(27) to afterId?.takeIf { it.isNotBlank() }),
        ).obj().list("messages").map { it.toChatMessage() }

    suspend fun chatSend(
        content: String,
        replyToId: String? = null,
        images: List<String> = emptyList(),
    ): List<ChatMessage> {
        val body = buildJsonObject {
            put(Sec.f(18), content)
            put(Sec.f(22), buildJsonArray { images.forEach { add(it) } })
            if (!replyToId.isNullOrBlank()) put(Sec.f(28), replyToId)
        }
        val data = Api.data("POST", Sec.p(39), body = body)
        val msgs = data.obj().list("messages").map { it.toChatMessage() }
        return msgs
    }

    suspend fun chatRecall(id: String): String =
        Api.envelope("POST", Sec.p(40) + id + Sec.p(62), body = buildJsonObject { }).str("msg") ?: "已撤回"

    suspend fun wheel(): WheelState =
        Api.data("GET", Sec.p(30)).toWheelState()

    suspend fun wheelSpin(): WheelSpinResult =
        Api.data("POST", Sec.p(31), body = buildJsonObject { }).toWheelSpinResult()

    suspend fun wheelSpinTen(): WheelTenResult =
        Api.data("POST", Sec.p(32), body = buildJsonObject { }).toWheelTenResult()

    private fun jsonMap(m: Map<String, String>) = buildJsonObject {
        m.forEach { (k, v) -> put(k, v) }
    }
}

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
