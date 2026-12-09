package com.sunff.nosemorehealth.domain

/** 一条文案落在哪个时段。挑选时先按时段对齐场景，再按类目包过滤。 */
enum class QuoteCategory { BOREDOM, SOLITUDE, LATE_NIGHT, LOW_MOOD, CONTENT }

/**
 * 来源。分两种，是为了**能说清楚每句话是谁的**：
 *
 * - `classic`：公有领域的古诗文、民国前格言，可以注明出处。
 * - `original`：本项目自写，不引用任何当代作者。
 *
 * 不抓现代网络鸡汤：来源不明的转载不等于可以再分发，
 * 开源仓库被投诉下架的首要原因就是这个。
 */
object QuoteSource {
    const val CLASSIC = "classic"
    const val ORIGINAL = "original"
}

/** 文案包 id。一个类目对应一个包，另有一个所有类目共用的中立包。 */
object QuotePackIds {
    const val PORN = "porn"
    const val PHONE = "phone"
    const val NEUTRAL = "neutral"
}

data class Quote(
    val id: String,
    val category: QuoteCategory,
    val text: String,
    /** 属于哪些包。中立包对所有类目可见，所以它不需要重复出现在每个包里。 */
    val packs: Set<String> = setOf(QuotePackIds.NEUTRAL),
    val source: String = QuoteSource.ORIGINAL,
    /** 出处，只有 classic 才有；界面上以小字附在文案下方。 */
    val from: String? = null
) {
    val isClassic: Boolean get() = source == QuoteSource.CLASSIC
}

/**
 * 内置文案库。160 条：戒色 60 + 手机 60 + 中立 40。
 *
 * 口径刻意保持中性：只描述机制、给具体动作，不做因果报应叙事，也不做身体恐吓。
 * 那类话短期刺激更强，但会把破戒变成"遭报应"，喂大羞耻感，
 * 而羞耻感正是隐瞒和复发的燃料 —— 和本项目"如实记录"的目标直接冲突。
 *
 * 文案是**内置常量**，不进数据库，因此也不进导出快照：
 * 它不含任何个人信息，且随版本走比随数据走更合理。
 */
object Quotes {

    val all: List<Quote> = QuoteLibrary.ALL

    /** 某个包实际能用的全部文案（含中立包）。 */
    fun ofPack(pack: String): List<Quote> = all.filter { it.packs.containsAllMatch(pack) }

    fun countOf(pack: String): Int = ofPack(pack).size

    private fun Set<String>.containsAllMatch(pack: String): Boolean =
        contains(pack) || (pack != QuotePackIds.NEUTRAL && contains(QuotePackIds.NEUTRAL))

    fun byId(id: String?): Quote? = pool.firstOrNull { it.id == id }

    /** 联网下载的文案包，跟内置的一起参与挑选；下载失败就等于没有。 */
    @Volatile
    private var extraPool: List<Quote> = emptyList()

    fun installExtra(quotes: List<Quote>) {
        extraPool = quotes
    }

    val pool: List<Quote> get() = if (extraPool.isEmpty()) all else all + extraPool

    /**
     * 救援时还没有触发源可依据（那要等填表才知道），所以按时段取类别。
     * 索引随分钟变化，同一个小时里不会一直撞到同一条。
     */
    fun pickForHour(
        hour: Int,
        pack: String = QuotePackIds.NEUTRAL,
        seedMinute: Long = System.currentTimeMillis() / 60_000L
    ): Quote {
        val slot = slotOf(hour)
        val usable = pool.filter { it.packs.containsAllMatch(pack) }

        val source = usable.filter { it.category == slot }
            .ifEmpty { usable }
            .ifEmpty { pool }
        val index = ((seedMinute % source.size + source.size) % source.size).toInt()
        return source[index]
    }

    fun slotOf(hour: Int): QuoteCategory = when (hour) {
        in 0..5 -> QuoteCategory.LATE_NIGHT
        in 6..11 -> QuoteCategory.CONTENT
        in 12..14 -> QuoteCategory.BOREDOM
        in 15..18 -> QuoteCategory.LOW_MOOD
        else -> QuoteCategory.SOLITUDE
    }
}

/** 替代动作清单：具体、五分钟内可执行、不需要任何准备。 */
val ALTERNATIVES = listOf(
    "冷水洗一把脸",
    "离开这个房间，去客厅或阳台站着",
    "做 20 个深蹲，做完再决定",
    "喝一大杯水，慢慢喝完",
    "出门走五分钟，不带耳机",
    "给一个人发条消息，随便聊两句",
    "开窗，深呼吸十次",
    "去洗个热水澡",
    "把手机放到另一个房间，回来躺下",
    "直接闭眼，允许自己睡过去"
)
