package com.byj.app.data

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

data class SiteConfig(
    val siteName: String,
    val logo: String?,
    val popupNotice: String?,
    val maintenance: Boolean,
    val loginImage: String? = null,
    val recordNo: String? = null,
)

data class Captcha(val enabled: Boolean, val imgBase64: String?, val uuid: String?)

data class User(
    val uid: String?,
    val account: String?,
    val name: String?,
    val money: Double,
    val totalRecharge: Double,
    val email: String?,
    val avatar: String? = null,
    val priceRate: Double? = null,
    val queryCount: Int = 0,
    val orderCount: Int = 0,
    val inviteCode: String? = null,
    val apiKeyOpened: Boolean = false,
    val vipStatus: Int = 0,
    val notice: String? = null,
    val createTime: String? = null,
    val lastLoginTime: String? = null,
    val parentAccount: String? = null,
    val parentNotice: String? = null,
    val dockIp: String? = null,
)

data class HomeStats(
    val thisMonth: Int,
    val today: Int,
    val yesterday: Int = 0,
    val lastMonth: Int = 0,
    val inProgress: Int = 0,
    val pendingTickets: Int = 0,
)

data class HomeTodo(
    val pendingSubmit: Int = 0,
    val submitFailed: Int = 0,
    val inProgress: Int = 0,
    val pendingTickets: Int = 0,
) {
    val total: Int get() = pendingSubmit + submitFailed + inProgress + pendingTickets
}

data class Notice(
    val id: String,
    val title: String,
    val time: String?,
    val content: String?,
    val top: Boolean = false,
)

data class Category(
    val id: String,
    val name: String,
    val badge: String?,
    val badgeColor: String? = null,
) {
    val label: String get() = name
    val value: String get() = id
}

data class Course(
    val cid: Long,
    val name: String,
    val price: Double,
    val priceLabel: String,
    val noCheck: Boolean,
    val noticeType: String?,
    val categoryId: Long?,
    val collected: Boolean,
    val teacherName: String?,
    val content: String? = null,
    val school: String? = null,
    val image: String? = null,
)

data class CoursePage(val rows: List<Course>, val hasMore: Boolean)

data class RankItem(val cid: Long, val name: String, val rank: Int)

data class ParamOption(val label: String, val value: String)

data class ParamDef(
    val name: String,
    val title: String,
    val type: String,
    val style: String?,
    val defVal: String?,
    val min: Double?,
    val max: Double?,
    val min2: Double?,
    val unit: String?,
    val options: List<ParamOption>,
    val placeholder: String? = null,
) {
    val isRange: Boolean
        get() = (type == "number" || type == "input-number") &&
            ((style ?: "").endsWith("2") || (defVal ?: "").contains("~"))

    val isNumber: Boolean
        get() = type == "number" || type == "input-number" || type == "dual"

    val default: String
        get() = when (type) {
            "switch" -> if (defVal == "1") "1" else "0"
            else -> defVal ?: ""
        }
}

data class CourseExpand(
    val remarks: List<String>,
    val cities: List<String>,
    val config: List<ParamDef>,
)

data class Subject(
    val id: String,
    val name: String,
    val teacherName: String?,
    val checked: Boolean = false,
)

data class AccountQuery(
    val school: String,
    val account: String,
    val password: String,
    val success: Boolean,
    val msg: String,
    val studentName: String?,
    val subjects: List<Subject>,
)

data class OrderRow(
    val oid: String,
    val courseName: String,
    val subjectName: String,
    val school: String,
    val account: String,
    val status: String,
    val process: String,
    val createTime: String,
    val fee: Double,
    val password: String = "",
    val studentName: String = "",
    val updateTime: String = "",
    val remarks: String = "",
    val cid: Long = 0,
) {
    val progress: Float
        get() {
            val n = process.replace("%", "").trim().toDoubleOrNull() ?: return 0f
            return (n.coerceIn(0.0, 100.0) / 100.0).toFloat()
        }
}

data class OrderPage(val rows: List<OrderRow>, val total: Int)

data class RechargeMethod(val value: String, val label: String)

data class GiftRule(val amount: Double, val ratio: Double)

data class RechargeConfig(
    val balance: Double,
    val totalRecharge: Double,
    val onlineAllowed: Boolean,
    val onlineReady: Boolean,
    val minAmount: Double,
    val methods: List<RechargeMethod>,
    val giftRules: List<GiftRule>,
    val cardAllowed: Boolean,
    val notice: String?,
    val noticeFrom: String?,
)

