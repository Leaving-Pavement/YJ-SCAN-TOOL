package com.yjscan.app

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.runtime.*
import java.util.UUID

fun blePermissions():Array<String> = if(Build.VERSION.SDK_INT>=31) arrayOf(Manifest.permission.BLUETOOTH_SCAN,Manifest.permission.BLUETOOTH_CONNECT) else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
fun bleAllowed(context:Context)=blePermissions().all{context.checkSelfPermission(it)==PackageManager.PERMISSION_GRANTED}

@SuppressLint("MissingPermission")
class BleLink(private val context:Context){
 private val handler=Handler(Looper.getMainLooper())
 private val adapter=(context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
 private val service=UUID.fromString(Protocol.uuid(0))
 private val live=UUID.fromString(Protocol.uuid(1))
 private val status=UUID.fromString(Protocol.uuid(2))
 private val cccd=UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
 private var gatt:BluetoothGatt?=null
 private var scanner:BluetoothLeScanner?=null
 private var active=false
 private var scanning=false
 private var lastFrame=0L
 private var pcm=0
 private var subscribed=false
 private var rssiPending=false
 private var rssiRequested=0L
 private var lastRssiPoll=0L
 private var rateStart=0L
 private var rateCount=0
 private var everConnected=false
 var rssi by mutableStateOf<Int?>(null);private set
 var scanRssi by mutableStateOf<Int?>(null);private set
 var minRssi by mutableStateOf<Int?>(null);private set
 var maxRssi by mutableStateOf<Int?>(null);private set
 var lastRssi by mutableStateOf<Int?>(null);private set
 var packets by mutableStateOf(0L);private set
 var malformed by mutableStateOf(0L);private set
 var packetRate by mutableStateOf(0.0);private set
 var packetAge by mutableStateOf<Long?>(null);private set
 var connections by mutableStateOf(0);private set
 var reconnects by mutableStateOf(0);private set
 var drops by mutableStateOf(0);private set
 var lastReason by mutableStateOf("None");private set
 var rssiErrors by mutableStateOf(0);private set
 val signalHistory=mutableStateListOf<Int?>()
 val events=mutableStateListOf<String>()
 private fun event(message:String){
  val stamp=java.text.SimpleDateFormat("HH:mm:ss",java.util.Locale.US).format(java.util.Date())
  events.add(0,stamp+"  "+message);if(events.size>80)events.removeAt(events.lastIndex)
 }
 private fun sample(value:Int?){signalHistory.add(value);if(signalHistory.size>120)signalHistory.removeAt(0)}
 fun resetDiagnostics(){packets=0;malformed=0;rateCount=0;rateStart=SystemClock.elapsedRealtime();packetRate=0.0;connections=0;reconnects=0;drops=0;lastReason="None";rssiErrors=0;minRssi=rssi;maxRssi=rssi;signalHistory.clear();events.clear();everConnected=subscribed;event("Diagnostics reset")}
 private fun disconnectWithReason(message:String){if(subscribed)drops++;lastReason=message;event(message+" · last RSSI "+(rssi?.toString()?:"—")+" dBm");disconnectInternal();schedule(message)}
 private val received=mutableMapOf<Int,Long>()
 val readings=mutableStateMapOf<Int,Reading>()
 var state by mutableStateOf("OFFLINE");private set
 var detail by mutableStateOf("Connect in Setup");private set
 private val pending=java.util.ArrayDeque<BluetoothGattCharacteristic>()
 private val retry=Runnable{if(active)scan()}
 private val timeout=Runnable{if(active)disconnectWithReason(if(scanning)"Scan timeout" else "Connection/setup timeout")}
 private val watch=object:Runnable{override fun run(){
  if(!active)return
  val now=SystemClock.elapsedRealtime()
  for(id in readings.keys.toList())if(now-(received[id]?:0L)>5000L){readings.remove(id);received.remove(id)}
  if(state=="LIVE" && readings.values.none{it.valid}){state="NO PCM";detail="Waiting for fresh valid readings"}
  packetAge=if(lastFrame>0)now-lastFrame else null
  if(rateStart==0L)rateStart=now
  if(now-rateStart>=2000){packetRate=rateCount*1000.0/(now-rateStart);rateCount=0;rateStart=now}
  if(subscribed&&now-lastRssiPoll>=2000){
   lastRssiPoll=now
   if(rssiPending&&now-rssiRequested>4000){rssiPending=false;rssiErrors++;rssi=null;sample(null)}
   if(!rssiPending){try{rssiPending=gatt?.readRemoteRssi()==true;rssiRequested=now;if(!rssiPending){rssiErrors++;rssi=null;sample(null)}}catch(_:Exception){rssiErrors++;rssi=null;sample(null)}}
  }
  if(gatt!=null && lastFrame>0 && now-lastFrame>15000){disconnectWithReason("APP: 15 s live-packet timeout")}
  handler.postDelayed(this,500)
 }}
 fun start(){if(active)return;active=true;scan();handler.removeCallbacks(watch);handler.post(watch)}
 fun stop(){if(active)event("Manual stop");active=false;handler.removeCallbacksAndMessages(null);disconnectInternal();state="OFFLINE";detail="Disconnected"}
 private fun clear(){if(subscribed)sample(null);subscribed=false;rssiPending=false;rssi=null;packetAge=null;packetRate=0.0;rateCount=0;rateStart=0;readings.clear();received.clear();lastFrame=0;pcm=0;pending.clear()}
 private fun stopScan(){if(scanning)try{scanner?.stopScan(scanCallback)}catch(_:Exception){};scanning=false;scanner=null}
 private fun disconnectInternal(){stopScan();val old=gatt;gatt=null;try{old?.disconnect();old?.close()}catch(_:Exception){};clear()}
 private fun schedule(message:String){handler.removeCallbacks(timeout);handler.removeCallbacks(retry);state="OFFLINE";detail=message;if(active)handler.postDelayed(retry,3000)}
 private fun scan(){
  if(!active)return
  disconnectInternal()
  if(!bleAllowed(context)){active=false;state="OFFLINE";detail="Bluetooth permission required";return}
  try{
   if(adapter?.isEnabled!=true){schedule("Turn on Bluetooth");return}
   scanner=adapter.bluetoothLeScanner
   if(scanner==null){schedule("Bluetooth scanner unavailable");return}
   state="SCANNING";detail="Searching for YJ-SCAN";scanning=true
   scanner?.startScan(listOf(ScanFilter.Builder().setServiceUuid(android.os.ParcelUuid(service)).build()),ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(),scanCallback)
   handler.postDelayed(timeout,12000)
  }catch(e:Exception){disconnectInternal();schedule("Scan failed: "+e.javaClass.simpleName)}
 }
 private val scanCallback=object:ScanCallback(){
  override fun onScanResult(callbackType:Int,result:ScanResult){handler.post{
   if(!active||!scanning)return@post
   scanRssi=result.rssi;event("Advertisement: "+result.rssi+" dBm");stopScan();handler.removeCallbacks(timeout);state="CONNECTING";detail="Connecting to scanner"
   try{gatt=result.device.connectGatt(context,false,callback,BluetoothDevice.TRANSPORT_LE);handler.postDelayed(timeout,12000)}catch(e:Exception){disconnectInternal();schedule("Connection failed")}
  }}
  override fun onScanFailed(errorCode:Int){handler.post{if(active&&scanning){disconnectInternal();schedule("Scan error "+errorCode)}}}
 }
 private fun fail(message:String){disconnectWithReason(message)}
 private fun subscribeNext(g:BluetoothGatt){
  val c=pending.poll()
  if(c==null){handler.removeCallbacks(timeout);lastFrame=SystemClock.elapsedRealtime();subscribed=true;lastRssiPoll=0;connections++;if(everConnected)reconnects++;everConnected=true;event("Notifications subscribed");state=if(readings.values.any{it.valid})"LIVE" else "NO PCM";detail="Bluetooth connected";return}
  try{
   val d=c.getDescriptor(cccd)
   if(d==null||!g.setCharacteristicNotification(c,true)){fail("Notification unavailable");return}
   val payload=if(c.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY !=0) BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE else BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
   val ok=if(Build.VERSION.SDK_INT>=33)g.writeDescriptor(d,payload)==BluetoothStatusCodes.SUCCESS else {d.value=payload;g.writeDescriptor(d)}
   if(!ok)fail("Subscription failed")
  }catch(_:Exception){fail("Subscription failed")}
 }
 private fun accept(g:BluetoothGatt,c:BluetoothGattCharacteristic,bytes:ByteArray){handler.post{
  if(g!==gatt||!active)return@post
  val now=SystemClock.elapsedRealtime()
  when(c.uuid){
   live->{val r=Protocol.live(bytes);if(r==null){malformed++;return@post};packets++;rateCount++;lastFrame=now;pcm=r.pcm
    if(pcm!=1){readings.clear();received.clear();state="NO PCM";detail="Scanner connected; PCM unavailable"}
    else {readings[r.pid]=r;received[r.pid]=now;if(r.valid){state="LIVE";detail="Receiving PCM data"}}
   }
   status->{val s=Protocol.status(bytes)?:return@post;pcm=s[1];if(pcm!=1){readings.clear();received.clear();state="NO PCM";detail="Scanner connected; PCM unavailable"}}
  }
 }}
 private val callback=object:BluetoothGattCallback(){
  override fun onReadRemoteRssi(g:BluetoothGatt,value:Int,statusCode:Int){handler.post{
   if(g!==gatt||!active||!subscribed)return@post
   rssiPending=false
   if(statusCode==BluetoothGatt.GATT_SUCCESS){rssi=value;lastRssi=value;minRssi=minOf(minRssi?:value,value);maxRssi=maxOf(maxRssi?:value,value);sample(value)}
   else{rssi=null;rssiErrors++;sample(null)}
  }}
  override fun onConnectionStateChange(g:BluetoothGatt,statusCode:Int,newState:Int){handler.post{
   if(g!==gatt||!active)return@post
   if(statusCode!=BluetoothGatt.GATT_SUCCESS||newState==BluetoothProfile.STATE_DISCONNECTED){fail("GATT disconnect: status "+statusCode+", state "+newState);return@post}
   if(newState==BluetoothProfile.STATE_CONNECTED){state="CONNECTING";detail="Discovering scanner service";try{if(!g.discoverServices())fail("Discovery failed")}catch(_:Exception){fail("Discovery failed")}}
  }}
  override fun onServicesDiscovered(g:BluetoothGatt,statusCode:Int){handler.post{
   if(g!==gatt||!active)return@post
   val svc=g.getService(service);val l=svc?.getCharacteristic(live);val st=svc?.getCharacteristic(status)
   if(statusCode!=BluetoothGatt.GATT_SUCCESS||l==null||st==null){fail("Scanner protocol not found");return@post}
   pending.clear();pending.add(l);pending.add(st);subscribeNext(g)
  }}
  override fun onDescriptorWrite(g:BluetoothGatt,d:BluetoothGattDescriptor,statusCode:Int){handler.post{if(g===gatt&&active){if(statusCode==BluetoothGatt.GATT_SUCCESS)subscribeNext(g) else fail("Notification setup failed")}}}
  @Deprecated("Legacy Android callback") override fun onCharacteristicChanged(g:BluetoothGatt,c:BluetoothGattCharacteristic){accept(g,c,c.value?.clone()?:return)}
  override fun onCharacteristicChanged(g:BluetoothGatt,c:BluetoothGattCharacteristic,value:ByteArray){accept(g,c,value.clone())}
 }
}
