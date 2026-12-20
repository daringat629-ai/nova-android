package com.finwise.app.utils

import java.security.MessageDigest

object Security {
    private const val SALT = "finwise.local.pin.v1"
    fun hashPin(pin: String): String =
        MessageDigest.getInstance("SHA-256").digest((SALT + pin).toByteArray()).joinToString("") { "%02x".format(it) }
    fun check(pin: String, hash: String?) = hash != null && hashPin(pin) == hash
}
