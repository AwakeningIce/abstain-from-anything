package com.sunff.nosemorehealth.domain

/**
 * 文案数据。和挑选逻辑分开放，是因为这里只需要被审阅、被数数，
 * 不需要被读懂 —— 一屏全是字符串的文件混进逻辑只会两边都难改。
 *
 * 三包的用法：
 * - `PORN`（60 条）：从 v1 的 90 条里按「有具体动作 > 解释机制 > 泛泛鼓励」精选，
 *   重复角度的 30 条并进了手机包里，不再两处各写一遍。
 * - `PHONE`（60 条）：针对刷手机/短视频，全部新写。
 * - `NEUTRAL`（40 条）：不指向具体东西，戒酒、戒赌、自定义类目直接用；
 *   另外它也是所有类目的补充池，所以任何类目都不会只有 40 条。
 *
 * `from` 非空的 12 条是公有领域古文，出处都写到了能查到的篇名。
 */
internal object QuoteLibrary {

    private fun q(
        id: String,
        slot: QuoteCategory,
        pack: String,
        text: String,
        from: String? = null
    ): Quote = Quote(
        id = id,
        category = slot,
        text = text,
        packs = setOf(pack),
        source = if (from != null) QuoteSource.CLASSIC else QuoteSource.ORIGINAL,
        from = from
    )

    // ---------- 戒色 60 ----------

    private val PORN_BOREDOM = listOf(
        q("b1", QuoteCategory.BOREDOM, QuotePackIds.PORN, "冲动常常不是欲望，只是手边没有别的事。"),
        q("b2", QuoteCategory.BOREDOM, QuotePackIds.PORN, "无聊是一段空档，空档会自己找东西填。"),
        q("b3", QuoteCategory.BOREDOM, QuotePackIds.PORN, "现在起身做一件具体的小事，比想明白更有用。"),
        q("b5", QuoteCategory.BOREDOM, QuotePackIds.PORN, "换一个房间，这个念头会掉一半。"),
        q("b6", QuoteCategory.BOREDOM, QuotePackIds.PORN, "身体在要刺激，不一定在要那个。"),
        q("b7", QuoteCategory.BOREDOM, QuotePackIds.PORN, "十几分钟的空白，撑过去就没了。"),
        q("b9", QuoteCategory.BOREDOM, QuotePackIds.PORN, "无聊的时候，人会把冲动估得比实际更强。"),
        q("b10", QuoteCategory.BOREDOM, QuotePackIds.PORN, "现在这个感觉不是命令，是提议。"),
        q("b12", QuoteCategory.BOREDOM, QuotePackIds.PORN, "有时候需要的只是一点声音：放首歌。"),
        q("b15", QuoteCategory.BOREDOM, QuotePackIds.PORN, "先做十个深蹲，再决定要不要继续想。"),
        q("b16", QuoteCategory.BOREDOM, QuotePackIds.PORN, "一天里最危险的时刻，往往是最闲的时刻。"),
        q("b17", QuoteCategory.BOREDOM, QuotePackIds.PORN, "把手机放到另一个房间，让无聊变得干净。")
    )

    private val PORN_SOLITUDE = listOf(
        q("s1", QuoteCategory.SOLITUDE, QuotePackIds.PORN, "一个人的时候没人替你按暂停，所以只能靠环境。"),
        q("s2", QuoteCategory.SOLITUDE, QuotePackIds.PORN, "门关上是自由，也是没有观众，这两件事是一体的。"),
        q("s3", QuoteCategory.SOLITUDE, QuotePackIds.PORN, "独处会放大念头，也会放大克制力。"),
        q("s5", QuoteCategory.SOLITUDE, QuotePackIds.PORN, "把门开着一条缝，冲动会小一点。"),
        q("s6", QuoteCategory.SOLITUDE, QuotePackIds.PORN, "独处时做的决定，才是你真正的样子。"),
        q("s7", QuoteCategory.SOLITUDE, QuotePackIds.PORN, "一个人不难，一个人加一部手机才难。"),
        q("s9", QuoteCategory.SOLITUDE, QuotePackIds.PORN, "房间不会替你拒绝，只有你会。"),
        q("s10", QuoteCategory.SOLITUDE, QuotePackIds.PORN, "给朋友发一条无关的消息，把世界接回来。"),
        q("s12", QuoteCategory.SOLITUDE, QuotePackIds.PORN, "你不必赢一整天，只要赢这十分钟。"),
        q("s14", QuoteCategory.SOLITUDE, QuotePackIds.PORN, "念头来了就站起来走动，别坐着跟它谈判。"),
        q("s16", QuoteCategory.SOLITUDE, QuotePackIds.PORN, "独处不等于孤独，别拿这个去换短暂的麻痹。"),
        q("s18", QuoteCategory.SOLITUDE, QuotePackIds.PORN, "这一刻没人知道，但明天你会知道。")
    )

