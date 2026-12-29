package com.laluan.my

import java.net.URI

internal const val REPO = "ymhomer/laluan-my"
internal const val WEB = "https://github.com/$REPO"
internal const val MAX_APK = 256L * 1024 * 1024

// Promotion follows the installed build. Older releases and lower channels never win.
internal enum class Track { ALPHA, BETA, RC, STABLE }
internal data class AppRelease(
    val name:String, val build:Int, val track:Track, val size:Long, val sha:String,
    val date:String, val notes:String
) {
    val filename get() = "LaluanMY-v$name-build$build.apk"
    val url get() = "$WEB/releases/download/v$name/$filename"
}

private val versionPattern = Regex("""[0-9]{1,5}\.[0-9]{1,5}\.[0-9]{1,5}(?:-(alpha|beta|rc)\.[1-9][0-9]{0,4})?""")
internal fun track(name:String):Track? {
    val match=versionPattern.matchEntire(name) ?: return null
    return when(match.groupValues[1]){
        "alpha" -> Track.ALPHA
        "beta" -> Track.BETA
        "rc" -> Track.RC
        else -> Track.STABLE
    }
}

internal fun releaseAsset(tag:String,pre:Boolean,filename:String,size:Long,digest:String,date:String,notes:String):AppRelease? {
    val name = tag.removePrefix("v")
    val channel = track(name) ?: return null
    if(tag!="v$name" || pre!=(channel!=Track.STABLE) || size !in 1..MAX_APK) return null
    if(!digest.matches(Regex("sha256:[0-9a-f]{64}"))) return null
    val code=filename.substringAfterLast("-build").removeSuffix(".apk").toIntOrNull() ?: return null
    if(code<=0)return null
    return AppRelease(name,code,channel,size,digest.substringAfter(':'),date.take(10),notes.take(6000))
        .takeIf { it.filename==filename }
}

// A higher Android build must not resurrect an older version by mistake.
private fun versionOrder(name:String):Pair<Long,Int> {
    val core=name.substringBefore('-').split('.')
    val number=if('-' in name)name.substringAfterLast('.').toInt() else 0
    return core.fold(0L){acc,part -> acc*100000L+part.toLong()} to number
}

internal fun recommended(all:List<AppRelease>,name:String,code:Int):AppRelease? {
    val minimum=track(name) ?: return null
    val installed=versionOrder(name)
    return all.filter {
        val candidate=versionOrder(it.name)
        it.build>code && it.track>=minimum && (candidate.first>installed.first ||
            candidate.first==installed.first && (it.track>minimum || candidate.second>=installed.second))
    }
        .maxWithOrNull(compareBy<AppRelease> { it.track }.thenBy { it.build })
}

internal fun trustedDownload(uri:URI):Boolean =
    uri.scheme=="https" && uri.port in listOf(-1,443) && uri.userInfo==null &&
        uri.fragment==null && uri.host in setOf("github.com","release-assets.githubusercontent.com",
            "objects.githubusercontent.com","github-releases.githubusercontent.com")

// A server ignoring Range must replace the partial file, never append to it.
internal fun resumeOffset(status:Int,range:String?,offset:Long,total:Long):Long {
    require(offset in 0 until total && total<=MAX_APK)
    if (status==200) return 0
    require(status==206 && range=="bytes $offset-${total-1}/$total")
    return offset
}

// A housekeeping failure cannot invalidate a catalogue response.
internal fun cleanupUpdates(action:()->Unit) {
    try { action() }
    catch (e:java.util.concurrent.CancellationException) { throw e }
    catch (_:java.io.IOException) { }
    catch (_:SecurityException) { }
}

internal class CatalogueLimit : java.io.IOException()
internal class CatalogueRejected : java.io.IOException()

internal fun checkCatalogueResponse(code:Int, remaining:String?) {
    when {
        code==200 -> Unit
        code==429 || code==403 && remaining=="0" -> throw CatalogueLimit()
        code==408 || code in 500..599 -> throw java.io.IOException()
        else -> throw CatalogueRejected()
    }
}

internal fun retryCheck(error:Exception) =
    error is java.io.IOException && error !is CatalogueLimit && error !is CatalogueRejected &&
        error !is javax.net.ssl.SSLException

internal fun checkResult(error:Exception?,available:Boolean):String = when(error) {
    is java.util.concurrent.CancellationException -> throw error
    is CatalogueLimit -> "Update limit reached. Try again later."
    null -> if(available)"Update available" else "Up to date"
    else -> "Cannot verify updates. Try again."
}
