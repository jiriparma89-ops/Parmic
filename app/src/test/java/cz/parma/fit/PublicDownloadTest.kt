package cz.parma.fit
import org.junit.Test
import org.junit.Assert.*
import java.io.File
import java.net.SocketTimeoutException
class PublicDownloadTest {
    @Test fun fullGithubResume(){
        val url="https://github.com/jiriparma89-ops/Parmic/releases/download/preview-v0.8.7/Parmic-Preview.apk"
        val f=File.createTempFile("parmic-", ".apk")
        val expected="d57a353426adfe00310dfb87ac793bd83e0d5196fc48be963f8c1043a07a4b9a"
        val hash=updateConnection(url+".sha256",1).inputStream.bufferedReader().use { it.readText() }
        assertEquals(expected,releaseChecksum(hash,"Parmic-Preview.apk"))
        var cut=0L
        var resumed=false
        try {
            downloadUpdate(f,expected,{updateConnection(url,it)},{attempt,count,total->
                if(attempt==1 && count>=8L*1024*1024){
                    cut=count
                    throw SocketTimeoutException("controlled disconnect")
                }
                if(attempt>1 && total!=null && cut>0 && !resumed){ assertTrue(count>cut); resumed=true }
            })
            assertTrue(resumed)
            assertTrue(f.length()>100000000)
            println("PASS github transfer after injected interruption at $cut, full size ${f.length()}, SHA-256 $expected")
        } finally { f.delete() }
    }
}
