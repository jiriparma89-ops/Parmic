package cz.parma.fit

import java.io.*
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

internal typealias DiaryCopy = Map<String,Map<String,Any>>
internal val diaryStores = listOf("parma_fit","parmic_manual_weight_kg","parmic_weight_target",
    "dinnerPlanV1","guided_session_v1")
internal const val MAX_ARCHIVE = 16 * 1024 * 1024
private val header = "PARMIC-1".toByteArray()

internal fun DiaryCopy.checked(): HistoryCheck {
    require(keys == diaryStores.toSet())
    require("running" !in getValue("guided_session_v1"))
    for ((name,store) in this) for ((key,value) in store) {
        require(key.isNotBlank() && key.length <= 2048 && '\u0000' !in key)
        require(when {
            name == "parma_fit" && key.startsWith("heavy.") -> value is Boolean
            name == "parma_fit" && key.startsWith("freeUntil.") -> value is Int && value in 0..1439
            name == "parma_fit" && key == "shift_import_count" -> value is Int
            name == "guided_session_v1" && key in listOf("voice","tones","buzz") -> value is Boolean
            name == "guided_session_v1" && key.startsWith("ended.") -> value is Long
            name == "dinnerPlanV1" && key == "days" -> value is Int && value in 1..7
            name == "dinnerPlanV1" && PantryItem.entries.any { it.name == key } -> value is Int && value in 0..100000
            else -> value is String && '\u0000' !in value
        })
    }
    WeekPlan(java.time.LocalDate.now(),getValue("dinnerPlanV1"))
    return historyCheck(1,getValue("parma_fit"),getValue("parmic_manual_weight_kg"),null)
        .also { require(it.readable) }
}

private fun cipher(password: CharArray, salt: ByteArray, iv: ByteArray, mode: Int): Cipher {
    require(password.size in 12..256)
    val spec = PBEKeySpec(password,salt,600000,256)
    val bytes = try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
        finally { spec.clearPassword() }
    return Cipher.getInstance("AES/GCM/NoPadding").apply {
        try { init(mode,SecretKeySpec(bytes,"AES"),GCMParameterSpec(128,iv)) }
        finally { bytes.fill(0) }
        updateAAD(header)
    }
}

internal fun sealDiary(copy: DiaryCopy, password: CharArray): ByteArray {
    copy.checked()
    val buffer = ByteArrayOutputStream()
    DataOutputStream(buffer).use { out ->
        fun text(s: String) {
            val b = s.encodeToByteArray(throwOnInvalidSequence=true)
            require(b.size + buffer.size() < MAX_ARCHIVE)
            out.writeInt(b.size)
            out.write(b)
        }
        for (name in diaryStores) {
            val data = copy.getValue(name)
            require(data.size <= 100000)
            out.writeInt(data.size)
            for ((key,value) in data) {
                text(key)
                when (value) {
                    is String -> { out.writeByte(1); text(value) }
                    is Int -> { out.writeByte(2); out.writeInt(value) }
                    is Long -> { out.writeByte(3); out.writeLong(value) }
                    is Boolean -> out.writeByte(if (value) 4 else 5)
                    else -> error("typ")
                }
            }
        }
    }
    val rng = SecureRandom()
    val salt = ByteArray(16).also(rng::nextBytes)
    val iv = ByteArray(12).also(rng::nextBytes)
    return (header + salt + iv + cipher(password,salt,iv,Cipher.ENCRYPT_MODE).doFinal(buffer.toByteArray()))
        .also { require(it.size <= MAX_ARCHIVE) }
}

internal fun openDiary(bytes: ByteArray,password: CharArray): DiaryCopy {
    require(bytes.size in 52..MAX_ARCHIVE && bytes.copyOfRange(0,8).contentEquals(header))
    val raw = cipher(password,bytes.copyOfRange(8,24),bytes.copyOfRange(24,36),Cipher.DECRYPT_MODE)
        .doFinal(bytes,36,bytes.size-36)
    return DataInputStream(ByteArrayInputStream(raw)).use { input ->
        fun text(): String {
            val length = input.readInt()
            require(length in 0..input.available())
            return ByteArray(length).also { input.readFully(it) }.decodeToString(throwOnInvalidSequence=true)
        }
        val copy = diaryStores.associateWith {
            val map = mutableMapOf<String,Any>()
            val count = input.readInt()
            require(count in 0..100000)
            repeat(count) {
                val key = text()
                require(key !in map)
                map[key] = when (input.readUnsignedByte()) {
                    1 -> text()
                    2 -> input.readInt()
                    3 -> input.readLong()
                    4 -> true
                    5 -> false
                    else -> error("typ")
                }
            }
            map
        }
        require(input.available()==0)
        copy.checked()
        copy
    }
}
