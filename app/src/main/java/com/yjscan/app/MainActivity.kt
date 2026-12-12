package com.yjscan.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.sin
import kotlin.math.roundToInt

class MainActivity: ComponentActivity(){override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent{YjApp()}}}
private val blue=Color(0xFF60A5FA)
private val teal=Color(0xFF2DD4BF)
@Composable fun YjApp(){
    var tab by rememberSaveable{mutableStateOf(0)}
    var demo by rememberSaveable{mutableStateOf(true)}
    var drive by rememberSaveable{mutableStateOf(false)}
    var dark by rememberSaveable{mutableStateOf(true)}
    var tick by remember{mutableStateOf(0)}
    var scanned by rememberSaveable{mutableStateOf(false)}
    var selected by rememberSaveable{mutableStateOf(pids.map{it.id}.toIntArray())}
    val history=remember{mutableStateListOf<Float>()}
    val oxygenHistory=remember{mutableStateListOf<Float>()}
    LaunchedEffect(demo,drive){history.clear();oxygenHistory.clear();if(demo) while(true){delay(500);tick++;history.add(if(drive)(75+25*sin(tick/8.0)).roundToInt()*32f else (24+sin(tick/4.0)*1.5).roundToInt()*32f);oxygenHistory.add(if(tick%4<2)0.0588f else 0.784f);if(history.size>60)history.removeAt(0);if(oxygenHistory.size>60)oxygenHistory.removeAt(0)}}
    val raw=listOf(218,210,if(drive)(85+30*sin(tick/8.0)).roundToInt() else 44,if(drive)140 else 97,if(drive)(75+25*sin(tick/8.0)).roundToInt() else (24+sin(tick/4.0)*1.5).roundToInt(),236,if(tick%4<2)3 else 40,28,21,if(drive)(35+12*sin(tick/8.0)).roundToInt() else 0,0)
    val values=pids.mapIndexed{i,p-> Reading(p.id,if(!demo)5 else if(i==10)3 else 0,raw[i],tick*500L,if(demo)1 else 2)}
    MaterialTheme(colorScheme=if(dark)darkColorScheme(primary=blue,secondary=teal,background=Color(0xFF10141B),surface=Color(0xFF1A222D))else lightColorScheme()){
        Scaffold(contentWindowInsets=WindowInsets.safeDrawing,bottomBar={NavigationBar{listOf("Cluster","Graphs","Codes","Logs","Setup").forEachIndexed{i,s->NavigationBarItem(selected=tab==i,onClick={tab=i},icon={Text(listOf("◴","≋","!","▣","⚙")[i],fontSize=22.sp)},label={Text(s)})}}}){padding->
            BoxWithConstraints(Modifier.padding(padding).fillMaxSize().padding(horizontal=12.dp)){
                val cols=if(maxWidth>=700.dp)4 else 2
                LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp),modifier=Modifier.fillMaxSize(),contentPadding=PaddingValues(vertical=12.dp)){
                    item{Text("YJ-SCAN",style=MaterialTheme.typography.headlineMedium);Text("1994 WRANGLER · 2.5L · PCM 56028829",style=MaterialTheme.typography.labelSmall);Text(if(demo)"DEMO MODE • SIMULATED DATA" else "OFFLINE • BLE NOT IMPLEMENTED",color=MaterialTheme.colorScheme.primary);HorizontalDivider(Modifier.padding(top=8.dp))}
                    when(tab){
                        0->{
                            val major=listOf(17,65).filter{it in selected}
                            if(major.isNotEmpty())item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){major.forEach{pid->ClusterGauge(values.first{it.pid==pid},demo,Modifier.weight(1f))}}}
                            items(listOf(7,2,5,11,10,12,21,27,18).filter{it in selected}.chunked(cols)){group->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){group.forEach{pid->ClusterGauge(values.first{it.pid==pid},demo,Modifier.weight(1f))};repeat(cols-group.size){Spacer(Modifier.weight(1f))}}}
                            item{Text("Gauge scales are illustrative, not alarm thresholds. Speed and intake temperature require validation.",fontSize=11.sp)}
                        }
                        1->{item{Text("Engine speed · RPM",style=MaterialTheme.typography.titleLarge);ClusterPlot(history,4000f,blue);Text("0–4000 RPM · 30 seconds · demo")};item{Text("O₂ voltage",style=MaterialTheme.typography.titleLarge);ClusterPlot(oxygenHistory,1f,teal);Text("0–1 V · 30 seconds · demo")}}
                        2->{item{Card{Column(Modifier.padding(16.dp)){Text("Fault codes",style=MaterialTheme.typography.titleLarge);Text(if(!demo)"Offline" else if(scanned)"Demo: no stored code bytes · 10 FE 0E" else "Demo request ready");Button(onClick={scanned=true},enabled=demo){Text("Read demo codes")};Text("Erase remains physical-scanner only.")}}}}
                        3->{item{Text("Data logging",style=MaterialTheme.typography.titleLarge);Text("Not enabled in v0.2. Future sessions will preserve raw readings, validity, timestamps and CSV export. No simulated data is recorded as vehicle data.")}}
                        4->{item{Text("Settings",style=MaterialTheme.typography.titleLarge);Row(verticalAlignment=Alignment.CenterVertically){Text("Demo mode",Modifier.weight(1f));Switch(demo,{demo=it;scanned=false})};Row(verticalAlignment=Alignment.CenterVertically){Text("Simulated driving",Modifier.weight(1f));Switch(drive,{drive=it},enabled=demo)};Row(verticalAlignment=Alignment.CenterVertically){Text("Night mode",Modifier.weight(1f));Switch(dark,{dark=it})};Text("Dashboard gauges");pids.forEach{p->Row(verticalAlignment=Alignment.CenterVertically){Checkbox(p.id in selected,{checked->selected=if(checked)selected+p.id else selected.filter{it!=p.id}.toIntArray()});Text(clusterSpec(p.id).title)}};Text("Raw data viewer · simulated",style=MaterialTheme.typography.titleMedium)};items(values){r->Text("PID %02X  raw %02X  status %d  t=%d ms".format(r.pid,r.raw,r.status,r.timestamp),style=MaterialTheme.typography.bodySmall)};item{Text("App 0.2 · Firmware protocol 1 · Felipe Rabat")}}
                    }
                }
            }
        }
    }
}