data class RechargeRecord(
    val oid: String,
    val outTradeNo: String,
    val type: String,
    val money: Double,
    val createTime: String?,
    val paidTime: String?,
    val status: Int,
    val checkable: Boolean,
)

data class CardRecord(
    val id: String,
    val content: String,
    val money: Double,
    val createTime: String?,
    val raw: String,
)

data class WorkMessage(
    val fromAdmin: Boolean,
    val content: String,
    val time: String?,
    val images: List<String> = emptyList(),
)

data class WorkTicket(
    val gid: String,
    val oid: String,
    val type: String,
    val content: String,
    val answer: String,
    val status: String,
    val createTime: String?,
    val courseName: String?,
    val subjectName: String?,
    val orderAccount: String?,
    val messages: List<WorkMessage>,
)

data class WorkPage(val rows: List<WorkTicket>, val total: Int)

data class SuperiorInfo(
    val name: String?,
    val account: String?,
    val inviteCode: String?,
    val notice: String?,
    val myNotice: String?,
)

data class ChatState(
    val enabled: Boolean = true,
    val allowed: Boolean = true,
    val admin: Boolean = false,
    val minMoney: Double = 0.0,
    val myMoney: Double = 0.0,
    val muted: Boolean = false,
    val muteReason: String = "",
    val lacks: List<String> = emptyList(),
)

data class ChatReply(
    val id: String,
    val uid: String,
    val name: String,
    val content: String,
    val recalled: Boolean,
    val missing: Boolean,
)

data class ChatMessage(
    val id: String,
    val uid: String,
    val name: String,
    val avatar: String?,
    val account: String,
    val admin: Boolean,
    val mine: Boolean,
    val type: String,
    val content: String,
    val recalled: Boolean,
    val createTime: String,
    val reply: ChatReply?,
)

data class WheelPrize(
    val id: String,
    val name: String,
    val amount: Double,
)

data class WheelLog(
    val name: String,
    val time: String,
    val price: Double,
    val amount: Double,
)

data class WheelFeed(
    val who: String,
    val name: String,
)

data class WheelStats(
    val todayCount: Int = 0,
    val todayIncome: Double = 0.0,
    val todayCost: Double = 0.0,
    val todayWin: Double = 0.0,
    val yesterdayCount: Int = 0,
    val yesterdayIncome: Double = 0.0,
)

data class WheelState(
    val enabled: Boolean = false,
    val price: Double = 0.0,
    val prizes: List<WheelPrize> = emptyList(),
    val logs: List<WheelLog> = emptyList(),
    val feed: List<WheelFeed> = emptyList(),
    val poolEmpty: Boolean = false,
    val balance: Double = 0.0,
    val stats: WheelStats = WheelStats(),
)

data class WheelSpinResult(
    val balance: Double = 0.0,
    val index: Int = 0,
    val amount: Double = 0.0,
    val name: String = "",
)

data class WheelTenItem(
    val index: Int = 0,
    val name: String = "",
    val amount: Double = 0.0,
)

data class WheelTenResult(
    val balance: Double = 0.0,
    val items: List<WheelTenItem> = emptyList(),
    val totalAmount: Double = 0.0,
    val totalPrice: Double = 0.0,
)

// ------------------------------------------------------------------- 解析

fun JsonElement.toSiteConfig(): SiteConfig {
    val o = obj()
    return SiteConfig(
        siteName = o.str("siteName") ?: "白玉京",
        logo = o.str("logo"),
        popupNotice = o.str("popupNotice"),
        maintenance = o.bool("maintenanceEnabled") ?: false,
        loginImage = o.str("loginImage"),
        recordNo = o.str("recordNo"),
    )
}

fun JsonElement.toCaptcha(): Captcha {
    val o = obj()
    return Captcha(
        enabled = o.bool("captchaEnabled") ?: false,
        imgBase64 = o.str("img"),
        uuid = o.str("uuid"),
    )
}

fun JsonElement.toUser(): User {
    val o = obj()
    return User(
        uid = o.str("uid"),
        account = o.str("account"),
        name = o.str("name"),
        money = o.num("money") ?: 0.0,
        totalRecharge = o.num("totalRecharge") ?: 0.0,
        email = o.str("email"),
        avatar = o.str("avatar"),
        priceRate = o.num("priceRate"),
        queryCount = o.int("queryCount") ?: 0,
        orderCount = o.int("orderCount") ?: 0,
        inviteCode = o.str("inviteCode"),
        apiKeyOpened = o.bool("apiKeyOpened") ?: false,
        vipStatus = o.int("vipStatus") ?: 0,
        notice = o.str("notice"),
        createTime = o.str("createTime"),
        lastLoginTime = o.str("lastLoginTime"),
        parentAccount = o.str("parentAccount"),
        parentNotice = o.str("parentNotice"),
        dockIp = o.str("dockIp"),
    )
}

