package com.sunff.nosemorehealth.data

/**
 * 一份导出快照的内存形态。解析（`Importer`）与校验（`ChainAudit`）分开，
 * 是为了让校验能脱离 JSON、脱离 Android 被单元测试直接钉住 ——
 * 这段逻辑一旦算错，用户会看到"备份损坏"而其实文件是好的，或者反过来。
 */
data class Snapshot(
    val exportedAt: Long,
    val profiles: List<ProfileEntity>,
    val relapses: List<RelapseEntity>,
    val urges: List<UrgeEntity>,
    val journals: List<JournalEntity>,
    val chain: List<IntegrityEntity>,
    val meta: Map<String, String>
) {
    /** 源设备的链头。导入时把它钉进本机链，作为"这份数据从哪来"的凭据。 */
    val head: String get() = chain.maxByOrNull { it.id }?.hash ?: HashChain.genesis()

    val isEmpty: Boolean
        get() = profiles.isEmpty() && relapses.isEmpty() && urges.isEmpty() && journals.isEmpty()

    val countLabel: String
        get() = "档案 ${profiles.size} · 破戒 ${relapses.size} · 欲望 ${urges.size} · 日志 ${journals.size}"
}

/**
 * 快照的完整性审计。**只依赖快照自身**：按每条链记录自己写入时的格式版本重算摘要，
 * 再与文件里存的摘要比对。算得过，说明这份文件从导出以来没被改过；
 * 算不过，就一个字节都不该写进库。
 *
 * 除了"对得上"，还要"盖得住"：每条数据都必须有对应的链记录。
 * 否则把 `integrity` 数组整段删掉再交过来，链是空的自洽 —— 那就等于没有校验。
 * 例外只有只读导入（见下方 `verify` 的注释），它不是漏洞，是这条链诚实边界的一部分。
 */
object ChainAudit {

    /** 通过返回 null；不通过返回一句能直接给人看的话。 */
    fun verify(s: Snapshot): String? {
        if (s.isEmpty && s.chain.isEmpty()) return "文件里既没有记录也没有链，像是空的"

        val profiles = s.profiles.associateBy { it.id }
        val relapses = s.relapses.associateBy { it.id }
        val urges = s.urges.associateBy { it.id }
        val journals = s.journals.associateBy { it.id }

        duplicateOf(s.profiles.map { "profile:${it.id}" })?.let { return "文件里有重复的档案：$it" }
        duplicateOf(s.relapses.map { "relapse:${it.id}" })?.let { return "文件里有重复的破戒记录：$it" }
        duplicateOf(s.urges.map { "urge:${it.id}" })?.let { return "文件里有重复的欲望记录：$it" }
        duplicateOf(s.journals.map { "journal:${it.id}" })?.let { return "文件里有重复的日志：$it" }
        // 只查"指向记录"的条目。迁移与导入条目没有 recordId，
        // 同一份备份被导入两次就会产生两条一模一样的 `import:<链头>` —— 那是合法的历史，不是重复。
        duplicateOf(s.chain.filterNot { isMetaRow(it.recordType) }.map { "${it.recordType}:${it.recordId}" })
            ?.let { return "文件里有重复的链记录：$it" }

        var prev = HashChain.genesis()
        val covered = HashSet<String>()
        // 改过时间的记录，库里存的是新时刻，链却按当初那一刻算过摘要 ——
        // 先把最初时刻与最后一次更正的结果还原出来，否则每一次合法更正都会让整份备份
        // "看起来被改过"；反过来，只还原 from 又会漏掉"改完再用 SQL 偷偷改一次"。
        // 顺序要紧：必须在下面逐条校验**之前**算好。
        val replay = occurredAtReplayOf(s.chain)

        s.chain.sortedBy { it.id }.forEachIndexed { index, row ->
            val position = index + 1
            if (row.prevHash != prev) {
                return "第 $position 条链记录接不上上一条（prevHash 不符），中间有记录被删或改过"
            }
            val payload = when {
                row.recordType.startsWith(ChainTypes.MIGRATION) -> {
                    val (from, to) = parseMigration(row.recordType)
                        ?: return "第 $position 条链记录的迁移标记格式不对：${row.recordType}"
                    HashChain.payloadOfMigration(from, to, row.createdAt)
                }

                row.recordType.startsWith(ChainTypes.IMPORT) -> {
                    val head = row.recordType.removePrefix(ChainTypes.IMPORT)
                    if (head.length != 64) return "第 $position 条链记录的导入标记格式不对"
                    HashChain.payloadOfImport(head, row.createdAt)
                }

                row.recordType.startsWith(ChainTypes.RELAPSE_TIME) -> {
                    val (from, to, at) = RelapseTimeEdit.parse(row.recordType)
                        ?: return "第 $position 条链记录的改时间标记格式不对：${row.recordType}"
                    HashChain.payloadOfRelapseTime(row.recordId, from, to, at)
                }

                row.recordType == "profile" -> profiles[row.recordId]?.let { HashChain.payloadOfProfile(it) }
                row.recordType == "relapse" -> relapses[row.recordId]?.let { relapse ->
                    val seen = replay[relapse.id]
                    if (seen != null && relapse.occurredAt != seen.latestAt) {
                        return "第 $position 条链记录的时刻与更正对不上：relapse #${relapse.id}"
                    }
                    HashChain.payloadOf(
                        relapse.copy(occurredAt = seen?.originalAt ?: relapse.occurredAt),
                        row.payloadVersion
                    )
                }

                row.recordType == "urge" ->
                    urges[row.recordId]?.let { HashChain.payloadOf(it, row.payloadVersion) }

                row.recordType == "journal" ->
                    journals[row.recordId]?.let { HashChain.payloadOf(it, row.payloadVersion) }

                else -> null
            } ?: return "第 $position 条链记录指向的数据不见了：${row.recordType} #${row.recordId}"

            if (HashChain.link(prev, payload) != row.hash) {
                return "第 $position 条链记录的内容与摘要不符：${row.recordType} #${row.recordId}"
            }
            prev = row.hash

            if (!isMetaRow(row.recordType)) covered += "${row.recordType}:${row.recordId}"
        }

        // 「盖得住」这一条要留一个口子：只读导入。
        //
        // HISTORY 导入刻意不把明细上链 —— id 重映射之后算出来的摘要必然跟源文件不同，
        // 硬塞进去的链只能证明"我照抄了这份文件"，证明不了这条内容本来是对的；
        // 所以链上只钉一条 `import:<源链头>`，那批明细本身就落在链外。
        // 如果仍然要求"每条记录都在链上"，那么只要导入过一次，这份库就再也导不出能读回去的备份。
        //
        // 于是换成两条更弱、但仍有牙齿的判据：
        //   1. 不在链上的档案，必须是原样从备份搬进来的（origin=import 且记下了源链头）；
        //   2. 不在链上的明细，必须挂在同样不在链上的档案底下 —— 整段档案是一起搬进来的。
        // 想借这个口子删记录就没那么容易了：本机开的档案 origin 还是 local，
        // 本机记的破戒，父档案还在链上，两条都会撞上。
        val missing = expectedIds(s) - covered
        if (missing.isNotEmpty()) {
            if (s.chain.none { it.recordType.startsWith(ChainTypes.IMPORT) }) {
                return "有 ${missing.size} 条记录不在链上（比如 ${missing.first()}），无法证明没被改过"
            }
            val looseProfiles = s.profiles.filter { "profile:${it.id}" in missing }
            looseProfiles.firstOrNull { it.origin != Origin.IMPORT || it.sourceHead.isNullOrBlank() }
                ?.let { return "档案 #${it.id} 不在链上，也不是从备份导入的：这一条来路不明" }

            val looseProfileIds = looseProfiles.map { it.id }.toSet()
            val stray = childrenOf(s).firstOrNull { it.key in missing && it.profileId !in looseProfileIds }
            if (stray != null) {
                return "${stray.label} #${stray.id} 不在链上，但它所属的档案在链上：这一条来路不明"
            }
        }
        return null
    }

