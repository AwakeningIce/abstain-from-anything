package com.sunff.nosemorehealth.data

import com.sunff.nosemorehealth.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

/**
 * 一个能装的版本。
 *
 * @param version `1.5.0`，本身不带 `v`。
 * @param size 字节数，用来判断"下下来是不是完整的"。
 * @param sha256 小写十六进制；GitHub 的 `digest` 字段给的就是这个。缺失时不做摘要校验。
 * @param notes release 的说明原文（Markdown）。原样留着，清洗交给界面。
 */
data class UpdateInfo(
    val version: String,
    val url: String,
    val size: Long,
    val sha256: String?,
    val notes: String = ""
)

sealed interface UpdateCheck {
    /** 有更新，且能直接下。 */
    data class Available(val info: UpdateInfo) : UpdateCheck

    /** 已经是最新。`version` 是远端那个版本号，用来让用户看见"确实查过了"。 */
    data class UpToDate(val version: String) : UpdateCheck

    /** 当前与远端属于不同版本线：能看见远端版本，但不引导跨线切换。 */
    data class OtherLine(val latest: String) : UpdateCheck

    data class Failed(val message: String) : UpdateCheck
}

/** 远端版本与当前版本的关系，由 [Updates.compareVersions] 判定。 */
enum class VersionRelation { SAME, OTHER_LINE, REMOTE_NEWER, REMOTE_OLDER }

/**
 * 应用内更新：只认 GitHub Releases 的**最新正式版**。
 *
 * 为什么不做"检查更新"的常驻后台：这个 app 的立场是能少一次请求就少一次。
 * 只有用户自己点「检查更新」才发请求，请求里除了 User-Agent 什么都没有。
 *
 * 为什么优先用 GitHub 的 `digest` 而不是信任下载结果：APK 走的是明文可达的
 * 公网，中间任何一跳都能换包。系统的签名校验只保证"签名和已装的一致"，
 * 挡不住"同一个开发者被冒名"以外的下载损坏 —— 摘要能挡下载损坏和替换。
 */
object Updates {

    private const val LATEST =
        "https://api.github.com/repos/AwakeningIce/abstain-from-anything/releases/latest"

    /** 检查要快（用户等着），下载要耐（9MB 在弱网下能拖十分钟）。 */
    private const val CHECK_TIMEOUT_MS = 12_000

    /** 这是「多久没有收到一个字节」的上限，不是整个下载的时限。 */
    private const val DOWNLOAD_TIMEOUT_MS = 120_000

    fun currentVersion(): String = BuildConfig.VERSION_NAME

    suspend fun check(): UpdateCheck = withContext(Dispatchers.IO) {
        runCatching {
            val body = get(LATEST, CHECK_TIMEOUT_MS)
            val json = JSONObject(body)
            if (json.optBoolean("draft") || json.optBoolean("prerelease")) {
                return@runCatching UpdateCheck.Failed("最新发布是预发布版，先不提醒")
            }
            val tag = json.optString("tag_name").removePrefix("v")
            val mine = currentVersion()
            val relation = compareVersions(tag, mine)
            // beta 测试包允许在应用内直接升到 GitHub 最新正式版（如 re-0.1.10），
            // 正式版仍不反向跨线；同 tag 与远端更旧一律算「已是最新」。
            val betaMayUpgrade = isBetaVersion(mine) && tag != mine
            when {
                relation == VersionRelation.SAME || relation == VersionRelation.REMOTE_OLDER ->
                    UpdateCheck.UpToDate(tag)

                relation != VersionRelation.REMOTE_NEWER && !betaMayUpgrade ->
                    UpdateCheck.OtherLine(tag)

                else -> {
                    val asset = json.optJSONArray("assets")
                        ?.let { arr -> (0 until arr.length()).map { arr.getJSONObject(it) } }
                        ?.firstOrNull { it.optString("name").endsWith(".apk", ignoreCase = true) }
                        ?: return@runCatching UpdateCheck.Failed("这一版没有 APK 附件")

                    val info = UpdateInfo(
                        version = tag,
                        url = asset.optString("browser_download_url"),
                        size = asset.optLong("size"),
                        sha256 = asset.optString("digest")
                            .removePrefix("sha256:")
                            .takeIf { it.length == 64 }
                            ?.lowercase(Locale.ROOT),
                        notes = json.optString("body")
                    )
                    val remote = parseVersion(tag)
                    val local = parseVersion(mine)
                    // 两边都是数字版时仍按先后判；只要有一边是非数字线（beta → re-），
                    // 已经确认不是同一个 tag，就直接提供最新正式版下载。
                    if (remote != null && local != null && !isNewer(remote, local)) {
                        UpdateCheck.UpToDate(tag)
                    } else {
                        UpdateCheck.Available(info)
                    }
                }
            }
        }.getOrElse { e ->
            UpdateCheck.Failed(describe(e))
        }
    }

