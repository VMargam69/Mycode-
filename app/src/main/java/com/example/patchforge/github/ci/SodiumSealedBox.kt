package com.example.patchforge.github.ci

import java.math.BigInteger
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/**
 * Pure-Kotlin Libsodium-compatible `crypto_box_seal` implementation (Zero external Gradle deps,
 * zero native `.so` additions — compatible with GitHub Actions Repository Secrets API).
 *
 * Primitives:
 * - X25519 (RFC 7748 Curve25519 scalar multiplication via Montgomery ladder mod 2^255 - 19)
 * - BLAKE2b-24 (RFC 7693) nonce derivation: `BLAKE2b-24(ephemeralPk || recipientPk)`
 * - HSalsa20 shared-key derivation & XSalsa20 stream cipher
 * - Poly1305 (RFC 8439) one-time authentication tag
 * - Wire format: `ephemeralPk (32B) || mac (16B) || ciphertext`
 */
object SodiumSealedBox {

    private const val PK_LEN = 32
    private const val SK_LEN = 32
    private const val MAC_LEN = 16
    private const val NONCE_LEN = 24
    private val ZERO_NONCE_16 = ByteArray(16)

    // Field prime p = 2^255 - 19
    private val P: BigInteger = BigInteger.ONE.shiftLeft(255).subtract(BigInteger.valueOf(19))
    private val P_MINUS_2: BigInteger = P.subtract(BigInteger.valueOf(2))
    private val A24: BigInteger = BigInteger.valueOf(121665)
    private val BASEPOINT_U: ByteArray = ByteArray(32).also { it[0] = 9 }

    // Poly1305 prime 2^130 - 5 and mask 2^128 - 1
    private val POLY_P: BigInteger = BigInteger.ONE.shiftLeft(130).subtract(BigInteger.valueOf(5))
    private val MASK_128: BigInteger = BigInteger.ONE.shiftLeft(128).subtract(BigInteger.ONE)

    // NaCl HSalsa20 / Salsa20 constant: "expand 32-byte k"
    private const val SIGMA_0 = 0x61707865
    private const val SIGMA_1 = 0x3320646E
    private const val SIGMA_2 = 0x79622D32
    private const val SIGMA_3 = 0x6B206574

    private val BLAKE2B_IV = longArrayOf(
        0x6A09E667F3BCC908L, -0x4498517A7B3558C5L,
        0x3C6EF372FE94F82BL, -0x5AB00AC5A0E2C90FL,
        0x510E527FADE682D1L, -0x64FA9773D4C193E1L,
        0x1F83D9ABFB41BD6BL, 0x5BE0CD19137E2179L
    )

