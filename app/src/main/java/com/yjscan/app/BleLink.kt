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
 private val received=mutableMapOf<Int,Long>()
 val readings=mutableStateMapOf<Int,Reading>()
 var state by mutableStateOf("OFFLINE");private set
 var detail by mutableStateOf("Connect in Setup");private set
 private val pending=java.util.ArrayDeque<BluetoothGattCharacteristic>()
 private val retry=Runnable{if(active)scan()}
 private val timeout=Runnable{if(active){disconnectInternal();schedule("Connection timed out")}}
 private val watch=object:Runnable{override fun run(){
  if(!active)return
  val now=SystemClock.elapsedRealtime()
  for(id in readings.keys.toList())if(now-(received[id]?:0L)>5000L){readings.remove(id);received.remove(id)}
  if(state=="LIVE" && readings.values.none{it.valid}){state="NO PCM";detail="Waiting for fresh valid readings"}
  if(gatt!=null && lastFrame>0 && now-lastFrame>15000){disconnectInternal();schedule("Data timeout")}
  handler.postDelayed(this,500)
 }}
 fun start(){if(active)return;active=true;scan();handler.removeCallbacks(watch);handler.post(watch)}
 fun stop(){active=false;handler.removeCallbacksAndMessages(null);disconnectInternal();state="OFFLINE";detail="Disconnected"}
 private fun clear(){readings.clear();received.clear();lastFrame=0;pcm=0;pending.clear()}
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
   stopScan();handler.removeCallbacks(timeout);state="CONNECTING";detail="Connecting to scanner"
   try{gatt=result.device.connectGatt(context,false,callback,BluetoothDevice.TRANSPORT_LE);handler.postDelayed(timeout,12000)}catch(e:Exception){disconnectInternal();schedule("Connection failed")}
  }}
  override fun onScanFailed(errorCode:Int){handler.post{if(active&&scanning){disconnectInternal();schedule("Scan error "+errorCode)}}}
 }
 private fun fail(message:String){disconnectInternal();schedule(message)}
 private fun subscribeNext(g:BluetoothGatt){
  val c=pending.poll()
  if(c==null){handler.removeCallbacks(timeout);lastFrame=SystemClock.elapsedRealtime();state="NO PCM";detail="Bluetooth connected; waiting for PCM";return}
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
   live->{val r=Protocol.live(bytes)?:return@post;lastFrame=now;pcm=r.pcm
    if(pcm!=1){readings.clear();received.clear();state="NO PCM";detail="Scanner connected; PCM unavailable"}
    else {readings[r.pid]=r;received[r.pid]=now;if(r.valid){state="LIVE";detail="Receiving PCM data"}}
   }
   status->{val s=Protocol.status(bytes)?:return@post;pcm=s[1];if(pcm!=1){readings.clear();received.clear();state="NO PCM";detail="Scanner connected; PCM unavailable"}}
  }
 }}
 private val callback=object:BluetoothGattCallback(){
  override fun onConnectionStateChange(g:BluetoothGatt,statusCode:Int,newState:Int){handler.post{
   if(g!==gatt||!active)return@post
   if(statusCode!=BluetoothGatt.GATT_SUCCESS||newState==BluetoothProfile.STATE_DISCONNECTED){fail("Scanner disconnected");return@post}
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
