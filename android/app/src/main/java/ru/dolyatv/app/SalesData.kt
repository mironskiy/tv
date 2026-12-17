package ru.dolyatv.app
import android.content.Context
import org.json.JSONObject
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
object SalesData {
 const val PREFS="dolya_tv_data"; const val KEY="dolya-tv:v1"
 val brands=listOf("Левак","Haier","Hisense")
 fun month()=SimpleDateFormat("yyyy-MM",Locale.US).format(Date())
 fun day()=SimpleDateFormat("d",Locale.US).format(Date())
 fun load(c:Context):JSONObject=try{JSONObject(c.getSharedPreferences(PREFS,0).getString(KEY,"{}")?: "{}")}catch(e:Exception){JSONObject()}
 fun save(c:Context,o:JSONObject){c.getSharedPreferences(PREFS,0).edit().putString(KEY,o.toString()).apply();SalesWidget.refresh(c)}
 fun add(c:Context,i:Int,v:Double):Boolean {
  if(i !in 0..2 || !v.isFinite() || v<=0)return false
  val o=load(c);val m=o.optJSONObject(month())?:JSONObject().also{o.put(month(),it)}
  val a=m.optJSONArray(day())?:JSONArray(listOf(0,0,0)).also{m.put(day(),it)}
  a.put(i,kotlin.math.round((a.optDouble(i)+v)*100)/100);m.put(day(),a);save(c,o);return true
 }
 fun totals(c:Context):DoubleArray {
  val out=doubleArrayOf(0.0,0.0,0.0);val m=load(c).optJSONObject(month())?:return out
  val it=m.keys();while(it.hasNext()){val a=m.optJSONArray(it.next())?:continue;for(i in 0..2)out[i]+=a.optDouble(i)}
  return out
 }
 fun valid(o:JSONObject):Boolean {
  val it=o.keys();while(it.hasNext()){val k=it.next();if(!k.matches(Regex("""\d{4}-(0[1-9]|1[0-2])""")))return false
   val m=o.optJSONObject(k)?:return false;val ds=m.keys();while(ds.hasNext()){val d=ds.next();val dn=d.toIntOrNull()?:return false;if(dn !in 1..31)return false
    val a=m.optJSONArray(d)?:return false;if(a.length()!=3)return false
    for(i in 0..2){val n=a.opt(i);if(n !is Number || !n.toDouble().isFinite() || n.toDouble()<0)return false}
   }
  };return true
 }
}