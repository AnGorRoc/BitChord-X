package com.music.bitchord.download

import java.security.MessageDigest

/** Collision-resistant offline package directory name, unlike a 32-bit hashCode. */
fun offlinePackageDirName(id: String): String = MessageDigest.getInstance("SHA-256")
    .digest(id.toByteArray(Charsets.UTF_8))
    .joinToString("") { "%02x".format(it) }
    .take(16)
