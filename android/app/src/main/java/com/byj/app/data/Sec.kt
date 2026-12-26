package com.byj.app.data

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

object Sec {
    private val pEnc = arrayOf(
        "PUIpHPrIocR5QDwCq8arjWRIJw==",
        "zGNUNDdR/t2rjnpQNg==",
        "SOfQsIstTS84F/M=",
        "XvHauoUjRyUO4cnrh30OIQ7k+g==",
        "k7qPbVB4E/jVup48UyAK6A==",
        "9JtsTD9Z+du0nWRE",
        "kbyJb1J2EfnQug==",
        "hr2UY1drAOfPtLqM",
        "ewbh1KLAbUgiH+/b55dnVjcU7dOk",
        "5p10QzdL4MevlJpsEjkW+9C02HVaMBY=",
        "UejPvog2WzIY4dGh3XRdLgfh",
        "naSDalxiD+7EvY11CSQU6o+qhYY=",
        "Az4Z7NrohWBKNwfzj96ulDFQPwC3xbOGcUc=",
        "i7aRZFIQPRjyz7+LN0QjBfHBu55i",
        "qMm3gGZQbhEK+8+l1nlWLQXl0Kc=",
        "Xf7Cq4t/Azgf68Wukg==",
        "nb6Ca0s/Q/jfq4VuUmgA6tCkg4s=",
        "Hj8d6si+xHpILwI=",
        "PV4iC+vf4w==",
        "fB3j1KqcIl4uDPvNtI4=",
        "TxDs2bmJNUs9A+TM",
        "dxjk0bGBPVIxAe3IoA==",
        "WfrGt5djHysL4cm/jw==",
        "l7iEcVEhXePVqZtjSA==",
        "xW9BKQfrx6bNYkFNOlLpyL8=",
        "+pJ6XDAe7Mvij2pYLUf206CWeg==",
        "S+XLr4GRfVhzCf/asJZkUjFc8d6+iWdK",
        "PlYmAOzCqI8mWiIF7cWxhWQPTz8E",
        "bgYW8NyymH8WKhL13bWBdVR/HevOo5luWg==",
        "XPTYvo5gTilE6ci6gylXIQDt06Ss",
        "QvvDr4xk",
        "7peXe1gwVOnJsZk=",
        "GiMb99S8wH1dJQWn3a2J",
        "t8C5h38=",
        "CTIL8cnukJ55WA==",
        "qtOskGoP",
        "FDwQ9NL5gGRfPRD0gLqEb0AvHaXOq4RjRg==",
        "6YNtTydO9e/Ssp1/FToQ9sL4nX5TNhU=",
        "tNmxmWMbPRX/3v6De085CQ==",
        "nbKYblpgBOrGpcdqQzYX4sWkkw==",
        "+5B6UCRC5syghyVELRT1xKOGcQ4=",
        "sd6zjmhKPVj11KCWdV4iBuve",
        "5otoUzcX5o2wlZpsRHEY9cyqhHNGewPz1rU=",
        "aAXq0bGRZA9bNw/52K7Ue1gjB+fWoQ==",
        "fhPg27+fbgU=",
        "bggQ89jzlGhdPQW7xqCSZkI=",
        "ud27nnceJADqwg==",
        "xGJGJQKp16WNaQ==",
        "95l5QT0Q956gjmlI",
        "MVgkC/vXvA==",
        "SuDMoYo=",
        "NFw4C+Obs5hmQTk=",
        "PUExHP3ao5lu",
        "SfbQrJI=",
        "RPrboYh0TDAa",
        "u9q8gmROIBk=",
        "W/bKsJ0iXCgY+dM=",
        "VPbWv4Q=",
        "NVo3G/rQt4c=",
        "6pRiUCANDA==",
        "OVQ6AOXUog==",
        "GTYY/MG0",
        "Eykf+tm7mg=="
    )
    private val pKey = intArrayOf(18, 227, 103, 113, 188, 219, 190, 169, 84, 201, 126, 178, 44, 164, 135, 114, 178, 49, 18, 83, 96, 88, 118, 184, 234, 213, 100, 17, 65, 115, 109, 193, 53, 152, 38, 133, 59, 198, 155, 178, 212, 158, 201, 71, 81, 65, 150, 235, 216, 30, 101, 27, 18, 102, 107, 148, 116, 123, 26, 197, 22, 54, 60)
    private val pCache = arrayOfNulls<String>(pEnc.size)

