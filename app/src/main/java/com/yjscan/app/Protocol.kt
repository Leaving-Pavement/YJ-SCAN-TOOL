package com.yjscan.app
import java.util.Locale
data class Pid(val id:Int,val name:String,val unit:String,val max:Float)
val pids = listOf(Pid(10,"Battery","V",16f),Pid(5,"Coolant","°F",266f),Pid(7,"Throttle","V",5f),Pid(11,"MAP","PSI",15f),Pid(17,"Engine speed","RPM",6000f),Pid(27,"Intake air","°F",266f),Pid(2,"Oxygen sensor","V",1f),Pid(21,"Ignition advance","°",60f),Pid(12,"IAC target","steps",255f),Pid(65,"Vehicle speed","RAW",255f),Pid(18,"Cam / crank sync","",1f))
data class Reading(val pid:Int,val status:Int,val raw:Int,val timestamp:Long,val pcm:Int) {
    val valid get() = status==0 && pcm==1
    fun numeric():Double? = if(!valid) null else when(pid){10->raw/16.0;5,27->(raw-128)*1.8+32;7,2->raw*0.0196;11->raw*0.059756;17->raw*32.0;21->raw/2.0;12,65->raw.toDouble();18->if(raw and 16 != 0) 1.0 else 0.0;else->null}
    fun display(metric:Boolean=false):String {
        val n=numeric() ?: return "N/A"
        if(pid==18) return if(n==1.0) "IN SYNC" else "NO SYNC"
        val value=when {metric && pid in listOf(5,27)->(n-32)*5/9;metric&&pid==11->n*6.894757;else->n}
        return String.format(Locale.US,when(pid){10,7,2,11->"%.2f";21->"%.1f";else->"%.0f"},value)
    }
}
object Protocol {
    const val suffix="-1d5c-4e71-8b2a-009400000001"
    fun uuid(index:Int)="8f43000$index$suffix"
    fun live(b:ByteArray):Reading? {
        if(b.size!=9 || b[0].toInt()!=1) return null
        fun u(i:Int)=b[i].toInt() and 255
        if(pids.none{it.id==u(1)} || u(2)>5 || u(8)>2) return null
        val t=(0..3).fold(0L){a,i->a or (u(4+i).toLong() shl (8*i))}
        return Reading(u(1),u(2),u(3),t,u(8))
    }
    fun status(b:ByteArray):List<Int>? = if(b.size==4 && b[0].toInt()==1 && (b[1].toInt() and 255)<=2 && b[2].toInt() in 0..1 && b[3].toInt() in 0..1) b.map{it.toInt() and 255} else null
    fun validDtc(raw:ByteArray):Boolean = raw.size>=3 && raw[0].toInt()==16 && (raw[raw.size-2].toInt() and 255) in listOf(253,254) && (raw.dropLast(1).sumOf{it.toInt() and 255} and 255)==(raw.last().toInt() and 255)
}