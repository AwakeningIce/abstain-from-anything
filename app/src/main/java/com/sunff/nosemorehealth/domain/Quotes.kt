package com.sunff.nosemorehealth.domain

enum class QuoteCategory { BOREDOM, SOLITUDE, LATE_NIGHT, LOW_MOOD, CONTENT }

data class Quote(val id: String, val category: QuoteCategory, val text: String)

/**
 * 内置文案库。90 条，5 类各 18 条。
 *
 * 口径刻意保持中性：只描述机制、给具体动作，不做因果报应叙事，也不做身体恐吓。
 * 那类话短期内刺激更强，但会把破戒变成"遭报应"，喂大羞耻感，
 * 而羞耻感正是隐瞒和复发的燃料 —— 和本项目"如实记录"的目标直接冲突。
 */
object Quotes {

    private val BOREDOM = listOf(
        "冲动常常不是欲望，只是手边没有别的事。",
        "无聊是一段空档，空档会自己找东西填。",
        "现在起身做一件具体的小事，比想明白更有用。",
        "你不是非做不可，你只是暂时没事做。",
        "换一个房间，这个念头会掉一半。",
        "身体在要刺激，不一定在要那个。",
        "十几分钟的空白，撑过去就没了。",
        "让手忙起来：洗个碗、收一下桌面。",
        "无聊的时候，人会把冲动估得比实际更强。",
        "现在这个感觉不是命令，是提议。",
        "出门走五分钟，回来时你已经换了一个人。",
        "有时候需要的只是一点声音：放首歌。",
        "空档不可怕，可怕的是拿手机去填它。",
        "你现在缺的是事做，不是释放。",
        "先做十个深蹲，再决定要不要继续想。",
        "一天里最危险的时刻，往往是最闲的时刻。",
        "把手机放到另一个房间，让无聊变得干净。",
        "无聊会过去，做过的事不会。"
    )

    private val SOLITUDE = listOf(
        "一个人的时候没人替你按暂停，所以只能靠环境。",
        "门关上是自由，也是没有观众，这两件事是一体的。",
        "独处会放大念头，也会放大克制力。",
        "现在没人看着你——这句话可以是陷阱，也可以是优势。",
        "把门开着一条缝，冲动会小一点。",
        "独处时做的决定，才是你真正的样子。",
        "一个人不难，一个人加一部手机才难。",
        "现在这个选择只有你知道，也正因如此它才作数。",
        "房间不会替你拒绝，只有你会。",
        "给朋友发一条无关的消息，把世界接回来。",
        "没有观众时的克制，是最硬的那种。",
        "你不必赢一整天，只要赢这十分钟。",
        "一个人的夜晚，最该做的事是早点睡。",
        "念头来了就站起来走动，别坐着跟它谈判。",
        "现在起身开窗，让空气换一次。",
        "独处不等于孤独，别拿这个去换短暂的麻痹。",
        "你正在证明：没人监督也算数。",
        "这一刻没人知道，但明天你会知道。"
    )

    private val LATE_NIGHT = listOf(
        "深夜的判断力，比白天低一个档。",
        "这个时间点，你不擅长做决定。",
        "睡意被打断之后，会变成别的东西。",
        "熬夜的代价不是困，是第二天更弱的自控。",
        "屏幕的光在告诉你「还没结束」，它在骗你。",
        "夜里三点的想法，别当成自己的想法。",
        "现在放下手机，是把明天买回来。",
        "困的时候最容易妥协，先去躺下。",
        "可以明天再想，现在先关灯。",
        "睡眠是唯一免费的、有效的重启。",
        "把充电线拔了，让手机离床远一点。",
        "夜晚会放大一切，包括「就这一次」。",
        "你不需要更多时间，你需要结束今天。",
        "现在最该做的不是对抗，是闭眼。",
        "深夜的自制力是借来的，明早要还。",
        "屏幕关掉那一刻，房间会安静得让你清醒。",
        "躺下之后别再看第二眼。",
        "今天到此为止，允许自己结束。"
    )