    private val PORN_LATE_NIGHT = listOf(
        q("n1", QuoteCategory.LATE_NIGHT, QuotePackIds.PORN, "深夜的判断力，比白天低一个档。"),
        q("n3", QuoteCategory.LATE_NIGHT, QuotePackIds.PORN, "睡意被打断之后，会变成别的东西。"),
        q("n4", QuoteCategory.LATE_NIGHT, QuotePackIds.PORN, "熬夜的代价不是困，是第二天更弱的自控。"),
        q("n5", QuoteCategory.LATE_NIGHT, QuotePackIds.PORN, "屏幕的光在告诉你「还没结束」，它在骗你。"),
        q("n7", QuoteCategory.LATE_NIGHT, QuotePackIds.PORN, "现在放下手机，是把明天买回来。"),
        q("n9", QuoteCategory.LATE_NIGHT, QuotePackIds.PORN, "可以明天再想，现在先关灯。"),
        q("n10", QuoteCategory.LATE_NIGHT, QuotePackIds.PORN, "睡眠是唯一免费的、有效的重启。"),
        q("n11", QuoteCategory.LATE_NIGHT, QuotePackIds.PORN, "把充电线拔了，让手机离床远一点。"),
        q("n13", QuoteCategory.LATE_NIGHT, QuotePackIds.PORN, "你不需要更多时间，你需要结束今天。"),
        q("n14", QuoteCategory.LATE_NIGHT, QuotePackIds.PORN, "现在最该做的不是对抗，是闭眼。"),
        q("n16", QuoteCategory.LATE_NIGHT, QuotePackIds.PORN, "屏幕关掉那一刻，房间会安静得让你清醒。"),
        q("n17", QuoteCategory.LATE_NIGHT, QuotePackIds.PORN, "躺下之后别再看第二眼。")
    )

    private val PORN_LOW_MOOD = listOf(
        q("m1", QuoteCategory.LOW_MOOD, QuotePackIds.PORN, "想用快感盖住情绪，情绪不会消失，只会延期。"),
        q("m3", QuoteCategory.LOW_MOOD, QuotePackIds.PORN, "你现在想要的是被安慰，不是那个。"),
        q("m4", QuoteCategory.LOW_MOOD, QuotePackIds.PORN, "情绪像天气，你不需要对天气做点什么。"),
        q("m5", QuoteCategory.LOW_MOOD, QuotePackIds.PORN, "难过不需要被解决，它可以只是被陪着。"),
        q("m6", QuoteCategory.LOW_MOOD, QuotePackIds.PORN, "去做一件让自己舒服但不刺激的事。"),
        q("m7", QuoteCategory.LOW_MOOD, QuotePackIds.PORN, "十分钟后这种感觉会淡，别在最浓的时候决定。"),
        q("m8", QuoteCategory.LOW_MOOD, QuotePackIds.PORN, "你不是失败，你只是今天很累。"),
        q("m9", QuoteCategory.LOW_MOOD, QuotePackIds.PORN, "情绪差的时候，判断「我想要什么」会失真。"),
        q("m11", QuoteCategory.LOW_MOOD, QuotePackIds.PORN, "哭出来、写下来、洗个热水澡，都比那个强。"),
        q("m12", QuoteCategory.LOW_MOOD, QuotePackIds.PORN, "现在的空虚是真实的，但那个不是解药。"),
        q("m13", QuoteCategory.LOW_MOOD, QuotePackIds.PORN, "你不需要靠这个撑过今晚。"),
        q("m16", QuoteCategory.LOW_MOOD, QuotePackIds.PORN, "累了就休息，别用刺激冒充休息。")
    )

