package com.yjscan.app

import android.os.Bundle
import android.content.Context
import android.view.WindowManager
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.BackHandler
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.shape.RoundedCornerShape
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
    val prefs=LocalContext.current.getSharedPreferences("cluster",Context.MODE_PRIVATE)
    val defaults=listOf(17,65,7,2,5,11,10,12,21,27,18)
    var selected by rememberSaveable{mutableStateOf(prefs.getString("selected",null)?.split(",")?.mapNotNull{it.toIntOrNull()}?.filter{it in defaults}?.toIntArray()?:defaults.toIntArray())}
    var order by rememberSaveable{mutableStateOf(prefs.getString("order",null)?.split(",")?.mapNotNull{it.toIntOrNull()}?.filter{it in defaults}?.distinct()?.let{(it+defaults.filter{d->d !in it}).toIntArray()}?:defaults.toIntArray())}
    var full by rememberSaveable{mutableStateOf(false)}
    LaunchedEffect(selected,order){prefs.edit().putString("selected",selected.joinToString(",")).putString("order",order.joinToString(",")).apply()}
    BackHandler(full){full=false}
    val activity=LocalContext.current as? ComponentActivity
    DisposableEffect(full){if(full)activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);onDispose{activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)}}
    val history=remember{mutableStateListOf<Float>()}
    val oxygenHistory=remember{mutableStateListOf<Float>()}
    LaunchedEffect(demo,drive){history.clear();oxygenHistory.clear();if(demo) while(true){delay(500);tick++;history.add(if(drive)(75+25*sin(tick/8.0)).roundToInt()*32f else (24+sin(tick/4.0)*1.5).roundToInt()*32f);oxygenHistory.add(if(tick%4<2)0.0588f else 0.784f);if(history.size>60)history.removeAt(0);if(oxygenHistory.size>60)oxygenHistory.removeAt(0)}}
    val raw=listOf(218,210,if(drive)(85+30*sin(tick/8.0)).roundToInt() else 44,if(drive)140 else 97,if(drive)(75+25*sin(tick/8.0)).roundToInt() else (24+sin(tick/4.0)*1.5).roundToInt(),236,if(tick%4<2)3 else 40,28,21,if(drive)(35+12*sin(tick/8.0)).roundToInt() else 0,0)
    val values=pids.mapIndexed{i,p-> Reading(p.id,if(!demo)5 else if(i==10)3 else 0,raw[i],tick*500L,if(demo)1 else 2)}
    MaterialTheme(colorScheme=if(dark)darkColorScheme(primary=blue,secondary=teal,background=Color(0xFF080D13),surface=Color(0xFF121C26),surfaceVariant=Color(0xFF121C26),onSurfaceVariant=Color(0xFFAFBFCD))else lightColorScheme()){
        Scaffold(contentWindowInsets=WindowInsets.safeDrawing,bottomBar={if(!full)NavigationBar{listOf("Cluster","Graphs","Codes","Logs","Setup").forEachIndexed{i,s->NavigationBarItem(selected=tab==i,onClick={tab=i},icon={Text(listOf("◴","≋","!","▣","⚙")[i],fontSize=22.sp)},label={Text(s)})}}}){padding->
            BoxWithConstraints(Modifier.padding(padding).fillMaxSize().padding(horizontal=8.dp)){
                val cols=if(maxWidth>=700.dp)4 else 2
                LazyColumn(verticalArrangement=Arrangement.spacedBy(6.dp),modifier=Modifier.fillMaxSize(),contentPadding=PaddingValues(vertical=6.dp)){
                    item{
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                            Column(Modifier.weight(1f)){
                                Text(if(full)"YJ-SCAN" else "YJ-SCAN · 2.5L",fontSize=if(full)16.sp else 22.sp,fontWeight=FontWeight.Bold)
                                Text(if(demo)"DEMO · SIMULATED" else "OFFLINE · NO DATA",fontSize=11.sp,color=MaterialTheme.colorScheme.primary)
                            }
                            if(tab==0)TextButton(onClick={full=!full}){Text(if(full)"Exit" else "Drive view")}
                        }
                    }
                    when(tab){
                        0->{
                            val major=order.filter{it in selected&&it in listOf(17,65)}
                            if(major.isNotEmpty())item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){major.forEach{pid->ClusterGauge(values.first{it.pid==pid},demo,Modifier.weight(1f))}}}
                            items(order.filter{it in selected&&it !in listOf(17,65,18)}.chunked(cols)){group->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){group.forEach{pid->ClusterGauge(values.first{it.pid==pid},demo,Modifier.weight(1f))};repeat(cols-group.size){Spacer(Modifier.weight(1f))}}}
                            if(18 in selected)item{Surface(color=MaterialTheme.colorScheme.surface,shape=RoundedCornerShape(8.dp)){Row(Modifier.fillMaxWidth().padding(10.dp),horizontalArrangement=Arrangement.SpaceBetween){Text("CAM / CRANK",fontSize=11.sp);Text("UNAVAILABLE",fontSize=11.sp,color=Color(0xFFFFBC66))}}}
                        }
                        1->{item{Text("Engine speed · RPM",style=MaterialTheme.typography.titleLarge);ClusterPlot(history,4000f,blue);Text("0–4000 RPM · 30 seconds · demo")};item{Text("O₂ voltage",style=MaterialTheme.typography.titleLarge);ClusterPlot(oxygenHistory,1f,teal);Text("0–1 V · 30 seconds · demo")}}
                        2->{item{Card{Column(Modifier.padding(16.dp)){Text("Fault codes",style=MaterialTheme.typography.titleLarge);Text(if(!demo)"Offline" else if(scanned)"Demo: no stored code bytes · 10 FE 0E" else "Demo request ready");Button(onClick={scanned=true},enabled=demo){Text("Read demo codes")};Text("Erase remains physical-scanner only.")}}}}
                        3->{item{Text("Data logging",style=MaterialTheme.typography.titleLarge);Text("Not enabled in v0.2.1. Future sessions will preserve raw readings, validity, timestamps and CSV export. No simulated data is recorded as vehicle data.")}}
                        4->{item{Text("Settings",style=MaterialTheme.typography.titleLarge);Row(verticalAlignment=Alignment.CenterVertically){Text("Demo mode",Modifier.weight(1f));Switch(demo,{demo=it;scanned=false})};Row(verticalAlignment=Alignment.CenterVertically){Text("Simulated driving",Modifier.weight(1f));Switch(drive,{drive=it},enabled=demo)};Row(verticalAlignment=Alignment.CenterVertically){Text("Night mode",Modifier.weight(1f));Switch(dark,{dark=it})};Text("Dashboard gauges");order.forEachIndexed{index,pid->Row(verticalAlignment=Alignment.CenterVertically){Checkbox(pid in selected,{checked->selected=if(checked)selected+pid else selected.filter{it!=pid}.toIntArray()});Text(clusterSpec(pid).title,Modifier.weight(1f),fontSize=12.sp);TextButton(onClick={val next=order.copyOf();next[index]=next[index-1];next[index-1]=pid;order=next},enabled=index>0){Text("↑")};TextButton(onClick={val next=order.copyOf();next[index]=next[index+1];next[index+1]=pid;order=next},enabled=index<order.lastIndex){Text("↓")}}};Text("RPM and speed remain in the primary row; cam/crank remains in the status strip.",fontSize=11.sp);TextButton(onClick={order=defaults.toIntArray();selected=defaults.toIntArray()}){Text("Reset dashboard")};Text("Raw data viewer · simulated",style=MaterialTheme.typography.titleMedium)};items(values){r->Text("PID %02X  raw %02X  status %d  t=%d ms".format(r.pid,r.raw,r.status,r.timestamp),style=MaterialTheme.typography.bodySmall)};item{Text("App 0.2.1 · Firmware protocol 1 · Felipe Rabat")}}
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
 val major=r.pid==17||r.pid==65
 val dial=major||r.pid==21
 val temp=r.pid==5||r.pid==27
 val amber=Color(0xFFFFBC66)
 val color=when(r.pid){27,65,21->amber;5,11->blue;else->teal}
 val fraction by animateFloatAsState((((v?:s.low)-s.low)/(s.high-s.low)).toFloat().coerceIn(0f,1f),tween(300),label="gauge")
 val ink=MaterialTheme.colorScheme.onSurface
 val track=MaterialTheme.colorScheme.onSurface.copy(alpha=.20f)
 val uncertain=r.pid in listOf(65,21,27)
 val reading=when(r.pid){2->when{v==null->"—";!running->"NOT READY";v<0.40->"LEAN";v>0.50->"RICH";else->"CROSSOVER"};else->fmt(v,s.decimals)}
 Card(modifier.height(if(major)186.dp else 112.dp),shape=RoundedCornerShape(10.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
  Column(Modifier.fillMaxSize().padding(8.dp),verticalArrangement=Arrangement.SpaceBetween){
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
    Text(s.title,fontSize=10.sp,fontWeight=FontWeight.Bold,letterSpacing=.35.sp,maxLines=1,modifier=Modifier.weight(1f))
    if(uncertain)Text("?",fontSize=11.sp,color=amber,fontWeight=FontWeight.Bold)
   }
   if(dial){
    Canvas(Modifier.fillMaxWidth().height(if(major)102.dp else 43.dp)){
     val radius=minOf(size.width*.43f,size.height*.78f)
     val center=Offset(size.width/2,size.height*.94f)
     val origin=Offset(center.x-radius,center.y-radius);val extent=Size(radius*2,radius*2)
     val stroke=if(major)6.dp.toPx() else 4.dp.toPx()
     drawArc(track,180f,180f,false,origin,extent,style=Stroke(stroke,cap=StrokeCap.Round))
     if(v!=null)drawArc(color,180f,180f*fraction,false,origin,extent,style=Stroke(stroke,cap=StrokeCap.Round))
     val paint=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply{this.color=ink.toArgb();textSize=if(major)9.sp.toPx() else 8.sp.toPx();textAlign=android.graphics.Paint.Align.CENTER}
     for(i in 0..12){
      val angle=Math.PI+Math.PI*i/12;val c=kotlin.math.cos(angle).toFloat();val si=sin(angle).toFloat()
      val outer=radius-5.dp.toPx();val inner=outer-(if(i%3==0)6.dp.toPx() else 3.dp.toPx())
      drawLine(ink.copy(alpha=.6f),Offset(center.x+c*outer,center.y+si*outer),Offset(center.x+c*inner,center.y+si*inner),1.dp.toPx())
      if(major&&i%3==0){val rr=radius-19.dp.toPx();val label=if(r.pid==17)(s.high*i/12/1000).let{if(it%1==0.0)it.toInt().toString() else it.toString()} else (s.high*i/12).toInt().toString();drawContext.canvas.nativeCanvas.drawText(label,center.x+c*rr,center.y+si*rr+paint.textSize*.25f,paint)}
     }
     if(v!=null){val angle=Math.PI+Math.PI*fraction;val rr=radius-(if(major)28.dp.toPx() else 9.dp.toPx());drawLine(color,center,Offset(center.x+kotlin.math.cos(angle).toFloat()*rr,center.y+sin(angle).toFloat()*rr),2.dp.toPx(),cap=StrokeCap.Round);drawCircle(color,3.dp.toPx(),center)}
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.Bottom){Text(reading,fontSize=if(major)32.sp else 20.sp,fontWeight=FontWeight.Bold,fontFamily=FontFamily.Monospace);Spacer(Modifier.width(4.dp));Text(s.unit,fontSize=11.sp,modifier=Modifier.padding(bottom=3.dp))}
    if(major&&r.pid==17)Text("×1000 scale",fontSize=9.sp,modifier=Modifier.align(Alignment.CenterHorizontally))
   }else if(temp){
    Row(Modifier.fillMaxWidth().weight(1f),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
     Canvas(Modifier.width(28.dp).fillMaxHeight().padding(vertical=4.dp)){
      val x=size.width/2;val bulb=7.dp.toPx();val top=4.dp.toPx();val bottom=size.height-bulb
      drawLine(track,Offset(x,top),Offset(x,bottom),8.dp.toPx(),cap=StrokeCap.Round);drawCircle(track,bulb,Offset(x,bottom))
      if(v!=null){drawLine(color,Offset(x,bottom-(bottom-top)*fraction),Offset(x,bottom),5.dp.toPx(),cap=StrokeCap.Round);drawCircle(color,bulb*.75f,Offset(x,bottom))}
      for(i in 0..4){val y=top+(bottom-top)*i/4;drawLine(ink.copy(alpha=.5f),Offset(x+7.dp.toPx(),y),Offset(x+12.dp.toPx(),y),1.dp.toPx())}
     }
     Column{Text(reading,fontSize=28.sp,fontWeight=FontWeight.Bold,fontFamily=FontFamily.Monospace);Text("°C",fontSize=12.sp)}
    }
   }else{
    Row(verticalAlignment=Alignment.Bottom,horizontalArrangement=Arrangement.spacedBy(4.dp)){Text(reading,fontSize=if(r.pid==2)18.sp else 27.sp,fontFamily=FontFamily.Monospace,fontWeight=FontWeight.Bold,maxLines=1);if(r.pid!=2)Text(s.unit,fontSize=11.sp,modifier=Modifier.padding(bottom=3.dp))}
    if(r.pid==2){
     Canvas(Modifier.fillMaxWidth().height(16.dp)){val h=7.dp.toPx();val y=5.dp.toPx();drawRect(blue,Offset(0f,y),Size(size.width*.4f,h));drawRect(track,Offset(size.width*.4f,y),Size(size.width*.1f,h));drawRect(amber,Offset(size.width*.5f,y),Size(size.width*.5f,h));if(v!=null&&running){val x=(v.toFloat().coerceIn(0f,1f)*size.width).coerceIn(2f,size.width-2f);drawLine(ink,Offset(x,0f),Offset(x,y+h),2.dp.toPx())}}
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("LEAN",fontSize=9.sp);Text("STOICH",fontSize=9.sp);Text("RICH",fontSize=9.sp)}
    }else if(r.pid==10){
     Canvas(Modifier.fillMaxWidth().height(22.dp)){val w=size.width*.92f;val pad=3.dp.toPx();drawRect(ink.copy(alpha=.6f),Offset(1f,1f),Size(w-2f,size.height-2f),style=Stroke(1.dp.toPx()));drawRect(ink.copy(alpha=.6f),Offset(w,size.height*.28f),Size(size.width-w,size.height*.44f));if(v!=null)drawRect(color,Offset(pad,pad),Size((w-2*pad)*fraction,size.height-2*pad))}
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("10",fontSize=9.sp);Text("16",fontSize=9.sp)}
    }else{
     Canvas(Modifier.fillMaxWidth().height(13.dp)){val gap=2.dp.toPx();val count=if(r.pid==7||r.pid==12)20 else 10;val w=((size.width-gap*(count-1))/count).coerceAtLeast(1f);for(i in 0 until count){val x=i*(w+gap);drawRect(track,Offset(x,0f),Size(w,size.height));val fill=(fraction*count-i).coerceIn(0f,1f);if(v!=null&&fill>0)drawRect(color,Offset(x,0f),Size(w*fill,size.height))}}
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(s.low.toInt().toString(),fontSize=9.sp);Text(s.high.toInt().toString(),fontSize=9.sp)}
    }
   }
  }
 }
}
@Composable private fun ClusterPlot(samples:List<Float>,max:Float,color:Color){
 Card{Canvas(Modifier.fillMaxWidth().height(150.dp).padding(12.dp)){
  for(i in 0..4){val y=size.height*i/4;drawLine(Color.Gray.copy(alpha=.3f),Offset(0f,y),Offset(size.width,y))}
  samples.zipWithNext().forEachIndexed{i,(a,b)->val step=size.width/59;drawLine(color,Offset(i*step,size.height*(1-a/max).coerceIn(0f,1f)),Offset((i+1)*step,size.height*(1-b/max).coerceIn(0f,1f)),2.dp.toPx())}
 }}
}
