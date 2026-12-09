package com.sunff.nosemorehealth.domain

import com.sunff.nosemorehealth.data.Granularity

/**
 * 救援页中段的动作。外壳（60 秒计时 + 不许跳过）统一，中段按类目换。
 *
 * 换的是「对抗什么」：短视频的冲动是手已经点下去了，呼吸接不住，得先拖延；
 * 赌博的冲动里混着金额，光呼吸没用，得先把钱算清楚。
 */
enum class RescueStep {
    /** 呼吸引导。适合冲动呈波峰、十几分钟会落的行为。 */
    BREATHING,

    /** 延迟十分钟再决定，并把「现在想干什么」写下来。 */
    DELAY_10,

    /** 先写下这次准备输多少、输了会怎样。 */
    COST_ACCOUNTING
}

data class SubTag(val id: String, val name: String)

/**
 * 类目 = 一套参数，不是一段 if 分支。
 *
 * 加类目几乎零代码成本，成本全在`buildable=false` 的那部分：标签要准、文案要贴。
 * 所以只把真正写过文案的两套标为 ready，其余先挂着「套框架」。
 */
data class Category(
    val id: String,
    val name: String,
    /** 计量语义：事件级（有明确时刻的一次）还是日结级（一天最多记一次）。 */
    val granularity: String,
    /** 大类本身没有行为时（如「戒手机」），必须选一个子标签才能开始。 */
    val requiresSubTag: Boolean,
    val subTags: List<SubTag>,
    val triggerTags: List<String>,
    val places: List<String>,
    val rescueStep: RescueStep,
    /** 是否已经为这一类写好专属文案与标签细节。 */
    val detailed: Boolean,
    /**
     * 首页顶栏要不要把这个名字藏起来。
     *
     * 只有「戒色」标了 true：手机是可能被旁人瞥见的设备，而首页标题就在最上面。
     * 藏的位置**只限顶栏** —— 档案面板、历史详情仍然写全名，
     * 因为点进去是有意识的操作，而瞟一眼不是。
     */
    val discreet: Boolean = false
) {
    fun subTag(id: String?): SubTag? = subTags.firstOrNull { it.id == id }

    /** 「戒手机·短视频」这种带子标签的显示名。 */
    fun displayNameOf(subTagId: String?): String {
        val sub = subTag(subTagId) ?: return name
        return "$name·${sub.name}"
    }

    /** 首页顶栏标题：敏感类目换成中性词，别的照旧。 */
    fun homeTitleOf(subTagId: String?): String =
        if (discreet) DISCREET_TITLE else displayNameOf(subTagId)

    companion object {
        val GOAL_PRESETS = listOf(30, 90, 180, 365)
        const val DEFAULT_GOAL_DAYS = 90

        /** 顶栏里替代敏感类目名的中性词。不带任何指向，看一眼记不住。 */
        const val DISCREET_TITLE = "这一段"
    }
}

/**
 * 内置类目表。**不走网络** —— 通用化之后如果还去拉配置，"纯本地"的招牌就站不住。
 *
 * `detailed = false` 的类目共用一套中立标签（无聊 / 压力 / 习惯 / 情绪 / 环境），
 * 够用但不够准：它们的预警先验会在头两周明显偏弱，这是没写细节的直接代价。
 */
object Categories {

    val PORN = Category(
        id = "porn",
        name = "戒色",
        granularity = Granularity.EVENT,
        requiresSubTag = false,
        subTags = emptyList(),
        triggerTags = listOf("无聊", "独处", "熬夜", "情绪差", "刷到内容"),
        places = listOf("床上", "厕所", "沙发", "其他"),
        rescueStep = RescueStep.BREATHING,
        detailed = true,
        discreet = true
    )

    val PHONE = Category(
        id = "phone",
        name = "戒手机",
        granularity = Granularity.DAILY,
        requiresSubTag = true,
        subTags = listOf(
            SubTag("shortvideo", "短视频"),
            SubTag("game", "游戏"),
            SubTag("social", "社交"),
            SubTag("news", "资讯")
        ),
        triggerTags = listOf("无聊", "躺床上", "睡前", "焦虑", "刷到停不下来"),
        places = listOf("床上", "沙发", "厕所", "通勤"),
        rescueStep = RescueStep.DELAY_10,
        detailed = true
    )

    val ALCOHOL = Category(
        id = "alcohol",
        name = "戒酒",
        granularity = Granularity.EVENT,
        requiresSubTag = false,
        subTags = emptyList(),
        triggerTags = listOf("应酬", "压力大", "朋友劝", "一个人待着", "习惯性"),
        places = listOf("饭桌", "酒吧", "家里", "路上"),
        rescueStep = RescueStep.BREATHING,
        detailed = false
    )

    val GAMBLING = Category(
        id = "gambling",
        name = "戒赌",
        granularity = Granularity.EVENT,
        requiresSubTag = false,
        subTags = emptyList(),
        triggerTags = listOf("输了想追", "赢了想再赢", "发工资", "无聊", "被人激"),
        places = listOf("家里", "手机上", "棋牌室", "外面"),
        rescueStep = RescueStep.COST_ACCOUNTING,
        detailed = false
    )

    val CUSTOM = Category(
        id = "custom",
        name = "自定义",
        granularity = Granularity.EVENT,
        requiresSubTag = false,
        subTags = emptyList(),
        triggerTags = listOf("无聊", "压力", "习惯", "情绪", "环境"),
        places = listOf("家里", "外面", "床上", "其他"),
        rescueStep = RescueStep.BREATHING,
        detailed = false
    )

    val ALL = listOf(PORN, PHONE, ALCOHOL, GAMBLING, CUSTOM)

    fun byId(id: String?): Category = ALL.firstOrNull { it.id == id } ?: CUSTOM

    /** 老档案可能存着已经下线的类目 id，取不到就退回自定义，不能让首页崩掉。 */
    fun of(categoryId: String?, subTagId: String?): Resolved {
        val c = byId(categoryId)
        val sub = c.subTag(subTagId)
        return Resolved(c, sub, c.displayNameOf(sub?.id))
    }

    /**
     * 文案包 id。类目 → 一套文案，不认识的一律走中立包，
     * 所以加类目不需要同时加 60 条文案（也就不会因为没写文案而崩）。
     */
    fun packOf(categoryId: String?): String = when (categoryId) {
        PORN.id -> QuotePackIds.PORN
        PHONE.id -> QuotePackIds.PHONE
        else -> QuotePackIds.NEUTRAL
    }

    data class Resolved(val category: Category, val subTag: SubTag?, val displayName: String) {
        /** 首页顶栏标题（敏感类目已隐去）。 */
        val homeTitle: String get() = category.homeTitleOf(subTag?.id)

        val quotePack: String get() = packOf(category.id)

        val triggerTags: List<String> get() = when {
            category.id == "phone" && subTag?.id == "shortvideo" -> category.triggerTags
            category.id == "phone" -> listOf("无聊", "睡前", "逃避", "习惯", "被打断")
            else -> category.triggerTags
        }

        val places: List<String> get() = when {
            category.id == "phone" && subTag?.id == "shortvideo" -> category.places
            category.id == "phone" -> listOf("家里", "通勤", "工位", "外面")
            else -> category.places
        }
    }
}