    private val PORN_CONTENT = listOf(
        q("c1", QuoteCategory.CONTENT, QuotePackIds.PORN, "算法不负责你的后果，它只负责你的停留时长。"),
        q("c2", QuoteCategory.CONTENT, QuotePackIds.PORN, "你不是被说服的，是被推着走的。"),
        q("c3", QuoteCategory.CONTENT, QuotePackIds.PORN, "现在关掉这个页面，比看完再决定容易十倍。"),
        q("c4", QuoteCategory.CONTENT, QuotePackIds.PORN, "点开一次，后面十次都是它来找你。"),
        q("c5", QuoteCategory.CONTENT, QuotePackIds.PORN, "推荐流没有终点，你得自己画一条。"),
        q("c7", QuoteCategory.CONTENT, QuotePackIds.PORN, "让你停留的东西，不一定是你想要的。"),
        q("c9", QuoteCategory.CONTENT, QuotePackIds.PORN, "现在退出，是给明天的自己省一次挣扎。"),
        q("c12", QuoteCategory.CONTENT, QuotePackIds.PORN, "手指往上一划，是最便宜的一次胜利。"),
        q("c13", QuoteCategory.CONTENT, QuotePackIds.PORN, "现在锁屏，把手机正面朝下。"),
        q("c15", QuoteCategory.CONTENT, QuotePackIds.PORN, "别在同一个 app 里跟自己谈判。"),
        q("c17", QuoteCategory.CONTENT, QuotePackIds.PORN, "点开之前的那一秒，才是真正的选择点。"),
        q("c18", QuoteCategory.CONTENT, QuotePackIds.PORN, "关掉它，然后去做刚才本来要做的事。")
    )

    // ---------- 手机 / 短视频 60 ----------

    private val PHONE_BOREDOM = listOf(
        q("p1", QuoteCategory.BOREDOM, QuotePackIds.PHONE, "手上没有别的事，屏幕就会自己找上来。"),
        q("p2", QuoteCategory.BOREDOM, QuotePackIds.PHONE, "你以为在休息，其实只是换了一种消耗。"),
        q("p3", QuoteCategory.BOREDOM, QuotePackIds.PHONE, "起个身，倒杯水，三十秒足够打断一次自动滑动。"),
        q("p4", QuoteCategory.BOREDOM, QuotePackIds.PHONE, "无聊的时候划屏幕最省力，回报也最少。"),
        q("p5", QuoteCategory.BOREDOM, QuotePackIds.PHONE, "做一件两分钟能做完的小事，比刷完这一条有用。"),
        q("p6", QuoteCategory.BOREDOM, QuotePackIds.PHONE, "手停不下来，不一定是想看，可能只是习惯了动。"),
        q("p7", QuoteCategory.BOREDOM, QuotePackIds.PHONE, "把手机放到桌子另一头，无聊会变得可以忍受。"),
        q("p8", QuoteCategory.BOREDOM, QuotePackIds.PHONE, "空档不该用别人的生活来填。"),
        q("p9", QuoteCategory.BOREDOM, QuotePackIds.PHONE, "你不是在找乐子，你是在躲开那段空白。"),
        q("p10", QuoteCategory.BOREDOM, QuotePackIds.PHONE, "往窗外看十秒，比再划十条更解乏。"),
        q("p11", QuoteCategory.BOREDOM, QuotePackIds.PHONE, "一条视频结束的那一秒，才是你真正做决定的时候。"),
        q("p12", QuoteCategory.BOREDOM, QuotePackIds.PHONE, "现在站起来走两步，再看还想不想接着刷。")
    )

    private val PHONE_SOLITUDE = listOf(
        q("p13", QuoteCategory.SOLITUDE, QuotePackIds.PHONE, "一个人的时候最容易一刷两小时，因为没人打断你。"),
        q("p14", QuoteCategory.SOLITUDE, QuotePackIds.PHONE, "房间里只有你和屏幕时，时间过得最快，也最不值。"),
        q("p15", QuoteCategory.SOLITUDE, QuotePackIds.PHONE, "独处时的自律，不是不看，是看完就停。"),
        q("p16", QuoteCategory.SOLITUDE, QuotePackIds.PHONE, "给一个人发条消息，比继续往下划更能打断循环。"),
        q("p17", QuoteCategory.SOLITUDE, QuotePackIds.PHONE, "你不需要观众，也就不必一直刷给别人看。"),
        q("p18", QuoteCategory.SOLITUDE, QuotePackIds.PHONE, "把手机正面朝下放，房间会安静下来。"),
        q("p19", QuoteCategory.SOLITUDE, QuotePackIds.PHONE, "没人催你，所以你得自己喊停。"),
        q("p20", QuoteCategory.SOLITUDE, QuotePackIds.PHONE, "一个人刷手机不是孤独的解药，是它的放大器。"),
        q("p21", QuoteCategory.SOLITUDE, QuotePackIds.PHONE, "开个窗，让外面的声音进来一会儿。"),
        q("p22", QuoteCategory.SOLITUDE, QuotePackIds.PHONE, "把「再看五分钟」换成「现在关掉」。"),
        q("p23", QuoteCategory.SOLITUDE, QuotePackIds.PHONE, "你现在缺的是人，不是下一条。"),
        q("p24", QuoteCategory.SOLITUDE, QuotePackIds.PHONE, "一个人待着的时候，最该做的事往往是离开屏幕。")
    )

