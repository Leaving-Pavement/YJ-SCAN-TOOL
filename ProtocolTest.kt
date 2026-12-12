import com.yjscan.app.*
fun main(){
 val r=Protocol.live(byteArrayOf(1,18,3,0,18,6,4,0,1))!!
 check(r.timestamp==263698L && !r.valid && r.numeric()==null)
 check(Protocol.live(byteArrayOf(1,10,0,218.toByte(),0,0,0,0,1))!!.display()=="13.63")
 check(Protocol.live(byteArrayOf(1,17,0,46,0,0,0,0,1))!!.numeric()==1472.0)
 check(Protocol.live(byteArrayOf(1,2,5,0,0,0,0,0,2))!!.numeric()==null)
 check(Protocol.live(byteArrayOf(1))==null)
 check(Protocol.status(byteArrayOf(1,1,1,0))==listOf(1,1,1,0))
 check(Protocol.validDtc(byteArrayOf(16,254.toByte(),14)))
 check(!Protocol.validDtc(byteArrayOf(16,254.toByte(),15)))
 println("8 protocol checks passed")
}