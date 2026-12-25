package com.manbansanhe.app.security.lock

import android.content.Intent
import com.manbansanhe.app.contract.*

fun parseDeepLink(intent: Intent, requestId: Long): PendingDeepLink? {
    if (intent.action != Intent.ACTION_VIEW) return null
    val uri = intent.data ?: return null
    if (uri.scheme != "manban" || uri.encodedAuthority != "detail" ||
        uri.encodedQuery != null || uri.encodedFragment != null) return null
    val path = uri.encodedPath ?: return null
    val parts = Regex("""/(jm|pica|eh)/([a-zA-Z0-9_-]+)""").matchEntire(path) ?: return null
    val source = Source.valueOf(parts.groupValues[1].uppercase())
    return PendingDeepLink(requestId, EditionKey(source, parts.groupValues[2]))
}