    private val PHONE_LATE_NIGHT = listOf(
        q("p25", QuoteCategory.LATE_NIGHT, QuotePackIds.PHONE, "睡前的半小时，决定了第二天的精神状态。"),
        q("p26", QuoteCategory.LATE_NIGHT, QuotePackIds.PHONE, "躺着刷是最贵的一种休息：越刷越累。"),
        q("p27", QuoteCategory.LATE_NIGHT, QuotePackIds.PHONE, "充电线拔掉，手机放远一点，这一晚就赢了一半。"),
        q("p28", QuoteCategory.LATE_NIGHT, QuotePackIds.PHONE, "现在关屏，明天不会少任何东西。"),
        q("p29", QuoteCategory.LATE_NIGHT, QuotePackIds.PHONE, "夜里刷到的东西，第二天基本都想不起来。"),
        q("p30", QuoteCategory.LATE_NIGHT, QuotePackIds.PHONE, "越晚越难停，不是因为你弱，是这个点判断力本来就低。"),
        q("p31", QuoteCategory.LATE_NIGHT, QuotePackIds.PHONE, "困了就睡，别用下一条视频给自己提神。"),
        q("p32", QuoteCategory.LATE_NIGHT, QuotePackIds.PHONE, "今天的最后一条，就是现在这一条。"),
        q("p33", QuoteCategory.LATE_NIGHT, QuotePackIds.PHONE, "「刷完这个就睡」是今晚最常说的一句谎。"),
        q("p34", QuoteCategory.LATE_NIGHT, QuotePackIds.PHONE, "把手机放到床头够不到的地方，比靠意志力便宜。"),
        q("p35", QuoteCategory.LATE_NIGHT, QuotePackIds.PHONE, "现在该结束今天，不是该再开始一段。"),
        q("p36", QuoteCategory.LATE_NIGHT, QuotePackIds.PHONE, "关屏之后那三分钟最难，过了就睡着了。")
    )

    private val PHONE_LOW_MOOD = listOf(
        q("p37", QuoteCategory.LOW_MOOD, QuotePackIds.PHONE, "情绪低的时候，划屏幕能麻木一会儿，但不会让你好起来。"),
        q("p38", QuoteCategory.LOW_MOOD, QuotePackIds.PHONE, "你不是想刷，你是想让难受先停一下。"),
        q("p39", QuoteCategory.LOW_MOOD, QuotePackIds.PHONE, "难受的时候，出门走十分钟比刷半小时有效。"),
        q("p40", QuoteCategory.LOW_MOOD, QuotePackIds.PHONE, "短视频不会安慰你，它只是让你暂时忘记。"),
        q("p41", QuoteCategory.LOW_MOOD, QuotePackIds.PHONE, "洗把脸，或者给朋友打个电话，都更快。"),
        q("p42", QuoteCategory.LOW_MOOD, QuotePackIds.PHONE, "情绪会自己过去，刷屏只会把时间也带走。"),
        q("p43", QuoteCategory.LOW_MOOD, QuotePackIds.PHONE, "今天很难，但不需要用四个小时来熬。"),
        q("p44", QuoteCategory.LOW_MOOD, QuotePackIds.PHONE, "你想要的不是内容，是一种被陪着的感觉。"),
        q("p45", QuoteCategory.LOW_MOOD, QuotePackIds.PHONE, "难受就说出来，别指望算法替你消化。"),
        q("p46", QuoteCategory.LOW_MOOD, QuotePackIds.PHONE, "关掉屏幕，深呼吸三次，再决定下一步。"),
        q("p47", QuoteCategory.LOW_MOOD, QuotePackIds.PHONE, "让情绪过去的方法不是划得更快，是慢下来。"),
        q("p48", QuoteCategory.LOW_MOOD, QuotePackIds.PHONE, "去阳台站两分钟，风比推荐流诚实。")
    )