    private val LOW_MOOD = listOf(
        "想用快感盖住情绪，情绪不会消失，只会延期。",
        "难受的时候，身体会想找最快的那条路。",
        "你现在想要的是被安慰，不是那个。",
        "情绪像天气，你不需要对天气做点什么。",
        "难过不需要被解决，它可以只是被陪着。",
        "去做一件让自己舒服但不刺激的事。",
        "十分钟后这种感觉会淡，别在最浓的时候决定。",
        "你不是失败，你只是今天很累。",
        "情绪差的时候，判断「我想要什么」会失真。",
        "给一个人发消息，比给自己找刺激有用。",
        "哭出来、写下来、洗个热水澡，都比那个强。",
        "现在的空虚是真实的，但那个不是解药。",
        "你不需要靠这个撑过今晚。",
        "允许自己不好受，不等于要惩罚自己。",
        "情绪会自己走完，只要你不再往里加东西。",
        "累了就休息，别用刺激冒充休息。",
        "现在最需要的是有人，不是屏幕。",
        "明天你会庆幸，今晚只是难受了一会儿。"
    )

    private val CONTENT = listOf(
        "算法不负责你的后果，它只负责你的停留时长。",
        "你不是被说服的，是被推着走的。",
        "现在关掉这个页面，比看完再决定容易十倍。",
        "点开一次，后面十次都是它来找你。",
        "推荐流没有终点，你得自己画一条。",
        "现在划走，不用解释给任何人听。",
        "让你停留的东西，不一定是你想要的。",
        "关掉自动播放，冲动会少一半。",
        "现在退出，是给明天的自己省一次挣扎。",
        "屏幕上的一切都是被设计来留住你的。",
        "你不是意志力差，你是在跟一整个团队对抗。",
        "手指往上一划，是最便宜的一次胜利。",
        "现在锁屏，把手机正面朝下。",
        "诱惑集中在开头三十秒，撑过去就淡了。",
        "别在同一个 app 里跟自己谈判。",
        "卸载一个，比忍住一百次省力。",
        "点开之前的那一秒，才是真正的选择点。",
        "关掉它，然后去做刚才本来要做的事。"
    )

    val all: List<Quote> = buildList {
        BOREDOM.forEachIndexed { i, t -> add(Quote("b${i + 1}", QuoteCategory.BOREDOM, t)) }
        SOLITUDE.forEachIndexed { i, t -> add(Quote("s${i + 1}", QuoteCategory.SOLITUDE, t)) }
        LATE_NIGHT.forEachIndexed { i, t -> add(Quote("n${i + 1}", QuoteCategory.LATE_NIGHT, t)) }
        LOW_MOOD.forEachIndexed { i, t -> add(Quote("m${i + 1}", QuoteCategory.LOW_MOOD, t)) }
        CONTENT.forEachIndexed { i, t -> add(Quote("c${i + 1}", QuoteCategory.CONTENT, t)) }
    }

    /** 联网下载的文案包，跟内置的一起参与挑选；下载失败就等于没有。 */
    @Volatile
    private var extraPool: List<Quote> = emptyList()

    fun installExtra(quotes: List<Quote>) {
        extraPool = quotes
    }

    val pool: List<Quote> get() = if (extraPool.isEmpty()) all else all + extraPool

    fun byId(id: String?): Quote? = pool.firstOrNull { it.id == id }

    /**
     * 救援时没有触发源可依据（那要等填表才知道），所以按时段取类别。
     * 索引随分钟变化，同一个小时里不会一直撞到同一条。
     */
    fun pickForHour(hour: Int, seedMinute: Long = System.currentTimeMillis() / 60_000L): Quote {
        val category = when (hour) {
            in 0..5 -> QuoteCategory.LATE_NIGHT
            in 6..11 -> QuoteCategory.CONTENT
            in 12..14 -> QuoteCategory.BOREDOM
            in 15..18 -> QuoteCategory.LOW_MOOD
            else -> QuoteCategory.SOLITUDE
        }
        val candidates = pool.filter { it.category == category }
        val source = candidates.ifEmpty { pool }
        return source[((seedMinute % source.size + source.size) % source.size).toInt()]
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