fun JsonElement.toHomeStats(): HomeStats {
    val o = obj()
    return HomeStats(
        thisMonth = o.int("thisMonth") ?: 0,
        today = o.int("today") ?: 0,
        yesterday = o.int("yesterday") ?: 0,
        lastMonth = o.int("lastMonth") ?: 0,
        inProgress = o.int("inProgress") ?: 0,
        pendingTickets = o.int("pendingTickets") ?: 0,
    )
}

fun JsonElement.toHomeTodo(): HomeTodo {
    val o = obj()
    return HomeTodo(
        pendingSubmit = o.int("pendingSubmit") ?: 0,
        submitFailed = o.int("submitFailed") ?: 0,
        inProgress = o.int("inProgress") ?: 0,
        pendingTickets = o.int("pendingTickets") ?: 0,
    )
}

fun JsonElement.toNotice(): Notice {
    val o = obj()
    return Notice(
        id = o.str("id") ?: "",
        title = o.str("title") ?: "站点通知",
        time = o.str("time") ?: o.str("createTime"),
        content = o.str("content"),
        top = (o.int("top") ?: 0) == 1,
    )
}

fun JsonElement.toCategory(): Category {
    val o = obj()
    return Category(
        id = o.str("id") ?: o.str("value") ?: "",
        name = o.str("name") ?: o.str("label") ?: "分类",
        badge = o.str("badge")?.takeIf { it.isNotBlank() },
        badgeColor = o.str("badgeColor"),
    )
}

fun JsonElement.toCourse(): Course {
    val o = obj()
    return Course(
        cid = (o.num("cid") ?: 0.0).toLong(),
        name = o.str("name") ?: "未知课程",
        price = o.num("price") ?: 0.0,
        priceLabel = o.str("priceLabel") ?: "¥",
        noCheck = o.bool("noCheck") ?: false,
        noticeType = o.str("noticeType"),
        categoryId = o.num("categoryId")?.toLong(),
        collected = o.bool("collected") ?: false,
        teacherName = o.str("teacherName"),
        content = o.str("content"),
        school = o.str("school"),
        image = o.str("img")?.takeIf { it.isNotBlank() },
    )
}

fun JsonElement.toParamDef(): ParamDef {
    val o = obj()
    val opts = o.list("options").map {
        val p = it.obj()
        ParamOption(p.str("label") ?: "", p.str("value") ?: "")
    }
    val rawType = o.str("type") ?: "text"
    return ParamDef(
        name = o.str("name") ?: o.str("value") ?: "",
        title = o.str("title") ?: o.str("label") ?: o.str("name") ?: o.str("value") ?: "",
        type = if (rawType == "input-number") "number" else rawType,
        style = o.str("style"),
        defVal = o.str("defVal") ?: o.str("defaultValue"),
        min = o.num("minVal"),
        max = o.num("maxVal"),
        min2 = o.num("min2"),
        unit = o.str("unit"),
        options = opts,
        placeholder = o.str("placeholder"),
    )
}

fun JsonElement.toCourseExpand(): CourseExpand {
    val o = obj()
    fun text(el: JsonElement): String =
        (el as? JsonPrimitive)?.contentOrNull ?: ""
    return CourseExpand(
        remarks = o.list("remarks").map { text(it) }.filter { it.isNotBlank() },
        cities = o.list("cities").map { text(it) }.filter { it.isNotBlank() },
        config = o.list("config").map { it.toParamDef() },
    )
}

fun JsonElement.toSubject(): Subject {
    val o = obj()
    return Subject(
        id = o.str("id") ?: "",
        name = o.str("name") ?: "",
        teacherName = o.str("teacherName"),
    )
}

fun JsonElement.toAccountQuery(): AccountQuery {
    val o = obj()
    return AccountQuery(
        school = o.str("school") ?: "",
        account = "",
        password = "",
        success = o.bool("success") ?: false,
        msg = o.str("msg") ?: "",
        studentName = o.str("studentName"),
        subjects = o.list("subjects").map { it.toSubject() },
    )
}