    private fun expectedIds(s: Snapshot): Set<String> = buildSet {
        s.profiles.forEach { add("profile:${it.id}") }
        s.relapses.forEach { add("relapse:${it.id}") }
        s.urges.forEach { add("urge:${it.id}") }
        s.journals.forEach { add("journal:${it.id}") }
    }

    private fun childrenOf(s: Snapshot): List<Child> = buildList {
        s.relapses.forEach { add(Child("relapse:${it.id}", "破戒记录", it.id, it.profileId)) }
        s.urges.forEach { add(Child("urge:${it.id}", "欲望记录", it.id, it.profileId)) }
        s.journals.forEach { add(Child("journal:${it.id}", "日志", it.id, it.profileId)) }
    }

    /** 挂在某段档案下的一条明细，只为拼错误话说得清是哪一条。 */
    private class Child(val key: String, val label: String, val id: Long, val profileId: Long)

    /**
     * 不指向「某条记录的唯一一条链」的条目：迁移、导入封条、改时间的历史。
     * 改时间会被改很多次，所以它不是"盖住记录"的那一条，也不参与重复判定。
     */
    private fun isMetaRow(type: String): Boolean =
        type.startsWith(ChainTypes.MIGRATION) ||
            type.startsWith(ChainTypes.IMPORT) ||
            type.startsWith(ChainTypes.RELAPSE_TIME)

    private fun duplicateOf(keys: List<String>): String? {
        val seen = HashSet<String>(keys.size)
        return keys.firstOrNull { !seen.add(it) }
    }

    private fun parseMigration(type: String): Pair<Int, Int>? {
        val parts = type.removePrefix(ChainTypes.MIGRATION).split(">")
        if (parts.size != 2) return null
        val from = parts[0].toIntOrNull() ?: return null
        val to = parts[1].toIntOrNull() ?: return null
        return from to to
    }
}
