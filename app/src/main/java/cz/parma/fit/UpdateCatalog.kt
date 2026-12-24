package cz.parma.fit

import org.json.JSONArray

internal data class RemoteApk(
    val tag:String, val page:String, val assetUrl:String,
    val checksumUrl:String, val apkName:String
)

internal fun numericVersion(tag:String):List<Int>? {
    val version=tag.substringAfter("-v")
    if (!version.matches(Regex("""[0-9]+\.[0-9]+\.[0-9]+"""))) return null
    val numbers=version.split(".")
    if(numbers.size!=3) return null
    return numbers.map { it.toIntOrNull() ?: return null }
}

internal fun latestRelease(releases: JSONArray, preview: Boolean): RemoteApk? {
    val channel=if(preview) "preview-v" else "stable-v"
    val apkName=if(preview) "Parmic-Preview.apk" else "Parmic.apk"
    val found=mutableListOf<RemoteApk>()
    for(i in 0 until releases.length()) {
        val release=releases.optJSONObject(i) ?: continue
        if(release.optBoolean("draft",false)) continue
        val tag=release.optString("tag_name")
        if(!tag.startsWith(channel) || numericVersion(tag)==null) continue
        val assets=release.optJSONArray("assets") ?: continue
        var apk:String?=null
        var checksum:String?=null
        for(j in 0 until assets.length()) {
            val entry=assets.optJSONObject(j) ?: continue
            val name=entry.optString("name")
            val url=entry.optString("browser_download_url")
            if(url!="https://github.com/jiriparma89-ops/Parmic/releases/download/$tag/$name") continue
            if(name==apkName) apk=url
            if(name==apkName+".sha256") checksum=url
        }
        val page=release.optString("html_url")
        if(apk!=null && checksum!=null && page=="https://github.com/jiriparma89-ops/Parmic/releases/tag/$tag") {
            found.add(RemoteApk(tag,page,apk,checksum,apkName))
        }
    }
    return found.maxWithOrNull(Comparator { x,y ->
        val vx=numericVersion(x.tag) ?: listOf(0,0,0)
        val vy=numericVersion(y.tag) ?: listOf(0,0,0)
        for(k in 0..2) if(vx[k]!=vy[k]) return@Comparator vx[k].compareTo(vy[k])
        0
    })
}