    private val PHONE_CONTENT = listOf(
        q("p49", QuoteCategory.CONTENT, QuotePackIds.PHONE, "推荐的顺序不是你选的，是别人替你排的。"),
        q("p50", QuoteCategory.CONTENT, QuotePackIds.PHONE, "自动播放是默认给你装上的，关掉它。"),
        q("p51", QuoteCategory.CONTENT, QuotePackIds.PHONE, "每一条都在争取你的下一分钟，边界得自己设。"),
        q("p52", QuoteCategory.CONTENT, QuotePackIds.PHONE, "划走不需要理由，也不需要告别。"),
        q("p53", QuoteCategory.CONTENT, QuotePackIds.PHONE, "停留时长是别人的 KPI，不是你的休息。"),
        q("p54", QuoteCategory.CONTENT, QuotePackIds.PHONE, "关掉红点和推送，世界不会塌。"),
        q("p55", QuoteCategory.CONTENT, QuotePackIds.PHONE, "你不是意志力差，你是在跟一整个团队对抗。"),
        q("p56", QuoteCategory.CONTENT, QuotePackIds.PHONE, "卸载一个 app，比每天忍一百次省力。"),
        q("p57", QuoteCategory.CONTENT, QuotePackIds.PHONE, "首页被人设计过，它比你自己更懂怎么留住你。"),
        q("p58", QuoteCategory.CONTENT, QuotePackIds.PHONE, "想看什么，自己搜；别让它替你决定。"),
        q("p59", QuoteCategory.CONTENT, QuotePackIds.PHONE, "现在退出，比「看完这个再退」容易十倍。"),
        q("p60", QuoteCategory.CONTENT, QuotePackIds.PHONE, "把最容易刷的那个图标从首页挪走，摩擦力就是防线。")
    )

    // ---------- 中立 40（含 12 条公有领域古文） ----------

    private val NEUTRAL_BOREDOM = listOf(
        q("g1", QuoteCategory.BOREDOM, QuotePackIds.NEUTRAL, "少则得，多则惑。", "《道德经》"),
        q("g2", QuoteCategory.BOREDOM, QuotePackIds.NEUTRAL, "无事可做的时候，人最容易去找刺激。"),
        q("g3", QuoteCategory.BOREDOM, QuotePackIds.NEUTRAL, "手边有一件没做完的事，冲动就少一半。"),
        q("g4", QuoteCategory.BOREDOM, QuotePackIds.NEUTRAL, "一百个念头里，真正需要行动的没有几个。"),
        q("g5", QuoteCategory.BOREDOM, QuotePackIds.NEUTRAL, "想得越久越难动，先动一下再想。"),
        q("g6", QuoteCategory.BOREDOM, QuotePackIds.NEUTRAL, "五色令人目盲，五音令人耳聋。", "《道德经》"),
        q("g7", QuoteCategory.BOREDOM, QuotePackIds.NEUTRAL, "你现在缺的是事做，不是又一次满足。"),
        q("g8", QuoteCategory.BOREDOM, QuotePackIds.NEUTRAL, "站起来，换个地方坐着，念头会散一半。")
    )

    private val NEUTRAL_SOLITUDE = listOf(
        q("g9", QuoteCategory.SOLITUDE, QuotePackIds.NEUTRAL, "君子慎其独也。", "《礼记·中庸》"),
        q("g10", QuoteCategory.SOLITUDE, QuotePackIds.NEUTRAL, "没人看着的时候做的事，才是你真正的标准。"),
        q("g11", QuoteCategory.SOLITUDE, QuotePackIds.NEUTRAL, "独处时最难的不是忍，是没人提醒你时间在走。"),
        q("g12", QuoteCategory.SOLITUDE, QuotePackIds.NEUTRAL, "一个人的时候，把选择权留给自己。"),
        q("g13", QuoteCategory.SOLITUDE, QuotePackIds.NEUTRAL, "一个人的时间，也是有人在看的：你自己。"),
        q("g14", QuoteCategory.SOLITUDE, QuotePackIds.NEUTRAL, "孤独的时候，先联系一个人，而不是先打开一个 app。"),
        q("g15", QuoteCategory.SOLITUDE, QuotePackIds.NEUTRAL, "不欺暗室。", "《后汉书·杨震传》"),
        q("g16", QuoteCategory.SOLITUDE, QuotePackIds.NEUTRAL, "一个人也能守住，这句话本身就是答案。")
    )