fun JsonElement.toOrderRow(): OrderRow {
    val o = obj()
    return OrderRow(
        oid = o.str("oid") ?: "",
        courseName = o.str("courseName") ?: o.str("name") ?: "课程订单",
        subjectName = o.str("subjectName") ?: "未填写科目",
        school = o.str("school") ?: "自动识别",
        account = o.str("account") ?: "",
        status = o.str("status") ?: "",
        process = o.str("process") ?: "",
        createTime = o.str("createTime") ?: "",
        fee = o.num("fee") ?: 0.0,
        password = o.str("password") ?: "",
        studentName = o.str("studentName") ?: "",
        updateTime = o.str("updateTime") ?: "",
        remarks = o.str("remarks") ?: "",
        cid = (o.num("cid") ?: 0.0).toLong(),
    )
}

fun JsonObject.toCoursePage(): CoursePage = CoursePage(
    rows = list("rows").map { it.toCourse() },
    hasMore = bool("hasMore") ?: false,
)

fun JsonObject.toOrderPage(): OrderPage = OrderPage(
    rows = list("rows").map { it.toOrderRow() },
    total = int("total") ?: 0,
)

fun JsonElement.toRankList(): List<RankItem> {
    val o = obj()
    val rows = if (o.containsKey("rows")) o.list("rows") else arr()
    return rows.mapIndexed { idx, el ->
        val p = el.obj()
        RankItem(
            cid = (p.num("cid") ?: 0.0).toLong(),
            name = p.str("name") ?: "课程",
            rank = p.int("rank") ?: (idx + 1),
        )
    }
}

fun JsonElement.toRechargeConfig(): RechargeConfig {
    val o = obj()
    return RechargeConfig(
        balance = o.num("balance") ?: 0.0,
        totalRecharge = o.num("totalRecharge") ?: 0.0,
        onlineAllowed = o.bool("onlineAllowed") ?: false,
        onlineReady = o.bool("onlineReady") ?: false,
        minAmount = o.num("minAmount") ?: 10.0,
        methods = o.list("methods").map {
            val p = it.obj()
            RechargeMethod(p.str("value") ?: "", p.str("label") ?: "")
        }.filter { it.value.isNotBlank() },
        giftRules = o.list("giftRules").map {
            val p = it.obj()
            GiftRule(p.num("amount") ?: 0.0, p.num("ratio") ?: 0.0)
        },
        cardAllowed = o.bool("cardAllowed") ?: false,
        notice = o.str("notice"),
        noticeFrom = o.str("noticeFrom"),
    )
}

fun JsonElement.toRechargeRecord(): RechargeRecord {
    val o = obj()
    return RechargeRecord(
        oid = o.str("oid") ?: "",
        outTradeNo = o.str("outTradeNo") ?: "",
        type = o.str("type") ?: "",
        money = o.num("money") ?: 0.0,
        createTime = o.str("createTime"),
        paidTime = o.str("paidTime"),
        status = o.int("status") ?: 0,
        checkable = o.bool("checkable") ?: false,
    )
}

fun JsonElement.toCardRecord(): CardRecord {
    val o = obj()
    val content = o.str("content") ?: o.str("cardNo") ?: o.str("code") ?: o.str("card") ?: o.toString()
    val masked = if (content.length > 24) content.take(10) + "…" + content.takeLast(6) else content
    return CardRecord(
        id = o.str("id") ?: o.str("oid") ?: "",
        content = masked,
        money = o.num("money") ?: o.num("amount") ?: 0.0,
        createTime = o.str("createTime") ?: o.str("useTime"),
        raw = o.toString(),
    )
}

fun JsonElement.toWorkMessage(): WorkMessage {
    val o = obj()
    return WorkMessage(
        fromAdmin = o.bool("fromAdmin") ?: false,
        content = o.str("content") ?: "",
        time = o.str("time"),
        images = o.list("images").mapNotNull { (it as? JsonPrimitive)?.contentOrNull },
    )
}

fun JsonElement.toWorkTicket(): WorkTicket {
    val o = obj()
    return WorkTicket(
        gid = o.str("gid") ?: o.str("id") ?: "",
        oid = o.str("oid") ?: "",
        type = o.str("type") ?: "工单",
        content = o.str("content") ?: "",
        answer = o.str("answer") ?: "",
        status = o.str("status") ?: "",
        createTime = o.str("createTime"),
        courseName = o.str("courseName"),
        subjectName = o.str("subjectName"),
        orderAccount = o.str("orderAccount"),
        messages = o.list("messages").map { it.toWorkMessage() },
    )
}

fun JsonObject.toWorkPage(): WorkPage = WorkPage(
    rows = list("rows").map { it.toWorkTicket() },
    total = int("total") ?: 0,
)

