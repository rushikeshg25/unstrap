package org.openstrap.app.export

import java.io.ByteArrayOutputStream

/** FIT 1.0. Define each local message once, little endian. Null fields use the FIT invalid value. */
internal class FitFile {
    @Suppress("MagicNumber") // FIT base type identifiers, widths and invalid values.
    enum class Type(val id: Int, val size: Int, val missing: Long) {
        Enum(0, 1, 0xff), Byte(2, 1, 0xff), Short(0x84, 2, 0xffff),
        Signed(0x85, 4, 0x7fffffff), LongWord(0x86, 4, 0xffffffff),
    }

    private val body = ByteArrayOutputStream()

    inner class Message(local: Int, global: Int, vararg fields: Pair<Int, Type>) {
        private val id = local
        private val types = fields.map { it.second }
        init {
            body.write(DEFINITION or local)
            body.number(0, WORD) // reserved, little endian
            body.number(global.toLong(), WORD)
            body.write(fields.size)
            for ((field, type) in fields) {
                body.write(field)
                body.write(type.size)
                body.write(type.id)
            }
        }

        fun write(vararg values: Number?) {
            require(values.size == types.size)
            body.write(id)
            types.forEachIndexed { i, type ->
                val value = values[i]?.toLong()
                if (value != null) require(value < type.missing && (value >= 0 || type == Type.Signed && value >= Int.MIN_VALUE))
                body.number(value ?: type.missing, type.size)
            }
        }
    }

    fun bytes(): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(HEADER)
        out.write(PROTOCOL)
        out.number(PROFILE, WORD)
        out.number(body.size().toLong(), DWORD)
        out.write(".FIT".toByteArray(Charsets.US_ASCII))
        out.number(crc(out.toByteArray()), WORD)
        body.writeTo(out)
        out.number(crc(body.toByteArray()), WORD)
        return out.toByteArray()
    }

    private fun ByteArrayOutputStream.number(value: Long, bytes: Int) {
        repeat(bytes) { write((value ushr (it * Byte.SIZE_BITS)).toInt()) }
    }

    private fun crc(bytes: ByteArray): Long {
        var result = 0
        for (byte in bytes) {
            result = result xor (byte.toInt() and BYTE_MASK)
            repeat(Byte.SIZE_BITS) {
                result = (result ushr 1) xor (if (result and 1 == 1) POLYNOMIAL else 0)
            }
        }
        return result.toLong()
    }

    private companion object {
        const val DEFINITION = 0x40
        const val HEADER = 14
        const val PROTOCOL = 0x10
        const val PROFILE = 2100L
        const val WORD = 2
        const val DWORD = 4
        const val BYTE_MASK = 255
        const val POLYNOMIAL = 0xa001
    }
}
