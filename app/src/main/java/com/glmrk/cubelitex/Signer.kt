package com.glmrk.cubelitex

import android.content.Context
import android.util.Base64
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec

/** Same link format as the web app: ECDSA P-256 / SHA-256 over "CLX1|payload". */
object Signer {
    private const val BASE = "https://glmrkk09.github.io/CubeLiteX/share.html"
    private class Keys(val priv: PrivateKey, val pub: ECPublicKey)

    private fun b64u(b: ByteArray) = Base64.encodeToString(b, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)

    @Synchronized
    private fun keys(ctx: Context): Keys {
        val pref = ctx.getSharedPreferences("signer", Context.MODE_PRIVATE)
        val f = KeyFactory.getInstance("EC")
        val a = pref.getString("priv", null)
        val b = pref.getString("pub", null)
        if (a != null && b != null) return Keys(
            f.generatePrivate(PKCS8EncodedKeySpec(Base64.decode(a, Base64.NO_WRAP))),
            f.generatePublic(X509EncodedKeySpec(Base64.decode(b, Base64.NO_WRAP))) as ECPublicKey
        )
        val kp = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
        pref.edit().putString("priv", Base64.encodeToString(kp.private.encoded, Base64.NO_WRAP))
            .putString("pub", Base64.encodeToString(kp.public.encoded, Base64.NO_WRAP)).apply()
        return Keys(kp.private, kp.public as ECPublicKey)
    }

    /** 32 bytes, big endian, from a BigInteger or DER integer. */
    private fun fixed(b: ByteArray): ByteArray {
        val out = ByteArray(32)
        val n = minOf(32, b.size)
        b.copyInto(out, 32 - n, b.size - n, b.size)
        return out
    }

    private fun compressed(k: ECPublicKey): ByteArray =
        byteArrayOf((if (k.w.affineY.testBit(0)) 3 else 2).toByte()) + fixed(k.w.affineX.toByteArray())

    fun id(ctx: Context): String = MessageDigest.getInstance("SHA-256").digest(compressed(keys(ctx).pub))
        .take(6).joinToString("") { "%02X".format(it.toInt() and 0xFF) }.chunked(4).joinToString("-")

    fun link(ctx: Context, s: Solve): String {
        val scr = s.scramble.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(".") { it.replace('\'', '-') }
        val pen = when (s.penalty) { -1 -> "D"; 2 -> "2"; else -> "0" }
        val payload = listOf(s.event, s.timeMs.toString(), pen, (s.date / 1000).toString(36), scr, if (s.src == "t") "t" else "x").joinToString("~")
        val k = keys(ctx)
        val der = Signature.getInstance("SHA256withECDSA").run { initSign(k.priv); update("CLX1|$payload".toByteArray()); sign() }
        // Java returns DER, the web verifier expects raw r || s
        val rLen = der[3].toInt()
        val r = der.copyOfRange(4, 4 + rLen)
        val sv = der.copyOfRange(6 + rLen, der.size)
        return "$BASE#v1=$payload&k=${b64u(compressed(k.pub))}&s=${b64u(fixed(r) + fixed(sv))}"
    }
}