    private val NEUTRAL_LATE_NIGHT = listOf(
        q("g17", QuoteCategory.LATE_NIGHT, QuotePackIds.NEUTRAL, "早睡是最便宜的自控。"),
        q("g18", QuoteCategory.LATE_NIGHT, QuotePackIds.NEUTRAL, "慎终如始，则无败事。", "《道德经》"),
        q("g19", QuoteCategory.LATE_NIGHT, QuotePackIds.NEUTRAL, "这个点做的决定，第二天往往想改。"),
        q("g20", QuoteCategory.LATE_NIGHT, QuotePackIds.NEUTRAL, "关灯这件事，比再想五分钟更有用。"),
        q("g21", QuoteCategory.LATE_NIGHT, QuotePackIds.NEUTRAL, "困的时候不做决定，只做一件事：躺下。"),
        q("g22", QuoteCategory.LATE_NIGHT, QuotePackIds.NEUTRAL, "行百里者半九十。", "《战国策》"),
        q("g23", QuoteCategory.LATE_NIGHT, QuotePackIds.NEUTRAL, "熬夜不会让你多活一点，只会让明天少一点。"),
        q("g24", QuoteCategory.LATE_NIGHT, QuotePackIds.NEUTRAL, "今天到此为止，允许自己结束。")
    )

    private val NEUTRAL_LOW_MOOD = listOf(
        q("g25", QuoteCategory.LOW_MOOD, QuotePackIds.NEUTRAL, "知人者智，自知者明。", "《道德经》"),
        q("g26", QuoteCategory.LOW_MOOD, QuotePackIds.NEUTRAL, "情绪会来，也会走，它不是指令。"),
        q("g27", QuoteCategory.LOW_MOOD, QuotePackIds.NEUTRAL, "想用快感盖住难受，难受只会延期。"),
        q("g28", QuoteCategory.LOW_MOOD, QuotePackIds.NEUTRAL, "允许自己不好受，不等于要惩罚自己。"),
        q("g29", QuoteCategory.LOW_MOOD, QuotePackIds.NEUTRAL, "过而不改，是谓过矣。", "《论语·卫灵公》"),
        q("g30", QuoteCategory.LOW_MOOD, QuotePackIds.NEUTRAL, "今天不顺，不等于这一段白走了。"),
        q("g31", QuoteCategory.LOW_MOOD, QuotePackIds.NEUTRAL, "现在最需要的是有人，不是刺激。"),
        q("g32", QuoteCategory.LOW_MOOD, QuotePackIds.NEUTRAL, "难受的时候先照顾身体：水、饭、睡。")
    )

    private val NEUTRAL_CONTENT = listOf(
        q("g33", QuoteCategory.CONTENT, QuotePackIds.NEUTRAL, "胜人者有力，自胜者强。", "《道德经》"),
        q("g34", QuoteCategory.CONTENT, QuotePackIds.NEUTRAL, "知止不殆。", "《道德经》"),
        q("g35", QuoteCategory.CONTENT, QuotePackIds.NEUTRAL, "诱惑集中在开头那几十秒，撑过去就淡了。"),
        q("g36", QuoteCategory.CONTENT, QuotePackIds.NEUTRAL, "现在停一下，不用解释给任何人听。"),
        q("g37", QuoteCategory.CONTENT, QuotePackIds.NEUTRAL, "克己复礼为仁。", "《论语·颜渊》"),
        q("g38", QuoteCategory.CONTENT, QuotePackIds.NEUTRAL, "手比脑子快的时候，先让手停下来。"),
        q("g39", QuoteCategory.CONTENT, QuotePackIds.NEUTRAL, "每一次「就这一次」，都是同一个开头。"),
        q("g40", QuoteCategory.CONTENT, QuotePackIds.NEUTRAL, "千里之行，始于足下。", "《道德经》")
    )

    val ALL: List<Quote> = buildList {
        addAll(PORN_BOREDOM)
        addAll(PORN_SOLITUDE)
        addAll(PORN_LATE_NIGHT)
        addAll(PORN_LOW_MOOD)
        addAll(PORN_CONTENT)
        addAll(PHONE_BOREDOM)
        addAll(PHONE_SOLITUDE)
        addAll(PHONE_LATE_NIGHT)
        addAll(PHONE_LOW_MOOD)
        addAll(PHONE_CONTENT)
        addAll(NEUTRAL_BOREDOM)
        addAll(NEUTRAL_SOLITUDE)
        addAll(NEUTRAL_LATE_NIGHT)
        addAll(NEUTRAL_LOW_MOOD)
        addAll(NEUTRAL_CONTENT)
    }
}
