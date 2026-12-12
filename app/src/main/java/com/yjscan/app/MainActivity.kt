package com.yjscan.app

import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Context
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.foundation.border
import androidx.compose.ui.unit.Dp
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
    val context=LocalContext.current
    val ble=remember{BleLink(context.applicationContext)}
    var permission by remember{mutableStateOf(bleAllowed(context))}
    val permissionLauncher=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){permission=bleAllowed(context);if(permission){demo=false;ble.start()}}
    DisposableEffect(ble){onDispose{ble.stop()}}
    LaunchedEffect(demo,permission){if(demo)ble.stop() else if(permission)ble.start()}
    var drive by rememberSaveable{mutableStateOf(false)}
    var dark by rememberSaveable{mutableStateOf(true)}
    var tick by remember{mutableStateOf(0)}
    var scanned by rememberSaveable{mutableStateOf(false)}
    val prefs=LocalContext.current.getSharedPreferences("cluster",Context.MODE_PRIVATE)
    val defaults=listOf(17,65,5,10,11,21,7,2,12,27,18)
    var selected by rememberSaveable{mutableStateOf(prefs.getString("selected",null)?.split(",")?.mapNotNull{it.toIntOrNull()}?.filter{it in defaults}?.toIntArray()?:defaults.toIntArray())}
    var order by rememberSaveable{mutableStateOf(prefs.getString("heritage_order",null)?.split(",")?.mapNotNull{it.toIntOrNull()}?.filter{it in defaults}?.distinct()?.let{(it+defaults.filter{d->d !in it}).toIntArray()}?:defaults.toIntArray())}
    var full by rememberSaveable{mutableStateOf(false)}
    LaunchedEffect(selected,order){prefs.edit().putString("selected",selected.joinToString(",")).putString("heritage_order",order.joinToString(",")).apply()}
    BackHandler(full){full=false}
    val activity=LocalContext.current as? ComponentActivity
    DisposableEffect(full){
        val window=activity?.window
        val controller=window?.let{WindowCompat.getInsetsController(it,it.decorView)}
        if(full){window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);controller?.systemBarsBehavior=WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE;controller?.hide(WindowInsetsCompat.Type.systemBars())}
        onDispose{window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);controller?.show(WindowInsetsCompat.Type.systemBars())}
    }
    val history=remember{mutableStateListOf<Float>()}
    val oxygenHistory=remember{mutableStateListOf<Float>()}
    LaunchedEffect(demo,drive){history.clear();oxygenHistory.clear();if(demo) while(true){delay(500);tick++;history.add(if(drive)(75+25*sin(tick/8.0)).roundToInt()*32f else (24+sin(tick/4.0)*1.5).roundToInt()*32f);oxygenHistory.add(if(tick%4<2)0.0588f else 0.784f);if(history.size>60)history.removeAt(0);if(oxygenHistory.size>60)oxygenHistory.removeAt(0)}}
    val raw=listOf(218,210,if(drive)(85+30*sin(tick/8.0)).roundToInt() else 44,if(drive)140 else 97,if(drive)(75+25*sin(tick/8.0)).roundToInt() else (24+sin(tick/4.0)*1.5).roundToInt(),236,if(tick%4<2)3 else 40,28,21,if(drive)(35+12*sin(tick/8.0)).roundToInt() else 0,0)
    val values=pids.mapIndexed{i,p->if(demo)Reading(p.id,if(i==10)3 else 0,raw[i],tick*500L,1) else ble.readings[p.id]?:Reading(p.id,5,0,0,2)}
    val running=demo || (ble.readings[17]?.numeric()?:0.0)>0.0
    val linkLabel=if(demo)"DEMO" else ble.state
    val linkColor=when(linkLabel){"LIVE"->Color(0xFF78C98A);"OFFLINE","NO PCM"->Color(0xFFF07865);else->Color(0xFFE5B65B)}
    LaunchedEffect(demo,ble.state){
      if(!demo){history.clear();oxygenHistory.clear();while(true){delay(500);val rpm=ble.readings[17]?.numeric();val o2=ble.readings[2]?.numeric();if(rpm!=null)history.add(rpm.toFloat()) else history.clear();if(o2!=null)oxygenHistory.add(o2.toFloat()) else oxygenHistory.clear();if(history.size>60)history.removeAt(0);if(oxygenHistory.size>60)oxygenHistory.removeAt(0)}}
    }
    MaterialTheme(colorScheme=if(dark)darkColorScheme(primary=Color(0xFFE7B660),secondary=Color(0xFFE76B40),background=Color(0xFF101010),surface=Color(0xFF252525),surfaceVariant=Color(0xFF303030),onSurface=Color(0xFFE8E5DA),onSurfaceVariant=Color(0xFFC5C1B5))else lightColorScheme()){
        Scaffold(contentWindowInsets=WindowInsets.safeDrawing,bottomBar={if(!full)NavigationBar(containerColor=MaterialTheme.colorScheme.surface){listOf("Cluster","Graphs","Codes","Logs","Setup").forEachIndexed{i,s->NavigationBarItem(colors=NavigationBarItemDefaults.colors(indicatorColor=Color(0xFF494034),selectedIconColor=Color(0xFFE5B65B),selectedTextColor=Color(0xFFE5B65B)),selected=tab==i,onClick={tab=i},icon={Text(listOf("◴","≋","!","▣","⚙")[i],fontSize=22.sp)},label={Text(s)})}}}){padding->
            BoxWithConstraints(Modifier.padding(padding).fillMaxSize().padding(horizontal=8.dp)){
                val cols=if(maxWidth>=600.dp)4 else 2
                val auxiliary=order.filter{it in selected&&it !in listOf(17,65,18)}
                val rows=(auxiliary.size+cols-1)/cols
                val majorVisible=order.any{it in selected&&it in listOf(17,65)}
                val overhead= (if(18 in selected) 38.dp else 8.dp) + 44.dp + 12.dp + 4.dp * (rows + (if(majorVisible) 1 else 0))
                val available=(maxHeight-overhead).coerceAtLeast(160.dp)
                val majorHeight=if(majorVisible)(available/(1f+rows*.52f)).coerceIn(100.dp,280.dp) else 0.dp
                val minorHeight=((available-majorHeight)/(rows.coerceAtLeast(1))).coerceIn(64.dp,155.dp)
                LazyColumn(verticalArrangement=Arrangement.spacedBy(4.dp),modifier=Modifier.fillMaxSize(),contentPadding=PaddingValues(vertical=4.dp)){
                    item{
                        Row(Modifier.fillMaxWidth().height(40.dp),verticalAlignment=Alignment.CenterVertically){
                            Row(Modifier.weight(1f),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                Text("YJ-SCAN",fontSize=16.sp,fontWeight=FontWeight.Bold,maxLines=1)
                                Text(linkLabel+(if(!demo&&ble.rssi!=null)" "+ble.rssi+" dBm" else ""),fontSize=10.sp,color=linkColor,maxLines=1)
                            }
                            if(tab==0)TextButton(onClick={full=!full},contentPadding=PaddingValues(horizontal=8.dp,vertical=0.dp)){Text(if(full)"Exit" else "Drive view")}
                        }
                    }
                    when(tab){
                        0->{
                            val major=order.filter{it in selected&&it in listOf(17,65)}
                            if(major.isNotEmpty())item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){major.forEach{pid->ClusterGauge(values.first{it.pid==pid},running,majorHeight,Modifier.weight(1f))}}}
                            items(auxiliary.chunked(cols)){group->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){group.forEach{pid->ClusterGauge(values.first{it.pid==pid},running,minorHeight,Modifier.weight(1f))};repeat(cols-group.size){Spacer(Modifier.weight(1f))}}}
                            if(18 in selected)item{Surface(color=MaterialTheme.colorScheme.surface,shape=RoundedCornerShape(8.dp)){Row(Modifier.fillMaxWidth().padding(horizontal=8.dp,vertical=4.dp),horizontalArrangement=Arrangement.SpaceBetween){Text("CAM / CRANK",fontSize=11.sp);Text("UNAVAILABLE",fontSize=11.sp,color=Color(0xFFFFBC66))}}}
                        }
                        1->{item{Text("Engine speed · RPM",style=MaterialTheme.typography.titleLarge);ClusterPlot(history,4000f,blue);Text("0–4000 RPM · 30 seconds · "+linkLabel)};item{Text("O₂ voltage",style=MaterialTheme.typography.titleLarge);ClusterPlot(oxygenHistory,1f,teal);Text("0–1 V · 30 seconds · "+linkLabel)}}
                        2->{item{Card{Column(Modifier.padding(16.dp)){Text("Fault codes",style=MaterialTheme.typography.titleLarge);Text(if(!demo)"Live fault-code requests are not enabled in this release" else if(scanned)"Demo: no stored code bytes · 10 FE 0E" else "Demo request ready");Button(onClick={scanned=true},enabled=demo){Text("Read demo codes")};Text("Erase remains physical-scanner only.")}}}}
                        3->{item{Text("Data logging",style=MaterialTheme.typography.titleLarge);Text("Not enabled in v0.3. Future sessions will preserve raw readings, validity, timestamps and CSV export. No simulated data is recorded as vehicle data.")}}
                        4->{item{Text("Settings",style=MaterialTheme.typography.titleLarge);Text("Bluetooth: "+linkLabel,color=linkColor);Text(if(demo)"Demo data only" else ble.detail);BluetoothDiagnostics(ble,demo);Button(onClick={if(bleAllowed(context)){permission=true;demo=false;ble.stop();ble.start()}else permissionLauncher.launch(blePermissions())}){Text("Connect scanner")};Row(verticalAlignment=Alignment.CenterVertically){Text("Demo mode",Modifier.weight(1f));Switch(demo,{if(it){demo=true;scanned=false}else if(bleAllowed(context)){permission=true;demo=false}else permissionLauncher.launch(blePermissions())})};Row(verticalAlignment=Alignment.CenterVertically){Text("Simulated driving",Modifier.weight(1f));Switch(drive,{drive=it},enabled=demo)};Row(verticalAlignment=Alignment.CenterVertically){Text("Night mode",Modifier.weight(1f));Switch(dark,{dark=it})};Text("Dashboard gauges");order.forEachIndexed{index,pid->Row(verticalAlignment=Alignment.CenterVertically){Checkbox(pid in selected,{checked->selected=if(checked)selected+pid else selected.filter{it!=pid}.toIntArray()});Text(clusterSpec(pid).title,Modifier.weight(1f),fontSize=12.sp);TextButton(onClick={val next=order.copyOf();next[index]=next[index-1];next[index-1]=pid;order=next},enabled=index>0){Text("↑")};TextButton(onClick={val next=order.copyOf();next[index]=next[index+1];next[index+1]=pid;order=next},enabled=index<order.lastIndex){Text("↓")}}};Text("RPM and speed remain in the primary row; cam/crank remains in the status strip.",fontSize=11.sp);TextButton(onClick={order=defaults.toIntArray();selected=defaults.toIntArray()}){Text("Reset dashboard")};Text(if(demo)"Raw data viewer · simulated" else "Raw data viewer · live",style=MaterialTheme.typography.titleMedium)};items(values){r->Text("PID %02X  raw %02X  status %d  t=%d ms".format(r.pid,r.raw,r.status,r.timestamp),style=MaterialTheme.typography.bodySmall)};item{Text("App 0.3.1 · Firmware protocol 1 · Felipe Rabat")}}
                    }
                }
            }
        }
    }
}