    private val BLAKE2B_SIGMA = arrayOf(
        intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15),
        intArrayOf(14, 10, 4, 8, 9, 15, 13, 6, 1, 12, 0, 2, 11, 7, 5, 3),
        intArrayOf(11, 8, 12, 0, 5, 2, 15, 13, 10, 14, 3, 6, 7, 1, 9, 4),
        intArrayOf(7, 9, 3, 1, 13, 12, 11, 14, 2, 6, 5, 10, 4, 0, 15, 8),
        intArrayOf(9, 0, 5, 7, 2, 4, 10, 15, 14, 1, 11, 12, 6, 8, 3, 13),
        intArrayOf(2, 12, 6, 10, 0, 11, 8, 3, 4, 13, 7, 5, 15, 14, 1, 9),
        intArrayOf(12, 5, 1, 15, 14, 13, 4, 10, 0, 7, 6, 3, 9, 2, 8, 11),
        intArrayOf(13, 11, 7, 14, 12, 1, 3, 9, 5, 0, 15, 4, 8, 6, 2, 10),
        intArrayOf(6, 15, 14, 9, 11, 3, 0, 8, 12, 2, 13, 7, 1, 4, 10, 5),
        intArrayOf(10, 2, 8, 4, 7, 6, 1, 5, 15, 11, 9, 14, 3, 12, 13, 0),
        intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15),
        intArrayOf(14, 10, 4, 8, 9, 15, 13, 6, 1, 12, 0, 2, 11, 7, 5, 3)
    )

    private val secureRandom = SecureRandom()

    fun generateKeyPair(randomSeed32: ByteArray? = null): Pair<ByteArray, ByteArray> {
        val sk = randomSeed32?.copyOf(SK_LEN) ?: ByteArray(SK_LEN).also { secureRandom.nextBytes(it) }
        clampScalarInPlace(sk)
        val pk = x25519(sk, BASEPOINT_U)
        return pk to sk
    }

    fun sealBase64(plaintextUtf8: String, recipientPublicKeyBase64: String): String {
        val recipientPk = Base64.getDecoder().decode(recipientPublicKeyBase64.trim())
        val sealed = seal(plaintextUtf8.toByteArray(StandardCharsets.UTF_8), recipientPk)
        return Base64.getEncoder().encodeToString(sealed)
    }

    fun seal(
        plaintext: ByteArray,
        recipientPublicKey32: ByteArray,
        ephemeralSeed32: ByteArray? = null
    ): ByteArray {
        require(recipientPublicKey32.size == PK_LEN) {
            "Recipient Curve25519 public key must be exactly 32 bytes."
        }
        val (ephemeralPk, ephemeralSk) = generateKeyPair(ephemeralSeed32)
        val sharedKey = deriveSharedKey(ephemeralSk, recipientPublicKey32)
        val nonce = deriveSealNonce(ephemeralPk, recipientPublicKey32)
        val subkey = hSalsa20(sharedKey, nonce.copyOfRange(0, 16))
        val nonce8 = nonce.copyOfRange(16, NONCE_LEN)

        // XSalsa20 block 0: bytes 0..31 = Poly1305 one-time key; bytes 32..63 encrypt first 32 bytes of plaintext
        val block0 = salsa20Block(subkey, nonce8, 0L)
        val polyKey = block0.copyOfRange(0, 32)
        val ciphertext = ByteArray(plaintext.size)
        val firstChunkLen = minOf(32, plaintext.size)
        for (i in 0 until firstChunkLen) {
            ciphertext[i] = (plaintext[i].toInt() xor block0[32 + i].toInt()).toByte()
        }

        var offset = 32
        var counter = 1L
        while (offset < plaintext.size) {
            val stream = salsa20Block(subkey, nonce8, counter++)
            val len = minOf(64, plaintext.size - offset)
            for (i in 0 until len) {
                ciphertext[offset + i] = (plaintext[offset + i].toInt() xor stream[i].toInt()).toByte()
            }
            offset += len
        }

        val mac = poly1305Mac(ciphertext, polyKey)
        val out = ByteArray(PK_LEN + MAC_LEN + ciphertext.size)
        System.arraycopy(ephemeralPk, 0, out, 0, PK_LEN)
        System.arraycopy(mac, 0, out, PK_LEN, MAC_LEN)
        System.arraycopy(ciphertext, 0, out, PK_LEN + MAC_LEN, ciphertext.size)
        return out
    }

    /**
     * Opens a sealed box produced by [seal] — used strictly for unit tests & mathematical proof.
     */
    internal fun sealedOpen(
        sealed: ByteArray,
        recipientPublicKey32: ByteArray,
        recipientSecretKey32: ByteArray
    ): ByteArray {
        require(recipientPublicKey32.size == PK_LEN && recipientSecretKey32.size == SK_LEN) {
            "Recipient keypair must be 32-byte public and 32-byte secret keys."
        }
        require(sealed.size >= PK_LEN + MAC_LEN) {
            "Sealed box payload is truncated."
        }
        val ephemeralPk = sealed.copyOfRange(0, PK_LEN)
        val mac = sealed.copyOfRange(PK_LEN, PK_LEN + MAC_LEN)
        val ciphertext = sealed.copyOfRange(PK_LEN + MAC_LEN, sealed.size)

        val sharedKey = deriveSharedKey(recipientSecretKey32, ephemeralPk)
        val nonce = deriveSealNonce(ephemeralPk, recipientPublicKey32)
        val subkey = hSalsa20(sharedKey, nonce.copyOfRange(0, 16))
        val nonce8 = nonce.copyOfRange(16, NONCE_LEN)

        val block0 = salsa20Block(subkey, nonce8, 0L)
        val polyKey = block0.copyOfRange(0, 32)
        val expectedMac = poly1305Mac(ciphertext, polyKey)
        if (!MessageDigest.isEqual(mac, expectedMac)) {
            throw SecurityException("Sealed box authentication failed (MAC mismatch).")
        }

        val plaintext = ByteArray(ciphertext.size)
        val firstChunkLen = minOf(32, ciphertext.size)
        for (i in 0 until firstChunkLen) {
            plaintext[i] = (ciphertext[i].toInt() xor block0[32 + i].toInt()).toByte()
        }
        var offset = 32
        var counter = 1L
        while (offset < ciphertext.size) {
            val stream = salsa20Block(subkey, nonce8, counter++)
            val len = minOf(64, ciphertext.size - offset)
            for (i in 0 until len) {
                plaintext[offset + i] = (ciphertext[offset + i].toInt() xor stream[i].toInt()).toByte()
            }
            offset += len
        }
        return plaintext
    }

    private fun deriveSharedKey(secretKey32: ByteArray, publicKey32: ByteArray): ByteArray {
        val rawShared = x25519(secretKey32, publicKey32)
        return hSalsa20(rawShared, ZERO_NONCE_16)
    }

    private fun deriveSealNonce(ephemeralPk: ByteArray, recipientPk: ByteArray): ByteArray {
        val input = ByteArray(PK_LEN * 2)
        System.arraycopy(ephemeralPk, 0, input, 0, PK_LEN)
        System.arraycopy(recipientPk, 0, input, PK_LEN, PK_LEN)
        return blake2b(input, NONCE_LEN)
    }

    private fun clampScalarInPlace(k: ByteArray) {
        k[0] = (k[0].toInt() and 248).toByte()
        k[31] = (k[31].toInt() and 127).toByte()
        k[31] = (k[31].toInt() or 64).toByte()
    }

    internal fun x25519(scalar32: ByteArray, uCoord32: ByteArray): ByteArray {
        val kBytes = scalar32.copyOf(32)
        clampScalarInPlace(kBytes)
        val uBytes = uCoord32.copyOf(32)
        uBytes[31] = (uBytes[31].toInt() and 0x7F).toByte()

        val k = decodeLittleEndian(kBytes)
        val x1 = decodeLittleEndian(uBytes).mod(P)

        var x2 = BigInteger.ONE
        var z2 = BigInteger.ZERO
        var x3 = x1
        var z3 = BigInteger.ONE
        var swap = false

        for (t in 254 downTo 0) {
            val kt = k.testBit(t)
            if (swap xor kt) {
                var tmp = x2; x2 = x3; x3 = tmp
                tmp = z2; z2 = z3; z3 = tmp
            }
            swap = kt

            val a = x2.add(z2).mod(P)
            val aa = a.multiply(a).mod(P)
            val b = x2.subtract(z2).mod(P)
            val bb = b.multiply(b).mod(P)
            val e = aa.subtract(bb).mod(P)
            val c = x3.add(z3).mod(P)
            val d = x3.subtract(z3).mod(P)
            val da = d.multiply(a).mod(P)
            val cb = c.multiply(b).mod(P)

            val daPlusCb = da.add(cb).mod(P)
            val daMinusCb = da.subtract(cb).mod(P)
            x3 = daPlusCb.multiply(daPlusCb).mod(P)
            z3 = x1.multiply(daMinusCb.multiply(daMinusCb).mod(P)).mod(P)
            x2 = aa.multiply(bb).mod(P)
            z2 = e.multiply(aa.add(A24.multiply(e).mod(P)).mod(P)).mod(P)
        }

        if (swap) {
            val tmpX = x2; x2 = x3; x3 = tmpX
            val tmpZ = z2; z2 = z3; z3 = tmpZ
        }

        val res = x2.multiply(z2.modPow(P_MINUS_2, P)).mod(P)
        return encodeLittleEndian(res, 32)
    }

    private fun hSalsa20(key32: ByteArray, in16: ByteArray): ByteArray {
        val x = IntArray(16)
        x[0] = SIGMA_0
        x[1] = loadIntLE(key32, 0)
        x[2] = loadIntLE(key32, 4)
        x[3] = loadIntLE(key32, 8)
        x[4] = loadIntLE(key32, 12)
        x[5] = SIGMA_1
        x[6] = loadIntLE(in16, 0)
        x[7] = loadIntLE(in16, 4)
        x[8] = loadIntLE(in16, 8)
        x[9] = loadIntLE(in16, 12)
        x[10] = SIGMA_2
        x[11] = loadIntLE(key32, 16)
        x[12] = loadIntLE(key32, 20)
        x[13] = loadIntLE(key32, 24)
        x[14] = loadIntLE(key32, 28)
        x[15] = SIGMA_3

        salsa20Rounds(x)

        val out = ByteArray(32)
        storeIntLE(out, 0, x[0])
        storeIntLE(out, 4, x[5])
        storeIntLE(out, 8, x[10])
        storeIntLE(out, 12, x[15])
        storeIntLE(out, 16, x[6])
        storeIntLE(out, 20, x[7])
        storeIntLE(out, 24, x[8])
        storeIntLE(out, 28, x[9])
        return out
    }

    private fun salsa20Block(key32: ByteArray, nonce8: ByteArray, counter: Long): ByteArray {
        val init = IntArray(16)
        init[0] = SIGMA_0
        init[1] = loadIntLE(key32, 0)
        init[2] = loadIntLE(key32, 4)
        init[3] = loadIntLE(key32, 8)
        init[4] = loadIntLE(key32, 12)
        init[5] = SIGMA_1
        init[6] = loadIntLE(nonce8, 0)
        init[7] = loadIntLE(nonce8, 4)
        init[8] = (counter and 0xFFFFFFFFL).toInt()
        init[9] = ((counter ushr 32) and 0xFFFFFFFFL).toInt()
        init[10] = SIGMA_2
        init[11] = loadIntLE(key32, 16)
        init[12] = loadIntLE(key32, 20)
        init[13] = loadIntLE(key32, 24)
        init[14] = loadIntLE(key32, 28)
        init[15] = SIGMA_3

        val x = init.copyOf()
        salsa20Rounds(x)

        val out = ByteArray(64)
        for (i in 0 until 16) {
            storeIntLE(out, i * 4, x[i] + init[i])
        }
        return out
    }

    private fun salsa20Rounds(x: IntArray) {
        fun rotl(v: Int, n: Int): Int = (v shl n) or (v ushr (32 - n))
        for (i in 0 until 10) {
            // Column rounds
            x[4] = x[4] xor rotl(x[0] + x[12], 7)
            x[8] = x[8] xor rotl(x[4] + x[0], 9)
            x[12] = x[12] xor rotl(x[8] + x[4], 13)
            x[0] = x[0] xor rotl(x[12] + x[8], 18)

            x[9] = x[9] xor rotl(x[5] + x[1], 7)
            x[13] = x[13] xor rotl(x[9] + x[5], 9)
            x[1] = x[1] xor rotl(x[13] + x[9], 13)
            x[5] = x[5] xor rotl(x[1] + x[13], 18)

            x[14] = x[14] xor rotl(x[10] + x[6], 7)
            x[2] = x[2] xor rotl(x[14] + x[10], 9)
            x[6] = x[6] xor rotl(x[2] + x[14], 13)
            x[10] = x[10] xor rotl(x[6] + x[2], 18)

            x[3] = x[3] xor rotl(x[15] + x[11], 7)
            x[7] = x[7] xor rotl(x[3] + x[15], 9)
            x[11] = x[11] xor rotl(x[7] + x[3], 13)
            x[15] = x[15] xor rotl(x[11] + x[7], 18)

            // Row rounds
            x[1] = x[1] xor rotl(x[0] + x[3], 7)
            x[2] = x[2] xor rotl(x[1] + x[0], 9)
            x[3] = x[3] xor rotl(x[2] + x[1], 13)
            x[0] = x[0] xor rotl(x[3] + x[2], 18)

            x[6] = x[6] xor rotl(x[5] + x[4], 7)
            x[7] = x[7] xor rotl(x[6] + x[5], 9)
            x[4] = x[4] xor rotl(x[7] + x[6], 13)
            x[5] = x[5] xor rotl(x[4] + x[7], 18)

            x[11] = x[11] xor rotl(x[10] + x[9], 7)
            x[8] = x[8] xor rotl(x[11] + x[10], 9)
            x[9] = x[9] xor rotl(x[8] + x[11], 13)
            x[10] = x[10] xor rotl(x[9] + x[8], 18)

            x[12] = x[12] xor rotl(x[15] + x[14], 7)
            x[13] = x[13] xor rotl(x[12] + x[15], 9)
            x[14] = x[14] xor rotl(x[13] + x[12], 13)
            x[15] = x[15] xor rotl(x[14] + x[13], 18)
        }
    }

    private fun poly1305Mac(message: ByteArray, key32: ByteArray): ByteArray {
        val rBytes = key32.copyOfRange(0, 16)
        rBytes[3] = (rBytes[3].toInt() and 0x0F).toByte()
        rBytes[7] = (rBytes[7].toInt() and 0x0F).toByte()
        rBytes[11] = (rBytes[11].toInt() and 0x0F).toByte()
        rBytes[15] = (rBytes[15].toInt() and 0x0F).toByte()
        rBytes[4] = (rBytes[4].toInt() and 0xFC).toByte()
        rBytes[8] = (rBytes[8].toInt() and 0xFC).toByte()
        rBytes[12] = (rBytes[12].toInt() and 0xFC).toByte()

        val r = decodeLittleEndian(rBytes)
        val s = decodeLittleEndian(key32.copyOfRange(16, 32))
        var acc = BigInteger.ZERO

        var offset = 0
        while (offset < message.size) {
            val len = minOf(16, message.size - offset)
            val block = ByteArray(len + 1)
            System.arraycopy(message, offset, block, 0, len)
            block[len] = 1
            val n = decodeLittleEndian(block)
            acc = acc.add(n).multiply(r).mod(POLY_P)
            offset += len
        }

        val tag = acc.add(s).and(MASK_128)
        return encodeLittleEndian(tag, MAC_LEN)
    }

    internal fun blake2b(message: ByteArray, outLen: Int): ByteArray {
        require(outLen in 1..64)
        val h = BLAKE2B_IV.copyOf()
        h[0] = h[0] xor (0x01010000L or outLen.toLong())

        var totalBytes = 0L
        if (message.isEmpty()) {
            blake2bCompress(h, ByteArray(128), 0L, isLast = true)
        } else {
            var offset = 0
            while (offset < message.size) {
                val remaining = message.size - offset
                val take = minOf(128, remaining)
                val block = ByteArray(128)
                System.arraycopy(message, offset, block, 0, take)
                totalBytes += take.toLong()
                offset += take
                blake2bCompress(h, block, totalBytes, isLast = offset >= message.size)
            }
        }

        val out = ByteArray(outLen)
        for (i in 0 until outLen) {
            val word = h[i ushr 3]
            out[i] = ((word ushr ((i and 7) * 8)) and 0xFFL).toByte()
        }
        return out
    }

    private fun blake2bCompress(h: LongArray, block: ByteArray, t: Long, isLast: Boolean) {
        val m = LongArray(16) { i -> loadLongLE(block, i * 8) }
        val v = LongArray(16)
        System.arraycopy(h, 0, v, 0, 8)
        System.arraycopy(BLAKE2B_IV, 0, v, 8, 8)
        v[12] = v[12] xor t
        if (isLast) v[14] = v[14] xor -1L

        fun rotr(x: Long, n: Int): Long = (x ushr n) or (x shl (64 - n))
        fun g(a: Int, b: Int, c: Int, d: Int, x: Long, y: Long) {
            v[a] = v[a] + v[b] + x
            v[d] = rotr(v[d] xor v[a], 32)
            v[c] = v[c] + v[d]
            v[b] = rotr(v[b] xor v[c], 24)
            v[a] = v[a] + v[b] + y
            v[d] = rotr(v[d] xor v[a], 16)
            v[c] = v[c] + v[d]
            v[b] = rotr(v[b] xor v[c], 63)
        }

        for (r in 0 until 12) {
            val s = BLAKE2B_SIGMA[r]
            g(0, 4, 8, 12, m[s[0]], m[s[1]])
            g(1, 5, 9, 13, m[s[2]], m[s[3]])
            g(2, 6, 10, 14, m[s[4]], m[s[5]])
            g(3, 7, 11, 15, m[s[6]], m[s[7]])
            g(0, 5, 10, 15, m[s[8]], m[s[9]])
            g(1, 6, 11, 12, m[s[10]], m[s[11]])
            g(2, 7, 8, 13, m[s[12]], m[s[13]])
            g(3, 4, 9, 14, m[s[14]], m[s[15]])
        }

        for (i in 0 until 8) {
            h[i] = h[i] xor v[i] xor v[i + 8]
        }
    }

    private fun decodeLittleEndian(bytes: ByteArray): BigInteger {
        val be = ByteArray(bytes.size)
        for (i in bytes.indices) {
            be[bytes.size - 1 - i] = bytes[i]
        }
        return BigInteger(1, be)
    }

    private fun encodeLittleEndian(value: BigInteger, length: Int): ByteArray {
        val be = value.toByteArray()
        val out = ByteArray(length)
        var outIdx = 0
        for (i in be.size - 1 downTo 0) {
            if (outIdx >= length) break
            out[outIdx++] = be[i]
        }
        return out
    }

    private fun loadIntLE(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xFF) or
            ((b[off + 1].toInt() and 0xFF) shl 8) or
            ((b[off + 2].toInt() and 0xFF) shl 16) or
            ((b[off + 3].toInt() and 0xFF) shl 24)

    private fun storeIntLE(b: ByteArray, off: Int, v: Int) {
        b[off] = (v and 0xFF).toByte()
        b[off + 1] = ((v ushr 8) and 0xFF).toByte()
        b[off + 2] = ((v ushr 16) and 0xFF).toByte()
        b[off + 3] = ((v ushr 24) and 0xFF).toByte()
    }

    private fun loadLongLE(b: ByteArray, off: Int): Long {
        var r = 0L
        for (i in 0 until 8) {
            r = r or ((b[off + i].toLong() and 0xFFL) shl (i * 8))
        }
        return r
    }
}
