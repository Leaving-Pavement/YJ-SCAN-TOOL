package com.yjscan.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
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
    var metric by rememberSaveable{mutableStateOf(false)}
    var dark by rememberSaveable{mutableStateOf(true)}
    var tick by remember{mutableStateOf(0)}
    var scanned by rememberSaveable{mutableStateOf(false)}
    var selected by rememberSaveable{mutableStateOf(pids.map{it.id}.toIntArray())}
    val history=remember{mutableStateListOf<Float>()}
    LaunchedEffect(demo){if(demo) while(true){delay(500);tick++;history.add((768+48*sin(tick/4.0)).toFloat());if(history.size>60)history.removeAt(0)}else history.clear()}
    val raw=listOf(218,211,44,88,(24+sin(tick/4.0)*1.5).roundToInt(),228,if(tick%4<2)4 else 44,28,48,0,0)
    val values=pids.mapIndexed{i,p-> Reading(p.id,if(!demo)5 else if(i==10)3 else 0,raw[i],tick*500L,if(demo)1 else 2)}
    MaterialTheme(colorScheme=if(dark)darkColorScheme(primary=blue,secondary=teal,background=Color(0xFF10141B),surface=Color(0xFF1A222D))else lightColorScheme()){
        Scaffold(contentWindowInsets=WindowInsets.safeDrawing,bottomBar={NavigationBar{listOf("Live","Graphs","Codes","Logs","Setup").forEachIndexed{i,s->NavigationBarItem(selected=tab==i,onClick={tab=i},icon={Text(listOf("◴","≋","!","▣","⚙")[i],fontSize=22.sp)},label={Text(s)})}}}){padding->
            BoxWithConstraints(Modifier.padding(padding).fillMaxSize().padding(horizontal=12.dp)){
                val cols=if(maxWidth>=700.dp)4 else 2
                LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp),modifier=Modifier.fillMaxSize(),contentPadding=PaddingValues(vertical=12.dp)){
                    item{Text("YJ-SCAN",style=MaterialTheme.typography.headlineMedium);Text("1994 WRANGLER · 2.5L · PCM 56028829",style=MaterialTheme.typography.labelSmall);Text(if(demo)"DEMO MODE • SIMULATED DATA" else "OFFLINE • BLE NOT IMPLEMENTED",color=MaterialTheme.colorScheme.primary);HorizontalDivider(Modifier.padding(top=8.dp))}
                    when(tab){
                        0->{items(pids.filter{it.id in selected}.chunked(cols)){group->Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){group.forEach{p->val r=values.first{it.pid==p.id};Card(Modifier.weight(1f)){Column(Modifier.padding(12.dp),horizontalAlignment=Alignment.CenterHorizontally){Text(p.name,style=MaterialTheme.typography.labelMedium);if(p.id in listOf(17,5)){Canvas(Modifier.fillMaxWidth().height(86.dp)){val width=10.dp.toPx();val side=minOf(size.width,size.height*1.5f)-width;val top=Offset((size.width-side)/2, width/2);drawArc(Color.Gray.copy(alpha=.3f),150f,240f,false,top,Size(side,side),style=Stroke(width));drawArc(blue,150f,240f*((r.numeric()?.toFloat()?:0f)/p.max).coerceIn(0f,1f),false,top,Size(side,side),style=Stroke(width))}};Text(r.display(metric),fontSize=27.sp);Text(if(metric&&p.id in listOf(5,27))"°C" else if(metric&&p.id==11)"kPa" else p.unit);if(p.id in listOf(27,2,21,12,65,18))Text("Unverified",style=MaterialTheme.typography.labelSmall)}}};repeat(cols-group.size){Spacer(Modifier.weight(1f))}}};item{Text("Vehicle speed remains raw; calibration pending.")}}
                        1->{item{Text("Engine speed · rolling demo graph",style=MaterialTheme.typography.titleLarge);Card{Canvas(Modifier.fillMaxWidth().height(200.dp).padding(12.dp)){for(i in 0..4){val y=size.height*i/4;drawLine(Color.Gray.copy(alpha=.3f),Offset(0f,y),Offset(size.width,y))};history.zipWithNext().forEachIndexed{i,(a,b)->val step=size.width/59;drawLine(blue,Offset(i*step,size.height*(1-a/1600)),Offset((i+1)*step,size.height*(1-b/1600)),3f)}}};Text("0–1600 RPM · simulated samples")};item{Text("Additional sensor graphs planned for the next version.")}}
                        2->{item{Card{Column(Modifier.padding(16.dp)){Text("Fault codes",style=MaterialTheme.typography.titleLarge);Text(if(!demo)"Offline" else if(scanned)"Demo: no stored code bytes · 10 FE 0E" else "Demo request ready");Button(onClick={scanned=true},enabled=demo){Text("Read demo codes")};Text("Erase remains physical-scanner only.")}}}}
                        3->{item{Text("Data logging",style=MaterialTheme.typography.titleLarge);Text("Not enabled in v0.1. Future sessions will preserve raw readings, validity, timestamps and CSV export. No simulated data is recorded as vehicle data.")}}
                        4->{item{Text("Settings",style=MaterialTheme.typography.titleLarge);Row(verticalAlignment=Alignment.CenterVertically){Text("Demo mode",Modifier.weight(1f));Switch(demo,{demo=it;scanned=false})};Row(verticalAlignment=Alignment.CenterVertically){Text("Metric units",Modifier.weight(1f));Switch(metric,{metric=it})};Row(verticalAlignment=Alignment.CenterVertically){Text("Night mode",Modifier.weight(1f));Switch(dark,{dark=it})};Text("Dashboard gauges");pids.forEach{p->Row(verticalAlignment=Alignment.CenterVertically){Checkbox(p.id in selected,{checked->selected=if(checked)selected+p.id else selected.filter{it!=p.id}.toIntArray()});Text(p.name)}};Text("Raw data viewer · simulated",style=MaterialTheme.typography.titleMedium)};items(values){r->Text("PID %02X  raw %02X  status %d  t=%d ms".format(r.pid,r.raw,r.status,r.timestamp),style=MaterialTheme.typography.bodySmall)};item{Text("App 0.1 · Firmware protocol 1 · Felipe Rabat")}}
                    }
                }
            }
        }
    }
}