package ru.dolyatv.app
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.text.NumberFormat
import java.util.Locale
class SalesWidget:AppWidgetProvider(){
 override fun onUpdate(c:Context,m:AppWidgetManager,ids:IntArray){ids.forEach{update(c,m,it)}}
 companion object{
  fun refresh(c:Context){val m=AppWidgetManager.getInstance(c);m.getAppWidgetIds(ComponentName(c,SalesWidget::class.java)).forEach{update(c,m,it)}}
  private fun update(c:Context,m:AppWidgetManager,id:Int){
   val t=SalesData.totals(c);val total=t.sum();val pct=if(total>0)t[2]/total*100 else 0.0
   val f=NumberFormat.getNumberInstance(Locale("ru","RU"))
   val v=RemoteViews(c.packageName,R.layout.widget)
   v.setTextViewText(R.id.widget_month,"Оборот: "+f.format(total)+" ₽")
   v.setTextViewText(R.id.widget_share,"Доля Hisense: "+String.format(Locale.US,"%.1f",pct)+"%")
   val pi=PendingIntent.getActivity(c,0,Intent(c,MainActivity::class.java),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
   v.setOnClickPendingIntent(R.id.widget_open,pi);m.updateAppWidget(id,v)
  }
 }
}