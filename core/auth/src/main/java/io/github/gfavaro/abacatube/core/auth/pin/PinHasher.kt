package io.github.gfavaro.abacatube.core.auth.pin

interface PinHasher {
    fun hash(pin: String): String
    fun verify(pin: String, encoded: String): Boolean
}
