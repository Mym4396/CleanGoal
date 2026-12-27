package com.cleangoal.app.data.remote

/**
 * Keeps `platform=web` on comment pagination URLs so subsequent pages return inline
 * `<img class="face">` emoji tags with URLs supplied by the server (the same format as page one),
 * avoiding any hardcoded third-party image links in the client.
 */
object CommentRequestUrls {

    fun withWebPlatform(url: String): String {
        val trimmed = url.trim()
        val hashIdx = trimmed.indexOf('#')
        val base = if (hashIdx >= 0) trimmed.substring(0, hashIdx) else trimmed
        val fragment = if (hashIdx >= 0) trimmed.substring(hashIdx) else ""
        val qIdx = base.indexOf('?')
        if (qIdx < 0) {
            return "$base?platform=web$fragment"
        }
        val pathPart = base.substring(0, qIdx)
        val queryPart = base.substring(qIdx + 1)
        val params = queryPart.split('&').filter { it.isNotEmpty() }
        val out = ArrayList<String>(params.size + 1)
        var found = false
        for (p in params) {
            val key = p.substringBefore('=')
            if (key == "platform") {
                if (!found) out.add("platform=web")
                found = true
            } else {
                out.add(p)
            }
        }
        if (!found) out.add("platform=web")
        return "$pathPart?" + out.joinToString("&") + fragment
    }
}