    /**
     * 下到 `dir` 里，边下边报百分比。
     *
     * 目标是缓存目录：装完系统会自己清，装失败也只是浪费一份临时文件。
     * 已经下过、大小和摘要都对得上就直接复用 —— 用户点了取消再点一次不该重下 9MB。
     */
    suspend fun download(
        info: UpdateInfo,
        dir: File,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            dir.mkdirs()
            val target = File(dir, "update-${info.version}.apk")
            if (target.exists() && target.length() > 0) {
                val complete = info.size > 0 && target.length() == info.size
                if (complete) {
                    val hashOk = info.sha256 == null || sha256Of(target) == info.sha256
                    if (hashOk) {
                        onProgress(100)
                        return@runCatching target
                    }
                    // 下完了但内容对不上：这一份只能作废，续传会把错的接在后面。
                    target.delete()
                } else if (info.size <= 0) {
                    // 连总大小都不知道，没法判断缺多少，重来更稳。
                    target.delete()
                }
                // 剩下这种情况就是「没下完」—— 留着，下面用 Range 接着要。
            }

            // 断点续传：上次下到一半断了，这次从那儿接着要。GitHub 的下载地址支持 Range，
            // 而弱网下 9MB 一次不中断的概率并不高 —— 不能让用户每次都从 0 开始。
            val already = target.takeIf { it.exists() }?.length() ?: 0L
            val connection = (URL(info.url).openConnection() as HttpURLConnection).apply {
                connectTimeout = CHECK_TIMEOUT_MS
                readTimeout = DOWNLOAD_TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", userAgent())
                setRequestProperty("Accept", "application/octet-stream")
                if (already > 0) setRequestProperty("Range", "bytes=$already-")
            }
            try {
                val code = connection.responseCode
                // 206 才是真的续上了；服务器不认 Range 会回 200，那就老实从头写。
                val resuming = code == 206 && already > 0
                if (code !in 200..299) error("下载失败：HTTP $code")

                val bodyLength = connection.contentLengthLong
                val total = when {
                    resuming && bodyLength > 0 -> already + bodyLength
                    bodyLength > 0 -> bodyLength
                    else -> info.size
                }
                var written = if (resuming) already else 0L
                var lastPercent = -1
                if (resuming) onProgress((written * 100 / total).toInt().coerceIn(0, 99))
                connection.inputStream.use { input ->
                    FileOutputStream(target, resuming).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            written += read
                            if (total > 0) {
                                val percent = (written * 100 / total).toInt().coerceIn(0, 100)
                                if (percent != lastPercent) {
                                    lastPercent = percent
                                    onProgress(percent)
                                }
                            }
                        }
                    }
                }
                // 先验收再报 100%：不验就冲 100，接着弹「校验不通过」，用户会以为下好了。
                if (info.size > 0 && target.length() != info.size) {
                    val got = target.length()
                    target.delete()
                    error("下载不完整：$got / ${info.size} 字节")
                }
                if (info.sha256 != null) {
                    val actual = sha256Of(target)
                    if (actual != info.sha256) {
                        target.delete()
                        error("校验不通过，文件已丢弃")
                    }
                }
                onProgress(100)
                target
            } finally {
                connection.disconnect()
            }
        }.fold(
            onSuccess = { Result.success(it) },
            // 这里只把"给人看的话"漏出去：timeout 这种词对着用户没有意义。
            onFailure = { Result.failure(IllegalStateException(describe(it))) }
        )
    }

    /**
     * 版本比大小。`1.10.0` 要大于 `1.9.9`，所以逐段按数字比，不能比字符串。
     * 缺的段按 0 算：`1.5` 与 `1.5.0` 视为同一个版本。
     */
    fun isNewer(remote: List<Int>, mine: List<Int>): Boolean {
        val n = maxOf(remote.size, mine.size)
        for (i in 0 until n) {
            val a = remote.getOrElse(i) { 0 }
            val b = mine.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return false
    }

    /**
     * 判断远端 tag 与当前版本的关系。
     *
     * 同 tag 一律算「已是最新」——`re-0.1.9` 这类非 `x.y.z` 的正式版本线，
     * 只要远端发布的正是它，就不该再被当成无法比较的版本报错或提示测试包。
     * 只有两边都能解析成 `x.y.z` 时才排先后；一边能解析一边不能则属于不同版本线。
     */
    fun compareVersions(remoteTag: String, currentTag: String): VersionRelation {
        val remote = remoteTag.removePrefix("v")
        val current = currentTag.removePrefix("v")
        if (remote == current) return VersionRelation.SAME
        val remoteNums = parseVersion(remote)
        val currentNums = parseVersion(current)
        if (remoteNums == null || currentNums == null) return VersionRelation.OTHER_LINE
        return if (isNewer(remoteNums, currentNums)) VersionRelation.REMOTE_NEWER
        else VersionRelation.REMOTE_OLDER
    }

    /** 显示用：数字版补 `v`，`re-0.1.9` 这类保持原样，避免出现 `v re-0.1.9`。 */
    fun displayTag(raw: String): String =
        if (parseVersion(raw) != null) "v$raw" else raw

    /** beta 测试包：允许在应用内直接更新到 GitHub 最新正式版。 */
    fun isBetaVersion(raw: String): Boolean =
        raw.removePrefix("v").startsWith("beta-", ignoreCase = true)

    /** `v1.5.0` / `1.5` → `[1, 5, 0]`；`beta-2.04` / `re-0.1.9` 这类返回 null。 */
    fun parseVersion(raw: String): List<Int>? {
        val core = raw.removePrefix("v").substringBefore('-').substringBefore('+')
        // 只认以数字开头的版本号，否则把 `re-0.1.9` 当成 0.1.9 会引导用户"升级"回旧正式版。
        if (core.isEmpty() || core.first() !in '0'..'9') return null
        val parts = core.split('.')
        if (parts.size > 3) return null
        val nums = parts.map { it.toIntOrNull() ?: return null }
        return if (nums.all { it >= 0 }) nums else null
    }

    fun sha256Of(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun get(url: String, timeoutMs: Int): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            setRequestProperty("User-Agent", userAgent())
            setRequestProperty("Accept", "application/vnd.github+json")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                // 403 多半是匿名额度用完了（每小时 60 次），这句提示得说人话。
                error(
                    when (code) {
                        403, 429 -> "请求太频繁了，过一会儿再试"
                        404 -> "还没发布过正式版"
                        else -> "HTTP $code"
                    }
                )
            }
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun userAgent(): String = "NoSeMoreHealth/${currentVersion()}"

    private fun describe(e: Throwable): String = when (e) {
        is java.net.UnknownHostException -> "连不上网，或者这边访问不了 GitHub"
        is java.net.SocketTimeoutException -> "请求超时了"
        else -> e.message?.takeIf { it.isNotBlank() } ?: "未知原因"
    }
}