fun JsonElement.toSuperiorInfo(): SuperiorInfo {
    val o = obj()
    return SuperiorInfo(
        name = o.str("name"),
        account = o.str("account"),
        inviteCode = o.str("inviteCode"),
        notice = o.str("notice"),
        myNotice = o.str("myNotice"),
    )
}

fun JsonElement.toChatState(): ChatState {
    val o = obj()
    return ChatState(
        enabled = o.bool("enabled") ?: true,
        allowed = o.bool("allowed") ?: true,
        admin = o.bool("admin") ?: false,
        minMoney = o.num("minMoney") ?: 0.0,
        myMoney = o.num("myMoney") ?: 0.0,
        muted = o.bool("muted") ?: false,
        muteReason = o.str("muteReason") ?: "",
        lacks = o.list("lacks").mapNotNull { (it as? JsonPrimitive)?.contentOrNull },
    )
}

fun JsonElement.toChatReply(): ChatReply? {
    val o = this as? JsonObject ?: return null
    return ChatReply(
        id = o.str("id") ?: "",
        uid = o.str("uid") ?: "",
        name = o.str("name") ?: "",
        content = o.str("content") ?: "",
        recalled = o.bool("recalled") ?: false,
        missing = o.bool("missing") ?: false,
    )
}

fun JsonElement.toChatMessage(): ChatMessage {
    val o = obj()
    return ChatMessage(
        id = o.str("id") ?: "",
        uid = o.str("uid") ?: "",
        name = o.str("name") ?: "用户",
        avatar = o.str("avatar"),
        account = o.str("account") ?: "",
        admin = o.bool("admin") ?: false,
        mine = o.bool("mine") ?: false,
        type = o.str("type") ?: "text",
        content = o.str("content") ?: "",
        recalled = o.bool("recalled") ?: false,
        createTime = o.str("createTime") ?: "",
        reply = o["reply"]?.toChatReply(),
    )
}

fun JsonElement.toWheelState(): WheelState {
    val o = obj()
    val s = o.obj("stats")
    return WheelState(
        enabled = o.bool("enabled") ?: false,
        price = o.num("price") ?: 0.0,
        prizes = o.list("prizes").map { el ->
            val p = el.obj()
            WheelPrize(
                id = p.str("id") ?: p.num("id")?.toLong()?.toString() ?: "",
                name = p.str("name") ?: "神秘奖品",
                amount = p.num("amount") ?: 0.0,
            )
        },
        logs = o.list("logs").map { el ->
            val p = el.obj()
            WheelLog(
                name = p.str("name") ?: p.str("prize") ?: "抽奖",
                time = p.str("time") ?: p.str("createTime") ?: "",
                price = p.num("price") ?: 0.0,
                amount = p.num("amount") ?: 0.0,
            )
        },
        feed = o.list("feed").map { el ->
            val p = el.obj()
            WheelFeed(
                who = p.str("who") ?: p.str("user") ?: "用户",
                name = p.str("name") ?: p.str("prize") ?: "奖品",
            )
        },
        poolEmpty = o.bool("poolEmpty") ?: false,
        balance = o.num("balance") ?: 0.0,
        stats = WheelStats(
            todayCount = s?.int("todayCount") ?: 0,
            todayIncome = s?.num("todayIncome") ?: 0.0,
            todayCost = s?.num("todayCost") ?: 0.0,
            todayWin = s?.num("todayWin") ?: 0.0,
            yesterdayCount = s?.int("yesterdayCount") ?: 0,
            yesterdayIncome = s?.num("yesterdayIncome") ?: 0.0,
        ),
    )
}

fun JsonElement.toWheelSpinResult(): WheelSpinResult {
    val o = obj()
    return WheelSpinResult(
        balance = o.num("balance") ?: 0.0,
        index = o.int("index") ?: o.int("prizeIndex") ?: 0,
        amount = o.num("amount") ?: 0.0,
        name = o.str("name") ?: o.str("prizeName") ?: "奖品",
    )
}

fun JsonElement.toWheelTenResult(): WheelTenResult {
    val o = obj()
    return WheelTenResult(
        balance = o.num("balance") ?: 0.0,
        items = o.list("items").map { el ->
            val p = el.obj()
            WheelTenItem(
                index = p.int("index") ?: 0,
                name = p.str("name") ?: "奖品",
                amount = p.num("amount") ?: 0.0,
            )
        },
        totalAmount = o.num("totalAmount") ?: 0.0,
        totalPrice = o.num("totalPrice") ?: 0.0,
    )
}