    fun p(i: Int): String {
        pCache[i]?.let { return it }
        val v = decode(pEnc[i], pKey[i])
        pCache[i] = v
        return v
    }

    private val fEnc = arrayOf(
        "7M+ohXxGMw==",
        "lWVQMRbv7do=",
        "MwDqyA==",
        "0baLZQ==",
        "06Wym3BePgjd3aGfdlE=",
        "NQLvxKCoZU0t",
        "zK6FUH5NLgv0yL0=",
        "qYNydCIR8tfQrJk=",
        "hm9AKTM=",
        "Nh33",
        "VyAK7s/T",
        "uZR1WiEd5sI=",
        "zqiOflw2A9jUuZY=",
        "AOfTuoptWT8=",
        "MQEN/9Cv",
        "+MylhnRONw==",
        "i25SPA==",
        "hmtNJAjn",
        "/tO1jnxWIw==",
        "FPfZs4w=",
        "PxP5zQ==",
        "/s6+nHpJExfo",
        "7sukg2ZR",
        "5dusgnRsIA==",
        "jml7TQ==",
        "5c8=",
        "qIRpRg==",
        "CuzdrZVPQQ==",
        "VSMV6NqWjkl7",
        "rIWMbVw7Huk=",
        "SiIG7A==",
        "Lxvv1bSe",
        "TSAd9M2zhA==",
        "lGJFJC4K8w==",
        "LR3834qRbVM=",
        "Phjq3ryb",
        "/8aq",
        "t5xnQyMKwMyhjg==",
        "89e+qXlEJQL7wbY=",
        "XTcGwM69nntEOA0=",
        "SjsY5tA=",
        "iWhcIgHq1ro=",
        "8Ni7j35O",
        "g2dAJR8="
    )
    private val fKey = intArrayOf(141, 229, 80, 164, 161, 80, 163, 199, 227, 85, 36, 216, 189, 115, 65, 138, 232, 229, 157, 121, 75, 140, 135, 138, 225, 140, 198, 107, 39, 193, 44, 95, 38, 228, 93, 77, 144, 212, 156, 51, 57, 234, 159, 239)
    private val fCache = arrayOfNulls<String>(fEnc.size)

    fun f(i: Int): String {
        fCache[i]?.let { return it }
        val v = decode(fEnc[i], fKey[i])
        fCache[i] = v
        return v
    }

    fun order(oid: String, suffixId: Int): String = p(18) + oid + p(suffixId)
    fun orderDetail(oid: String): String = p(18) + oid
    fun workDetail(gid: String): String = p(35) + gid
    fun upload(kind: Int): String = p(36 + kind)
    fun course(cid: Long, suffixId: Int): String = p(44) + cid + p(suffixId)

    private val signKey: ByteArray by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        decode("dp+Fg/lBD1oo6Nas3Ep7UUEY8s2euVIjeFO714bPXQM=", 109).toByteArray(Charsets.UTF_8)
    }
    private val rnd = SecureRandom()

    private fun decode(s: String, k: Int): String {
        val raw = Base64.decode(s, Base64.NO_WRAP)
        val out = ByteArray(raw.size)
        for (i in raw.indices) {
            out[i] = (raw[i].toInt() xor ((k + i * 31) and 0xFF)).toByte()
        }
        return String(out, Charsets.UTF_8)
    }

    fun nonce(): String {
        val b = ByteArray(12)
        rnd.nextBytes(b)
        return hex(b)
    }

    fun sha256(bytes: ByteArray): String =
        hex(MessageDigest.getInstance("SHA-256").digest(bytes))

    fun sign(method: String, canonical: String, bodyDigest: String, ts: Long, nonce: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(signKey, "HmacSHA256"))
        val canonicalText = method.uppercase() + "\n" + canonical + "\n" + ts + "\n" + nonce + "\n" + bodyDigest
        return hex(mac.doFinal(canonicalText.toByteArray(Charsets.UTF_8)))
    }

    private fun hex(b: ByteArray): String {
        val sb = StringBuilder(b.size * 2)
        for (v in b) {
            val n = v.toInt() and 0xFF
            sb.append("0123456789abcdef"[n ushr 4])
            sb.append("0123456789abcdef"[n and 0x0F])
        }
        return sb.toString()
    }
}