private data class ClusterSpec(val title:String,val unit:String,val low:Double,val high:Double,val note:String="",val decimals:Int=0)
private fun clusterSpec(pid:Int)=when(pid){
 17->ClusterSpec("ENGINE SPEED","RPM",0.0,6000.0)
 65->ClusterSpec("VEHICLE SPEED","km/h",0.0,160.0,"Provisional conversion")
 7->ClusterSpec("THROTTLE","%",0.0,100.0,"Calibrated 0.86–4.12 V")
 2->ClusterSpec("O₂ MIXTURE","V",0.0,1.0,"Narrowband · not AFR",2)
 5->ClusterSpec("COOLANT","°C",0.0,130.0)
 11->ClusterSpec("MAP · ABSOLUTE","PSI",0.0,16.0,"",2)
 10->ClusterSpec("PCM VOLTAGE","V",10.0,16.0,"PCM reported",2)
 12->ClusterSpec("IAC TARGET","steps",0.0,150.0,"Commanded steps")
 21->ClusterSpec("IGNITION ADVANCE","°",0.0,60.0,"Provisional",1)
 27->ClusterSpec("INTAKE AIR","°C",0.0,150.0,"Unverified")
 else->ClusterSpec("CAM / CRANK","",0.0,1.0,"PID unresolved")
}
private fun clusterValue(r:Reading):Double?=r.numeric()?.let{n->when(r.pid){
 5,27->(n-32)*5/9
 7->((n-0.86)/(4.12-0.86)*100).coerceIn(0.0,100.0)
 65->r.raw*1.609344
 else->n
}}
private fun fmt(v:Double?,digits:Int=0)=if(v==null)"—" else String.format(java.util.Locale.US,"%."+digits+"f",v)
@Composable private fun ClusterGauge(r:Reading,running:Boolean,modifier:Modifier=Modifier){
 val s=clusterSpec(r.pid);val v=clusterValue(r)
 val dial=r.pid==17||r.pid==65
 val color=when(r.pid){27,65,18,21->Color(0xFFFFBC66);5,11->blue;else->teal}
 val fraction by animateFloatAsState((((v?:s.low)-s.low)/(s.high-s.low)).toFloat().coerceIn(0f,1f),tween(350),label="gauge")
 Card(modifier.height(if(dial)224.dp else 176.dp)){
  Column(Modifier.fillMaxSize().padding(12.dp),verticalArrangement=Arrangement.SpaceBetween){
   Text(s.title,fontSize=11.sp,fontWeight=FontWeight.Bold,letterSpacing=0.7.sp,maxLines=2)
   if(dial)Canvas(Modifier.fillMaxWidth().height(100.dp)){
    val radius=minOf(size.width*.42f,size.height*.8f);val center=Offset(size.width/2,size.height*.9f);val origin=Offset(center.x-radius,center.y-radius);val extent=Size(radius*2,radius*2)
    drawArc(Color.Gray.copy(alpha=.4f),180f,180f,false,origin,extent,style=Stroke(7.dp.toPx(),cap=StrokeCap.Round))
    if(v!=null)drawArc(color,180f,180f*fraction,false,origin,extent,style=Stroke(7.dp.toPx(),cap=StrokeCap.Round))
    for(i in 0..12){val angle=Math.PI+Math.PI*i/12;val c=kotlin.math.cos(angle).toFloat();val si=sin(angle).toFloat();drawLine(Color.Gray,Offset(center.x+c*(radius-10.dp.toPx()),center.y+si*(radius-10.dp.toPx())),Offset(center.x+c*(radius-17.dp.toPx()),center.y+si*(radius-17.dp.toPx())),2.dp.toPx())}
    if(v!=null){val angle=Math.PI+Math.PI*fraction;drawLine(color,center,Offset(center.x+kotlin.math.cos(angle).toFloat()*(radius-21.dp.toPx()),center.y+sin(angle).toFloat()*(radius-21.dp.toPx())),3.dp.toPx(),cap=StrokeCap.Round);drawCircle(color,4.dp.toPx(),center)}
   }
   val reading=when(r.pid){2->when{v==null->"—";!running->"NOT READY";v<0.40->"LEAN";v>0.50->"RICH";else->"CROSSOVER"};18->"N/A";else->fmt(v,s.decimals)}
   Row(verticalAlignment=Alignment.Bottom,horizontalArrangement=Arrangement.spacedBy(4.dp)){
    Text(reading,fontSize=if(r.pid==2)20.sp else if(dial)34.sp else 27.sp,fontFamily=FontFamily.Monospace,fontWeight=FontWeight.Bold,maxLines=1)
    if(r.pid!=2&&r.pid!=18)Text(s.unit,fontSize=11.sp,modifier=Modifier.padding(bottom=4.dp))
   }
   if(r.pid==2){
    Canvas(Modifier.fillMaxWidth().height(22.dp)){
     val y=8.dp.toPx();val h=8.dp.toPx();drawRect(blue,Offset(0f,y),Size(size.width*.4f,h));drawRect(Color.Gray,Offset(size.width*.4f,y),Size(size.width*.1f,h));drawRect(Color(0xFFFFBC66),Offset(size.width*.5f,y),Size(size.width*.5f,h))
     if(v!=null&&running){val x=(v.toFloat().coerceIn(0f,1f)*size.width).coerceIn(2f,size.width-2f);drawLine(Color.White,Offset(x,0f),Offset(x,y+h),3.dp.toPx())}
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("LEAN",fontSize=9.sp);Text("STOICH*",fontSize=9.sp);Text("RICH",fontSize=9.sp)}
    Text(fmt(v,2)+" V · not AFR",fontSize=10.sp)
   }else if(r.pid!=18){
    if(!dial)Canvas(Modifier.fillMaxWidth().height(15.dp)){
     val gap=2.dp.toPx();val w=((size.width-gap*19)/20).coerceAtLeast(1f)
     for(i in 0..19){val x=i*(w+gap);drawRect(Color.Gray.copy(alpha=.3f),Offset(x,0f),Size(w,size.height));val fill=(fraction*20-i).coerceIn(0f,1f);if(v!=null&&fill>0)drawRect(color,Offset(x,0f),Size(w*fill,size.height))}
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(s.low.toInt().toString(),fontSize=10.sp);Text(s.high.toInt().toString(),fontSize=10.sp)}
    if(s.note.isNotEmpty())Text(s.note,fontSize=10.sp,color=if(r.pid in listOf(27,65,21))color else MaterialTheme.colorScheme.onSurfaceVariant,maxLines=2)
   }else Text(s.note,fontSize=11.sp,color=color)
  }
 }
}
@Composable private fun ClusterPlot(samples:List<Float>,max:Float,color:Color){
 Card{Canvas(Modifier.fillMaxWidth().height(150.dp).padding(12.dp)){
  for(i in 0..4){val y=size.height*i/4;drawLine(Color.Gray.copy(alpha=.3f),Offset(0f,y),Offset(size.width,y))}
  samples.zipWithNext().forEachIndexed{i,(a,b)->val step=size.width/59;drawLine(color,Offset(i*step,size.height*(1-a/max).coerceIn(0f,1f)),Offset((i+1)*step,size.height*(1-b/max).coerceIn(0f,1f)),2.dp.toPx())}
 }}
}