private data class ClusterSpec(val title:String,val unit:String,val low:Double,val high:Double,val note:String="",val decimals:Int=0)
private fun clusterSpec(pid:Int)=when(pid){
 17->ClusterSpec("ENGINE SPEED","RPM",0.0,7000.0)
 65->ClusterSpec("VEHICLE SPEED","km/h",0.0,160.0,"Provisional conversion")
 7->ClusterSpec("THROTTLE","%",0.0,100.0,"Calibrated 0.86–4.12 V")
 2->ClusterSpec("O₂ MIXTURE","V",0.0,1.0,"Narrowband · not AFR",2)
 5->ClusterSpec("COOLANT","°C",40.0,130.0)
 11->ClusterSpec("MAP · ABSOLUTE","PSI",0.0,16.0,"",2)
 10->ClusterSpec("PCM VOLTAGE","V",9.0,19.0,"PCM reported",2)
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
@Composable private fun ClusterGauge(r:Reading,running:Boolean,height:Dp,modifier:Modifier=Modifier){
 val spec=clusterSpec(r.pid);val v=clusterValue(r)
 val major=r.pid==17||r.pid==65
 val dial=major||r.pid in listOf(5,10,11,21,27)
 val ink=Color(0xFFE8E5DA);val needle=Color(0xFFEA6439);val amber=Color(0xFFE5B65B);val muted=Color(0xFFAAA79D)
 val fraction by animateFloatAsState((((v?:spec.low)-spec.low)/(spec.high-spec.low)).toFloat().coerceIn(0f,1f),tween(300),label="heritage needle")
 val reading=when(r.pid){2->when{v==null->"—";!running->"NOT READY";v<0.40->"LEAN";v>0.50->"RICH";else->"CROSSOVER"};else->fmt(v,spec.decimals)}
 Card(modifier.height(height).border(1.dp,Color(0xFF4A4A45),RoundedCornerShape(5.dp)),shape=RoundedCornerShape(5.dp),colors=CardDefaults.cardColors(containerColor=Color(0xFF252525))){
  Column(Modifier.fillMaxSize().padding(horizontal=5.dp,vertical=3.dp),verticalArrangement=Arrangement.SpaceBetween){
   Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
    Text(spec.title,color=ink,fontSize=if(major)11.sp else 10.sp,fontWeight=FontWeight.Bold,maxLines=1,modifier=Modifier.weight(1f))
    if(r.pid in listOf(65,21,27))Text("?",color=amber,fontSize=10.sp)
   }
   if(dial){
    Canvas(Modifier.fillMaxWidth().weight(1f)){
     val start=if(major)140f else 180f
     val sweep=if(major)260f else 180f
     val radius=minOf(size.width*.47f,size.height*(if(major).49f else .88f)).coerceAtLeast(1f)
     val center=Offset(size.width/2,if(major)size.height/2 else size.height*.95f)
     val origin=Offset(center.x-radius,center.y-radius);val extent=Size(radius*2,radius*2)
     if(major){drawCircle(Color(0xFF090909),radius,center);drawCircle(Color(0xFF4A4A45),radius,center,style=Stroke(2.dp.toPx()))}
     else {drawArc(Color(0xFF090909),180f,180f,true,origin,extent);drawArc(Color(0xFF4A4A45),180f,180f,false,origin,extent,style=Stroke(1.dp.toPx()))}
     val steps=when(r.pid){17->35;65->40;else->8}
     val labelEvery=if(r.pid==65 && radius<65.dp.toPx())10 else if(major)5 else 4
     val paint=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply{color=ink.toArgb();textSize=minOf(if(major)12.sp.toPx() else 10.sp.toPx(),radius*.23f);textAlign=android.graphics.Paint.Align.CENTER;typeface=android.graphics.Typeface.DEFAULT_BOLD}
     for(i in 0..steps){
      val angle=(start+sweep*i/steps)*Math.PI/180
      val c=kotlin.math.cos(angle).toFloat();val si=sin(angle).toFloat()
      val outer=radius*.9f;val inner=radius*(if(i%labelEvery==0).75f else .83f)
      drawLine(ink,Offset(center.x+c*outer,center.y+si*outer),Offset(center.x+c*inner,center.y+si*inner),if(i%labelEvery==0)2.dp.toPx() else 1.dp.toPx())
      if(i%labelEvery==0){val rr=radius*.59f;val n=spec.low+(spec.high-spec.low)*i/steps;val label=if(r.pid==17)(n/1000).roundToInt().toString() else n.roundToInt().toString();drawContext.canvas.nativeCanvas.drawText(label,center.x+c*rr,center.y+si*rr+paint.textSize*.33f,paint)}
     }
     if(r.pid==17){paint.textSize=radius*.14f;drawContext.canvas.nativeCanvas.drawText("×1000",center.x,center.y+radius*.66f,paint)}
     if(v!=null){val angle=(start+sweep*fraction)*Math.PI/180;val c=kotlin.math.cos(angle).toFloat();val si=sin(angle).toFloat();drawLine(needle,Offset(center.x-c*radius*.13f,center.y-si*radius*.13f),Offset(center.x+c*radius*.86f,center.y+si*radius*.86f),if(major)3.dp.toPx() else 2.dp.toPx(),cap=StrokeCap.Round);drawCircle(Color(0xFF393939),radius*.075f,center);drawCircle(needle,radius*.035f,center)}
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.Bottom){Text(reading,color=ink,fontSize=if(major)26.sp else if(height<90.dp)16.sp else 19.sp,fontWeight=FontWeight.Bold,maxLines=1);Spacer(Modifier.width(4.dp));Text(if(r.pid==17)"RPM" else spec.unit,color=muted,fontSize=10.sp,modifier=Modifier.padding(bottom=2.dp))}
   }else{
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.Bottom){Text(reading,color=ink,fontSize=if(r.pid==2)15.sp else if(height<90.dp)18.sp else 23.sp,fontWeight=FontWeight.Bold,maxLines=1);if(r.pid!=2){Spacer(Modifier.width(3.dp));Text(spec.unit,color=muted,fontSize=10.sp,modifier=Modifier.padding(bottom=2.dp))}else{Spacer(Modifier.width(4.dp));Text(fmt(v,2)+" V",color=muted,fontSize=9.sp)}}
    Canvas(Modifier.fillMaxWidth().height(if(height<90.dp)8.dp else 12.dp)){
     if(r.pid==2){drawRect(Color(0xFF658CA5),Offset.Zero,Size(size.width*.4f,size.height));drawRect(muted,Offset(size.width*.4f,0f),Size(size.width*.1f,size.height));drawRect(amber,Offset(size.width*.5f,0f),Size(size.width*.5f,size.height));if(v!=null&&running){val x=(v.toFloat().coerceIn(0f,1f)*size.width).coerceIn(2f,size.width-2f);drawLine(ink,Offset(x,0f),Offset(x,size.height),2.dp.toPx())}}
     else {val gap=2.dp.toPx();val count=20;val w=((size.width-gap*(count-1))/count).coerceAtLeast(1f);for(i in 0 until count){val x=i*(w+gap);drawRect(Color(0xFF484848),Offset(x,0f),Size(w,size.height));val fill=(fraction*count-i).coerceIn(0f,1f);if(v!=null&&fill>0)drawRect(needle,Offset(x,0f),Size(w*fill,size.height))}}
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){if(r.pid==2){Text("LEAN",color=muted,fontSize=9.sp);Text("STOICH",color=muted,fontSize=9.sp);Text("RICH",color=muted,fontSize=9.sp)}else{Text(spec.low.toInt().toString(),color=muted,fontSize=9.sp);Text(spec.high.toInt().toString(),color=muted,fontSize=9.sp)}}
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

@Composable private fun BluetoothDiagnostics(ble:BleLink,demo:Boolean){
 Card(Modifier.fillMaxWidth().padding(vertical=6.dp)){
  Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
   Text("Bluetooth diagnostics",style=MaterialTheme.typography.titleMedium)
   Text(if(demo)"DEMO — no simulated radio measurements" else ble.state)
   val r=if(demo)null else ble.rssi
   val signal=when{r==null->"No current sample";r>=-65->"Strong";r>=-80->"Moderate";r>=-90->"Weak";else->"Very weak"}
   Text(r?.let{"$it dBm"}?:"— dBm",fontSize=30.sp,fontWeight=FontWeight.Bold)
   Text(signal+" · indicative only")
   LinearProgressIndicator(progress={if(r==null)0f else ((r+100)/60f).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth())
   Text("Last connected RSSI: "+(ble.lastRssi?.toString()?:"—")+" dBm")
   Text("Min / max: "+(ble.minRssi?.toString()?:"—")+" / "+(ble.maxRssi?.toString()?:"—")+" dBm")
   Text("Advertisement RSSI: "+(ble.scanRssi?.toString()?:"—")+" dBm")
   Text("Signal history · one sample per ~2 seconds")
   Canvas(Modifier.fillMaxWidth().height(100.dp)){
    for(i in 0..3){val y=size.height*i/3;drawLine(Color.Gray.copy(alpha=.35f),Offset(0f,y),Offset(size.width,y))}
    val data=ble.signalHistory.toList();val step=size.width/(data.size-1).coerceAtLeast(1)
    data.zipWithNext().forEachIndexed{i,(a,b)->if(a!=null&&b!=null)drawLine(Color(0xFFE5B65B),Offset(i*step,size.height*(1-((a+100)/60f).coerceIn(0f,1f))),Offset((i+1)*step,size.height*(1-((b+100)/60f).coerceIn(0f,1f))),2.dp.toPx())}
   }
   Text("−40 dBm (top) · −100 dBm (bottom)")
   Text("Live notifications: "+ble.packets+" · malformed: "+ble.malformed)
   Text("Received rate: "+String.format(java.util.Locale.US,"%.1f",ble.packetRate)+" packets/s")
   Text("Last live packet age: "+(ble.packetAge?.let{"${it/1000.0} s"}?:"—"))
   Text("Connections: "+ble.connections+" · Reconnects: "+ble.reconnects+" · Drops: "+ble.drops)
   Text("RSSI read failures: "+ble.rssiErrors)
   Text("Last failure: "+ble.lastReason)
   Text("Connection events (latest first)",fontWeight=FontWeight.Bold)
   ble.events.take(12).forEach{Text(it,fontSize=11.sp)}
   Text("Counters and history are session-only. GATT status is Android-reported, not proof of RF failure.",fontSize=10.sp)
   TextButton(onClick={ble.resetDiagnostics()}){Text("Reset diagnostics")}
  }
 }
}
