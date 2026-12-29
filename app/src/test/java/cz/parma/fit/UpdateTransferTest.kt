package cz.parma.fit

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.net.HttpURLConnection
import java.net.URL
import java.net.SocketTimeoutException
import java.security.MessageDigest

class UpdateTransferTest {
    @get:Rule val folder = TemporaryFolder()
    private val payload = ByteArray(15000) { (it % 127).toByte() }
    private val hash = MessageDigest.getInstance("SHA-256").digest(payload).joinToString("") { "%02x".format(it) }

    private class Reply(val status:Int, val bytes:ByteArray, val count:Long = bytes.size.toLong(),
                        val range:String? = null):HttpURLConnection(URL("https://github.com")) {
        override fun connect() {}
        override fun disconnect() {}
        override fun usingProxy() = false
        override fun getResponseCode() = status
        override fun getContentLengthLong() = count
        override fun getHeaderField(name:String?) = if(name=="Content-Range") range else null
        override fun getInputStream() = bytes.inputStream()
    }

    private fun fetch(vararg replies:Reply) {
        val file=folder.newFile()
        downloadUpdate(file,hash,{ replies[it-1] },{ _,_,_ -> },{})
        assertArrayEquals(payload,file.readBytes())
    }

    private fun interrupted()=Reply(200,payload.copyOf(11000),15000L)

    @Test fun resumeAfterPrematureEnd() {
        val rest=Reply(206,payload.copyOfRange(11000,15000),4000L,"bytes 11000-14999/15000")
        fetch(interrupted(),rest)
        assertEquals("bytes=11000-",rest.getRequestProperty("Range"))
    }

    @Test fun ignoresRangeByReplacingPartialFile() {
        fetch(interrupted(),Reply(200,payload))
        val retry=Reply(200,payload)
        fetch(interrupted(),Reply(416,byteArrayOf()),retry)
        assertNull(retry.getRequestProperty("Range"))
    }

    @Test fun rejectsWrongOffsetsCorruptBytesAndOversizedResponse() {
        for(reply in listOf(
            Reply(206,payload.copyOfRange(11000,15000),4000L,"bytes 10999-14999/15000"),
            Reply(200,ByteArray(15000)),Reply(200,payload,200_000_000L)
        )) assertThrows(IllegalStateException::class.java) { fetch(interrupted(),reply) }
    }

    @Test fun retriesTransientFailureButStopsForForbiddenOrRepeatedTimeouts() {
        fetch(Reply(503,byteArrayOf()),Reply(200,payload))
        assertThrows(IllegalStateException::class.java) { fetch(Reply(403,byteArrayOf())) }
        var attempts=0
        assertThrows(IllegalStateException::class.java) {
            updateAttempts<Unit>({}) { attempts++;throw SocketTimeoutException() }
        }
        assertEquals(3,attempts)
    }
}
